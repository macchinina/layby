package app.layby

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.ScrollView
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import java.io.File
import java.io.PrintWriter
import java.io.StringWriter

/** Saves the error when the app crashes, and shows it the next time the app opens (so it can be sent to fix it). */
object CrashLog {
    private var installed = false

    fun install(c: Context) {
        if (installed) return
        installed = true
        val app = c.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            save(app, e, "thread ${t.name}")
            previous?.uncaughtException(t, e)
        }
    }

    fun save(c: Context, e: Throwable, where: String) {
        try {
            val sw = StringWriter(); e.printStackTrace(PrintWriter(sw))
            val v = try { c.packageManager.getPackageInfo(c.packageName, 0).versionName } catch (x: Exception) { "?" }
            File(c.filesDir, "last_crash.txt").writeText("Layby $v · $where\n\n$sw")
        } catch (x: Exception) { }
    }

    /** The last crash we know about (shown or not), for "Report a problem". */
    fun last(c: Context): String? = listOf("last_crash.txt", "last_crash_seen.txt").map { File(c.filesDir, it) }
        .firstOrNull { it.exists() }?.let { try { it.readText().lines().getOrNull(2)?.let { l -> it.readText().lines().first() + " · " + l } } catch (e: Exception) { null } }

    /** Web addresses, e-mail addresses, long numbers and file paths are replaced, so no personal data goes out. */
    private fun scrub(t: String): String = t
        .replace(Regex("""[a-zA-Z][a-zA-Z0-9+.-]*://\S+"""), "<url>")
        .replace(Regex("""[\w.+-]+@[\w-]+\.[\w.]+"""), "<email>")
        .replace(Regex("""(/[\w.-]+){2,}"""), "<path>")
        .replace(Regex("""\d{5,}"""), "<n>")
        .take(200)

    /** What the crash event carries (see PRIVACY.md). */
    internal fun crashProps(text: String): Map<String, Any?> {
        val lines = text.lines().drop(2)
        val head = lines.firstOrNull().orEmpty()
        val frames = lines.map { it.trim() }.filter { it.startsWith("at ") }.map { it.removePrefix("at ").take(140) }
        val cause = lines.lastOrNull { it.startsWith("Caused by:") }?.removePrefix("Caused by: ")
        return mapOf(
            "error" to head.substringBefore(':').take(120),
            "message" to head.substringAfter(':', "").trim().takeIf { it.isNotEmpty() }?.let(::scrub),
            "at" to frames.firstOrNull { it.startsWith("app.") }?.let { "at $it" },
            "stack" to frames.take(8).joinToString("\n").takeIf { it.isNotEmpty() },
            "cause" to cause?.substringBefore(':')?.take(120),
            "cause_message" to cause?.substringAfter(':', "")?.trim()?.takeIf { it.isNotEmpty() }?.let(::scrub),
            "thread" to text.lines().firstOrNull()?.substringAfter("thread ", "")?.take(40)?.takeIf { it.isNotEmpty() },
        )
    }

    /** If the last run crashed, show what happened. */
    fun showIfAny(a: Activity) {
        val f = File(a.filesDir, "last_crash.txt")
        if (!f.exists()) return
        val text = try { f.readText() } catch (e: Exception) { return }
        // Anonymous crash report: the error's type, its message with anything personal removed, where it happened
        // in Layby, and the top of the stack (code locations only), so crashes outside Layby's own code can be traced too.
        Stats.track(a, "crash", crashProps(text))
        // Keep a copy for "Report a problem", then don't show it again.
        try { f.copyTo(File(a.filesDir, "last_crash_seen.txt"), overwrite = true) } catch (e: Exception) {}
        f.delete()
        val tv = TextView(a).apply { setText(text.take(6000)); textSize = 11f; setTextIsSelectable(true); setPadding(40, 20, 40, 20) }
        AlertDialog.Builder(a)
            .setTitle(tr("Layby closed last time"))
            .setMessage(null)
            .setView(ScrollView(a).apply { addView(tv) })
            .setPositiveButton(tr("Copy error")) { _, _ ->
                a.getSystemService(ClipboardManager::class.java).setPrimaryClip(ClipData.newPlainText("Layby error", text))
            }
            .setNegativeButton(tr("Close"), null)
            .show()
    }
}
