package app.layby

import android.content.Context
import android.provider.Settings
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Layby Premium: Games, the Spaceship cockpit, and Spotify lyrics and music videos are a thank-you for a contribution of any amount.
 * A contribution on Ko-fi gets a code; the code is checked once with Layby's server and then remembered on the phone.
 * It is a symbolic gesture, not a lock: Layby stays open source. Everything that was free before stays free:
 *  - phones that already had Layby before 3.0 keep Spaceship mode, lyrics and music videos,
 *  - Spotify's player in the car (play, pause, queue, library) is never locked,
 *  - the drive view (speed, heading, odometer while moving) is never locked,
 *  - one free game a day, so anyone can try the games.
 */
object Premium {
    const val KOFI = "https://ko-fi.com/macchinina"
    private const val REDEEM = "https://lbxoiugztewxuozsrwda.supabase.co/rest/v1/rpc/redeem_premium"
    private const val KEY = "sb_publishable_zKf-Ah1pA7b2AJJQQk-iZw_IglNZfkS" // publishable: can only call redeem_premium

    /** Once, on the first start of a version with Premium: was Layby already set up on this phone? */
    fun init(c: Context) {
        val sp = Prefs.sp(c)
        if (sp.contains("premium_checked")) return
        val existing = sp.all.keys.any { it != "language" }
        sp.edit().putBoolean("premium_checked", true).putBoolean("legacy_ship", existing).apply()
    }

    fun unlocked(c: Context) = Prefs.sp(c).getBoolean("premium", false)

    /** Spaceship mode (the parked cockpit): with Premium, or for anyone who had Layby before it became Premium. */
    fun shipIncluded(c: Context) = unlocked(c) || Prefs.sp(c).getBoolean("legacy_ship", false)

    private fun today() = SimpleDateFormat("yyyyMMdd", Locale.ROOT).format(Date())

    /** Song lyrics and music videos in the Spotify screen: with Premium, or for anyone who had Layby before 3.0. The player itself is free. */
    fun spotifyExtrasIncluded(c: Context) = shipIncluded(c)

    /** Games: with Premium, or the one free game of the day. */
    fun canPlay(c: Context) = unlocked(c) || Prefs.sp(c).getString("free_game_day", "") != today()

    /** Counts the free game of the day (no effect with Premium). True if this game is the free one. */
    fun useFreeGame(c: Context): Boolean {
        if (unlocked(c)) return false
        Prefs.sp(c).edit().putString("free_game_day", today()).apply()
        return true
    }

    private fun device(c: Context): String {
        val id = Settings.Secure.getString(c.contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"
        val d = MessageDigest.getInstance("SHA-256").digest("layby-premium:$id".toByteArray())
        return d.take(16).joinToString("") { "%02x".format(it) } // not the ID itself: only a fingerprint of it
    }

    /** Checks [code] with the server, off the main thread. [done] runs on the main thread with (ok, message). */
    fun redeem(c: Context, code: String, done: (Boolean, String) -> Unit) {
        val app = c.applicationContext
        Net.io.execute {
            val (ok, msg) = try {
                val conn = URL(REDEEM).openConnection() as HttpURLConnection
                conn.requestMethod = "POST"; conn.doOutput = true
                conn.connectTimeout = 12000; conn.readTimeout = 12000
                conn.setRequestProperty("apikey", KEY)
                conn.setRequestProperty("Content-Type", "application/json")
                conn.outputStream.use { it.write(JSONObject().put("p_code", code.trim()).put("p_device", device(app)).toString().toByteArray()) }
                val body = (if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream).bufferedReader().readText()
                val j = JSONObject(body)
                when {
                    j.optBoolean("ok") -> { Prefs.sp(app).edit().putBoolean("premium", true).apply(); true to tr("Thank you! Games, Spaceship mode, lyrics and music videos are unlocked.") }
                    j.optString("reason") == "used" -> false to tr("This code is already used on the maximum number of phones.")
                    else -> false to tr("That code isn't valid. Check it and try again.")
                }
            } catch (e: Exception) { false to tr("Couldn't check the code. Check the connection and try again.") }
            Net.main.post { done(ok, msg) }
        }
    }

    /**
     * A locked part was opened on the car: a notification on the phone leads straight to the Premium page,
     * where the Ko-fi panel takes a contribution of any amount. At most once every 30 minutes.
     */
    fun askOnPhone(c: Context) {
        if (unlocked(c)) return
        val sp = Prefs.sp(c); val now = System.currentTimeMillis()
        if (now - sp.getLong("premium_asked", 0) < 30 * 60_000L) return
        sp.edit().putLong("premium_asked", now).apply()
        val nm = c.getSystemService(android.app.NotificationManager::class.java)
        if (android.os.Build.VERSION.SDK_INT >= 26)
            nm.createNotificationChannel(android.app.NotificationChannel("premium", tr("Layby Premium"), android.app.NotificationManager.IMPORTANCE_DEFAULT))
        val pi = android.app.PendingIntent.getActivity(c, 7,
            android.content.Intent(c, PremiumActivity::class.java).putExtra("thanks", true).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT)
        val n = androidx.core.app.NotificationCompat.Builder(c, "premium")
            .setSmallIcon(R.drawable.ms_rocket)
            .setContentTitle(tr("Thank you for using Layby!"))
            .setContentText(tr("Premium is a thank-you for a contribution of any amount. Tap to see how."))
            .setContentIntent(pi).setAutoCancel(true)
            .build()
        try { nm.notify(41, n) } catch (_: SecurityException) {}
    }

    /**
     * Now and then, a gentle reminder on the phone: only after Layby has been opened a few times, at most every
     * two weeks, never while the car screen is in use, never with Premium.
     */
    fun maybeRemind(a: android.app.Activity) {
        if (unlocked(a)) return
        if (CarController.ui != null) return // on the car: not the moment
        val sp = Prefs.sp(a); val now = System.currentTimeMillis()
        val opens = sp.getInt("premium_opens", 0) + 1
        val first = sp.getLong("premium_first_open", 0).takeIf { it > 0 } ?: now
        sp.edit().putInt("premium_opens", opens).putLong("premium_first_open", first).apply()
        val last = sp.getLong("premium_reminded", 0)
        if (opens < 5 || now - first < 3 * 86_400_000L || now - last < 14 * 86_400_000L) return
        sp.edit().putLong("premium_reminded", now).apply()
        android.app.AlertDialog.Builder(a)
            .setTitle(tr("Enjoying Layby?"))
            .setMessage(tr("Layby is free and stays free. If it's useful to you, a contribution of any amount unlocks Premium as a thank-you: games, Spaceship mode, lyrics and music videos."))
            .setPositiveButton(tr("Support")) { _, _ -> a.startActivity(android.content.Intent(a, PremiumActivity::class.java).putExtra("thanks", true)) }
            .setNegativeButton(tr("Not now"), null)
            .show()
    }
}
