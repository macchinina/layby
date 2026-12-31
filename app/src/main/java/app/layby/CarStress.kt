package app.layby

import android.os.Debug
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import kotlin.random.Random

/**
 * CI stress robot for the car screen (emulator only, started by CarSelfTestActivity with "stress"). Thousands of
 * random taps, double taps, swipes, Back, driving on/off, speed unknown and unplug/replug of the car, from a seed so
 * every failure can be repeated. After each action it checks: the driving rule (CarUi.stressProblem), "null" or
 * "undefined" on screen, that Home is always reachable, and memory. Logs "LaybyStress: …"; a crash fails the CI job.
 */
class CarStress(
    private val seed: Long,
    private val steps: Int,
    private val makeUi: () -> CarUi?,
    private val replug: () -> Unit,
    private val done: () -> Unit,
    /** Replay: the exact actions to run (from a FAIL line's "replay:" list), instead of random ones. Used by the shrinker. */
    private val script: List<String>? = null,
    private val trim: (Int) -> Unit = {},
) {
    private val r = Random(seed)
    private val h = Handler(Looper.getMainLooper())
    private var step = 0
    private var fails = 0
    private var driving = false
    private val log = ArrayList<String>()
    private var startPss = 0L

    fun start() { startPss = Debug.getPss(); Log.i(TAG, "START seed=$seed steps=$steps"); h.postDelayed(::next, 300) }

    private fun next() {
        if (step >= (script?.size ?: steps)) { finish(); return }
        val ui = makeUi() ?: run { h.postDelayed(::next, 300); return }
        val what = try { act(ui) } catch (e: Throwable) { fail("action threw ${e.javaClass.simpleName}: ${e.message}"); "crash" }
        log += what; if (log.size > 200) log.removeAt(0)
        step++
        h.postDelayed({ check(); h.postDelayed(::next, 15) }, 70)
    }

    private fun act(ui: CarUi): String {
        val w = ui.width.coerceAtLeast(1); val hh = ui.height.coerceAtLeast(1)
        script?.let { return run(ui, it[step]) }
        val n = r.nextInt(100)
        val a = when {
            n < 44 -> "t:${r.nextInt(w)}:${r.nextInt(hh)}:${if (r.nextInt(5) == 0) 2 + r.nextInt(9) else 1}"
            n < 52 -> "s:${r.nextInt(w)}:${r.nextInt(hh)}:${r.nextInt(hh)}"
            n < 60 -> "b"
            n < 70 -> if (driving) "d0" else "d1"
            n < 74 -> "o:${r.nextInt(3, 9)}"                       // stopped → 5 km/h → stopped → 20 km/h… in a burst
            n < 77 -> if (r.nextBoolean()) "u1" else "u0"
            n < 81 -> "k:${listOf(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE, KeyEvent.KEYCODE_BACK)[r.nextInt(5)]}"
            n < 86 -> "x:${r.nextInt(w)}:${r.nextInt(hh)}:${r.nextInt(4)}" // two things at once: tap + Back / driving / replug / tap
            n < 88 -> "r"
            n < 90 -> "m"
            else -> "B:${1 + r.nextInt(6)}"
        }
        return run(ui, a)
    }

    /** One action from its token (the same tokens are logged, so a failure can be replayed exactly). */
    private fun run(ui: CarUi, a: String): String {
        val f = a.split(':')
        when (f[0]) {
            "t" -> repeat(f[3].toInt()) { tap(ui, f[1].toFloat(), f[2].toFloat()) }
            "s" -> swipe(ui, f[1].toFloat(), f[2].toFloat(), f[3].toFloat())
            "b" -> ui.back()
            "d1", "d0" -> { driving = f[0] == "d1"; ui.setDriving(driving) }
            "o" -> repeat(f[1].toInt()) { driving = !driving; ui.setDriving(driving) }
            "u1", "u0" -> ui.setSpeedUnknown(f[0] == "u1")
            "k" -> ui.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, f[1].toInt()))
            "x" -> { tap(ui, f[1].toFloat(), f[2].toFloat()); when (f[3]) {
                "0" -> ui.back(); "1" -> { driving = !driving; ui.setDriving(driving) }; "2" -> { replug(); driving = false }; else -> tap(ui, f[1].toFloat(), f[2].toFloat()) } }
            "r" -> { replug(); driving = false }
            "m" -> trim(android.content.ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL)
            "B" -> repeat(f[1].toInt()) { ui.back() }
        }
        return a
    }

    private fun tap(v: View, x: Float, y: Float) {
        val t = SystemClock.uptimeMillis()
        v.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y, 0))
        v.dispatchTouchEvent(MotionEvent.obtain(t, t + 40, MotionEvent.ACTION_UP, x, y, 0))
    }

    private fun swipe(v: View, x: Float, y0: Float, y1: Float) {
        val t = SystemClock.uptimeMillis()
        v.dispatchTouchEvent(MotionEvent.obtain(t, t, MotionEvent.ACTION_DOWN, x, y0, 0))
        for (i in 1..6) v.dispatchTouchEvent(MotionEvent.obtain(t, t + i * 16L, MotionEvent.ACTION_MOVE, x, y0 + (y1 - y0) * i / 6f, 0))
        v.dispatchTouchEvent(MotionEvent.obtain(t, t + 120, MotionEvent.ACTION_UP, x, y1, 0))
    }

    private fun check() {
        val ui = makeUi() ?: return
        ui.stressProblem()?.let { fail("DRIVING RULE: $it") }
        badText(ui)?.let { fail("text on screen: \"$it\"") }
        if (step % 100 == 0) Log.i(TAG, "AT seed=$seed step=$step last: ${log.takeLast(8).joinToString(" ")}")
        if (step % 500 == 0) {
            // Home reachable: Back a few times while parked, then Home.
            val was = driving
            if (was) ui.setDriving(false)
            ui.showHome()
            if (!ui.homeShown()) fail("Home not reachable")
            if (was) ui.setDriving(true)
            // Car screens closed by an unplug that memory still holds after a full clean-up: a leak.
            Runtime.getRuntime().gc(); System.runFinalization(); Runtime.getRuntime().gc()
            val held = gone.count { it.get() != null }
            val pss = Debug.getPss()
            val heapKB = (Runtime.getRuntime().totalMemory() - Runtime.getRuntime().freeMemory()) / 1024
            Log.i(TAG, "PROGRESS seed=$seed step=$step fails=$fails pssKB=$pss javaHeapKB=$heapKB nativeKB=${Debug.getNativeHeapAllocatedSize() / 1024} closedCarScreensStillInMemory=$held of ${gone.size} threads=${Thread.activeCount()} (start $startPss)")
        }
    }

    private fun badText(v: View): String? {
        if (v.visibility != View.VISIBLE) return null
        if (v is TextView) { val t = v.text?.toString().orEmpty(); if (BAD.containsMatchIn(t)) return t.take(60) }
        if (v is ViewGroup) for (i in 0 until v.childCount) badText(v.getChildAt(i))?.let { return it }
        return null
    }

    private fun fail(what: String) {
        fails++
        if (fails <= 40) Log.e(TAG, "FAIL seed=$seed step=$step $what | replay: ${log.joinToString(" ")}")
    }

    private fun finish() {
        // Closed car screens may wait for their last delayed tasks (up to a minute) before they can go: check after
        // that, so only screens that are really kept count. More than a few kept is a leak.
        Log.i(TAG, "WAIT seed=$seed 65 s for closed car screens to be released")
        h.postDelayed({
            Runtime.getRuntime().gc(); System.runFinalization(); Runtime.getRuntime().gc()
            val held = gone.count { it.get() != null }
            Log.i(TAG, "MEMORYCHECK seed=$seed closedCarScreensStillInMemory=$held of ${gone.size}")
            if (held > 3) fail("MEMORY: $held of ${gone.size} closed car screens still in memory a minute after closing")
            end()
        }, 65_000)
    }

    private fun end() {
        Log.i(TAG, "DONE seed=$seed steps=$step fails=$fails pssKB=${Debug.getPss()} (start $startPss)")
        done()
    }

    companion object {
        /** Car screens closed by an unplug (weak: a full clean-up should free them). */
        val gone = ArrayList<java.lang.ref.WeakReference<CarUi>>()
        private const val TAG = "LaybyStress"
        private val BAD = Regex("\\b(null|undefined|NaN)\\b")
    }
}
