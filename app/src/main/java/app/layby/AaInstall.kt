package app.layby

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.core.content.FileProvider
import java.io.File

/**
 * "Fix for Android Auto": installs Layby over itself through Android's own installer screen, asking it to record
 * Google Play as the installer — Android Auto only lists apps that look like they came from Play. The same official
 * APK (this one, or the newest release from GitHub), same signature: settings and games are kept.
 * It's a standard install request with documented extras; newer Android versions may ignore the "installer" part,
 * in which case the Setup check still says so and the other installers (AA Enabler, UnknownAuto…) remain.
 */
object AaInstall {
    private const val PLAY = "com.android.vending"

    /**
     * 6.0: the fix as Help and the setup check start it. On phones whose installer is known to ignore the request
     * (risk 2: realme, OnePlus, OPPO…), or after [MAX_FAILS] attempts that didn't work, the phone's installer can't
     * help, so this goes to Shizuku instead (PostHog 24–28 Dec 2026: 0 of ~80 phone-installer fixes worked there).
     */
    fun startBest(a: Activity, from: String) {
        val stuck = brandRisk() == 2 || (triedAndFailed(a) && !retryAllowed(a))
        Stats.track(a, "aa_fix_entry", mapOf("from" to from, "route" to if (stuck) "shizuku" else "installer"))
        if (stuck) ShizukuInstall.start(a) else start(a)
    }

    /**
     * 6.0: an update from Layby itself. On phones where Android ignores the "installed by Google Play" request
     * (known brands, a fix that already failed here, or Layby already shown as installed by something else), a
     * plain update would leave Android Auto hiding Layby. There, Shizuku installs the update instead when it's ready;
     * otherwise Layby says so first and lets the user pick (Shizuku, their installer app, or update anyway).
     */
    fun startUpdate(a: Activity) {
        val risky = !XposedState.active() && (brandRisk() == 2 || triedAndFailed(a) ||
            !Diagnostics.installerLooksOk(Diagnostics.installer(a)))
        Stats.track(a, "update_entry", mapOf("route" to if (!risky) "installer" else if (ShizukuInstall.ready(a)) "shizuku" else "ask"))
        when {
            !risky -> start(a, isFix = false)
            ShizukuInstall.ready(a) -> ShizukuInstall.start(a, update = true)
            else -> {
                if (a.isFinishing || a.isDestroyed) return
                androidx.appcompat.app.AlertDialog.Builder(a).setTitle(tr("Update without losing Android Auto"))
                    .setMessage(tr("On this phone, updating from here can make Android Auto hide Layby again. Update with Shizuku, or with your installer app (AAAI, KingInstaller, UnknownAuto…), and Layby stays in the car. Your settings stay either way."))
                    .setPositiveButton(tr("Use Shizuku")) { _, _ -> ShizukuInstall.start(a, update = true) }
                    .setNeutralButton(tr("Update anyway")) { _, _ -> start(a, isFix = false) }
                    .setNegativeButton(tr("How to")) { _, _ -> openGuide(a) }
                    .show()
            }
        }
    }

    /** The step-by-step guide for "Layby opens only as an audio app" in the user's language (Italian or English). */
    fun openGuide(a: Activity) {
        val l = L10n.lang.ifBlank { java.util.Locale.getDefault().language }.take(2)
        val url = when (l) {
            "it" -> "https://github.com/macchinina/layby/blob/main/docs/INSTALL.it.md#in-auto-layby-si-apre-solo-come-app-audio"
            "de", "es", "fr", "pl", "tr", "ar" -> "https://github.com/macchinina/layby/blob/main/docs/INSTALL.$l.md"
            else -> "https://github.com/macchinina/layby/blob/main/docs/INSTALL.md#in-the-car-layby-opens-only-as-an-audio-app"
        }
        try { a.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: Exception) {}
    }

