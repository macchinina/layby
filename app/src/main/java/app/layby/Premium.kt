package app.layby

import app.layby.core.PremiumCode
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
 * Layby Premium: Games, the Spaceship cockpit, and Spotify lyrics and music videos, bought on Ko-fi, or free by inviting
 * 2 friends (see Referral). Buying on Ko-fi emails a code; the code is checked with Layby's server and remembered on the phone.
 * Until the server lists offers (see [offers]) Premium is €5 once, for good. From 5.2 the server can list time offers
 * (1 month, 12 months) and a Ko-fi monthly membership: then a code lasts a number of days, codes add up, and the phone
 * asks once or twice a day until when it is Premium (see [PremiumWorker]).
 * It is a symbolic gesture, not a lock: Layby stays open source. Everything that was free before stays free:
 *  - phones that already had Layby before 3.0 keep Spaceship mode, lyrics and music videos,
 *  - Spotify's player in the car (play, pause, queue, library) is never locked,
 *  - the drive view (speed, heading, odometer while moving) is never locked,
 *  - one free game a day, so anyone can try the games.
 */
object Premium {
    const val KOFI = "https://ko-fi.com/macchinina"
    /** Where Premium is bought (€5): the Layby Premium product in the Ko-fi shop. */
    const val KOFI_SHOP = "https://ko-fi.com/s/4e071f731c"
    private const val RPC = "https://lbxoiugztewxuozsrwda.supabase.co/rest/v1/rpc/"
    internal const val KEY = "sb_publishable_zKf-Ah1pA7b2AJJQQk-iZw_IglNZfkS" // publishable: can only call the Premium and invite functions

    /** Once, on the first start of a version with Premium: was Layby already set up on this phone? */
    fun init(c: Context) {
        val sp = Prefs.sp(c)
        if (sp.contains("premium_checked")) return
        val existing = sp.all.keys.any { it != "language" }
        sp.edit().putBoolean("premium_checked", true).putBoolean("legacy_ship", existing).apply()
    }

    /** Premium for good (bought before time codes, or a code without an end), or a time code that hasn't ended yet. */
    fun unlocked(c: Context): Boolean {
        val sp = Prefs.sp(c)
        return sp.getBoolean("premium", false) || System.currentTimeMillis() < sp.getLong("premium_until", 0)
    }
    fun forever(c: Context) = Prefs.sp(c).getBoolean("premium", false)
    /** When a time code ends (ms), 0 if this phone never had one. */
    fun until(c: Context) = Prefs.sp(c).getLong("premium_until", 0)
    /** Renewed every month by a Ko-fi membership. */
    fun member(c: Context) = Prefs.sp(c).getBoolean("premium_member", false)
    fun untilText(c: Context): String =
        java.text.DateFormat.getDateInstance(java.text.DateFormat.LONG, Locale.forLanguageTag(L10n.lang)).format(Date(until(c)))

    /** Something Premium offers in the Ko-fi shop, as Layby's server lists it. */
    data class Offer(val id: String, val kind: String, val days: Int, val price: String, val url: String) {
        val label: String get() = when {
            kind == "member" -> tr("Monthly, renews by itself · %1\$s a month", price)
            days in 28..31 -> tr("1 month · %1\$s", price)
            days % 365 == 0 -> if (days == 365) tr("12 months · %1\$s", price) else tr("%1\$d years · %2\$s", days / 365, price)
            else -> tr("%1\$d days · %2\$s", days, price)
        }
    }

    /** The offers the server listed last (empty = Premium is still €5 once, for good). */
    fun offers(c: Context): List<Offer> = try {
        val a = org.json.JSONArray(Prefs.sp(c).getString("premium_offers", "[]") ?: "[]")
        (0 until a.length()).mapNotNull { i ->
            val o = a.getJSONObject(i)
            val url = o.optString("url")
            if (!url.startsWith("https://ko-fi.com/")) null // only Ko-fi links are opened from here
            else Offer(o.optString("id"), o.optString("kind"), o.optInt("days"), o.optString("price"), url)
        }
    } catch (_: Exception) { emptyList() }.ifEmpty {
        // 6.0: from 1 January the old €5 for good is gone. If the phone couldn't load the plans (offline, first start),
        // it shows these instead of the old €5 button, which from then on would buy only 1 month.
        if (System.currentTimeMillis() >= FOREVER_UNTIL) FALLBACK_OFFERS else emptyList()
    }

