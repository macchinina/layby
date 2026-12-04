package app.layby

import android.content.Context
import org.json.JSONObject

/**
 * "A new version is out": checks Layby's latest release on GitHub at most every 6 hours and remembers it.
 * The phone app shows a banner with a download button; the car's home screen shows a short note.
 * Nothing is installed automatically: install it the same way as before (AA Enabler, UnknownAuto or KingInstaller).
 */
object Updates {
    private const val API = "https://api.github.com/repos/macchinina/layby/releases/latest"
    const val PAGE = "https://github.com/macchinina/layby/releases/latest"
    private const val EVERY_MS = 6 * 60 * 60 * 1000L

    class Release(val version: String, val apkUrl: String, val notes: String)

    private fun prefs(c: Context) = c.getSharedPreferences("updates", Context.MODE_PRIVATE)

    fun current(c: Context): String = try {
        c.packageManager.getPackageInfo(c.packageName, 0).versionName ?: "0"
    } catch (e: Exception) { "0" }

    /** The newer release we know about, or null if Layby is up to date (or we haven't checked yet). */
    fun available(c: Context): Release? {
        val p = prefs(c)
        val v = p.getString("version", null) ?: return null
        if (!newer(v, current(c))) return null
        if (p.getString("dismissed", null) == v) return null
        return Release(v, p.getString("apk", PAGE)!!, p.getString("notes", "")!!)
    }

    /** "Later" on the phone banner: hide it until the next version. */
    fun dismiss(c: Context) {
        prefs(c).getString("version", null)?.let { prefs(c).edit().putString("dismissed", it).apply() }
    }

    /** Checks GitHub in the background if it's time; [onNew] runs on the main thread when a newer version is found. */
    fun check(c: Context, force: Boolean = false, onNew: (Release) -> Unit = {}) {
        val app = c.applicationContext
        val p = prefs(app)
        val now = System.currentTimeMillis()
        if (!force && now - p.getLong("checked", 0) < EVERY_MS) return
        p.edit().putLong("checked", now).apply()
        Net.io.execute {
            try {
                val o = JSONObject(Net.getText(API))
                val v = o.optString("tag_name").removePrefix("v").ifBlank { return@execute }
                val assets = o.optJSONArray("assets")
                var apk = PAGE
                if (assets != null) for (i in 0 until assets.length()) {
                    val a = assets.getJSONObject(i)
                    if (a.optString("name").endsWith(".apk")) { apk = a.optString("browser_download_url", PAGE); break }
                }
                // First lines of the notes under "What's new" make a short summary.
                val notes = o.optString("body").lines()
                    .map { it.trim().removePrefix("- ").replace("**", "") }
                    .filter { it.isNotBlank() && !it.startsWith("#") && !it.startsWith("Install") && !it.startsWith("Layby is updated") }
                    .take(3).joinToString("\n") { "• " + it.substringBefore(". ").take(110) }
                p.edit().putString("version", v).putString("apk", apk).putString("notes", notes).apply()
                if (newer(v, current(app))) Net.main.post { available(app)?.let(onNew) }
            } catch (e: Exception) { p.edit().putLong("checked", 0).apply() } // try again next time
        }
    }

    /** Compares versions like 1.10.2 and 1.9.0 number by number. */
    fun newer(a: String, b: String): Boolean {
        val x = a.split('.', '-').map { it.toIntOrNull() ?: 0 }
        val y = b.split('.', '-').map { it.toIntOrNull() ?: 0 }
        for (i in 0 until maxOf(x.size, y.size)) {
            val d = x.getOrElse(i) { 0 } - y.getOrElse(i) { 0 }
            if (d != 0) return d > 0
        }
        return false
    }
}
