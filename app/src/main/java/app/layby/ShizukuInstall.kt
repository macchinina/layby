package app.layby

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.widget.Toast
import rikka.shizuku.Shizuku
import java.io.File

/**
 * "Fix with Shizuku" (4.1.0-beta6): Layby reinstalls itself through Shizuku, which runs commands with the same rights
 * as a computer connected by USB (ADB). Like `adb install -i com.android.vending`, Android then records Google Play
 * as the installer, which is what Android Auto checks. This works where "Fix now" is ignored: on most phones that
 * aren't Samsung (Pixel, Xiaomi, Motorola, OnePlus, Nothing…), see AaInstall.brandRisk.
 *
 * Only Layby's own installed APK is reinstalled (same version, same signature: nothing is lost), only after the user
 * taps the button and allows Layby in Shizuku. No other command is ever run through Shizuku.
 */
object ShizukuInstall {
    private const val SHIZUKU_PKG = "moe.shizuku.privileged.api"
    const val SHIZUKU_PAGE = "https://play.google.com/store/apps/details?id=moe.shizuku.privileged.api"
    private const val REQ = 4207

    fun installed(c: Context): Boolean = try { c.packageManager.getPackageInfo(SHIZUKU_PKG, 0); true } catch (_: Exception) { false }
    private fun running(): Boolean = try { Shizuku.pingBinder() } catch (_: Throwable) { false }
    /** Installed, running and Layby allowed: an update can go straight through Shizuku. */
    fun ready(c: Context): Boolean = installed(c) && running() && allowed()
    private fun allowed(): Boolean = try { !Shizuku.isPreV11() && Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED } catch (_: Throwable) { false }
    private fun isXiaomi() = setOf(Build.MANUFACTURER.lowercase(), Build.BRAND.lowercase()).any { it in setOf("xiaomi", "redmi", "poco") }