    /** The plans on sale from 1 January 2027 (the same as premium_offers on the server). */
    private val FALLBACK_OFFERS = listOf(
        Offer("month1", "time", 31, "€3", "https://ko-fi.com/s/4eccaa0ef8"),
        Offer("year1", "time", 365, "€25", "https://ko-fi.com/s/5aef7e7432"),
        Offer("member", "member", 31, "€3", "https://ko-fi.com/macchinina/tiers"))
    fun timeBased(c: Context) = offers(c).isNotEmpty()
    /** The cheapest monthly price for short texts ("€3"), or null before the switch. */
    fun monthPrice(c: Context): String? = offers(c).firstOrNull { it.days in 28..31 }?.price

    private fun call(fn: String, body: JSONObject): String {
        val conn = URL(RPC + fn).openConnection() as HttpURLConnection
        conn.requestMethod = "POST"; conn.doOutput = true
        conn.connectTimeout = 12000; conn.readTimeout = 12000
        conn.setRequestProperty("apikey", KEY)
        conn.setRequestProperty("Content-Type", "application/json")
        conn.outputStream.use { it.write(body.toString().toByteArray()) }
        return (if (conn.responseCode in 200..299) conn.inputStream else conn.errorStream).bufferedReader().readText()
    }

    private fun parseTime(s: String?): Long =
        if (s.isNullOrBlank() || s == "null") 0 else try { java.time.OffsetDateTime.parse(s).toInstant().toEpochMilli() } catch (_: Exception) {
            try { java.time.OffsetDateTime.parse(s.replace(" ", "T").replace(Regex("([+-]\\d\\d)$"), "$1:00")).toInstant().toEpochMilli() } catch (_: Exception) { 0 }
        }

    /**
     * Keeps what the server said about this phone. Premium for good is taken away only when the server says its code
     * was revoked (6.0: a refund, marked by hand on the server) and no other code of this phone is for good.
     */
    private fun keep(c: Context, j: JSONObject) {
        val e = Prefs.sp(c).edit()
        if (j.optBoolean("forever")) e.putBoolean("premium", true)
        else if (j.optBoolean("revoked")) e.putBoolean("premium", false)
        val u = parseTime(j.optString("until", ""))
        // An end date that can't be read doesn't wipe the one kept (5.2.0-beta3): only a real date or "none" is stored.
        if (u > 0 || j.isNull("until")) e.putLong("premium_until", u)
        e.putBoolean("premium_member", j.optBoolean("member")).putLong("premium_status_at", System.currentTimeMillis()).apply()
    }

    /** Asks the server until when this phone is Premium, and which offers there are. Blocking: call off the main thread. */
    fun refreshNow(c: Context, force: Boolean = false) {
        val app = c.applicationContext; val sp = Prefs.sp(app); val now = System.currentTimeMillis()
        if (force || now - sp.getLong("premium_offers_at", 0) > 12 * 3_600_000L) try {
            // 6.0 beta: the new plans are listed before 1 January only to beta versions (see premium_offers_beta).
            val fn = if (Updates.current(app).contains("-beta")) "premium_offers_beta" else "premium_offers"
            val a = org.json.JSONArray(call(fn, JSONObject()))
            sp.edit().putString("premium_offers", a.toString()).putLong("premium_offers_at", now).apply()
        } catch (_: Exception) {}
        // Phones with a time code check twice a day. Premium for good is checked every 3 days, only to learn of a
        // code revoked after a refund (6.0). Premium from inviting friends has no code, so nothing can revoke it.
        if (!forever(app) && until(app) == 0L && !member(app)) return
        if (forever(app) && sp.getString("premium_via", "") == "referral") return
        val every = if (forever(app)) 72 * 3_600_000L else 10 * 3_600_000L
        if (!force && now - sp.getLong("premium_status_at", 0) < every) return
        try {
            val j = JSONObject(call("premium_status", JSONObject().put("p_device", device(app))))
            if (j.optBoolean("ok")) keep(app, j)
        } catch (_: Exception) {}
    }

    /** [refreshNow] off the main thread; [done] runs on the main thread. */
    fun refresh(c: Context, force: Boolean = false, done: (() -> Unit)? = null) {
        val app = c.applicationContext
        Net.io.execute { refreshNow(app, force); if (done != null) Net.main.post(done) }
    }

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

    internal fun device(c: Context): String {
        val id = Settings.Secure.getString(c.contentResolver, Settings.Secure.ANDROID_ID) ?: "unknown"
        val d = MessageDigest.getInstance("SHA-256").digest("layby-premium:$id".toByteArray())
        return d.take(16).joinToString("") { "%02x".format(it) } // not the ID itself: only a fingerprint of it
    }

