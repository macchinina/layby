package app.layby

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import org.json.JSONObject
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.URL
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * "VPN for Layby": sends only Layby's own traffic (its web pages, Live TV, downloads) through a proxy server of the
 * user's VPN provider. The rest of the phone, and Android Auto itself, keep the normal connection, so it can't upset
 * Android Auto the way a whole-phone VPN sometimes does.
 *
 * How: a tiny proxy inside the app ([LocalProxy], on 127.0.0.1) forwards everything to the provider's server, adding
 * the login. Layby's web views and its downloads are pointed at it. If the provider's server can't be reached,
 * pages simply don't load: nothing goes out over the normal connection by mistake.
 */
object Vpn {
    enum class Kind { SOCKS5, HTTP }

    /** A provider preset: what to ask for and where to find it. */
    class Provider(val id: String, val name: String, val kind: Kind, val port: Int, val servers: List<Pair<String, String>>,
                   val userHint: String, val help: String)

    val PROVIDERS = listOf(
        Provider("nordvpn", "NordVPN", Kind.SOCKS5, 1080,
            listOf("Stockholm, Sweden" to "stockholm.se.socks.nordhold.net", "San Francisco, USA" to "san-francisco.us.socks.nordhold.net"),
            "Service username",
            "Use your NordVPN service credentials, not your email login: Nord Account › NordVPN › Set up NordVPN manually › Service credentials. Server names are listed in NordVPN's help pages (search \"NordVPN SOCKS5 servers\")."),
        Provider("pia", "Private Internet Access", Kind.SOCKS5, 1080,
            listOf("Netherlands" to "proxy-nl.privateinternetaccess.com"),
            "SOCKS username (starts with x)",
            "Use PIA's separate SOCKS5 login, not your p-username: sign in at privateinternetaccess.com › Downloads › VPN Settings › SOCKS › Generate."),
        Provider("surfshark", "Surfshark", Kind.SOCKS5, 1080, emptyList(),
            "Service username",
            "Use Surfshark's manual-setup credentials: surfshark.com › VPN › Manual setup › Credentials. Copy a SOCKS5 server address from Surfshark's help pages."),
        Provider("socks5", "Other · SOCKS5 proxy", Kind.SOCKS5, 1080, emptyList(), "Username (if any)",
            "Any SOCKS5 proxy with a username and password, from your VPN provider or elsewhere."),
        Provider("http", "Other · HTTP proxy", Kind.HTTP, 8080, emptyList(), "Username (if any)",
            "Any HTTP proxy (with CONNECT support), with or without a login."),
    )

    fun provider(id: String?) = PROVIDERS.firstOrNull { it.id == id }

    data class Config(val on: Boolean, val providerId: String, val server: String, val port: Int, val user: String, val pass: String) {
        val kind get() = provider(providerId)?.kind ?: Kind.SOCKS5
        val complete get() = server.isNotBlank() && port in 1..65535
    }

    private const val PREFS = "vpn" // left out of the settings backup (see Backup.keep)
    private var local: LocalProxy? = null
    @Volatile var active: Config? = null
        private set
    /** Why the last start failed, for the settings screen (null = fine or off). */
    @Volatile var problem: String? = null
        private set

    fun load(c: Context): Config {
        val p = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        return Config(
            on = p.getBoolean("on", false),
            providerId = p.getString("provider", "nordvpn")!!,
            server = p.getString("server", "")!!,
            port = p.getInt("port", 1080),
            user = Secret.decrypt(p.getString("user", null)) ?: "",
            pass = Secret.decrypt(p.getString("pass", null)) ?: "",
        )
    }

    fun save(c: Context, cfg: Config) {
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("on", cfg.on).putString("provider", cfg.providerId).putString("server", cfg.server.trim())
            .putInt("port", cfg.port).putString("user", Secret.encrypt(cfg.user)).putString("pass", Secret.encrypt(cfg.pass))
            .apply()
        apply(c, cfg)
    }

    /** Called when Layby starts (phone app and car). */
    fun init(c: Context) { if (active == null) apply(c.applicationContext, load(c)) }

