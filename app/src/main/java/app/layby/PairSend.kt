package app.layby

import android.content.Context
import android.net.Uri
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * 6.2: sends this phone's setup to Layby Web in a car's browser (Tesla, Volvo…). The car shows a code (and a QR code
 * with it); the phone locks the setup with that code (AES-GCM, key from the code) and leaves it on Layby's server under
 * an id also made from the code. The car takes it once; after 10 minutes it is gone. The server never gets the code,
 * so it can't read anything. Same format and crypto as getlayby.com/car (car.js, "pairing with a code").
 */
object PairSend {
    private const val SB = "https://lbxoiugztewxuozsrwda.supabase.co/rest/v1/rpc/pair_put"
    private const val CHARS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789"

    /** "gdxr-5gvd", "GDXR5GVD" or the car's QR link (…/car/#send=GDXR5GVD) → "GDXR5GVD"; null if it isn't a code. */
    fun code(raw: String): String? {
        val s = raw.trim().let { t -> Regex("""(?:#send=|/car/send/?#)([A-Za-z0-9-]{8,9})""").find(t)?.groupValues?.get(1) ?: t }
        val c = s.uppercase().filter { it.isLetterOrDigit() }
        return c.takeIf { it.length == 8 && it.all { ch -> ch in CHARS } }
    }

    internal fun boxId(code: String): String =
        MessageDigest.getInstance("SHA-256").digest("layby-pair-id|$code".toByteArray()).joinToString("") { "%02x".format(it) }

    internal fun lock(code: String, plain: ByteArray, iv: ByteArray = ByteArray(12).also { SecureRandom().nextBytes(it) }): String {
        val spec = PBEKeySpec(code.toCharArray(), "layby-pair-key".toByteArray(), 150_000, 256)
        val key = SecretKeySpec(SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded, "AES")
        val ct = Cipher.getInstance("AES/GCM/NoPadding").apply { init(Cipher.ENCRYPT_MODE, key, GCMParameterSpec(128, iv)) }.doFinal(plain)
        return android.util.Base64.encodeToString(iv + ct, android.util.Base64.NO_WRAP)
    }

    /** The same setup Layby Web sends: favourite stations, followed podcasts, playlist links, a few settings. */
    fun setup(c: Context): JSONObject {
        // 6.2.1: stations and podcasts travel with their names and pictures, so the car shows the lists straight
        // away (no lookup that can fail in the car). "r", "p" and "m" stay for Layby Web pages from 6.2.0.
        val allFavs = Radio.favourites(c); val favs = allFavs.take(300)
        val radio = JSONArray().apply { allFavs.forEach { put(it.id) } }
        val rs = JSONArray().apply { favs.forEach { put(JSONObject().put("id", it.id).put("n", it.name).put("u", it.url).put("l", it.logo).put("c", it.codec)) } }
        val allSubs = try { app.layby.core.db.LaybyDb.get(c).podcasts().subscriptions() } catch (_: Exception) { emptyList() }
        val subs = allSubs.take(300)
        val pods = JSONArray().apply { allSubs.forEach { put(it.url) } }
        val pt = JSONArray().apply { subs.forEach { put(JSONObject().put("f", it.url).put("t", it.title).put("i", it.art).put("a", it.author)) } }
        val lists = JSONArray(); val names = JSONArray()
        app.layby.tv.TvSources.all(c).forEach { s ->
            val u = if (s.type == "xtream") "${s.url.trimEnd('/')}/get.php?username=${Uri.encode(s.user)}&password=${Uri.encode(s.pass)}&type=m3u_plus&output=ts" else s.url
            if (u.startsWith("http")) { lists.put(u); names.put(s.name) }
        }
        val lang = if (L10n.chosen(c) == "it" || (L10n.chosen(c) == "system" && java.util.Locale.getDefault().language == "it")) "it" else "en"
        val s = JSONObject().put("unit", if (Prefs.miles(c)) "mph" else "kmh").put("lang", lang)
            .put("country", Radio.homeCountry() ?: "IT")
        val out = JSONObject().put("v", 1).put("r", radio).put("rs", rs).put("p", pods).put("pt", pt).put("m", lists).put("mn", names).put("s", s)
        // 6.2.2: with Premium, the phone's anonymous Premium fingerprint, so Layby Web in the car can ask the server
        // for the same Premium (the one-way hash Layby already uses for codes, never the phone's ID).
        if (Premium.unlocked(c)) out.put("pd", Premium.device(c))
        return out
    }