    /** Checks [code] with the server, off the main thread. [done] runs on the main thread with (ok, message). */
    fun redeem(c: Context, code: String, done: (Boolean, String) -> Unit) {
        val app = c.applicationContext
        Net.io.execute {
            val (ok, msg) = try {
                val j = JSONObject(call("redeem_premium2", JSONObject().put("p_code", PremiumCode.normalize(code)).put("p_device", device(app))))
                when {
                    j.optBoolean("ok") -> {
                        keep(app, j)
                        val bonus = j.optInt("bonus")
                        when {
                            forever(app) -> true to tr("Thank you! Games, Spaceship mode, lyrics and music videos are unlocked.")
                            bonus > 0 && unlocked(app) -> true to tr("Thank you! Premium is on until %1\$s, with %2\$d bonus days.", untilText(app), bonus)
                            unlocked(app) -> true to tr("Thank you! Premium is on until %1\$s.", untilText(app))
                            else -> false to tr("This code has already ended.")
                        }
                    }
                    j.optString("reason") == "revoked" -> false to tr("This code has been cancelled.")
                    j.optString("reason") == "used" -> false to tr("This code is already used on the maximum number of phones.")
                    else -> false to tr("That code isn't valid. Check it and try again.")
                }
            } catch (e: Exception) { false to tr("Couldn't check the code. Check the connection and try again.") }
            Net.main.post { done(ok, msg) }
        }
    }

    /** Once or twice a day in the background (see [PremiumWorker]): refreshes the state and reminds before and after the end. */
    fun schedule(c: Context) {
        try {
            val req = androidx.work.PeriodicWorkRequestBuilder<PremiumWorker>(12, java.util.concurrent.TimeUnit.HOURS)
                .setConstraints(androidx.work.Constraints.Builder().setRequiredNetworkType(androidx.work.NetworkType.CONNECTED).build())
                .build()
            androidx.work.WorkManager.getInstance(c).enqueueUniquePeriodicWork("premium-check", androidx.work.ExistingPeriodicWorkPolicy.KEEP, req)
        } catch (_: Exception) {}
    }

    /**
     * Reminders for time codes, each once per end date, on the phone only (never on the car screen): 7 days and 1 day
     * before (not for a membership, which renews by itself), on the day it ends, and once a week later.
     */
    fun remind(c: Context) {
        if (forever(c)) return
        val end = until(c); if (end == 0L) return
        val now = System.currentTimeMillis(); val day = 86_400_000L
        val stage = when {
            !member(c) && end - now in (day + 1)..(7 * day) -> "7"
            !member(c) && end - now in 1..day -> "1"
            now - end in 0 until 2 * day -> "0"
            now - end in (7 * day) until (14 * day) -> "after"
            else -> return
        }
        val sp = Prefs.sp(c)
        if (sp.getLong("premium_reminded_$stage", 0) == end) return
        sp.edit().putLong("premium_reminded_$stage", end).apply()
        val date = untilText(c)
        val (title, text) = when (stage) {
            "7" -> tr("Premium ends on %1\$s", date) to tr("Renew now and keep the days you have left, plus a bonus: 3 days on 1 month, a whole month on 12 months.")
            "1" -> tr("Premium ends tomorrow") to tr("Renew now and keep the days you have left, plus a bonus: 3 days on 1 month, a whole month on 12 months.")
            "0" -> (if (member(c)) tr("Your membership payment hasn't arrived") else tr("Premium has ended")) to
                tr("Your settings are kept. Tap to renew whenever you like.")
            else -> tr("Missing Premium?") to tr("Come back within 30 days of the end with 12 months and get a month free.")
        }
        notify(c, title, text)
    }

    /** False when notifications are off for Layby (Android 13+ asks first): the caller can try again later. */
    private fun notify(c: Context, title: String, text: String): Boolean {
        if (!androidx.core.app.NotificationManagerCompat.from(c).areNotificationsEnabled()) return false
        val nm = c.getSystemService(android.app.NotificationManager::class.java) ?: return false
        if (android.os.Build.VERSION.SDK_INT >= 26)
            nm.createNotificationChannel(android.app.NotificationChannel("premium", tr("Layby Premium"), android.app.NotificationManager.IMPORTANCE_DEFAULT))
        // Its own number (44, request 9): the update notice uses 42 and 8, and the two must not replace each other.
        val pi = android.app.PendingIntent.getActivity(c, 9,
            android.content.Intent(c, PremiumActivity::class.java).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK),
            android.app.PendingIntent.FLAG_IMMUTABLE or android.app.PendingIntent.FLAG_UPDATE_CURRENT)
        val n = androidx.core.app.NotificationCompat.Builder(c, "premium")
            .setSmallIcon(R.drawable.ms_rocket).setContentTitle(title).setContentText(text)
            .setStyle(androidx.core.app.NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(pi).setAutoCancel(true).build()
        return try { nm.notify(44, n); true } catch (_: SecurityException) { false }
    }

