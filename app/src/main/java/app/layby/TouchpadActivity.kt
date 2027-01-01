package app.layby

import android.annotation.SuppressLint
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import kotlin.math.abs
import kotlin.math.hypot

/**
 * Phone: a touchpad for the car screen (issue #42). Dragging one finger moves a pointer drawn on the car screen,
 * a tap taps where the pointer is, two fingers scroll the page under it and a two-finger tap goes back.
 * Handy on cars with a knob, where a page's buttons are hard to reach. Parked only: while driving the pad does
 * nothing and says so (CarController ignores it too).
 */
class TouchpadActivity : AppCompatActivity() {
    private lateinit var ui: PhoneUi
    private lateinit var status: TextView
    private lateinit var pad: View
    private val h = Handler(Looper.getMainLooper())
    private val refresh = object : Runnable { override fun run() { showState(); h.postDelayed(this, 700) } }

    @SuppressLint("ClickableViewAccessibility")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = tr("Touchpad")
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        ui = PhoneUi(this)
        window.decorView.setBackgroundColor(PhoneUi.BG)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(ui.dp(16), ui.dp(8), ui.dp(16), ui.dp(16)) }
        status = ui.text("", 14f, PhoneUi.MUTED, bold = true).apply { gravity = Gravity.CENTER }
        col.addView(status, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT))
        pad = ui.text(tr("Drag to move the pointer. Tap to click, two fingers to scroll, a two-finger tap goes back."), 14f, PhoneUi.MUTED).apply {
            gravity = Gravity.CENTER
            setPadding(ui.dp(24), ui.dp(24), ui.dp(24), ui.dp(24))
            background = ui.rounded(PhoneUi.CARD, 20, PhoneUi.LINE)
            contentDescription = tr("Touchpad")
            setOnTouchListener { v, e -> onPad(v, e); true }
        }
        col.addView(pad, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f).apply { topMargin = ui.dp(10) })
        val row = LinearLayout(this)
        fun btn(label: String, act: () -> Unit) = ui.bigButton(label, PhoneUi.BLUE, filled = false) {
            Haptics.tap(this)
            if (CarController.ui == null) showState() else if (!CarController.isDriving) act()
        }
        row.addView(btn(tr("Back")) { CarController.ui?.back() }, LinearLayout.LayoutParams(0, ui.dp(56), 1f).apply { rightMargin = ui.dp(8) })
        row.addView(btn(tr("Click")) { CarController.pointerTap() }, LinearLayout.LayoutParams(0, ui.dp(56), 1f).apply { rightMargin = ui.dp(8) })
        row.addView(btn(tr("Home")) { CarController.ui?.showHome() }, LinearLayout.LayoutParams(0, ui.dp(56), 1f))
        col.addView(row, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = ui.dp(12) })
        setContentView(col)
    }

    override fun onResume() { super.onResume(); h.post(refresh) }
    override fun onPause() { super.onPause(); h.removeCallbacks(refresh) }
    override fun onSupportNavigateUp(): Boolean { finish(); return true }

    private fun showState() {
        val (t, c) = when {
            CarController.ui == null -> tr("Car not connected") to PhoneUi.MUTED
            CarController.isDriving -> tr("The touchpad works when you're parked.") to PhoneUi.AMBER
            else -> tr("Car connected · parked") to PhoneUi.GREEN
        }
        if (status.text != t) { status.text = t; status.setTextColor(c) }
        pad.alpha = if (CarController.ui != null && !CarController.isDriving) 1f else 0.5f
    }

    // ---------- the pad ----------
    private var lastX = 0f
    private var lastY = 0f
    private var downAt = 0L
    private var travel = 0f
    private var maxFingers = 1

    private fun onPad(v: View, e: MotionEvent) {
        val n = e.pointerCount
        var cx = 0f; var cy = 0f
        for (i in 0 until n) { cx += e.getX(i); cy += e.getY(i) }
        cx /= n; cy /= n
        when (e.actionMasked) {
            MotionEvent.ACTION_DOWN -> { downAt = SystemClock.uptimeMillis(); travel = 0f; maxFingers = 1; lastX = cx; lastY = cy }
            // A finger more or less: the centre jumps, so start measuring from the new one.
            MotionEvent.ACTION_POINTER_DOWN, MotionEvent.ACTION_POINTER_UP -> {
                if (e.actionMasked == MotionEvent.ACTION_POINTER_DOWN) maxFingers = maxOf(maxFingers, n)
                val left = if (e.actionMasked == MotionEvent.ACTION_POINTER_UP) e.actionIndex else -1
                var sx = 0f; var sy = 0f; var k = 0
                for (i in 0 until n) if (i != left) { sx += e.getX(i); sy += e.getY(i); k++ }
                if (k > 0) { lastX = sx / k; lastY = sy / k }
            }
            MotionEvent.ACTION_MOVE -> {
                val dx = cx - lastX; val dy = cy - lastY
                lastX = cx; lastY = cy
                travel += hypot(dx, dy)
                if (abs(dx) + abs(dy) < 0.5f) return
                if (n >= 2) CarController.pointerScroll(dx, dy, v.width)
                else CarController.pointerMove(dx, dy, v.width)
            }
            MotionEvent.ACTION_UP -> {
                val quick = SystemClock.uptimeMillis() - downAt < 300 && travel < ui.dp(12)
                if (!quick || CarController.ui == null || CarController.isDriving) return
                Haptics.tap(this)
                if (maxFingers >= 2) CarController.ui?.back() else CarController.pointerTap()
            }
        }
    }
}
