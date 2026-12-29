package app.layby

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.car.app.connection.CarConnection

/**
 * "Setup check": what Layby can see about its own setup, each with a fix.
 * Android Auto's own "Unknown sources" and developer settings are private to Android Auto and can't be read by
 * any app; the "car connected but Layby never opened there" row is the sign that Android Auto hides Layby.
 */
object SetupCheck {
    const val AA = "com.google.android.projection.gearhead"

    /** ok: true = fine, false = needs fixing, null = nothing to say yet. */
    class Item(val ok: Boolean?, val title: String, val detail: String, val fixLabel: String? = null, val fix: ((Context) -> Unit)? = null)

    // ---- what Layby remembers about its car sessions ----
    private const val K_SESSIONS = "setup_car_sessions"
    private const val K_LAST = "setup_car_last"

    /** A new car session started (Layby is on the car screen). */
    fun carSessionStarted(c: Context) {
        val p = Prefs.sp(c)
        p.edit().putInt(K_SESSIONS, p.getInt(K_SESSIONS, 0) + 1).putLong(K_LAST, System.currentTimeMillis()).apply()
    }

    fun carSessions(c: Context) = Prefs.sp(c).getInt(K_SESSIONS, 0)

    private fun aaVersion(c: Context): String? = try { c.packageManager.getPackageInfo(AA, 0).versionName ?: "?" } catch (_: Exception) { null }

    private fun openAppSettings(c: Context, pkg: String) = try {
        c.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {}

    private fun openPlay(c: Context, pkg: String) = try {
        c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    } catch (_: Exception) {
        try { c.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$pkg")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {}
    }

    /**
     * The checks. [carConnected] is what CarConnection says now (null = not known yet): connected to Android Auto
     * but Layby never opened on the car means Android Auto is hiding it.
     */
    fun items(c: Context, carConnected: Boolean?): List<Item> {
        val out = ArrayList<Item>()
        val inst = Diagnostics.installer(c)
        val viaModule = XposedState.active()
        val okInstall = viaModule || Diagnostics.installerLooksOk(inst)
        if (viaModule) out += Item(true, tr("Installed the right way"), tr("The LSPosed/Vector module is on: Android Auto lists Layby whatever installed it."))
        else out += Item(okInstall, if (okInstall) tr("Installed the right way") else tr("Android Auto may hide Layby"),
            if (okInstall) tr("Installed by %1\$s. Android Auto should list Layby.", Diagnostics.installerName(inst))
            else tr("Installed by %1\$s. Android Auto only lists apps that look like they came from Google Play: tap Fix, or reinstall with one of the apps in step 1.", Diagnostics.installerName(inst)),
            if (okInstall) null else tr("Fix"), if (okInstall) null else { c -> (c as? android.app.Activity)?.let { AaInstall.startBest(it, "setup") } })

        val aa = aaVersion(c)
        out += if (aa == null) Item(false, tr("Android Auto isn't installed"), tr("Install Android Auto from Google Play, then connect the car."),
            tr("Open"), { openPlay(it, AA) })
        else Item(true, tr("Android Auto %1\$s", aa), tr("Installed. Keep it up to date from Google Play."), tr("Update"), { openPlay(it, AA) })

        val sessions = carSessions(c)
        out += when {
            sessions > 0 -> Item(true, tr("Layby has opened on the car"), tr("%1\$s times so far.", sessions.toString()))
            carConnected == true -> Item(false, tr("The car is connected, but Layby has never opened on it"),
                tr("Android Auto is probably hiding Layby: it shows apps like Layby only when Android says they came from Google Play. Use Fix now on Layby's home page, or reinstall Layby with AAAI, UnknownAuto or KingInstaller."),
                tr("Android Auto"), { openAppSettings(it, AA) })
            else -> Item(null, tr("Not on the car yet"), tr("Connect the car and open Layby from Android Auto's app list. Open this page while connected to check."))
        }

        val notif = NowPlaying.hasAccess(c)
        out += Item(notif, tr("Notification access"),
            if (notif) tr("On · the players and the steering wheel follow your music app")
            else tr("Off · needed for the music players, lyrics and the steering-wheel buttons with Spotify and other apps"),
            if (notif) null else tr("Allow"), if (notif) null else { x -> NowPlaying.openAccessSettings(x) })

        val loc = CockpitData.hasLocation(c)
        out += Item(loc, tr("Location"),
            if (loc) tr("On · speed from GPS when the car doesn't share it, and the weather")
            else tr("Off · without it, cars that don't share their speed can't hide video while moving, and there's no weather"),
            if (loc) null else tr("Allow"), if (loc) null else { x -> openAppSettings(x, x.packageName) })

        if (android.os.Build.VERSION.SDK_INT >= 31) {
            val alarms = app.layby.tv.TvRecorder.canExact(c)
            out += Item(alarms, tr("Alarms and reminders"),
                if (alarms) tr("On · scheduled recordings start on time")
                else tr("Off · only needed to start scheduled Live TV recordings on time"),
                if (alarms) null else tr("Allow"),
                if (alarms) null else { x -> try { x.startActivity(Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${x.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {} })
        }

        val web = Vpn.webSupported
        out += Item(web, tr("Browser engine (WebView) %1\$s", Diagnostics.webViewVersion()),
            if (web) tr("Up to date") else tr("Too old for some features (VPN for Layby). Update \"Android System WebView\" from Google Play."),
            if (web) null else tr("Update"), if (web) null else { x -> openPlay(x, "com.google.android.webview") })
        return out
    }

    /** One line for "Report a problem" and the performance report. */
    fun summary(c: Context): String = items(c, null).joinToString(" · ") { (if (it.ok == true) "✓ " else if (it.ok == false) "✗ " else "– ") + it.title }

    /** Watches whether the phone is connected to Android Auto now (for the "never opened on the car" row). */
    fun watchCar(owner: androidx.lifecycle.LifecycleOwner, c: Context, cb: (Boolean) -> Unit) = try {
        CarConnection(c).type.observe(owner) { t -> cb(t == CarConnection.CONNECTION_TYPE_PROJECTION) }
    } catch (_: Exception) {}
}