    // ---------- 5.2: three streaming services free, all of them with Premium ----------

    /** On from 6.0: before [STREAMING_LIMIT_FROM] the phone only shows the notice; from that day the limit applies. */
    const val STREAMING_LIMIT_ON = true
    /** From this moment (30 Dec 2026, 23:00 Rome) a phone without Premium opens only its first 3 streaming services. */
    const val STREAMING_LIMIT_FROM = 1798668000000L // 2026-12-30 23:00 Europe/Rome (6.0.1: the switch came a day early)
    const val FREE_STREAMING = 3

    /**
     * The streaming services that stay free: the ones picked on the phone (6.0, [StreamingPickActivity]), then, if
     * fewer than 3 are picked or a picked one was removed, the first ones shown on the car, in their order.
     */
    fun freeSites(c: Context): List<Site> {
        val sites = Sites.load(c)
        val order = Tiles.visible(c).filter { it.key.startsWith("s:") }.map { it.key.removePrefix("s:") }
        val shown = order.mapNotNull { u -> sites.firstOrNull { it.url == u } }
        val picked = pickedFree(c).let { p -> shown.filter { it.url in p } }
        return (picked + shown.filterNot { it in picked }).take(FREE_STREAMING)
    }

    private const val FREE_PICK = "free_sites_picked"
    private const val FREE_ASKED = "free_sites_asked"

    /** The addresses of the services picked to stay free (empty until a pick is saved). */
    fun pickedFree(c: Context): Set<String> =
        Prefs.sp(c).getString(FREE_PICK, null)?.split('\n')?.filter { it.isNotBlank() }?.toSet() ?: emptySet()

    fun pickFree(c: Context, urls: List<String>) {
        Prefs.sp(c).edit().putString(FREE_PICK, urls.take(FREE_STREAMING).joinToString("\n")).putBoolean(FREE_ASKED, true).apply()
    }

    /** Without Premium and with more than 3 services: has the phone not yet asked which 3 stay free? */
    fun needsFreePick(c: Context): Boolean =
        STREAMING_LIMIT_ON && !unlocked(c) && !Prefs.sp(c).getBoolean(FREE_ASKED, false) &&
            Tiles.visible(c).count { it.key.startsWith("s:") } > FREE_STREAMING

    /** Shown once: closing the page without saving keeps the first 3 in the list. */
    fun markFreeAsked(c: Context) { Prefs.sp(c).edit().putBoolean(FREE_ASKED, true).apply() }

    /** May this phone open [site]? Always with Premium, and for everyone before the limit starts. */
    fun siteAllowed(c: Context, site: Site): Boolean =
        !STREAMING_LIMIT_ON || unlocked(c) || System.currentTimeMillis() < STREAMING_LIMIT_FROM || freeSites(c).any { it.url == site.url }

    /** How many saved streaming services need Premium (0 before the limit or with Premium). */
    fun sitesLockedCount(c: Context): Int {
        if (!STREAMING_LIMIT_ON || unlocked(c)) return 0
        val shown = Tiles.visible(c).count { it.key.startsWith("s:") }
        return (shown - FREE_STREAMING).coerceAtLeast(0)
    }

    // ---------- the last days of Premium for good (until 31 Dec 2026) ----------

    /** Premium for good is sold until the end of 2026; from 1 January it is 1 month, 12 months or monthly. */
    const val FOREVER_UNTIL = 1798668000000L // 2026-12-30 23:00 Europe/Rome (6.0.1: the switch came a day early)
    fun lastDaysForever(c: Context) = !unlocked(c) && !timeBased(c) && System.currentTimeMillis() < FOREVER_UNTIL

    /** Premium is changing in Layby 6.0 (plans by the month or year). Before the switch (no offers yet). */
    fun changing(c: Context) = offers(c).isEmpty()

