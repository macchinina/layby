package app.layby.desk

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import app.layby.Mirror
import app.layby.tr

/**
 * Layby Desk on the phone (proof of concept): start, see the address and code to type in the car's browser,
 * turn on taps, stop. The page itself is in assets/desk/index.html.
 */
class DeskActivity : Activity() {
    private lateinit var status: TextView
    private lateinit var address: TextView
    private lateinit var startBtn: Button
    private lateinit var tapsBtn: Button
    private val onMirror: (Boolean) -> Unit = { on -> if (on && wantStart) { wantStart = false; Desk.start(this) }; runOnUiThread { render() } }
    private val onDesk: () -> Unit = { runOnUiThread { render() } }
    private var wantStart = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val d = resources.displayMetrics.density
        fun dp(v: Int) = (v * d).toInt()
        fun text(size: Float, bold: Boolean = false, color: Int = 0xFFF4F1EA.toInt()) = TextView(this).apply {
            textSize = size; setTextColor(color); if (bold) setTypeface(typeface, Typeface.BOLD); setPadding(0, dp(6), 0, dp(6))
        }
        fun button(label: String, color: Int, onClick: () -> Unit) = Button(this).apply {
            text = label; isAllCaps = false; textSize = 17f; setTextColor(0xFF14162B.toInt()); minHeight = dp(60)
            background = GradientDrawable().apply { setColor(color); cornerRadius = dp(16).toFloat() }
            setOnClickListener { onClick() }
        }
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(28), dp(20), dp(28)) }
        col.addView(text(28f, true).apply { text = tr("Layby Desk (test)") })
        col.addView(text(16f, color = 0xFFB7C0D4.toInt()).apply {
            text = tr("Your phone's screen in the car's browser, as a desktop with your apps. Connect the car to the phone's hotspot (or both to the same Wi-Fi), start here, then open the address below in the car's browser and type the code.")
        })
        status = text(18f, true); col.addView(status)
        address = text(24f, true, 0xFFFFD166.toInt()).apply { setTextIsSelectable(true) }; col.addView(address)
        startBtn = button("", 0xFF4AC07A.toInt()) { toggle() }
        col.addView(startBtn, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        tapsBtn = button(tr("Turn on taps from the car"), 0xFF8C7BFF.toInt()) { startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)) }
        col.addView(tapsBtn, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(12) })
        col.addView(text(14f, color = 0xFFB7C0D4.toInt()).apply {
            text = tr("Only while parked: nothing is shown while the phone's GPS says the car is moving. Apps that protect their screen (films, banking) show black. Nothing goes through the internet: the car talks straight to the phone, and only with the code.")
        }, LinearLayout.LayoutParams(-1, -2).apply { topMargin = dp(16) })
        setContentView(ScrollView(this).apply { setBackgroundColor(0xFF10131F.toInt()); addView(col) })
        window.statusBarColor = Color.parseColor("#10131F")
        Mirror.listeners += onMirror; Desk.listeners += onDesk
    }

    // Listened to for the whole life of the screen: the answer to "share the screen?" arrives while it is behind.
    override fun onStart() { super.onStart(); render() }
    override fun onResume() { super.onResume(); render() }
    override fun onDestroy() { Mirror.listeners -= onMirror; Desk.listeners -= onDesk; super.onDestroy() }

    private fun toggle() {
        if (Desk.running) { Desk.stop(); return }
        if (Mirror.isRunning) { if (!Desk.start(this)) status.text = tr("Couldn't start: another app may be using port %1\$s", Desk.PORT.toString()); return }
        wantStart = true
        Mirror.start(this) // Android asks to share the screen; Desk starts when it is allowed
    }

    private fun render() {
        val on = Desk.running
        startBtn.text = if (on) tr("Stop") else tr("Start")
        status.text = when {
            !on -> tr("Off")
            Desk.clientCount > 0 -> tr("Connected: %1\$s", Desk.clientCount.toString())
            else -> tr("Waiting for the car's browser")
        }
        address.text = if (on) (Desk.addresses().joinToString("\n") { "http://$it:${Desk.PORT}" } + "\n" + tr("Code: %1\$s", Desk.pin)) else ""
        tapsBtn.text = if (DeskInput.enabled) tr("Taps from the car: on") else tr("Turn on taps from the car")
        address.gravity = Gravity.START
    }
}