    /** The server keeps boxes up to 200,000 characters: without pictures first, then with the ids alone. */
    internal fun fit(d: JSONObject): String {
        var t = d.toString(); if (t.toByteArray().size <= 140_000) return t
        for (k in listOf("rs" to "l", "pt" to "i")) d.optJSONArray(k.first)?.let { a -> for (i in 0 until a.length()) a.optJSONObject(i)?.remove(k.second) }
        t = d.toString(); if (t.toByteArray().size <= 140_000) return t
        d.remove("rs"); d.remove("pt"); return d.toString()
    }

    /** Runs off the main thread. True when the car can now take it. */
    fun send(c: Context, code: String): Boolean {
        val body = JSONObject().put("p_id", boxId(code)).put("p_data", lock(code, fit(setup(c)).toByteArray()))
        val conn = URL(SB).openConnection() as HttpURLConnection
        conn.requestMethod = "POST"; conn.doOutput = true; conn.connectTimeout = 12_000; conn.readTimeout = 15_000
        conn.setRequestProperty("apikey", Premium.KEY); conn.setRequestProperty("Content-Type", "application/json")
        return try {
            conn.outputStream.use { it.write(body.toString().toByteArray()) }
            conn.responseCode in 200..299 && conn.inputStream.bufferedReader().use { it.readText() }.trim() == "true"
        } finally { conn.disconnect() }
    }
}

/** Phone: "Send to Layby Web": scan the car's code or type it. */
class PairSendActivity : AppCompatActivity() {
    private lateinit var u: PhoneUi
    private lateinit var input: EditText

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = tr("Send to Layby Web")
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        u = PhoneUi(this)
        val col = u.page()
        col.addView(u.note(tr("For cars without Android Auto. In the car's browser, open getlayby.com/car › Send to car › Show a code. Then scan it here, or type it.")))
        col.addView(u.bigButton(tr("Scan the car's code")) { scan() }, u.lp(14))
        input = EditText(this).apply {
            hint = "XXXX-XXXX"; setSingleLine(); inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
            setTextColor(PhoneUi.TEXT); setHintTextColor(PhoneUi.MUTED); textSize = 22f; gravity = Gravity.CENTER
            background = u.rounded(PhoneUi.CARD, 14, PhoneUi.LINE); setPadding(u.dp(16), u.dp(12), u.dp(16), u.dp(12))
        }
        col.addView(input, u.lp(14))
        col.addView(u.bigButton(tr("Send"), PhoneUi.BLUE, filled = false) { send(input.text.toString()) }, u.lp(10))
        col.addView(u.note(tr("Sent: your favourite stations, followed podcasts, Live TV playlists (with their logins) and your units and language. They are locked on this phone with the car's code and wait on Layby's server for at most 10 minutes; the server can't read them. Use it only with your own car.")))
        // Opened from the car's QR code: only getlayby.com links, and only to fill in the code; sending is a tap.
        intent?.data?.takeIf { it.scheme == "https" && it.host == "getlayby.com" }?.toString()?.let { d -> PairSend.code(d)?.let { input.setText(it.chunked(4).joinToString("-")) } }
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }

    private fun scan() {
        try {
            val opts = com.google.mlkit.vision.codescanner.GmsBarcodeScannerOptions.Builder()
                .setBarcodeFormats(com.google.mlkit.vision.barcode.common.Barcode.FORMAT_QR_CODE).build()
            com.google.mlkit.vision.codescanner.GmsBarcodeScanning.getClient(this, opts).startScan()
                .addOnSuccessListener { b ->
                    val c = PairSend.code(b.rawValue.orEmpty())
                    // Filled in, not sent: the person checks it's their car and taps Send.
                    if (c == null) toast(tr("That isn't a Layby Web code.")) else input.setText(c.chunked(4).joinToString("-"))
                }
                .addOnFailureListener { toast(tr("The scanner isn't available on this phone. Type the code instead.")) }
        } catch (_: Throwable) { toast(tr("The scanner isn't available on this phone. Type the code instead.")) }
    }

    private fun send(raw: String) {
        val code = PairSend.code(raw) ?: return toast(tr("That code isn't valid."))
        toast(tr("Sending…"))
        val app = applicationContext
        Net.io.execute {
            val ok = try { PairSend.send(app, code) } catch (_: Exception) { false }
            Net.main.post { if (!isFinishing) toast(if (ok) tr("Sent to the car") else tr("Couldn't reach Layby's server. Try again.")) }
        }
    }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_LONG).show()
}
