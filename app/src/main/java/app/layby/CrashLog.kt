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

    /**
     * The last few things Layby's own screens did ("MirrorActivity resumed"…). Some crashes happen inside Android
     * with no Layby line in them; this says which screen was coming and going. Screen names only.
     */
    private val recent = ArrayDeque<String>()
    @Synchronized fun note(what: String) { recent.addLast(what.take(60)); while (recent.size > 8) recent.removeFirst() }
    @Synchronized private fun recentText() = recent.joinToString(" › ")

    fun save(c: Context, e: Throwable, where: String) {
        try {
            val sw = StringWriter(); e.printStackTrace(PrintWriter(sw))
            val v = try { c.packageManager.getPackageInfo(c.packageName, 0).versionName } catch (x: Exception) { "?" }
            val screens = recentText().takeIf { it.isNotEmpty() }?.let { "\nScreens: $it\n" } ?: ""
            File(c.filesDir, "last_crash.txt").writeText("Layby $v · $where\n\n$sw$screens")
        } catch (x: Exception) { }
    }

    /** The last crash we know about (shown or not), for "Report a problem": its header and error line, scrubbed. */
    fun last(c: Context): String? = listOf("last_crash.txt", "last_crash_seen.txt").map { File(c.filesDir, it) }
        .firstOrNull { it.exists() }?.let {
            try {
                val lines = it.readText().lines()
                lines.getOrNull(2)?.let { l -> scrub(lines.first()) + " · " + scrubLine(l) }
            } catch (e: Exception) { null }
        }

    /** An "Error: message" line with the message scrubbed. */
    internal fun scrubLine(l: String): String {
        val msg = l.substringAfter(':', "").trim()
        return l.substringBefore(':').take(120) + if (msg.isEmpty()) "" else ": " + scrub(msg)
    }

    // A quoted Java method signature ('void android.view.View.setVisibility(int)') is kept: it names code, not people.
    // Built on first use, never at app start, and never able to crash Layby: Android's regex engine differs from
    // the desktop one (3.1.2 and 3.2.0-beta10/11 closed at start because of a flag Android doesn't support).
    private val SIGNATURE by lazy { Regex("""^[\w$.<>\[\]]+(?: [\w$.<>\[\]]+)?\([\w$.<>\[\], ]*\)$""") }
    private val QUOTED by lazy { Regex("""("[^"]*"|'[^']*')""") }
    private val SCRUBS by lazy { listOf(
        Regex("""\{.*\}""") to "<data>",                                       // JSON and other {…} blobs
        Regex("""\[[^\]]{12,}\]""") to "<data>",
        Regex("""[a-zA-Z][a-zA-Z0-9+.-]*://.*""") to "<url>",               // a web address, to the end (it may hold spaces)
        Regex("""[\w.+-]+@[\w-]+(?:\.[\w-]+)+""") to "<email>",
        Regex("""(?:/[^/:\n\u0001]+){2,}/?""") to "<path>",               // file paths, names with spaces and accents too
        Regex("""\b\d{1,3}(?:\.\d{1,3}){3}\b""") to "<ip>",
        Regex("""\b[0-9a-fA-F]{1,4}(?::[0-9a-fA-F]{0,4}){3,}\b""") to "<ip>",
        Regex("""-?\d{1,3}\.\d{3,}""") to "<n>",                                // coordinates
        // Host names and addresses without "http://" (code names such as java.lang.X or app.layby.Y are kept).
        Regex("""(?<![\w.$-])(?!(?:java|javax|android|androidx|kotlin|kotlinx|dalvik|libcore|org\.json|app\.layby|com\.android|com\.google\.android)\.)(?:[a-z0-9-]+\.)+[a-z]{2,24}(?![\w$])(?:[/?#]\S*|:\d+\S*)?""") to "<host>",
        Regex("""(?<![\w.$-])[\w.-]+:\d{2,5}\b\S*""") to "<host>",           // a LAN server and its port
        Regex("""\+?\d[\d \-]{6,}\d""") to "<n>",                              // phone numbers
        Regex("""\d{5,}""") to "<n>",
    ) }

    /**
     * Web addresses, host names, IP addresses, e-mail addresses, file paths, quoted text, data blobs, coordinates and
     * long numbers are replaced, so no personal data goes out (see PRIVACY.md).
     */
    internal fun scrub(t: String): String = try { scrubOrThrow(t) } catch (e: Throwable) { "<removed>" }

    private fun scrubOrThrow(t: String): String {
        val kept = mutableListOf<String>()
        var s = QUOTED.replace(t) { m ->
            val inner = m.value.substring(1, m.value.length - 1)
            if (SIGNATURE.matches(inner)) { kept += m.value; "\u0001${kept.size - 1}\u0001" } else "<text>"
        }
        SCRUBS.forEach { (re, to) -> s = re.replace(s, to) }
        kept.forEachIndexed { i, k -> s = s.replace("\u0001$i\u0001", k) }
        return s.take(200)
    }

    /** A stack line that is only a code location ("at pkg.Class.method(File.kt:12)"); anything else isn't sent. */
    private val FRAME by lazy { Regex("""^at [\w.$<>-]+\((?:[\w.$-]+(?::\d+)?|Native Method|Unknown Source(?::\d+)?)\)$""") }

    /** What the crash event carries (see PRIVACY.md). */
    internal fun crashProps(text: String): Map<String, Any?> {
        val lines = text.lines().drop(2)
        val head = lines.firstOrNull().orEmpty()
        val frames = lines.map { it.trim() }.filter { try { FRAME.matches(it) } catch (e: Throwable) { false } }.map { it.removePrefix("at ").take(140) }
        val cause = lines.lastOrNull { it.startsWith("Caused by:") }?.removePrefix("Caused by: ")
        return mapOf(
            "error" to head.substringBefore(':').take(120),
            "message" to head.substringAfter(':', "").trim().takeIf { it.isNotEmpty() }?.let(::scrub),
            "at" to frames.firstOrNull { it.startsWith("app.") }?.let { "at $it" },
            "stack" to frames.take(8).joinToString("\n").takeIf { it.isNotEmpty() },
            "cause" to cause?.substringBefore(':')?.take(120),
            "cause_message" to cause?.substringAfter(':', "")?.trim()?.takeIf { it.isNotEmpty() }?.let(::scrub),
            "screens" to text.lines().lastOrNull { it.startsWith("Screens: ") }?.removePrefix("Screens: ")
                ?.takeIf { s -> s.all { it.isLetterOrDigit() || it in " ›._" } }?.take(400),
            "thread" to text.lines().firstOrNull()?.substringAfter("thread ", "")?.take(40)?.takeIf { it.isNotEmpty() }?.let(::scrub), // thread names can carry a URL or a file name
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
