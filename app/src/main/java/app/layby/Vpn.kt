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
    enum class Kind { WG_PIA, WG_FILE, SOCKS5, HTTP }

    /** A provider preset: what to ask for and where to find it. */
    class Provider(val id: String, val name: String, val kind: Kind, val port: Int, val servers: List<Pair<String, String>>,
                   val userHint: String, val help: String)

    val PROVIDERS = listOf(
        Provider("pia_wg", tr("Private Internet Access · WireGuard"), Kind.WG_PIA, 0, emptyList(),
            tr("PIA username (starts with p)"),
            tr("Recommended. Your normal PIA login and a location of your choice: Layby signs in and sets up a WireGuard connection by itself.")),
        Provider("wg_file", tr("WireGuard file · any provider"), Kind.WG_FILE, 0, emptyList(), "",
            tr("Proton VPN, Mullvad, Surfshark, Windscribe, IVPN and others let you download a WireGuard file (.conf) from your account. Pick it here.")),
        Provider("nordvpn", tr("NordVPN · SOCKS5 (not encrypted)"), Kind.SOCKS5, 1080,
            listOf("Stockholm, Sweden" to "stockholm.se.socks.nordhold.net", "San Francisco, USA" to "san-francisco.us.socks.nordhold.net"),
            tr("Service username"),
            tr("Use your NordVPN service credentials, not your email login: Nord Account › NordVPN › Set up NordVPN manually › Service credentials. Server names are listed in NordVPN's help pages (search \"NordVPN SOCKS5 servers\").")),
        Provider("pia", tr("Private Internet Access · SOCKS5 (Netherlands only)"), Kind.SOCKS5, 1080,
            listOf("Netherlands" to "proxy-nl.privateinternetaccess.com"),
            tr("SOCKS username (starts with x)"),
            tr("Use PIA's separate SOCKS5 login, not your p-username: sign in at privateinternetaccess.com › Downloads › VPN Settings › SOCKS › Generate.")),
        Provider("surfshark", tr("Surfshark · SOCKS5 (not encrypted)"), Kind.SOCKS5, 1080, emptyList(),
            tr("Service username"),
            tr("Use Surfshark's manual-setup credentials: surfshark.com › VPN › Manual setup › Credentials. Copy a SOCKS5 server address from Surfshark's help pages.")),
        Provider("socks5", tr("Other · SOCKS5 proxy"), Kind.SOCKS5, 1080, emptyList(), tr("Username (if any)"),
            tr("Any SOCKS5 proxy with a username and password, from your VPN provider or elsewhere.")),
        Provider("http", tr("Other · HTTP proxy"), Kind.HTTP, 8080, emptyList(), tr("Username (if any)"),
            tr("Any HTTP proxy (with CONNECT support), with or without a login.")),
    )

    fun provider(id: String?) = PROVIDERS.firstOrNull { it.id == id }

    data class Config(val on: Boolean, val providerId: String, val server: String, val port: Int, val user: String, val pass: String,
                      val region: String = "", val regionName: String = "", val wgConf: String = "") {
        val kind get() = provider(providerId)?.kind ?: Kind.SOCKS5
        val complete get() = when (kind) {
            Kind.WG_PIA -> user.isNotBlank() && pass.isNotBlank() && region.isNotBlank()
            Kind.WG_FILE -> wgConf.isNotBlank()
            else -> server.isNotBlank() && port in 1..65535
        }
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
            providerId = p.getString("provider", "pia_wg")!!,
            server = p.getString("server", "")!!,
            port = p.getInt("port", 1080),
            user = Secret.decrypt(p.getString("user", null)) ?: "",
            pass = Secret.decrypt(p.getString("pass", null)) ?: "",
            region = p.getString("region", "")!!, regionName = p.getString("regionName", "")!!,
            wgConf = Secret.decrypt(p.getString("wg", null)) ?: "",
        )
    }

    fun save(c: Context, cfg: Config) {
        appContext = c.applicationContext
        c.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putBoolean("on", cfg.on).putString("provider", cfg.providerId).putString("server", cfg.server.trim())
            .putInt("port", cfg.port).putString("user", Secret.encrypt(cfg.user)).putString("pass", Secret.encrypt(cfg.pass))
            .putString("region", cfg.region).putString("regionName", cfg.regionName).putString("wg", Secret.encrypt(cfg.wgConf))
            .apply()
        apply(c, cfg)
    }

    /** Called when Layby starts (phone app and car). */
    fun init(c: Context) {
        appContext = c.applicationContext
        if (active == null && !starting) apply(c.applicationContext, load(c))
    }

    @Volatile var appContext: Context? = null

    val webSupported: Boolean get() = WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)

    @Synchronized
    fun apply(c: Context, cfg: Config) {
        stop()
        if (!cfg.on || !cfg.complete) return
        if (!webSupported) { problem = tr("This phone's Android System WebView is too old for VPN for Layby. Update it from Google Play."); return }
        val gen = ++generation
        if (cfg.kind == Kind.WG_PIA || cfg.kind == Kind.WG_FILE) {
            // Until the tunnel is up, point everything at a closed port: pages wait rather than leak.
            route(1)
            starting = true
            Net.io.execute {
                try {
                    val t = WgTunnel.start(c, cfg)
                    synchronized(this) {
                        if (gen != generation) { t.stop(); return@execute }
                        wg = t
                        startRelay(Config(true, "socks5", "127.0.0.1", t.port, "", ""), cfg)
                    }
                } catch (e: Exception) {
                    synchronized(this) { if (gen == generation) problem = e.message ?: tr("Couldn't start WireGuard") }
                } finally { starting = false }
            }
        } else startRelay(cfg, cfg)
    }

    @Volatile private var generation = 0
    @Volatile var starting = false
        private set
    private var wg: WgTunnel? = null

    private fun startRelay(upstream: Config, cfg: Config) {
        try {
            val lp = LocalProxy(upstream).also { it.start() }
            local = lp
            route(lp.port)
            active = cfg
        } catch (e: Exception) {
            problem = tr("Couldn't start: %1\$s", e.message)
        }
    }

    /** Points Layby's web views and downloads at 127.0.0.1:[port]. */
    private fun route(port: Int) {
        ProxyController.getInstance().setProxyOverride(
            ProxyConfig.Builder().addProxyRule("127.0.0.1:$port").build(), { it.run() }, {})
        for (s in listOf("http", "https")) { System.setProperty("$s.proxyHost", "127.0.0.1"); System.setProperty("$s.proxyPort", port.toString()) }
        System.setProperty("http.nonProxyHosts", "localhost|127.*|[::1]")
    }

    @Synchronized
    private fun stop() {
        problem = null
        active = null
        generation++
        local?.stop(); local = null
        wg?.stop(); wg = null
        for (s in listOf("http", "https")) { System.clearProperty("$s.proxyHost"); System.clearProperty("$s.proxyPort") }
        try { if (webSupported) ProxyController.getInstance().clearProxyOverride({ it.run() }, {}) } catch (_: Exception) {}
    }

    /** Result of a connection test: the address and country websites see. */
    class TestResult(val ok: Boolean, val text: String)

    /** Tries [cfg] without saving it: asks ipinfo.io through the provider which address it sees. Call off the main thread. */
    fun test(cfg: Config): TestResult {
        if (!cfg.complete) return TestResult(false, tr("Fill in the details first"))
        var tunnel: WgTunnel? = null
        var lp: LocalProxy? = null
        return try {
            val up = if (cfg.kind == Kind.WG_PIA || cfg.kind == Kind.WG_FILE) {
                tunnel = WgTunnel.start(appContext!!, cfg)
                Config(true, "socks5", "127.0.0.1", tunnel.port, "", "")
            } else cfg
            lp = LocalProxy(up).also { it.start() }
            val conn = URL("https://ipinfo.io/json").openConnection(Proxy(Proxy.Type.HTTP, InetSocketAddress("127.0.0.1", lp.port))) as java.net.HttpURLConnection
            conn.connectTimeout = 12000; conn.readTimeout = 12000
            conn.setRequestProperty("User-Agent", "Layby")
            val code = conn.responseCode
            if (code !in 200..299) return TestResult(false, (lp.lastError ?: tr("The server answered %1\$s", code)))
            val j = JSONObject(conn.inputStream.bufferedReader().readText())
            val place = listOf(j.optString("city"), j.optString("country")).filter { it.isNotBlank() }.joinToString(", ")
            TestResult(true, tr("Connected · websites now see %1\$s%2\$s", j.optString("ip"), if (place.isNotBlank()) " ($place)" else "") +
                (j.optString("org").takeIf { it.isNotBlank() }?.let { " · $it" } ?: ""))
        } catch (e: Exception) {
            TestResult(false, lp?.lastError ?: (e.message ?: tr("Couldn't connect")))
        } finally { lp?.stop(); tunnel?.stop() }
    }

    fun summary(c: Context): String {
        val cfg = load(c)
        if (!cfg.on) return tr("Off · send only Layby's traffic through your VPN (WireGuard: PIA, Proton, Mullvad…)")
        problem?.let { return tr("Problem · %1\$s", it) }
        if (starting) return tr("Connecting…")
        if (cfg.kind == Kind.WG_PIA) return tr("On · PIA WireGuard · %1\$s", cfg.regionName.ifBlank { cfg.region })
        if (cfg.kind == Kind.WG_FILE) return tr("On · WireGuard · %1\$s", WgTunnel.describe(cfg.wgConf))
        val name = provider(cfg.providerId)?.name?.substringBefore(" · ") ?: "Proxy"
        val place = provider(cfg.providerId)?.servers?.firstOrNull { it.second == cfg.server }?.first ?: cfg.server
        return tr("On · %1\$s · %2\$s", name, place)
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

/** A WireGuard tunnel running inside Layby (Go library in wg/), reachable as a SOCKS5 proxy on 127.0.0.1:[port]. */
class WgTunnel private constructor(val port: Int) {
    fun stop() { try { app.layby.wg.laybywg.Laybywg.stop(port.toLong()) } catch (_: Throwable) {} }

    companion object {
        /** Builds the config (signing in to PIA if needed) and starts the tunnel. Slow: call off the main thread. */
        fun start(c: Context, cfg: Vpn.Config): WgTunnel {
            val conf = when (cfg.kind) {
                Vpn.Kind.WG_PIA -> goCall { app.layby.wg.laybywg.Laybywg.piaConfig(cfg.user, cfg.pass, cfg.region) }
                else -> cfg.wgConf
            }
            val f = java.io.File(c.noBackupFilesDir, "wg-${System.nanoTime()}.conf")
            try {
                f.writeText(conf)
                return WgTunnel(goCall { app.layby.wg.laybywg.Laybywg.start(f.absolutePath) }.toInt())
            } finally { f.delete() } // holds a private key: only on disk for the moment it takes to read it
        }

        /** PIA locations as (id, "Name") pairs. Slow. */
        fun piaRegions(): List<Pair<String, String>> {
            val arr = org.json.JSONArray(goCall { app.layby.wg.laybywg.Laybywg.piaRegions() })
            return (0 until arr.length()).map { arr.getJSONObject(it).let { o -> o.getString("id") to o.getString("name") } }
        }

        /** "host:port" of a WireGuard file, or throws with a readable reason. */
        fun check(conf: String): String = goCall { app.layby.wg.laybywg.Laybywg.describe(conf) }

        fun describe(conf: String): String = try { check(conf).substringBefore(':') } catch (e: Exception) { "file" }

        /** Go errors arrive as exceptions whose message is already in plain words; keep only that. */
        private fun <T> goCall(f: () -> T): T = try { f() } catch (e: LinkageError) {
            // WireGuard is built for 64-bit phones only (keeps Layby small); older 32-bit phones can still use SOCKS5.
            throw java.io.IOException(tr("WireGuard isn't available on this phone (it needs a 64-bit phone). The SOCKS5 options still work."))
        } catch (e: Exception) {
            throw java.io.IOException((e.message ?: tr("WireGuard error")).replaceFirstChar { it.uppercase() })
        }
    }
}