    /** [isFix]: false for a plain update (the update banner), which must not count as a fix attempt. */
    fun start(a: Activity, isFix: Boolean = true) {
        // Android asks once to allow Layby to install apps (only Layby itself, here).
        if (Build.VERSION.SDK_INT >= 26 && !a.packageManager.canRequestPackageInstalls()) {
            // Remember what was asked: when the user comes back with the permission on, it carries on by itself.
            a.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putString("aa_pending", if (isFix) "fix" else "update").putLong("aa_pending_at", System.currentTimeMillis()).apply()
            Toast.makeText(a, tr("Allow Layby to install apps, then come back: it carries on by itself"), Toast.LENGTH_LONG).show()
            try { a.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:" + a.packageName))) } catch (_: Exception) {}
            return
        }
        Toast.makeText(a, tr("Preparing Layby…"), Toast.LENGTH_SHORT).show()
        Net.io.execute {
            // An update needs the new version: if it can't be downloaded (offline), say so rather than putting the
            // same version back. Only the Android Auto fix may reinstall the version already here.
            val f = try { newest(a) ?: if (isFix) own(a) else null } catch (e: Exception) { null }
            a.runOnUiThread {
                if (a.isFinishing || a.isDestroyed) return@runOnUiThread
                if (f == null) {
                    if (isFix) Stats.track(a, "aa_fix_error", mapOf("stage" to "prepare"))
                    Toast.makeText(a, tr("Couldn't prepare the install. Try again."), Toast.LENGTH_LONG).show(); return@runOnUiThread
                }
                install(a, f, isFix)
            }
        }
    }

    /** Back from Android's "install unknown apps" screen: continue the fix or update that asked for it, once. */
    fun resumePending(a: Activity) {
        val sp = a.getSharedPreferences("ui", Context.MODE_PRIVATE)
        val what = sp.getString("aa_pending", null) ?: return
        // Asked more than 10 minutes ago and still no permission: the user said no; forget it.
        if (System.currentTimeMillis() - sp.getLong("aa_pending_at", 0L) > 10 * 60_000L) { sp.edit().remove("aa_pending").apply(); return }
        // Still no permission: keep waiting (the screen that asks may not have opened yet, e.g. right after a
        // notification tap); a "no" there just leaves it for the next time the user taps fix or update.
        if (Build.VERSION.SDK_INT >= 26 && !a.packageManager.canRequestPackageInstalls()) return
        sp.edit().remove("aa_pending").apply()
        start(a, isFix = what == "fix")
    }

    /** After a fix that worked: one card pointing to the last step in Android Auto, until the user taps Done. */
    fun nextStepPending(c: Context) = c.getSharedPreferences("ui", Context.MODE_PRIVATE).getBoolean("aa_next_step", false)
    fun nextStepDone(c: Context) = c.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putBoolean("aa_next_step", false).apply()

    private fun dir(a: Activity) = File(a.cacheDir, "apk").apply { mkdirs(); listFiles()?.forEach { it.delete() } }

    /** The newest release from GitHub when it's newer than this one (stable, or beta if betas are on). */
    internal fun newest(a: Activity): File? {
        val r = Updates.fetch(a.applicationContext) ?: return null
        if (!r.apkUrl.endsWith(".apk")) return null
        val out = File(dir(a), "layby.apk")
        Net.open(r.apkUrl).run { inputStream.use { i -> out.outputStream().use { o -> i.copyTo(o) } }; disconnect() }
        return out.takeIf { it.length() > 1_000_000 }
    }

    /** This same version, reinstalled (only to change who's recorded as the installer). */
    private fun own(a: Activity): File? {
        val src = File(a.applicationInfo.sourceDir)
        if (!a.applicationInfo.splitSourceDirs.isNullOrEmpty()) return null // installed in parts (not from GitHub)
        val out = File(dir(a), "layby.apk"); src.copyTo(out, overwrite = true); return out
    }

    /**
     * A shareable link to one of Layby's own files, or null. The provider's authority is fixed when Layby is built
     * ("app.layby.files"); an installer that renames the package (e.g. app.layby.aaai) changes packageName but not
     * the authority, so Android is asked for the real one.
     */
    fun fileUri(c: Context, f: File): android.net.Uri? = try {
        val auth = c.packageManager.getProviderInfo(android.content.ComponentName(c, FileProvider::class.java), 0).authority
        FileProvider.getUriForFile(c, auth, f)
    } catch (e: Exception) { null }

    private fun install(a: Activity, f: File, isFix: Boolean) {
        // The provider's authority is fixed when Layby is built ("app.layby.files"); an installer that renames the
        // package (e.g. app.layby.aaai) changes packageName but not the authority, so ask Android for the real one.
        val uri = fileUri(a, f) ?: run {
            if (isFix) Stats.track(a, "aa_fix_error", mapOf("stage" to "provider"))
            Toast.makeText(a, tr("Couldn't prepare the install. Try again."), Toast.LENGTH_LONG).show()
            return
        }
        @Suppress("DEPRECATION")
        // Same request as AAAI (which works on phones where ours didn't): the APK type set, no new task, and
        // started for a result, so the installer knows Layby asked and keeps the "installed by" we pass.
        val i = Intent(Intent.ACTION_INSTALL_PACKAGE).setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            .putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
            .putExtra(Intent.EXTRA_INSTALLER_PACKAGE_NAME, PLAY)
            .putExtra(Intent.EXTRA_RETURN_RESULT, true)
        // A fix attempt is recorded only now, right before Android's installer opens (not when preparing failed).
        val sp = a.getSharedPreferences("ui", Context.MODE_PRIVATE)
        // An ordinary update clears any fix attempt still pending, so it can't be counted as one.
        val now = System.currentTimeMillis()
        sp.edit().putLong("aa_fix_at", nextAttempt(sp.getLong("aa_fix_at", 0L), if (isFix) Step.FIX_OPENED else Step.UPDATE_OPENED, now))
            .putBoolean("aa_fix_cancelled", false).apply()
        if (isFix) Stats.track(a, "aa_fix_start", mapOf("installer" to installerKind(a)))
        try { a.startActivityForResult(i, REQ_INSTALL) } catch (e: Exception) {
            sp.edit().putLong("aa_fix_at", nextAttempt(sp.getLong("aa_fix_at", 0L), Step.OPEN_FAILED, now)).apply()
            if (isFix) Stats.track(a, "aa_fix_error", mapOf("stage" to "launch"))
            Toast.makeText(a, tr("Couldn't prepare the install. Try again."), Toast.LENGTH_LONG).show()
        }
    }

    const val AAAI = "https://github.com/pablosguajardo/AAAI"
    const val REQ_INSTALL = 4711

    /** What can happen to a pending fix attempt. */
    internal enum class Step { FIX_OPENED, UPDATE_OPENED, OPEN_FAILED, CANCELLED, INSTALL_FAILED }

    /**
     * The pending fix attempt (its start time, 0 for none) after [step]. Only opening the installer for a fix starts
     * one; an ordinary update, a cancel or a failure ends it, so nothing later can be counted as that fix.
     */
    internal fun nextAttempt(at: Long, step: Step, now: Long): Long = when (step) {
        Step.FIX_OPENED -> now
        Step.UPDATE_OPENED, Step.OPEN_FAILED, Step.CANCELLED, Step.INSTALL_FAILED -> 0L
    }

    /**
     * Android's installer answered. When the reinstall succeeds Layby is replaced and this process ends, so an
     * answer here means it didn't happen: cancelled, or failed.
     */
    fun onInstallerResult(a: Activity, resultCode: Int) {
        val sp = a.getSharedPreferences("ui", Context.MODE_PRIVATE)
        val at = sp.getLong("aa_fix_at", 0L)
        if (resultCode == Activity.RESULT_OK) return
        val step = if (resultCode == Activity.RESULT_CANCELED) Step.CANCELLED else Step.INSTALL_FAILED
        sp.edit().putLong("aa_fix_at", nextAttempt(at, step, System.currentTimeMillis()))
            .putBoolean("aa_fix_cancelled", at > 0L && step == Step.CANCELLED).apply()
        if (at > 0L) {
            if (step == Step.CANCELLED) Stats.track(a, "aa_fix_cancelled", emptyMap())
            else Stats.track(a, "aa_fix_error", mapOf("stage" to "install"))
        }
        if (step == Step.INSTALL_FAILED) Toast.makeText(a, tr("Android couldn't install Layby. Try again, or use one of the other methods."), Toast.LENGTH_LONG).show()
    }

    /** The last fix was cancelled (shown on the card until the next attempt). */
    fun fixCancelled(c: Context) = c.getSharedPreferences("ui", Context.MODE_PRIVATE).getBoolean("aa_fix_cancelled", false)

    /** Pure rule: confirm a fix when the car screen showed, Android Auto's rule is met, and not confirmed before. */
    internal fun shouldConfirm(done: Long, confirmed: Long, installerOk: Boolean, shown: Boolean): Boolean =
        shown && installerOk && done > 0L && confirmed != done

    /**
     * The car screen has just shown. If that follows a fix whose reinstall completed, this is the real proof that
     * Layby works in Android Auto: send aa_fix_confirmed once for that attempt. Only stored values are used, so it
     * survives the process ending in between; car sessions before the fix never count (no completed fix then).
     */
    fun confirmIfFixed(c: Context) {
        val sp = c.getSharedPreferences("ui", Context.MODE_PRIVATE)
        val done = sp.getLong("aa_fix_done", 0L)
        val ok = Diagnostics.installerLooksOk(Diagnostics.installer(c))
        if (!shouldConfirm(done, sp.getLong("aa_fix_confirmed", 0L), ok, shown = true)) return
        sp.edit().putLong("aa_fix_confirmed", done).putBoolean("aa_next_step", false).putBoolean("aa_confirmed_card", true).apply()
        Stats.track(c, "aa_fix_confirmed", mapOf("installer" to installerKind(c),
            "hours_after_fix" to ((System.currentTimeMillis() - done) / 3_600_000L).coerceIn(0L, 720L)))
    }
    /**
     * 6.1: after a completed fix the user says Layby still isn't in the car. Sent once per fix, like aa_fix_result,
     * so the statistics show where the fix isn't enough (aa_fix_confirmed only counts the phones where it worked).
     */
    fun reportNotVisible(c: Context) {
        val sp = c.getSharedPreferences("ui", Context.MODE_PRIVATE)
        val done = sp.getLong("aa_fix_done", 0L)
        if (done <= 0L || sp.getLong("aa_fix_not_visible", 0L) == done) return
        sp.edit().putLong("aa_fix_not_visible", done).apply()
        Stats.track(c, "aa_fix_not_visible", mapOf("installer" to installerKind(c),
            "hours_after_fix" to ((System.currentTimeMillis() - done) / 3_600_000L).coerceIn(0L, 720L)))
    }

    /** 6.1: plan B when the fix isn't enough: Android Auto's own Unknown sources switch (it shows Layby on any install). */
    fun showPlanB(a: Activity) {
        if (a.isFinishing || a.isDestroyed) return
        androidx.appcompat.app.AlertDialog.Builder(a).setTitle(tr("Still not in the car?"))
            .setMessage(tr("Some phones and Android Auto versions still hide Layby after the fix. Then turn on Android Auto's own switch:") + "\n\n" +
                tr("Android Auto settings › tap Version 10 times › ⋮ › Developer settings › Unknown sources: on.") + "\n\n" +
                tr("Then force-stop Android Auto, or restart the phone, and reconnect the car."))
            .setPositiveButton(tr("Open Android Auto")) { _, _ -> openAndroidAuto(a) }
            .setNeutralButton(tr("How to")) { _, _ -> openGuide(a) }
            .setNegativeButton(tr("Close"), null)
            .show()
    }

    fun confirmedCardPending(c: Context) = c.getSharedPreferences("ui", Context.MODE_PRIVATE).getBoolean("aa_confirmed_card", false)
    fun confirmedCardDone(c: Context) = c.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putBoolean("aa_confirmed_card", false).apply()

    /** Which kind of app installed Layby, for the statistics: the installer's package name (an app, not a person). */
    private fun installerKind(c: Context) = installerKindOf(Diagnostics.installer(c))

    /** The kind only, never the package name: a rare installer could point to a person or company. */
    internal fun installerKindOf(p: String?): String = when {
        p == null -> "unknown"
        p == PLAY -> "google_play"
        p.contains("packageinstaller") -> "phone_installer"
        else -> "other"
    }

    /** Pure rule behind [completedAttempt]: started on this install, and Layby reinstalled within 30 minutes. */
    internal fun isCompletedAttempt(firstInstall: Long, lastUpdate: Long, at: Long): Boolean =
        at > 0L && firstInstall < at && lastUpdate > at && lastUpdate - at < 30 * 60_000L

    /** A fix attempt this install made, which Layby's reinstall within 30 minutes completed; 0 if none. */
    private fun completedAttempt(c: Context): Long {
        val at = c.getSharedPreferences("ui", Context.MODE_PRIVATE).getLong("aa_fix_at", 0L)
        if (at <= 0L) return 0L
        val info = try { c.packageManager.getPackageInfo(c.packageName, 0) } catch (e: Exception) { return 0L }
        return if (isCompletedAttempt(info.firstInstallTime, info.lastUpdateTime, at)) at else 0L
    }

    /**
     * Once after a fix: did Android record Layby as installed by Google Play? Anonymous statistics only (shows
     * on which phones the fix works). Called when Layby opens on the phone.
     */
    fun reportResult(c: Context) {
        val sp = c.getSharedPreferences("ui", Context.MODE_PRIVATE)
        val at = completedAttempt(c)
        if (at == 0L || sp.getLong("aa_fix_reported", 0L) == at) return
        val ok = Diagnostics.installerLooksOk(Diagnostics.installer(c))
        sp.edit().putLong("aa_fix_reported", at).putLong("aa_fix_done", at) // the reinstall completed: kept for aa_fix_confirmed
            .putInt("aa_fix_fails", nextFails(sp.getInt("aa_fix_fails", 0), ok)).apply()
        if (ok) sp.edit().putBoolean("aa_next_step", true).apply()
        Stats.track(c, "aa_fix_result", mapOf("ok" to ok, "installer" to installerKind(c)))
    }

    /**
     * Completed reinstalls where Android kept the old installer, in a row. Users on phones that ignore the request
     * kept retrying (Nubia: 31 attempts from 8 phones in 4 days): after [MAX_FAILS] the card offers "How to" (the install
     * guide) instead of "Try the fix again".
     */
    internal fun nextFails(fails: Int, ok: Boolean): Int = if (ok) 0 else fails + 1
    internal const val MAX_FAILS = 2
    internal fun retryAllowed(fails: Int): Boolean = fails < MAX_FAILS
    fun retryAllowed(c: Context): Boolean = retryAllowed(c.getSharedPreferences("ui", Context.MODE_PRIVATE).getInt("aa_fix_fails", 0))

    /** True when the fix ran but Android kept the old installer (some phones ignore the request). */
    fun triedAndFailed(c: Context): Boolean =
        // Only a fix started on THIS installation and followed by Layby's reinstall within 30 minutes: not a
        // backup, a cancelled or failed attempt, or a later ordinary update.
        completedAttempt(c) != 0L


    /** Opens Android Auto's own settings (where Customize launcher is). */
    /** Brands where Android's own installer is known (2 = confirmed by users) or suspected (1) to ignore "Fix now". */
    fun brandRisk(): Int = brandRiskOf(Build.MANUFACTURER, Build.BRAND)

    /** Pure rule behind [brandRisk]. */
    internal fun brandRiskOf(manufacturer: String?, brand: String?): Int {
        val b = setOf(manufacturer.orEmpty().lowercase(), brand.orEmpty().lowercase())
        return when {
            // From the fix results over 30 days (19 Dec 2026): Samsung 93/106 works; Pixel 2/35, Xiaomi 9/36,
            // Motorola 4/19, OPPO 2/11, OnePlus 1/8, Nothing 0/8, Nubia 0/7, realme 2/6: Shizuku first there.
            // 21 Dec 2026 (4.0.0 rollout, 4 days): Oukitel 0/6 installs (13 attempts), added.
            // 24 Dec 2026 (4 days): Honor 1/5 installs (0 of 9 with the phone's installer), Wheatek 0/2: added.
            // 26 Dec 2026 (4 days): vivo 0/3 installs (0 of 4 results): added.
            b.any { it in setOf("google", "xiaomi", "redmi", "poco", "motorola", "oppo", "oneplus", "nothing", "nubia", "realme", "doogee", "oukitel", "honor", "wheatek", "vivo") } -> 2
            else -> 0
        }
    }
    fun brandName(): String = when (val b = Build.BRAND.lowercase()) {
        "oppo", "poco" -> b.uppercase()
        "oneplus" -> "OnePlus"
        else -> Build.BRAND.replaceFirstChar { it.uppercase() }
    }

    // Other installers that make Android record Google Play as the source (they use Shizuku or root on recent Android).
    const val UNKNOWN_AUTO = "https://github.com/GitMag/UnknownAuto"
    const val KING_INSTALLER = "https://github.com/fcaronte/KingInstaller"

    fun openAndroidAuto(a: Activity) {
        val pm = a.packageManager
        // Android Auto's own settings (the screen with "Customize launcher"). It has no launcher icon on Android 10+,
        // so getLaunchIntentForPackage is null there; the system Settings entry uses this action instead.
        val ia = Intent("com.android.settings.action.IA_SETTINGS").setPackage(SetupCheck.AA)
        val i = ia.takeIf { it.resolveActivity(pm) != null }
            ?: pm.getLaunchIntentForPackage(SetupCheck.AA)
            ?: Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + SetupCheck.AA))
        try { a.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Exception) {
            Toast.makeText(a, tr("Android Auto isn't installed"), Toast.LENGTH_LONG).show()
        }
    }
}
