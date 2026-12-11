package app.layby

import android.app.ActivityManager
import android.content.Context
import android.os.Build
import android.os.Debug
import android.os.PowerManager
import android.os.SystemClock
import android.view.FrameMetrics
import android.view.Window
import org.json.JSONObject

/**
 * "Performance report" (Help & settings): what the car screen went through, to find the cause of slowdowns
 * and freezes (#7, #12). Kept on the phone only; it leaves the phone only if the user shares it.
 * No web addresses, titles, sign-ins or location: counts, timings and memory figures.
 */
object Perf {
    private val startedAt = SystemClock.elapsedRealtime()

    @Volatile var sessions = 0
    @Volatile var resizes = 0
    @Volatile var resizeErrors = 0
    @Volatile var webGone = 0
    @Volatile var frames = 0L
    @Volatile var slowFrames = 0L     // over 50 ms: a visible stutter
    @Volatile var frozenFrames = 0L   // over 700 ms: looks frozen
    @Volatile var worstFrameMs = 0L
    @Volatile private var sessionStartedAt = 0L

    /** Counts the car screen's frames (Android 7+ reports how long each one took). */
    private val frameListener = Window.OnFrameMetricsAvailableListener { _, m, _ ->
        val ms = m.getMetric(FrameMetrics.TOTAL_DURATION) / 1_000_000
        frames++
        if (ms > 50) slowFrames++
        if (ms > 700) frozenFrames++
        if (ms > worstFrameMs) worstFrameMs = ms
    }

    fun watch(w: Window?) {
        try { w?.addOnFrameMetricsAvailableListener(frameListener, Net.main) } catch (_: Exception) {}
    }

    fun sessionStarted() { sessions++; sessionStartedAt = SystemClock.elapsedRealtime() }

    /** Saved every minute on the car and at the end, so the report still has it after a freeze and a restart. */
    fun save(c: Context) {
        try { c.getSharedPreferences("perf", Context.MODE_PRIVATE).edit().putString("last", snapshot(c).toString()).apply() } catch (_: Exception) {}
    }

    private fun snapshot(c: Context): JSONObject {
        val rt = Runtime.getRuntime()
        val am = c.getSystemService(ActivityManager::class.java)
        val mi = ActivityManager.MemoryInfo().also { am?.getMemoryInfo(it) }
        val thermal = if (Build.VERSION.SDK_INT >= 29) try { c.getSystemService(PowerManager::class.java).currentThermalStatus } catch (_: Exception) { -1 } else -1
        return JSONObject()
            .put("at", System.currentTimeMillis())
            .put("version", Updates.current(c))
            .put("minutes_running", (SystemClock.elapsedRealtime() - startedAt) / 60000)
            .put("session_minutes", if (sessionStartedAt > 0) (SystemClock.elapsedRealtime() - sessionStartedAt) / 60000 else 0)
            .put("car_sessions", sessions)
            .put("screen_resizes", resizes)
            .put("resize_errors", resizeErrors)
            .put("web_engine_restarts", webGone)
            .put("frames", frames)
            .put("slow_frames", slowFrames)
            .put("frozen_frames", frozenFrames)
            .put("worst_frame_ms", worstFrameMs)
            .put("java_mb", (rt.totalMemory() - rt.freeMemory()) / 1_048_576)
            .put("java_max_mb", rt.maxMemory() / 1_048_576)
            .put("native_mb", Debug.getNativeHeapAllocatedSize() / 1_048_576)
            .put("phone_free_mb", mi.availMem / 1_048_576)
            .put("phone_low_memory", mi.lowMemory)
            .put("thermal", thermal)
    }

    /** The report as plain text, ready to paste into a bug report. */
    fun report(c: Context): String = buildString {
        fun block(title: String, o: JSONObject) {
            appendLine(title)
            o.keys().forEach { k -> if (k != "at") appendLine("- $k: ${o.opt(k)}") }
        }
        appendLine("Layby performance report")
        appendLine("- phone: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE}")
        appendLine("- WebView: ${Diagnostics.webViewVersion()}")
        appendLine("- games controller: ${GameDiag.summary()}")
        appendLine("- setup check: ${SetupCheck.summary(c)}")
        appendLine()
        block("Now:", snapshot(c))
        c.getSharedPreferences("perf", Context.MODE_PRIVATE).getString("last", null)?.let {
            try {
                val o = JSONObject(it)
                appendLine()
                block("Last saved on the car (" + java.text.DateFormat.getDateTimeInstance().format(java.util.Date(o.optLong("at"))) + "):", o)
            } catch (_: Exception) {}
        }
    }
}