    /**
     * Once, on the phone: Premium is changing. Owners hear that theirs stays for life; the others, until 1 January,
     * that buying now makes it theirs for life too.
     */
    fun lastDaysNotice(c: Context) {
        if (!changing(c)) return
        val sp = Prefs.sp(c)
        if (forever(c)) {
            if (sp.getBoolean("premium_owner_notice", false)) return
            if (notify(c, tr("Layby Premium is changing"),
                    tr("You already have Premium: it stays yours for life, nothing changes for you. Layby 6.0 brings monthly and yearly plans for new users.")))
                sp.edit().putBoolean("premium_owner_notice", true).apply()
            return
        }
        if (!lastDaysForever(c)) return
        if (sp.getBoolean("premium_forever_notice", false)) return
        if (System.currentTimeMillis() - sp.getLong("premium_first_open", System.currentTimeMillis()) < 86_400_000L) return // not on the first day
        if (notify(c, tr("Layby Premium is changing"),
                tr("Layby 6.0 brings monthly and yearly plans. Buy Premium before 1 January and it's yours for life, €5 once. If you already have Premium, you keep it for life.")))
            sp.edit().putBoolean("premium_forever_notice", true).apply()
    }

    /** "€5 once, or free with 2 friends", or from the switch "From €3 a month, or free with 2 friends". */
    fun shortOffer(c: Context): String = monthPrice(c)?.let { tr("From %1\$s a month, or free with 2 friends", it) } ?: tr("€5 once, or free with 2 friends")

    /**
     * A locked part was opened on the car: a notification on the phone leads straight to the Premium page,
     * where Premium can be bought or earned by inviting friends. At most once every 30 minutes.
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
            .setContentText(monthPrice(c)?.let { tr("Premium: from %1\$s a month, or free if 2 friends join with your invite code. Tap to see how.", it) }
                ?: tr("Premium: €5 once, or free if 2 friends join with your invite code. Tap to see how."))
            .setContentIntent(pi).setAutoCancel(true)
            .build()
        try { nm.notify(41, n) } catch (_: SecurityException) {}
    }

    /**
     * Now and then, a gentle reminder on the phone: only after Layby has been opened a few times, at most every
     * two weeks, never while the car screen is in use, never with Premium.
     */
    /** Layby's only ad: a small card for Premium on the phone (never on the car), from the 4th day, not for Premium
     *  users; "×" hides it for 30 days. Nothing is tracked or sent. */
    fun showCard(c: Context): Boolean {
        if (unlocked(c)) return false
        val sp = Prefs.sp(c); val now = System.currentTimeMillis()
        val first = sp.getLong("premium_first_open", 0).takeIf { it > 0 } ?: now.also { sp.edit().putLong("premium_first_open", it).apply() }
        return now - first >= 3 * 86_400_000L && now >= sp.getLong("premium_card_hidden_until", 0)
    }
    fun hideCard(c: Context) { Prefs.sp(c).edit().putLong("premium_card_hidden_until", System.currentTimeMillis() + 30 * 86_400_000L).apply() }
    /** One line for the card, changing by day. */
    fun cardLine(c: Context? = null): String {
        if (c != null && lastDaysForever(c)) return tr("Premium for life, only until 31 December")
        val lines = listOf(tr("All games on the car, every day"), tr("Every cockpit look, F1 included"), tr("Lyrics and music videos for your songs"), tr("Invite 2 friends and Premium is free"))
        return lines[((System.currentTimeMillis() / 86_400_000L) % lines.size).toInt()]
    }

    fun maybeRemind(a: android.app.Activity) {
        if (unlocked(a)) return
        if (CarController.ui != null) return // on the car: not the moment
        val sp = Prefs.sp(a); val now = System.currentTimeMillis()
        val opens = sp.getInt("premium_opens", 0) + 1
        val first = sp.getLong("premium_first_open", 0).takeIf { it > 0 } ?: now
        sp.edit().putInt("premium_opens", opens).putLong("premium_first_open", first).apply()
        val last = sp.getLong("premium_reminded", 0)
        if (opens < 5 || now - first < 3 * 86_400_000L || now - last < 7 * 86_400_000L) return
        sp.edit().putLong("premium_reminded", now).apply()
        android.app.AlertDialog.Builder(a)
            .setTitle(tr("Enjoying Layby?"))
            .setMessage(monthPrice(a)?.let { tr("Layby is free and stays free. If it's useful to you, Premium unlocks games, Spaceship mode, lyrics and music videos: from %1\$s a month, or free if 2 friends join with your invite code.", it) }
                ?: tr("Layby is free and stays free. If it's useful to you, Premium unlocks games, Spaceship mode, lyrics and music videos: €5 once, or free if 2 friends join with your invite code."))
            .setPositiveButton(tr("Support")) { _, _ -> a.startActivity(android.content.Intent(a, PremiumActivity::class.java).putExtra("thanks", true)) }
            .setNegativeButton(tr("Not now"), null)
            .show()
    }
}