    val webSupported: Boolean get() = WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)

    @Synchronized
    fun apply(c: Context, cfg: Config) {
        stop()
        if (!cfg.on || !cfg.complete) return
        if (!webSupported) { problem = "This phone's Android System WebView is too old for VPN for Layby. Update it from Google Play."; return }
        try {
            val lp = LocalProxy(cfg).also { it.start() }
            local = lp
            val addr = "127.0.0.1:${lp.port}"
            ProxyController.getInstance().setProxyOverride(
                ProxyConfig.Builder().addProxyRule(addr).build(), { it.run() }, {})
            // Layby's own downloads (Live TV, playlists, guide, logos, updates) go the same way.
            for (s in listOf("http", "https")) { System.setProperty("$s.proxyHost", "127.0.0.1"); System.setProperty("$s.proxyPort", lp.port.toString()) }
            System.setProperty("http.nonProxyHosts", "localhost|127.*|[::1]")
            active = cfg
        } catch (e: Exception) {
            problem = "Couldn't start: ${e.message}"
            stop()
        }
    }

    @Synchronized
    private fun stop() {
        problem = null
        active = null
        local?.stop(); local = null
        for (s in listOf("http", "https")) { System.clearProperty("$s.proxyHost"); System.clearProperty("$s.proxyPort") }
        try { if (webSupported) ProxyController.getInstance().clearProxyOverride({ it.run() }, {}) } catch (_: Exception) {}
    }

    /** Result of a connection test: the address and country websites see. */
    class TestResult(val ok: Boolean, val text: String)

    /** Tries [cfg] without saving it: asks ipinfo.io through the provider which address it sees. Call off the main thread. */
    fun test(cfg: Config): TestResult {
        if (!cfg.complete) return TestResult(false, "Enter a server first")
        val lp = LocalProxy(cfg)
        return try {
            lp.start()
            val conn = URL("https://ipinfo.io/json").openConnection(Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", lp.port))) as java.net.HttpURLConnection
            conn.connectTimeout = 12000; conn.readTimeout = 12000
            conn.setRequestProperty("User-Agent", "Layby")
            val code = conn.responseCode
            if (code !in 200..299) return TestResult(false, (lp.lastError ?: "The server answered $code"))
            val j = JSONObject(conn.inputStream.bufferedReader().readText())
            val place = listOf(j.optString("city"), j.optString("country")).filter { it.isNotBlank() }.joinToString(", ")
            TestResult(true, "Connected · websites now see ${j.optString("ip")}${if (place.isNotBlank()) " ($place)" else ""}" +
                (j.optString("org").takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""))
        } catch (e: Exception) {
            TestResult(false, lp.lastError ?: (e.message ?: "Couldn't connect"))
        } finally { lp.stop() }
    }

    fun summary(c: Context): String {
        val cfg = load(c)
        if (!cfg.on) return "Off · send only Layby's traffic through your VPN provider (NordVPN, PIA, Surfshark…)"
        problem?.let { return "Problem · $it" }
        val name = provider(cfg.providerId)?.name ?: "Proxy"
        val place = provider(cfg.providerId)?.servers?.firstOrNull { it.second == cfg.server }?.first ?: cfg.server
        return "On · $name · $place"
    }
}

/** Keeps the VPN login encrypted with a key that never leaves this phone's secure hardware (Android Keystore). */
private object Secret {
    private const val ALIAS = "layby_vpn"

    private fun key(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
        g.init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        return g.generateKey()
    }

    fun encrypt(s: String): String? = if (s.isEmpty()) null else try {
        val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key()) }
        Base64.encodeToString(c.iv, Base64.NO_WRAP) + ":" + Base64.encodeToString(c.doFinal(s.toByteArray()), Base64.NO_WRAP)
    } catch (e: Exception) { null }

    /** Null if missing or unreadable (e.g. restored onto another phone, whose keys differ). */
    fun decrypt(s: String?): String? = try {
        if (s == null) null else {
            val (iv, data) = s.split(":").let { Base64.decode(it[0], Base64.NO_WRAP) to Base64.decode(it[1], Base64.NO_WRAP) }
            val c = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, iv)) }
            String(c.doFinal(data))
        }
    } catch (e: Exception) { null }
}
