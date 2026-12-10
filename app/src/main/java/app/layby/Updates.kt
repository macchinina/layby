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
    /** Every release, test versions ("pre-releases") included, newest first. */
    private const val API_ALL = "https://api.github.com/repos/macchinina/layby/releases?per_page=30"
    const val PAGE = "https://github.com/macchinina/layby/releases/latest"
    const val ALL_PAGE = "https://github.com/macchinina/layby/releases"
    private const val EVERY_MS = 6 * 60 * 60 * 1000L

    class Release(val version: String, val apkUrl: String, val notes: String)

    private fun prefs(c: Context) = c.getSharedPreferences("updates", Context.MODE_PRIVATE)

    /** Beta versions: also offer test versions before everyone gets them. Off by default. */
    fun beta(c: Context): Boolean = prefs(c).getBoolean("beta", false)

    fun setBeta(c: Context, on: Boolean) {
        // Forget what we saw, so the next check looks again straight away with the new setting.
        prefs(c).edit().putBoolean("beta", on).remove("version").remove("dismissed").putLong("checked", 0).apply()
    }

    fun current(c: Context): String = try {
        c.packageManager.getPackageInfo(c.packageName, 0).versionName ?: "0"
    } catch (e: Exception) { "0" }

    /** The newer release we know about, or null if Layby is up to date (or we haven't checked yet). */
    fun available(c: Context): Release? {
        val p = prefs(c)
        val v = p.getString("version", null) ?: return null
        if (!newer(v, current(c))) return null
        // "Later" hides the banner for a few days, not for good: many testers stayed on an old version for weeks.
        if (p.getString("dismissed", null) == v && System.currentTimeMillis() - p.getLong("dismissed_at", 0) < SNOOZE_MS) return null
        return Release(v, p.getString("apk", PAGE)!!, p.getString("notes", "")!!)
    }

    private const val SNOOZE_MS = 3 * 24 * 60 * 60 * 1000L

    /** "Later" on the phone banner: hide it for three days. */
    fun dismiss(c: Context) {
        prefs(c).getString("version", null)?.let { prefs(c).edit().putString("dismissed", it).putLong("dismissed_at", System.currentTimeMillis()).apply() }
    }

    /** A notification on the phone, once per new version, so it isn't missed when Layby is mostly used on the car. */
    private fun notifyOnce(c: Context, r: Release) {
        val p = prefs(c)
        if (p.getString("notified", null) == r.version) return
        p.edit().putString("notified", r.version).apply()
        val nm = c.getSystemService(android.app.NotificationManager::class.java)
        if (android.os.Build.VERSION.SDK_INT >= 26)
            nm.createNotificationChannel(android.app.NotificationChannel("updates", tr("Layby updates"), android.app.NotificationManager.IMPORTANCE_DEFAULT))
        val pi = android.app.PendingIntent.getActivity(c, 8,
            android.content.Intent(c, MainActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT)
        val n = androidx.core.app.NotificationCompat.Builder(c, "updates")
            .setSmallIcon(R.drawable.ms_update)
            .setContentTitle(tr("Layby %1\$s is out", r.version))
            .setContentText(tr("You have %1\$s. Tap to see what's new and download it.", current(c)))
            .setContentIntent(pi).setAutoCancel(true)
            .build()
        try { nm.notify(42, n) } catch (_: SecurityException) {}
    }

    /** Checks GitHub in the background if it's time; [onNew] runs on the main thread when a newer version is found. */
    fun check(c: Context, force: Boolean = false, onNew: (Release) -> Unit = {}) {
        val app = c.applicationContext
        val p = prefs(app)
        val now = System.currentTimeMillis()
        if (!force && now - p.getLong("checked", 0) < EVERY_MS) return
        p.edit().putLong("checked", now).apply()
        Net.io.execute {
            val r = fetch(app)
            if (r != null) Net.main.post { available(app)?.let { notifyOnce(app, it); onNew(it) } }
        }
    }

    /**
     * Asks GitHub for the newest release (test versions too if "Beta versions" is on) and remembers it.
     * Returns it when it's newer than this Layby, else null. Blocking: call it off the main thread.
     */
    fun fetch(app: Context): Release? {
        val p = prefs(app)
        return try {
            // Beta: the newest release of all, test versions included. Otherwise only finished versions.
            // GitHub lists releases by tag name, not by date ("beta9" before "beta12"): take the highest version
            // that has its APK attached, not the first one listed.
            val o = if (beta(app)) org.json.JSONArray(Net.getText(API_ALL)).let { a ->
                (0 until a.length()).map { a.getJSONObject(it) }
                    .filter { r -> !r.optBoolean("draft") && r.optString("tag_name").isNotBlank() && hasApk(r) }
                    .reduceOrNull { best, r -> if (newer(r.optString("tag_name").removePrefix("v"), best.optString("tag_name").removePrefix("v"))) r else best }
                    ?: return null
            } else JSONObject(Net.getText(API))
            val v = o.optString("tag_name").removePrefix("v").ifBlank { return null }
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
            p.edit().putString("version", v).putString("apk", apk).putString("notes", notes).putLong("checked", System.currentTimeMillis()).apply()
            if (newer(v, current(app))) Release(v, apk, notes) else null
        } catch (e: Exception) { p.edit().putLong("checked", 0).apply(); null } // try again next time
    }

    /** Every 12 hours, with Layby closed too: a new version gets its phone notification without opening the app. */
    fun schedule(c: Context) {
        try {
            val req = androidx.work.PeriodicWorkRequestBuilder<UpdateWorker>(12, java.util.concurrent.TimeUnit.HOURS)
                .setConstraints(androidx.work.Constraints.Builder().setRequiredNetworkType(androidx.work.NetworkType.CONNECTED).build())
                .build()
            androidx.work.WorkManager.getInstance(c).enqueueUniquePeriodicWork("update-check", androidx.work.ExistingPeriodicWorkPolicy.KEEP, req)
        } catch (_: Exception) {}
    }

    private fun hasApk(r: JSONObject): Boolean {
        val a = r.optJSONArray("assets") ?: return false
        return (0 until a.length()).any { a.getJSONObject(it).optString("name").endsWith(".apk") }
    }

    /** From the background check: the notification, once per version, if that version is newer. */
    internal fun notifyFromBackground(app: Context) { available(app)?.let { notifyOnce(app, it) } }

    /**
     * Compares versions like 1.10.2 and 1.9.0 number by number. A test version comes before the finished one:
     * 2.0.0-beta1 < 2.0.0-beta2 < 2.0.0, and 2.0.0-beta1 > 1.5.6.
     */
    fun newer(a: String, b: String): Boolean {
        fun nums(v: String) = v.substringBefore('-').split('.').map { it.toIntOrNull() ?: 0 }
        fun beta(v: String): Int? = if ('-' !in v) null else Regex("\\d+").find(v.substringAfter('-'))?.value?.toIntOrNull() ?: 0
        val x = nums(a); val y = nums(b)
        for (i in 0 until maxOf(x.size, y.size)) {
            val d = x.getOrElse(i) { 0 } - y.getOrElse(i) { 0 }
            if (d != 0) return d > 0
        }
        val ba = beta(a); val bb = beta(b)
        return when {
            ba == null -> bb != null      // finished version beats a test version of the same number
            bb == null -> false
            else -> ba > bb
        }
    }
}
