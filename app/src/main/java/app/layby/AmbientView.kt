package app.layby

import android.content.Context
import android.graphics.BlendMode
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import android.os.Build
import android.os.SystemClock
import android.view.View
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/**
 * Calm moving background for the car's home screen: a deep blue–violet gradient, three soft ribbons of light
 * that drift slowly, and small specks of light floating upwards. Our own design, in the spirit of a console's
 * home screen. Drawn at about 30 frames a second and only while [active] says it's on screen.
 */
class AmbientView(ctx: Context, private val active: () -> Boolean) : View(ctx) {

    private val bg = Paint()
    private val ribbon = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL }
    private val dot = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val start = SystemClock.uptimeMillis()
    private var lastFrame = 0L

    private class Speck(var x: Float, var y: Float, val r: Float, val speed: Float, val phase: Float)
    private val specks = ArrayList<Speck>()

    /** Ribbon colours (with transparency), speed and height on the screen. */
    private val ribbons = listOf(
        Triple(0x553A7BFF, 0.050f, 0.62f),
        Triple(0x44A15CFF, -0.035f, 0.70f),
        Triple(0x3333D6FF, 0.025f, 0.78f),
    )

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        bg.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(),
            intArrayOf(0xFF0B0F2A.toInt(), 0xFF141236.toInt(), 0xFF0A1A33.toInt()), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
        glow.shader = RadialGradient(w * 0.75f, h * 0.15f, w * 0.6f, 0x332F5BFF, Color.TRANSPARENT, Shader.TileMode.CLAMP)
        specks.clear()
        val rnd = Random(7)
        repeat(28) {
            specks += Speck(rnd.nextFloat() * w, rnd.nextFloat() * h, 1.2f + rnd.nextFloat() * 2.6f,
                6f + rnd.nextFloat() * 14f, rnd.nextFloat() * 6.28f)
        }
    }

    override fun onDraw(c: Canvas) {
        val w = width.toFloat(); val h = height.toFloat()
        if (w == 0f) return
        val t = (SystemClock.uptimeMillis() - start) / 1000f
        c.drawRect(0f, 0f, w, h, bg)
        c.drawRect(0f, 0f, w, h, glow)

        // Ribbons of light: two sine waves mixed, filled down to the bottom with a soft fade.
        ribbons.forEachIndexed { i, (color, speed, base) ->
            path.reset()
            val y0 = h * base
            val amp = h * (0.06f + 0.02f * i)
            path.moveTo(0f, h)
            var x = 0f
            while (x <= w + 8f) {
                val p = x / w * 2f * PI.toFloat()
                val y = y0 + amp * sin(p * (1.1f + 0.3f * i) + t * speed * 6f + i) +
                    amp * 0.45f * sin(p * 2.3f - t * speed * 4f + i * 2f)
                path.lineTo(x, y)
                x += 8f
            }
            path.lineTo(w, h); path.close()
            ribbon.shader = LinearGradient(0f, y0 - amp, 0f, h, color, Color.TRANSPARENT, Shader.TileMode.CLAMP)
            if (Build.VERSION.SDK_INT >= 29) ribbon.blendMode = BlendMode.SCREEN
            c.drawPath(path, ribbon)
        }

        // Specks floating up, gently swaying and twinkling.
        val dt = if (lastFrame == 0L) 0f else (SystemClock.uptimeMillis() - lastFrame) / 1000f
        specks.forEach { s ->
            s.y -= s.speed * dt
            if (s.y < -10f) { s.y = h + 10f; s.x = Random.nextFloat() * w }
            val sx = s.x + 10f * sin(t * 0.4f + s.phase)
            val a = (110 + 90 * sin(t * 0.8f + s.phase)).toInt().coerceIn(20, 200)
            dot.color = Color.argb(a, 200, 215, 255)
            c.drawCircle(sx, s.y, s.r, dot)
        }
        lastFrame = SystemClock.uptimeMillis()
    }

    private val frame = object : Runnable {
        override fun run() {
            if (!isAttachedToWindow) return
            if (active()) invalidate() else lastFrame = 0L
            postDelayed(this, if (active()) 33L else 500L) // ~30 fps on screen, a quick check every ½ s when hidden
        }
    }

    override fun onAttachedToWindow() { super.onAttachedToWindow(); removeCallbacks(frame); post(frame) }
    override fun onDetachedFromWindow() { removeCallbacks(frame); super.onDetachedFromWindow() }

    companion object {
        private const val KEY = "ambient_bg"
        fun isOn(c: Context) = Prefs.sp(c).getBoolean(KEY, true)
        fun setOn(c: Context, on: Boolean) = Prefs.sp(c).edit().putBoolean(KEY, on).apply()
    }
}