    /** The button: walks the user through what's missing (install Shizuku, start it, allow Layby), then reinstalls. */
    fun start(a: Activity, update: Boolean = false) {
        when {
            !installed(a) -> explain(a, tr("Install Shizuku first"),
                tr("Shizuku is a free app that lets Layby reinstall itself the way Android Auto expects, like a computer connected by cable would. Install it, start it with Wireless debugging (Shizuku shows how), then come back and tap this button again.") +
                    (if (isXiaomi()) "\n\n" + xiaomiNote() else ""),
                tr("Get Shizuku")) { open(a, SHIZUKU_PAGE) }
            !running() -> explain(a, tr("Start Shizuku"),
                tr("Shizuku is installed but not running. Open it and tap Start (with Wireless debugging; Shizuku shows the steps), then come back and tap this button again.") +
                    (if (isXiaomi()) "\n\n" + xiaomiNote() else ""),
                tr("Open Shizuku")) { a.packageManager.getLaunchIntentForPackage(SHIZUKU_PKG)?.let { a.startActivity(it) } }
            !allowed() -> {
                val l = object : Shizuku.OnRequestPermissionResultListener {
                    override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
                        if (requestCode != REQ) return
                        try { Shizuku.removeRequestPermissionResultListener(this) } catch (_: Throwable) {}
                        a.runOnUiThread { if (grantResult == PackageManager.PERMISSION_GRANTED) confirm(a, update) else Toast.makeText(a, tr("Layby wasn't allowed in Shizuku: nothing changed."), Toast.LENGTH_LONG).show() }
                    }
                }
                try { Shizuku.addRequestPermissionResultListener(l); Shizuku.requestPermission(REQ) } catch (e: Throwable) { failed(a, e.message ?: "") }
            }
            else -> confirm(a, update)
        }
    }

    private fun confirm(a: Activity, update: Boolean = false) = if (update) explain(a, tr("Update with Shizuku"),
        tr("Layby downloads the new version and installs it through Shizuku, the way Android Auto expects. Your settings, games and logins stay. Layby closes for a moment: open it again afterwards."),
        tr("Update")) { reinstall(a, update = true) }
    else explain(a, tr("Fix with Shizuku"),
        tr("Layby reinstalls itself now, the way Android Auto expects. Your settings, games and logins stay. Layby closes for a moment: open it again afterwards."),
        tr("Reinstall")) { reinstall(a) }

    /** [update]: install the newest release (6.0) instead of reinstalling this same version. */
    private fun reinstall(a: Activity, update: Boolean = false) {
        if (update) Stats.track(a, "update_start", mapOf("installer" to "shizuku"))
        else {
            Stats.track(a, "aa_fix_start", mapOf("installer" to "shizuku"))
            // The same bookkeeping as "Fix now": on the next start Layby reports whether Android now says Google Play.
            a.getSharedPreferences("ui", Context.MODE_PRIVATE).edit().putLong("aa_fix_at", System.currentTimeMillis()).putBoolean("aa_fix_cancelled", false).apply()
        }
        Toast.makeText(a, if (update) tr("Preparing Layby…") else tr("Reinstalling Layby…"), Toast.LENGTH_SHORT).show()
        Net.io.execute {
            val apk = if (update) (try { AaInstall.newest(a) } catch (_: Exception) { null }) else File(a.applicationInfo.sourceDir)
            if (apk == null) { a.runOnUiThread { Toast.makeText(a, tr("Couldn't prepare the install. Try again."), Toast.LENGTH_LONG).show() }; return@execute }
            val out = try { run(arrayOf("pm", "install", "-r", "-i", "com.android.vending", "-S", apk.length().toString()), apk) } catch (e: Throwable) { "error: " + (e.message ?: e.javaClass.simpleName) }
            // On success Android replaces Layby and closes it, so this is reached only when something went wrong.
            a.runOnUiThread { if (!out.contains("Success")) failed(a, out) }
        }
    }

    /** Runs one command through Shizuku with [input] as its standard input; returns what it printed. */
    private fun run(cmd: Array<String>, input: File): String {
        // Shizuku's process call isn't public in its library since version 12; it's the documented way all
        // installer apps use, reached here directly.
        val m = Shizuku::class.java.getDeclaredMethod("newProcess", Array<String>::class.java, Array<String>::class.java, String::class.java)
        m.isAccessible = true
        val p = m.invoke(null, cmd, null, null) as Process
        p.outputStream.use { o -> input.inputStream().use { it.copyTo(o) } }
        val text = (p.inputStream.bufferedReader().readText() + "\n" + p.errorStream.bufferedReader().readText()).trim()
        p.waitFor()
        return text
    }

    private fun failed(a: Activity, out: String) {
        Stats.track(a, "aa_fix_error", mapOf("stage" to "shizuku", "reason" to (Regex("INSTALL_[A-Z_]+").find(out)?.value ?: "other"))) // only the error code
        val restricted = out.contains("USER_RESTRICTED") || out.contains("INSTALL_FAILED_ABORTED")
        explain(a, tr("The reinstall didn't go through"),
            (if (restricted && isXiaomi()) xiaomiNote() else if (restricted) tr("Android blocked the install. In Developer options, turn on Install via USB (and on some phones USB debugging (Security settings)), then try again.")
            else tr("Android answered: %1\$s", out.take(200))), null, null)
    }

    private fun xiaomiNote() = tr("On Xiaomi, Redmi and POCO: in Settings › Additional settings › Developer options, also turn on Install via USB and USB debugging (Security settings). Xiaomi asks you to sign in with a Xiaomi account for it, sometimes with a SIM card in the phone.")

    private fun explain(a: Activity, title: String, msg: String, yes: String?, onYes: (() -> Unit)?) {
        if (a.isFinishing || a.isDestroyed) return
        AlertDialog.Builder(a).setTitle(title).setMessage(msg)
            .apply { if (yes != null && onYes != null) { setPositiveButton(yes) { _, _ -> onYes() }; setNegativeButton(tr("Cancel"), null) } else setPositiveButton(tr("OK"), null) }
            .show()
    }

    private fun open(a: Activity, url: String) { try { a.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) } catch (_: Exception) {} }
}
