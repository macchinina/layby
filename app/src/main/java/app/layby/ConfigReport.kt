package app.layby

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.widget.Toast
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * "Send full configuration": one text file with Layby's settings, the phone, Android, Android Auto and the
 * car's last known state, for debugging. Built only when the user taps it and shared only where they choose.
 * Never included: sign-ins and cookies, Premium codes, links and playlists, titles and history, e-mail addresses.
 */
object ConfigReport {
    private val SECRET = Regex("cookie|code|premium|signin|token|key|pass|mail|url|link|playlist|history|watch|search|query|account|name|title|host|addr|obd", RegexOption.IGNORE_CASE)

    fun share(a: Activity) {
        // The file is written off the main thread (reads settings and reports); sharing happens back on it.
        Net.io.execute {
            val f = try { build(a) } catch (e: Exception) { null }
            a.runOnUiThread { if (!a.isFinishing) send(a, f) }
        }
    }

    private fun send(a: Activity, f: File?) {
        if (f == null) { Toast.makeText(a, tr("Couldn't prepare the file. Try again."), Toast.LENGTH_LONG).show(); return }
        val uri = AaInstall.fileUri(a, f) ?: run { Toast.makeText(a, tr("Couldn't prepare the file. Try again."), Toast.LENGTH_LONG).show(); return }
        val send = Intent(Intent.ACTION_SEND).setType("text/plain")
            .putExtra(Intent.EXTRA_STREAM, uri)
            .putExtra(Intent.EXTRA_SUBJECT, "Layby configuration " + Updates.current(a))
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        try { a.startActivity(Intent.createChooser(send, tr("Send full configuration"))) } catch (_: Exception) {}
    }

    private fun build(c: Context): File {
        val stamp = SimpleDateFormat("yyyy-MM-dd_HHmm", Locale.ROOT).format(Date())
        val dir = File(c.cacheDir, "share").apply { mkdirs(); listFiles()?.forEach { it.delete() } }
        val f = File(dir, "layby-config-$stamp.txt")
        f.writeText(buildString {
            appendLine("Layby configuration · $stamp")
            appendLine()
            appendLine("## Summary")
            append(Diagnostics.text(c))
            appendLine()
            appendLine("## Phone")
            val dm = c.resources.displayMetrics
            appendLine("- Device: ${Build.MANUFACTURER} ${Build.MODEL} (${Build.DEVICE}), brand ${Build.BRAND}")
            appendLine("- Android ${Build.VERSION.RELEASE}, API ${Build.VERSION.SDK_INT}, security patch ${if (Build.VERSION.SDK_INT >= 23) Build.VERSION.SECURITY_PATCH else "?"}")
            appendLine("- Build: ${Build.DISPLAY}")
            appendLine("- Screen: ${dm.widthPixels}×${dm.heightPixels} px, density ${dm.density}")
            appendLine("- Language: ${Locale.getDefault().toLanguageTag()} · Layby language: ${L10n.lang.ifBlank { "system" }}")
            appendLine()
            appendLine("## Android Auto and Google apps")
            listOf(
                "Android Auto" to SetupCheck.AA,
                "Google Play services" to "com.google.android.gms",
                "Google Play Store" to "com.android.vending",
                "Android System WebView" to "com.google.android.webview",
                "Chrome" to "com.android.chrome",
            ).forEach { (n, p) -> appendLine("- $n: ${version(c, p)}") }
            appendLine()
            appendLine("## Car (last known state)")
            appendLine(try { CarController.debugState() } catch (e: Exception) { "not available" })
            appendLine()
            appendLine("## Car screen diary (latest last)")
            appendLine(CarLog.text(c))
            appendLine()
            appendLine("## Layby settings")
            listOf("carhub", "ui", "updates").forEach { name ->
                c.getSharedPreferences(name, Context.MODE_PRIVATE).all.toSortedMap().forEach { (k, v) ->
                    if (SECRET.containsMatchIn(k)) return@forEach
                    val shown = when (v) {
                        is Boolean, is Int, is Long, is Float -> v.toString()
                        is String -> if (v.length <= 24 && !v.contains("http") && !v.contains("@") && !v.contains("/")) v else null
                        else -> null
                    } ?: return@forEach
                    appendLine("- $name.$k = $shown")
                }
            }
            appendLine()
            appendLine("## Performance")
            appendLine(try { Perf.report(c) } catch (e: Exception) { "not available" })
            CrashLog.last(c)?.let {
                appendLine()
                appendLine("## Last crash")
                appendLine(it.take(6000))
            }
        })
        return f
    }

    private fun version(c: Context, pkg: String): String = try {
        val i = c.packageManager.getPackageInfo(pkg, 0)
        @Suppress("DEPRECATION")
        val code = if (Build.VERSION.SDK_INT >= 28) i.longVersionCode else i.versionCode.toLong()
        val inst = try {
            if (Build.VERSION.SDK_INT >= 30) c.packageManager.getInstallSourceInfo(pkg).installingPackageName else null
        } catch (_: Exception) { null }
        "${i.versionName} ($code)" + (inst?.let { ", installed by $it" } ?: "") +
            (if (i.applicationInfo?.enabled == false) ", disabled" else "")
    } catch (e: PackageManager.NameNotFoundException) { "not installed" }
}
