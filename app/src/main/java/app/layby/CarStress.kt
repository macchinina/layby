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
        if (step >= steps) { finish(); return }
        val ui = makeUi() ?: run { h.postDelayed(::next, 300); return }
        val what = try { act(ui) } catch (e: Throwable) { fail("action threw ${e.javaClass.simpleName}: ${e.message}"); "crash" }
        log += what; if (log.size > 12) log.removeAt(0)
        step++
        h.postDelayed({ check(); h.postDelayed(::next, 15) }, 70)
    }

    private fun act(ui: CarUi): String {
        val w = ui.width.coerceAtLeast(1); val hh = ui.height.coerceAtLeast(1)
        val n = r.nextInt(100)
        return when {
            n < 52 -> { val x = r.nextInt(w).toFloat(); val y = r.nextInt(hh).toFloat(); val k = if (r.nextInt(6) == 0) 2 + r.nextInt(3) else 1
                repeat(k) { tap(ui, x, y) }; "tap${if (k > 1) "x$k" else ""} ${x.toInt()},${y.toInt()}" }
            n < 62 -> { val x = r.nextInt(w).toFloat(); val y0 = r.nextInt(hh).toFloat(); val y1 = r.nextInt(hh).toFloat(); swipe(ui, x, y0, y1); "swipe $x ${y0.toInt()}→${y1.toInt()}" }
            n < 72 -> { ui.back(); "back" }
            n < 85 -> { driving = !driving; ui.setDriving(driving); "driving=$driving" }
            n < 89 -> { val u = r.nextBoolean(); ui.setSpeedUnknown(u); "speedUnknown=$u" }
            n < 93 -> { ui.dispatchKeyEvent(KeyEvent(KeyEvent.ACTION_DOWN, listOf(KeyEvent.KEYCODE_DPAD_RIGHT, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE)[r.nextInt(4)])); "key" }
            n < 95 -> { replug(); driving = false; "replug" }
            else -> { repeat(1 + r.nextInt(6)) { ui.back() }; "back×n" }
        }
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
        if (step % 500 == 0) {
            // Home reachable: Back a few times while parked, then Home.
            val was = driving
            if (was) ui.setDriving(false)
            ui.showHome()
            if (!ui.homeShown()) fail("Home not reachable")
            if (was) ui.setDriving(true)
            val pss = Debug.getPss()
            Log.i(TAG, "PROGRESS seed=$seed step=$step fails=$fails pssKB=$pss (start $startPss)")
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
        if (fails <= 40) Log.e(TAG, "FAIL seed=$seed step=$step $what | last: ${log.joinToString(" ; ")}")
    }

    private fun finish() {
        Log.i(TAG, "DONE seed=$seed steps=$step fails=$fails pssKB=${Debug.getPss()} (start $startPss)")
        done()
    }

    private companion object {
        const val TAG = "LaybyStress"
        val BAD = Regex("\\b(null|undefined|NaN)\\b")
    }
}
