package app.layby

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import java.util.Calendar
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A look for the cockpit screen. All original designs: no real car makers, logos or cartoon characters.
 * [analog] themes use classic needle gauges; [glow] adds the neon blur.
 */
class CockpitTheme(
    val id: String, val name: String, val title: String,
    val accent: Int, val accent2: Int, val warn: Int, val ok: Int, val ink: Int, val muted: Int,
    val face: Int, val bezel: Int, val needle: Int,
    val glow: Boolean, val analog: Boolean, val font: Typeface, val outline: Float = 0f,
)

object CockpitThemes {
    val ALL = listOf(
        CockpitTheme("ship", "SPACESHIP", "◢ LAYBY FLIGHT DECK ◣",
            0xFF2EF2FF.toInt(), 0xFFFF2E9A.toInt(), 0xFFFFB020.toInt(), 0xFF39FF7A.toInt(), Color.WHITE, 0xFF7FA8B8.toInt(),
            0xFF0A0D14.toInt(), 0xFF2EF2FF.toInt(), 0xFFFF2E9A.toInt(), glow = true, analog = false, font = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)),
        CockpitTheme("stone", "STONE AGE", "LAYBY · STONE AGE MOTORS",
            0xFFF4E3C1.toInt(), 0xFFE07A2E.toInt(), 0xFFE0A52E.toInt(), 0xFF8DBF5A.toInt(), 0xFFFFF3DC.toInt(), 0xFFD9C3A0.toInt(),
            0xFF8C8478.toInt(), 0xFF5E564B.toInt(), 0xFFFFF8E8.toInt(), glow = false, analog = true, font = Typeface.create(Typeface.SERIF, Typeface.BOLD), outline = 3f),
        CockpitTheme("gt", "ITALIAN GT", "LAYBY · GRAN TURISMO",
            0xFFD7263D.toInt(), 0xFFD7263D.toInt(), 0xFFF2A541.toInt(), 0xFF6BBF59.toInt(), 0xFF1A1A1A.toInt(), 0xFFE9DCC4.toInt(),
            0xFFF3EBDD.toInt(), 0xFFD9D9D9.toInt(), 0xFFD7263D.toInt(), glow = false, analog = true, font = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD_ITALIC)),
        CockpitTheme("classic", "CLASSIC SPORT", "LAYBY · CLASSIC SPORT",
            0xFFE8F0E8.toInt(), 0xFFFF7A1A.toInt(), 0xFFFFC23D.toInt(), 0xFF7CFC9A.toInt(), 0xFFE8F0E8.toInt(), 0xFF9AA59A.toInt(),
            0xFF0E0F10.toInt(), 0xFFC8C8C8.toInt(), 0xFFFF7A1A.toInt(), glow = false, analog = true, font = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)),
        CockpitTheme("toon", "TOON", "LAYBY · TOON TOWN",
            0xFF1E88E5.toInt(), 0xFFFF4081.toInt(), 0xFFFFB300.toInt(), 0xFF43A047.toInt(), 0xFF1B1B1B.toInt(), 0xFF3B3B3B.toInt(),
            0xFFFFF59D.toInt(), 0xFF1B1B1B.toInt(), 0xFFFF4081.toInt(), glow = false, analog = true, font = Typeface.create("sans-serif-black", Typeface.NORMAL), outline = 5f),
    )
    fun byId(id: String?) = ALL.firstOrNull { it.id == id } ?: ALL[0]
    fun current(c: Context) = byId(Prefs.sp(c).getString("cockpit_theme", "ship"))
    fun next(c: Context): CockpitTheme {
        val i = ALL.indexOf(current(c)); val n = ALL[(i + 1) % ALL.size]
        Prefs.sp(c).edit().putString("cockpit_theme", n.id).apply(); return n
    }
}

/**
 * Spaceship mode: a just-for-fun cockpit made of the phone's own sensors and the car's speed, in several looks.
 * Speed (from the car, or the phone's GPS when the car doesn't share it), G-force, artificial horizon, compass,
 * altitude, an analog clock, and the weather, humidity, air pressure and air quality outside. All metric.
 * Tap the theme name (top right) to change the look. Tap the screen three times for a surprise (Spaceship look).
 */
class SpaceshipView(ctx: Context) : View(ctx), SensorEventListener {

    // ---------- live values ----------
    private var gX = 0f; private var gY = 0f; private var gZ = 1f        // acceleration in g (phone axes)
    private var gPeak = 0f
    private val trail = ArrayDeque<Pair<Float, Float>>()
    private var pitch = 0f; private var roll = 0f; private var heading = 0f // degrees
    private var rotRate = 0f                                               // °/s, all axes
    private var pressure = Float.NaN; private var altitude = Float.NaN
    private var lux = Float.NaN; private var magField = Float.NaN
    private var battery = -1
    private var tripMeters = 0.0
    private var lastSpeedAt = 0L
    private val departed = System.currentTimeMillis()

    private val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private var listening = false

    // ---------- drive view ----------
    /**
     * While the car moves: a calm instrument panel. No start-up sweep, blinking, sweeping lights or surprise,
     * fewer redraws, and the useful numbers (speed, heading, odometer, fuel/battery, range, trip, drive time).
     */
    private var driving = false
    fun setDriving(on: Boolean) { if (on != driving) { driving = on; if (on) eggAt = 0L; invalidate() } }

    // ---------- animation ----------
    private var bootAt = 0L
    private var shownSpeed = 0f
    private var eggAt = 0L
    private val taps = ArrayDeque<Long>()

    // ---------- theme & paints ----------
    private var th = CockpitThemes.current(ctx)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = th.font; color = Color.WHITE }
    private var themeChip = RectF()
    private var themeToastAt = 0L

    private val CYAN get() = th.accent
    private val MAGENTA get() = th.accent2
    private val AMBER get() = th.warn
    private val GREEN get() = th.ok
    private val RED = 0xFFFF3B3B.toInt()
    private val DIM get() = (th.accent and 0x00FFFFFF) or 0x33000000

    init {
        setBackgroundColor(0xFF04060C.toInt())
        setLayerType(LAYER_TYPE_SOFTWARE, null) // the glow (blur) needs software drawing
    }

    private fun applyTheme(t: CockpitTheme) { th = t; text.typeface = t.font; invalidate() }

    // ---------- lifecycle ----------

    /** Call when the screen is shown / hidden. */
    fun setActive(on: Boolean) {
        if (on && !listening) {
            listening = true
            bootAt = SystemClock.uptimeMillis()
            gPeak = 0f; trail.clear()
            applyTheme(CockpitThemes.current(context))
            listOf(Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_GYROSCOPE, Sensor.TYPE_ROTATION_VECTOR,
                Sensor.TYPE_PRESSURE, Sensor.TYPE_LIGHT, Sensor.TYPE_MAGNETIC_FIELD).forEach { t ->
                sm.getDefaultSensor(t)?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
            }
            battery = readBattery()
            // GPS speed (for cars that don't share theirs) and the weather: ask for location once if needed.
            if (CockpitData.hasLocation(context)) CockpitData.start(context)
            else CarController.requestLocation?.invoke { if (listening) CockpitData.start(context) }
                ?: (context as? android.app.Activity)?.requestPermissions(arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION), 41)
            postInvalidateOnAnimation()
        } else if (!on && listening) {
            listening = false
            sm.unregisterListener(this)
            CockpitData.stop()
        }
    }

    override fun onDetachedFromWindow() { setActive(false); super.onDetachedFromWindow() }

    private fun readBattery(): Int = try {
        val i = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val l = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val s = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        if (l >= 0) l * 100 / s else -1
    } catch (e: Exception) { -1 }

    override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) {}

    override fun onSensorChanged(e: SensorEvent) {
        when (e.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                val k = 0.15f // smoothing
                gX += (e.values[0] / 9.81f - gX) * k; gY += (e.values[1] / 9.81f - gY) * k; gZ += (e.values[2] / 9.81f - gZ) * k
                val total = sqrt(gX * gX + gY * gY + gZ * gZ)
                if (SystemClock.uptimeMillis() - bootAt > 2500) gPeak = max(gPeak, total)
                // Horizontal "friction circle": gravity removed as far as the phone's tilt allows.
                trail.addLast(lateralX() to lateralY()); while (trail.size > 40) trail.removeFirst()
            }
            Sensor.TYPE_GYROSCOPE -> {
                val r = sqrt(e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2]) * 180f / PI.toFloat()
                rotRate += (r - rotRate) * 0.2f
            }
            Sensor.TYPE_ROTATION_VECTOR -> {
                val m = FloatArray(9); val o = FloatArray(3)
                SensorManager.getRotationMatrixFromVector(m, e.values)
                SensorManager.getOrientation(m, o)
                heading = ((Math.toDegrees(o[0].toDouble()).toFloat() + 360f) % 360f)
                pitch = Math.toDegrees(o[1].toDouble()).toFloat()
                roll = Math.toDegrees(o[2].toDouble()).toFloat()
            }
            Sensor.TYPE_PRESSURE -> {
                pressure = e.values[0]
                altitude = SensorManager.getAltitude(SensorManager.PRESSURE_STANDARD_ATMOSPHERE, pressure)
            }
            Sensor.TYPE_LIGHT -> lux = e.values[0]
            Sensor.TYPE_MAGNETIC_FIELD -> magField = sqrt(e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2])
        }
    }


    private fun lateralX() = gX
    private fun lateralY() = gZ - 1f * cos(Math.toRadians(pitch.toDouble())).toFloat()

    /** Where the speed comes from right now. */
    private enum class Src { CAR, GPS, NONE }
    private var src = Src.NONE

    /** Speed in m/s: the car's if it shares it, else the phone's GPS. Also adds up the trip. */
    private fun speedMs(): Float {
        val car = CarController.lastSpeed
        val gps = CockpitData.freshGpsSpeed()
        val s = when { car != null -> { src = Src.CAR; car }; gps != null -> { src = Src.GPS; gps }; else -> { src = Src.NONE; return 0f } }
        val now = SystemClock.uptimeMillis()
        if (lastSpeedAt != 0L && now - lastSpeedAt < 5000) tripMeters += s * (now - lastSpeedAt) / 1000.0
        lastSpeedAt = now
        return s
    }

    // ---------- touch: theme chip and the easter egg ----------

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (ev.action == MotionEvent.ACTION_UP && !driving) {
            if (themeChip.contains(ev.x, ev.y)) { applyTheme(CockpitThemes.next(context)); themeToastAt = SystemClock.uptimeMillis(); bootAt = themeToastAt; return true }
            val now = SystemClock.uptimeMillis()
            taps.addLast(now); while (taps.isNotEmpty() && now - taps.first() > 1200) taps.removeFirst()
            if (taps.size >= 3 && th.id == "ship") { taps.clear(); eggAt = now }
        }
        return true
    }

    // ---------- drawing ----------

    override fun onDraw(c: Canvas) {
        super.onDraw(c)
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0 || h <= 0) return
        val now = SystemClock.uptimeMillis()
        val boot = if (driving) 1f else ((now - bootAt) / 1800f).coerceIn(0f, 1f) // 0..1 start-up
        val sweep = if (boot < 1f) sin(boot * PI).toFloat() else 0f    // gauges swing up and back
        val egg = if (!driving && eggAt != 0L && now - eggAt < 4500) (now - eggAt) / 4500f else -1f

        drawBackground(c, w, h, now)

        val ms = speedMs()
        val unitMax = 260f
        var target = ms * 3.6f
        if (egg >= 0f) target = 141.6f * min(1f, egg * 2.2f)
        shownSpeed += (max(target, sweep * unitMax) - shownSpeed) * 0.18f

        // Bands: header 0–10 %, gauges to ~60 %, readouts · clock · weather 63–92 %, now playing at the bottom.
        val top = h * 0.10f
        val dialR = min(w * 0.13f, h * 0.20f)
        val cy = top + h * 0.04f + dialR
        if (th.analog) drawAnalogSpeed(c, w * 0.18f, cy, dialR, shownSpeed, unitMax) else drawSpeed(c, w * 0.18f, cy, dialR, shownSpeed, unitMax, egg)
        drawHorizon(c, w * 0.5f, cy, dialR * 0.92f, sweep)
        drawGForce(c, w * 0.82f, cy, dialR * 0.92f, sweep)
        drawStatus(c, w, top, now, boot)
        val rowsTop = h * 0.63f
        drawReadouts(c, w, rowsTop, h, boot)
        drawClock(c, w * 0.5f, rowsTop + (h * 0.92f - rowsTop) / 2f, (h * 0.92f - rowsTop) * 0.46f, boot)
        drawWeather(c, w, rowsTop, h, boot)
        val np = nowPlaying(now)
        if (np != null) drawNowPlaying(c, w, h, np)
        else if (driving) label(c, "DRIVE VIEW · eyes on the road", w / 2f, h * 0.97f, h * 0.03f, th.muted)
        else if (th.id == "ship") drawScanner(c, w, h, now)
        if (egg >= 0f) drawEgg(c, w, h, egg)
        if (now - themeToastAt < 1500) label(c, th.name, w / 2f, h * 0.5f, h * 0.09f, CYAN, glowOn = true)

        // About 30 frames a second when parked; a calm 4 while driving.
        if (listening) postInvalidateDelayed(if (driving) 250 else 33)
    }

    private fun neon(color: Int, stroke: Float, blur: Float = stroke * 1.6f): Paint {
        glow.reset(); glow.isAntiAlias = true
        glow.style = Paint.Style.STROKE; glow.strokeWidth = stroke * 2.2f; glow.color = color
        glow.alpha = if (th.glow) 110 else 0; glow.strokeCap = Paint.Cap.ROUND
        if (th.glow) glow.maskFilter = BlurMaskFilter(max(1f, blur), BlurMaskFilter.Blur.NORMAL)
        return glow
    }

    private fun line(color: Int, stroke: Float): Paint {
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = stroke; p.color = color; p.strokeCap = Paint.Cap.ROUND
        return p
    }

    private fun fill(color: Int): Paint { p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL; p.color = color; return p }

    private fun label(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int, align: Paint.Align = Paint.Align.CENTER, glowOn: Boolean = false) {
        text.textSize = size; text.textAlign = align; text.color = color
        if (glowOn && th.glow) text.setShadowLayer(size * 0.5f, 0f, 0f, color) else text.clearShadowLayer()
        if (th.outline > 0f && glowOn) { // cartoon / stone: a dark outline behind big labels
            text.style = Paint.Style.STROKE; text.strokeWidth = th.outline; val col = text.color; text.color = 0xCC000000.toInt()
            c.drawText(s, x, y, text); text.style = Paint.Style.FILL; text.color = col
        }
        c.drawText(s, x, y, text)
    }

    /** A gauge's round face and rim in the theme's look. */
    private fun dialFace(c: Canvas, cx: Float, cy: Float, r: Float) {
        when (th.id) {
            "ship" -> {}
            "stone" -> {
                p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL
                p.shader = RadialGradient(cx - r * 0.3f, cy - r * 0.3f, r * 1.4f, 0xFFA59D90.toInt(), 0xFF5E564B.toInt(), Shader.TileMode.CLAMP)
                c.drawCircle(cx, cy, r * 1.06f, p); p.shader = null
                val rnd = java.util.Random((cx * 7 + cy).toLong()) // cracks and pits, always the same per gauge
                repeat(9) { val a = rnd.nextFloat() * 6.28f; val d = rnd.nextFloat() * r * 0.9f
                    c.drawCircle(cx + cos(a) * d, cy + sin(a) * d, r * (0.03f + rnd.nextFloat() * 0.05f), fill(0x33000000)) }
                val crack = Path().apply { moveTo(cx - r * 0.9f, cy + r * 0.2f); lineTo(cx - r * 0.55f, cy + r * 0.35f); lineTo(cx - r * 0.4f, cy + r * 0.62f) }
                c.drawPath(crack, line(0x55000000, 2.5f))
                c.drawCircle(cx, cy, r * 1.06f, line(0xFF3A332A.toInt(), r * 0.05f))
            }
            "gt" -> {
                c.drawCircle(cx, cy, r * 1.08f, fill(0xFF9E9E9E.toInt()))
                p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.07f
                p.shader = LinearGradient(cx, cy - r, cx, cy + r, 0xFFFFFFFF.toInt(), 0xFF7A7A7A.toInt(), Shader.TileMode.CLAMP)
                c.drawCircle(cx, cy, r * 1.04f, p); p.shader = null
                c.drawCircle(cx, cy, r, fill(th.face))
            }
            "classic" -> {
                p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.08f
                p.shader = LinearGradient(cx - r, cy - r, cx + r, cy + r, 0xFFEFEFEF.toInt(), 0xFF6E6E6E.toInt(), Shader.TileMode.CLAMP)
                c.drawCircle(cx, cy, r * 1.04f, p); p.shader = null
                c.drawCircle(cx, cy, r, fill(th.face))
            }
            "toon" -> {
                c.drawCircle(cx + r * 0.06f, cy + r * 0.08f, r * 1.06f, fill(0x55000000))
                c.drawCircle(cx, cy, r * 1.04f, fill(th.face))
                c.drawCircle(cx, cy, r * 1.04f, line(th.bezel, th.outline * 1.4f))
            }
        }
    }

    private val rocks = ArrayList<FloatArray>()
    private fun drawBackground(c: Canvas, w: Float, h: Float, now: Long) {
        when (th.id) {
            "ship" -> {
                c.drawColor(0xFF04060C.toInt())
                val step = h / 12f
                val l = line(0x1A2EF2FF, 1f)
                var x = if (driving) 0f else (now / 40 % step.toLong()).toFloat()
                while (x < w) { c.drawLine(x, 0f, x, h, l); x += step }
                var y = 0f
                while (y < h) { c.drawLine(0f, y, w, y, l); y += step }
            }
            "stone" -> {
                p.reset(); p.shader = LinearGradient(0f, 0f, 0f, h, 0xFF7A5230.toInt(), 0xFF3E2716.toInt(), Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, w, h, p); p.shader = null
                if (rocks.isEmpty()) { val r = java.util.Random(3); repeat(40) { rocks.add(floatArrayOf(r.nextFloat(), r.nextFloat(), 0.01f + r.nextFloat() * 0.03f)) } }
                rocks.forEach { (x, y, s) -> c.drawCircle(x * w, y * h * 0.55f, s * h, fill(0x22000000)) }
                // a dashboard of wooden logs under the readouts
                val y0 = h * 0.6f; val logH = (h - y0) / 3f
                for (i in 0 until 3) {
                    val y = y0 + i * logH
                    p.reset(); p.shader = LinearGradient(0f, y, 0f, y + logH, 0xFF9C6A3C.toInt(), 0xFF5C3A1E.toInt(), Shader.TileMode.CLAMP)
                    c.drawRoundRect(RectF(0f, y + 2, w, y + logH - 2), logH / 2, logH / 2, p); p.shader = null
                    for (k in 0 until 6) c.drawLine(w * (0.1f + k * 0.16f), y + logH * 0.3f, w * (0.18f + k * 0.16f), y + logH * 0.36f, line(0x33000000, 2f))
                    c.drawCircle(w * 0.015f, y + logH / 2, logH * 0.38f, fill(0xFFC89A62.toInt()))
                    c.drawCircle(w * 0.015f, y + logH / 2, logH * 0.22f, line(0x55000000, 2f))
                }
            }
            "gt" -> {
                p.reset(); p.shader = LinearGradient(0f, 0f, 0f, h, 0xFF5A0F16.toInt(), 0xFF22070A.toInt(), Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, w, h, p); p.shader = null
                // stitched leather panels
                val stitch = line(0x88E9DCC4.toInt(), 2f).apply { pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f) }
                c.drawRoundRect(RectF(w * 0.01f, h * 0.02f, w * 0.99f, h * 0.6f), 30f, 30f, stitch)
                c.drawRoundRect(RectF(w * 0.01f, h * 0.62f, w * 0.99f, h * 0.935f), 30f, 30f, stitch)
                p.pathEffect = null
            }
            "classic" -> {
                c.drawColor(0xFF111213.toInt())
                // a walnut strip behind the lower band
                p.reset(); p.shader = LinearGradient(0f, h * 0.6f, 0f, h * 0.94f, 0xFF6B3E22.toInt(), 0xFF3C2112.toInt(), Shader.TileMode.CLAMP)
                c.drawRect(0f, h * 0.6f, w, h * 0.94f, p); p.shader = null
                val r = java.util.Random(11)
                repeat(14) { val y = h * (0.61f + r.nextFloat() * 0.32f); c.drawLine(0f, y, w, y + r.nextFloat() * 6f - 3f, line(0x22000000, 2f + r.nextFloat() * 3f)) }
            }
            "toon" -> {
                p.reset(); p.shader = LinearGradient(0f, 0f, 0f, h, 0xFF81D4FA.toInt(), 0xFFE1F5FE.toInt(), Shader.TileMode.CLAMP)
                c.drawRect(0f, 0f, w, h, p); p.shader = null
                val drift = if (driving) 0f else (now / 30 % w.toLong()).toFloat()
                for ((fx, fy) in listOf(0.1f to 0.08f, 0.45f to 0.05f, 0.8f to 0.1f)) {
                    val x = (fx * w + drift) % (w + h * 0.2f) - h * 0.1f; val y = fy * h
                    for ((dx, dy, rr) in listOf(Triple(0f, 0f, 0.05f), Triple(0.04f, -0.02f, 0.06f), Triple(0.09f, 0f, 0.045f)))
                        c.drawCircle(x + dx * h, y + dy * h, rr * h, fill(0xFFFFFFFF.toInt()))
                }
                c.drawRect(0f, h * 0.6f, w, h, fill(0xFFFFCC80.toInt()))
                c.drawLine(0f, h * 0.6f, w, h * 0.6f, line(th.bezel, th.outline))
            }
        }
    }

    /** Neon speed dial (Spaceship look): segments that light up. */
    private fun drawSpeed(c: Canvas, cx: Float, cy: Float, r: Float, v: Float, vMax: Float, egg: Float) {
        val rect = RectF(cx - r, cy - r, cx + r, cy + r)
        val start = 135f; val span = 270f
        val segs = 36
        val lit = ((v / vMax).coerceIn(0f, 1f) * segs).toInt()
        val sw = r * 0.12f
        for (i in 0 until segs) {
            val a = start + span * i / segs
            val col = when { i < segs * 0.6 -> CYAN; i < segs * 0.85 -> AMBER; else -> MAGENTA }
            if (i < lit) {
                c.drawArc(rect, a, span / segs * 0.7f, false, neon(col, sw))
                c.drawArc(rect, a, span / segs * 0.7f, false, line(col, sw).apply { strokeCap = Paint.Cap.BUTT })
            } else c.drawArc(rect, a, span / segs * 0.7f, false, line(DIM, sw).apply { strokeCap = Paint.Cap.BUTT })
        }
        val inner = RectF(cx - r * 0.8f, cy - r * 0.8f, cx + r * 0.8f, cy + r * 0.8f)
        c.drawArc(inner, start, span, false, line(0x552EF2FF, 2f))
        val col = if (egg >= 0f) MAGENTA else Color.WHITE
        label(c, if (src == Src.NONE && egg < 0f) "—" else v.toInt().toString(), cx, cy + r * 0.18f, r * 0.55f, col, glowOn = true)
        label(c, "KM/H", cx, cy + r * 0.42f, r * 0.13f, CYAN)
        speedSource(c, cx, cy + r * 0.95f, r)
    }

    /** Needle speedometer (analog looks): 0–260 km/h, numbers every 20. */
    private fun drawAnalogSpeed(c: Canvas, cx: Float, cy: Float, r: Float, v: Float, vMax: Float) {
        dialFace(c, cx, cy, r)
        val start = 135f; val span = 270f
        for (k in 0..(vMax / 10).toInt()) {
            val a = Math.toRadians((start + span * k * 10 / vMax).toDouble())
            val major = k % 2 == 0
            val r1 = r * (if (major) 0.80f else 0.86f); val r2 = r * 0.94f
            val col = if (k * 10 >= 200) th.accent2 else th.ink
            c.drawLine(cx + cos(a).toFloat() * r1, cy + sin(a).toFloat() * r1, cx + cos(a).toFloat() * r2, cy + sin(a).toFloat() * r2, line(col, if (major) r * 0.03f else r * 0.015f))
            if (major) label(c, "${k * 10}", cx + cos(a).toFloat() * r * 0.66f, cy + sin(a).toFloat() * r * 0.66f + r * 0.05f, r * 0.1f, col)
        }
        val a = Math.toRadians((start + span * (v / vMax).coerceIn(0f, 1f)).toDouble())
        val nx = cx + cos(a).toFloat() * r * 0.86f; val ny = cy + sin(a).toFloat() * r * 0.86f
        if (th.outline > 0f) c.drawLine(cx, cy, nx, ny, line(0xFF1B1B1B.toInt(), r * 0.07f))
        c.drawLine(cx - (nx - cx) * 0.15f, cy - (ny - cy) * 0.15f, nx, ny, line(th.needle, r * 0.045f))
        c.drawCircle(cx, cy, r * 0.09f, fill(if (th.id == "stone") 0xFF3A332A.toInt() else 0xFF2A2A2A.toInt()))
        c.drawCircle(cx, cy, r * 0.09f, line(th.needle, r * 0.02f))
        label(c, if (src == Src.NONE) "—" else v.toInt().toString(), cx, cy + r * 0.42f, r * 0.22f, th.ink, glowOn = th.outline > 0f)
        label(c, "km/h", cx, cy + r * 0.58f, r * 0.1f, th.ink)
        speedSource(c, cx, cy + r * 1.22f, r)
    }

    private fun speedSource(c: Canvas, x: Float, y: Float, r: Float) {
        val s = when (src) {
            Src.CAR -> "SPEED · FROM THE CAR"
            Src.GPS -> "SPEED · FROM GPS"
            Src.NONE -> if (CockpitData.hasLocation(context)) "SPEED · WAITING FOR GPS" else "SPEED · ALLOW LOCATION ON THE PHONE"
        }
        label(c, s, x, y, r * 0.1f, if (src == Src.NONE) AMBER else th.muted)
    }

    private fun drawHorizon(c: Canvas, cx: Float, cy: Float, r: Float, sweep: Float) {
        c.save()
        val clip = Path().apply { addCircle(cx, cy, r, Path.Direction.CW) }
        c.clipPath(clip)
        val rl = roll + sweep * 25f; val pt = pitch + sweep * 15f
        c.rotate(-rl, cx, cy)
        val off = (pt / 45f).coerceIn(-1f, 1f) * r
        p.reset(); p.style = Paint.Style.FILL
        p.shader = LinearGradient(0f, cy - r, 0f, cy + off, 0xFF0B2A4A.toInt(), 0xFF1A6FA8.toInt(), Shader.TileMode.CLAMP)
        c.drawRect(cx - r * 2, cy - r * 2, cx + r * 2, cy + off, p)
        p.shader = LinearGradient(0f, cy + off, 0f, cy + r, 0xFF4A2A0B.toInt(), 0xFF1E1206.toInt(), Shader.TileMode.CLAMP)
        c.drawRect(cx - r * 2, cy + off, cx + r * 2, cy + r * 2, p)
        p.shader = null
        c.drawLine(cx - r * 2, cy + off, cx + r * 2, cy + off, line(Color.WHITE, 2.5f))
        for (d in listOf(-20, -10, 10, 20)) {
            val yy = cy + off - d / 45f * r
            c.drawLine(cx - r * 0.2f, yy, cx + r * 0.2f, yy, line(0xAAFFFFFF.toInt(), 1.5f))
            label(c, "$d", cx + r * 0.32f, yy + r * 0.04f, r * 0.09f, 0xAAFFFFFF.toInt())
        }
        c.restore()
        ring(c, cx, cy, r)
        // fixed aircraft symbol
        c.drawLine(cx - r * 0.45f, cy, cx - r * 0.12f, cy, line(AMBER, 5f))
        c.drawLine(cx + r * 0.12f, cy, cx + r * 0.45f, cy, line(AMBER, 5f))
        c.drawCircle(cx, cy, 5f, line(AMBER, 5f))
        val hd = (heading + sweep * 180f) % 360f
        label(c, "HDG ${hd.toInt().toString().padStart(3, '0')}° ${compass(hd)}", cx, cy - r - r * 0.12f, r * 0.14f, headInk(), glowOn = true)
        label(c, "PITCH ${pitch.toInt()}°  ROLL ${roll.toInt()}°", cx, cy + r + r * 0.2f, r * 0.11f, th.muted)
    }

    /** Text colour for labels drawn straight on the background. */
    private fun headInk() = when (th.id) { "ship" -> GREEN; "toon" -> th.ink; "gt" -> th.muted; else -> th.accent }

    /** The rim around the horizon and G-force gauges. */
    private fun ring(c: Canvas, cx: Float, cy: Float, r: Float) {
        when (th.id) {
            "ship" -> { c.drawCircle(cx, cy, r, neon(CYAN, 3f)); c.drawCircle(cx, cy, r, line(CYAN, 3f)) }
            "stone" -> c.drawCircle(cx, cy, r * 1.03f, line(0xFF5E564B.toInt(), r * 0.08f))
            "gt", "classic" -> {
                p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = r * 0.07f
                p.shader = LinearGradient(cx, cy - r, cx, cy + r, 0xFFFFFFFF.toInt(), 0xFF6E6E6E.toInt(), Shader.TileMode.CLAMP)
                c.drawCircle(cx, cy, r * 1.02f, p); p.shader = null
            }
            "toon" -> c.drawCircle(cx, cy, r * 1.02f, line(th.bezel, th.outline * 1.4f))
        }
    }

    private fun compass(d: Float) = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")[(((d + 22.5f) % 360f) / 45f).toInt().coerceIn(0, 7)]

    private fun drawGForce(c: Canvas, cx: Float, cy: Float, r: Float, sweep: Float) {
        if (th.analog) dialFace(c, cx, cy, r)
        val grid = if (th.analog) (th.ink and 0x00FFFFFF) or 0x55000000 else 0x552EF2FF
        for (k in 1..3) c.drawCircle(cx, cy, r * k / 3f, line(if (k == 3 && !th.analog) CYAN else grid, if (k == 3) 3f else 1.5f))
        if (!th.analog) c.drawCircle(cx, cy, r, neon(CYAN, 3f)) else ring(c, cx, cy, r)
        c.drawLine(cx - r, cy, cx + r, cy, line(grid, 1.5f)); c.drawLine(cx, cy - r, cx, cy + r, line(grid, 1.5f))
        // 1.5 g at the edge
        val scale = r / 1.5f
        var prev: Pair<Float, Float>? = null
        val tc = th.accent2
        trail.forEachIndexed { i, (x, y) ->
            val px = cx + (x + sweep * 0.6f) * scale; val py = cy - y * scale
            prev?.let { (ax, ay) -> c.drawLine(ax, ay, px, py, line(Color.argb(40 + i * 5, Color.red(tc), Color.green(tc), Color.blue(tc)), 3f)) }
            prev = px to py
        }
        val dx = cx + (lateralX() + sweep * 0.6f).coerceIn(-1.5f, 1.5f) * scale
        val dy = cy - lateralY().coerceIn(-1.5f, 1.5f) * scale
        fill(MAGENTA); if (th.glow) p.setShadowLayer(r * 0.12f, 0f, 0f, MAGENTA)
        c.drawCircle(dx, dy, r * 0.07f, p); p.clearShadowLayer()
        if (th.outline > 0f) c.drawCircle(dx, dy, r * 0.07f, line(0xFF1B1B1B.toInt(), th.outline * 0.6f))
        val total = sqrt(gX * gX + gY * gY + gZ * gZ)
        label(c, "%.2f G".format(total), cx, cy - r - r * 0.12f, r * 0.14f, if (th.id == "ship") MAGENTA else headInk(), glowOn = true)
        label(c, "PEAK %.2f G".format(gPeak), cx, cy + r + r * 0.2f, r * 0.11f, th.muted)
    }

    // ---- Small "now playing" strip at the bottom: artist – title and the time in the song (Spotify or any music app) ----
    // Now playing: asked from Android once a second (each question is a call to another process), drawn every frame.
    private var npCheckedAt = 0L
    private var npLabel: String? = null
    private var npState: android.media.session.PlaybackState? = null
    private var npDur = 0L

    private fun nowPlaying(now: Long): Pair<String, String>? {
        if (now - npCheckedAt > 1000) {
            npCheckedAt = now
            npLabel = null; npState = null
            try {
                val ctl = if (NowPlaying.hasAccess(context)) NowPlaying.musicController(context) else null
                val md = ctl?.metadata; val st = ctl?.playbackState
                val title = md?.getString(android.media.MediaMetadata.METADATA_KEY_TITLE)
                if (md != null && st != null && !title.isNullOrBlank() &&
                    (st.state == android.media.session.PlaybackState.STATE_PLAYING || st.state == android.media.session.PlaybackState.STATE_PAUSED)) {
                    val artist = md.getString(android.media.MediaMetadata.METADATA_KEY_ARTIST) ?: md.getString(android.media.MediaMetadata.METADATA_KEY_ALBUM_ARTIST)
                    npLabel = if (artist.isNullOrBlank()) title else "$artist – $title"
                    npState = st; npDur = md.getLong(android.media.MediaMetadata.METADATA_KEY_DURATION)
                }
            } catch (_: Exception) {}
        }
        val label = npLabel ?: return null
        val st = npState ?: return null
        val playing = st.state == android.media.session.PlaybackState.STATE_PLAYING
        var pos = st.position
        if (playing && st.lastPositionUpdateTime > 0) pos += ((SystemClock.elapsedRealtime() - st.lastPositionUpdateTime) * st.playbackSpeed).toLong()
        if (npDur > 0) pos = pos.coerceAtMost(npDur)
        fun mmss(ms: Long) = (ms.coerceAtLeast(0) / 1000).let { "%d:%02d".format(it / 60, it % 60) }
        return label to ((if (playing) "" else "❚❚ ") + mmss(pos) + if (npDur > 0) " / " + mmss(npDur) else "")
    }

    private fun drawNowPlaying(c: Canvas, w: Float, h: Float, np: Pair<String, String>) {
        val size = h * 0.032f; val y = h * 0.965f
        val bw = w * 0.62f; val x0 = (w - bw) / 2f
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL; p.color = 0xCC0A1A12.toInt()
        c.drawRoundRect(x0, y - size * 1.1f, x0 + bw, y + size * 0.55f, size, size, p)
        line(0xFF1DB954.toInt(), 2f).let { c.drawRoundRect(x0, y - size * 1.1f, x0 + bw, y + size * 0.55f, size, size, it) }
        text.textSize = size
        val timeW = text.measureText(np.second)
        var name = "♫  " + np.first
        val maxW = bw - timeW - size * 2.5f
        while (text.measureText(name) > maxW && name.length > 6) name = name.dropLast(2) + "…"
        label(c, name, x0 + size, y, size, 0xFFE8FFF0.toInt(), Paint.Align.LEFT)
        label(c, np.second, x0 + bw - size, y, size, 0xFF1DB954.toInt(), Paint.Align.RIGHT, glowOn = true)
    }


    private fun drawStatus(c: Canvas, w: Float, top: Float, now: Long, boot: Float) {
        val s = top * 0.42f
        label(c, th.title, w / 2f, top * 0.62f, s, if (th.id == "ship") CYAN else headInk(), glowOn = true)
        if (th.id == "ship") {
            // blinking status lights, lighting up one by one at start-up
            val names = listOf("PWR", "NAV", "GYRO", "BARO", "COMMS", "SHLD")
            val n = names.size
            names.forEachIndexed { i, nm ->
                val x = w * 0.04f + i * w * 0.045f
                val on = boot > i / n.toFloat() && (driving || i != 4 || (now / 500) % 2 == 0L)
                fill(if (on) (if (i % 3 == 0) GREEN else if (i % 3 == 1) CYAN else AMBER) else 0xFF1A2230.toInt())
                if (on) p.setShadowLayer(s * 0.6f, 0f, 0f, p.color)
                c.drawCircle(x, top * 0.5f, s * 0.28f, p); p.clearShadowLayer()
                label(c, nm, x, top * 0.5f + s * 0.95f, s * 0.42f, th.muted)
            }
        }
        // The look's name, top right: tap to change (parked only)
        text.textSize = s * 0.55f
        val label = if (driving) th.name else "◂ ${th.name} ▸"
        val tw = text.measureText(label) + s
        themeChip = RectF(w * 0.97f - tw, top * 0.22f, w * 0.97f, top * 0.86f)
        c.drawRoundRect(themeChip, s * 0.4f, s * 0.4f, fill(0x55000000))
        c.drawRoundRect(themeChip, s * 0.4f, s * 0.4f, line((th.accent and 0x00FFFFFF) or 0x99000000.toInt(), 2f))
        label(c, label, themeChip.centerX(), themeChip.centerY() + s * 0.2f, s * 0.55f, if (th.id == "toon") th.ink else th.accent)
    }

    /** A rounded panel behind a group of readouts, in the theme's look. */
    private fun panel(c: Canvas, r: RectF) {
        val rad = r.height() * 0.08f
        when (th.id) {
            "ship" -> { c.drawRoundRect(r, rad, rad, fill(0xAA0A0D14.toInt())); c.drawRoundRect(r, rad, rad, line(0x552EF2FF, 2f)) }
            "stone" -> { c.drawRoundRect(r, rad, rad, fill(0xCC5E564B.toInt())); c.drawRoundRect(r, rad, rad, line(0xFF3A332A.toInt(), 4f)) }
            "gt" -> { c.drawRoundRect(r, rad, rad, fill(0xEE2A0A0E.toInt())); c.drawRoundRect(r, rad, rad, line(0xFFBDBDBD.toInt(), 3f)) }
            "classic" -> { c.drawRoundRect(r, rad, rad, fill(0xEE0E0F10.toInt())); c.drawRoundRect(r, rad, rad, line(0xFFB0B0B0.toInt(), 3f)) }
            "toon" -> { c.drawRoundRect(r.left + 6, r.top + 8, r.right + 6, r.bottom + 8, rad, rad, fill(0x44000000)); c.drawRoundRect(r, rad, rad, fill(0xFFFFFFFF.toInt())); c.drawRoundRect(r, rad, rad, line(th.bezel, th.outline)) }
        }
    }

    /** Text on top of a [panel]. */
    private fun panelInk() = when (th.id) { "toon" -> th.ink; "gt" -> 0xFFF3EBDD.toInt(); else -> th.accent }
    private fun panelMuted() = when (th.id) { "toon" -> th.muted; "gt" -> 0xFFBFA98C.toInt(); else -> th.muted }

    private fun drawReadouts(c: Canvas, w: Float, y0: Float, h: Float, boot: Float) {
        fun dist(m: Float) = "%,.0f km".format(m / 1000f)
        val car = listOfNotNull(
            CarController.odometerMeters?.let { "ODO" to dist(it) },
            CarController.energyPercent?.let { "FUEL" to "${it.toInt()} %" },
            CarController.rangeMeters?.let { "RANGE" to dist(it) },
        )
        val mins = (System.currentTimeMillis() - departed) / 60000
        val trip = "TRIP" to "%.1f km".format(tripMeters / 1000.0)
        val time = "DRIVE" to "%d:%02d".format(mins / 60, mins % 60)
        val alt = "ALT" to (if (altitude.isNaN()) "—" else "${altitude.toInt()} m")
        val sensors = listOf(
            alt,
            "ROT" to "${rotRate.toInt()} °/s",
            "LUX" to (if (lux.isNaN()) "—" else "${lux.toInt()}"),
            "BATT" to (if (battery < 0) "—" else "$battery %"),
            "MAG" to (if (magField.isNaN()) "—" else "${magField.toInt()} µT"),
        )
        // Driving: only what's useful at a glance. Parked: everything, up to 8.
        val items = (if (driving) car + listOf(trip, time, alt) else car + listOf(trip, time) + sensors).take(8)
        val box = RectF(w * 0.02f, y0, w * 0.36f, h * 0.92f)
        panel(c, box)
        val colW = box.width() / 2f
        val rowH = box.height() / ((items.size + 1) / 2).coerceAtLeast(1)
        items.forEachIndexed { i, (k, v) ->
            if (boot < (i + 1) / (items.size + 1f)) return@forEachIndexed
            val x = box.left + box.width() * 0.04f + (i % 2) * colW; val y = box.top + (i / 2) * rowH + rowH * 0.66f
            label(c, k, x, y, rowH * 0.3f, panelMuted(), Paint.Align.LEFT)
            label(c, v, x + colW * 0.36f, y, rowH * 0.4f, panelInk(), Paint.Align.LEFT, glowOn = th.glow)
        }
    }

    /** The one clock: an old-style analog face with hands (the seconds hand only when parked). */
    private fun drawClock(c: Canvas, cx: Float, cy: Float, r: Float, boot: Float) {
        if (boot < 0.3f) return
        if (th.analog) dialFace(c, cx, cy, r) else {
            c.drawCircle(cx, cy, r, fill(0xAA0A0D14.toInt())); c.drawCircle(cx, cy, r, neon(CYAN, 3f)); c.drawCircle(cx, cy, r, line(CYAN, 3f))
        }
        val ink = if (th.analog) th.ink else CYAN
        for (k in 0 until 60) {
            val a = Math.toRadians(k * 6.0 - 90)
            val big = k % 5 == 0
            val r1 = r * (if (big) 0.80f else 0.88f)
            c.drawLine(cx + cos(a).toFloat() * r1, cy + sin(a).toFloat() * r1, cx + cos(a).toFloat() * r * 0.94f, cy + sin(a).toFloat() * r * 0.94f, line(ink, if (big) r * 0.035f else r * 0.012f))
        }
        val numerals = if (th.id == "gt" || th.id == "classic" || th.id == "stone") listOf("XII", "III", "VI", "IX") else listOf("12", "3", "6", "9")
        listOf(-90.0, 0.0, 90.0, 180.0).forEachIndexed { i, d ->
            val a = Math.toRadians(d)
            label(c, numerals[i], cx + cos(a).toFloat() * r * 0.64f, cy + sin(a).toFloat() * r * 0.64f + r * 0.07f, r * 0.17f, ink)
        }
        val cal = Calendar.getInstance()
        val sec = cal.get(Calendar.SECOND) + cal.get(Calendar.MILLISECOND) / 1000f
        val min = cal.get(Calendar.MINUTE) + sec / 60f
        val hr = cal.get(Calendar.HOUR) + min / 60f
        fun hand(turn: Float, len: Float, width: Float, col: Int) {
            val a = Math.toRadians(turn * 360.0 - 90)
            val x = cx + cos(a).toFloat() * r * len; val y = cy + sin(a).toFloat() * r * len
            if (th.outline > 0f) c.drawLine(cx, cy, x, y, line(0xFF1B1B1B.toInt(), width + th.outline))
            c.drawLine(cx, cy, x, y, line(col, width))
            if (th.glow) c.drawLine(cx, cy, x, y, neon(col, width))
        }
        val handCol = if (th.analog) (if (th.id == "stone") 0xFFFFF8E8.toInt() else th.ink) else Color.WHITE
        hand(hr / 12f, 0.5f, r * 0.07f, handCol)
        hand(min / 60f, 0.76f, r * 0.045f, handCol)
        if (!driving) hand(sec / 60f, 0.84f, r * 0.018f, th.needle)
        c.drawCircle(cx, cy, r * 0.06f, fill(th.needle))
    }

    /** Weather where you are: sky, temperature, humidity, air pressure, wind and the air quality index. */
    private fun drawWeather(c: Canvas, w: Float, y0: Float, h: Float, boot: Float) {
        if (boot < 0.5f) return
        val box = RectF(w * 0.64f, y0, w * 0.98f, h * 0.92f)
        panel(c, box)
        val wx = CockpitData.weather
        val pad = box.width() * 0.05f
        val ink = panelInk(); val muted = panelMuted()
        if (wx == null) {
            val msg = if (CockpitData.hasLocation(context)) "WEATHER · LOADING…" else "WEATHER · ALLOW LOCATION ON THE PHONE"
            label(c, msg, box.centerX(), box.centerY(), box.height() * 0.08f, muted)
            return
        }
        val bh = box.height()
        label(c, wx.icon, box.left + pad, box.top + bh * 0.36f, bh * 0.26f, ink, Paint.Align.LEFT)
        label(c, "%.0f°C".format(wx.tempC), box.left + pad + bh * 0.36f, box.top + bh * 0.34f, bh * 0.24f, ink, Paint.Align.LEFT, glowOn = th.glow)
        label(c, wx.sky, box.left + pad + bh * 0.36f, box.top + bh * 0.47f, bh * 0.08f, muted, Paint.Align.LEFT)
        val rows = listOf(
            "HUMIDITY" to "${wx.humidity} %",
            "PRESSURE" to "%.0f hPa".format(wx.pressureHpa),
            "WIND" to "%.0f km/h".format(wx.windKmh),
        )
        val colW = (box.width() - 2 * pad) / 3f
        rows.forEachIndexed { i, (k, v) ->
            val x = box.left + pad + i * colW
            label(c, k, x, box.top + bh * 0.66f, bh * 0.07f, muted, Paint.Align.LEFT)
            label(c, v, x, box.top + bh * 0.78f, bh * 0.1f, ink, Paint.Align.LEFT)
        }
        val aqi = wx.aqi
        if (aqi != null) {
            val (band, col) = CockpitData.aqiBand(aqi)
            val pill = RectF(box.left + pad, box.top + bh * 0.84f, box.right - pad, box.top + bh * 0.96f)
            c.drawRoundRect(pill, pill.height() / 2, pill.height() / 2, fill((col and 0x00FFFFFF) or 0x44000000))
            c.drawRoundRect(pill, pill.height() / 2, pill.height() / 2, line(col, 2f))
            val pm = wx.pm25?.let { "  ·  PM2.5 %.0f µg/m³".format(it) } ?: ""
            label(c, "AIR QUALITY $aqi · $band$pm", pill.centerX(), pill.centerY() + pill.height() * 0.22f, pill.height() * 0.55f, if (th.id == "toon") th.ink else col)
        }
        // Air pressure from the phone's own barometer, when it has one, next to the weather station's
        if (!pressure.isNaN()) label(c, "PHONE BARO %.0f hPa".format(pressure), box.right - pad, box.top + bh * 0.47f, bh * 0.07f, muted, Paint.Align.RIGHT)
    }

    /** A row of red lights with one sweeping back and forth (Spaceship look). */
    private fun drawScanner(c: Canvas, w: Float, h: Float, now: Long) {
        val n = 24; val y = h - h * 0.05f; val bw = w * 0.5f; val x0 = (w - bw) / 2f; val cell = bw / n
        val t = (now % 1600) / 1600f
        val pos = (if (t < 0.5f) t * 2 else 2 - t * 2) * (n - 1)
        for (i in 0 until n) {
            val d = abs(i - pos)
            val a = (255 * (1f - d / 4f)).toInt().coerceIn(18, 255)
            fill(Color.argb(a, 255, 40, 40))
            if (a > 120) p.setShadowLayer(cell * 0.8f, 0f, 0f, RED)
            c.drawRoundRect(RectF(x0 + i * cell + 2, y - h * 0.012f, x0 + (i + 1) * cell - 2, y + h * 0.012f), 4f, 4f, p)
            p.clearShadowLayer()
        }
    }

    /** Three taps on the screen: the needle climbs to 88, a flash, and a power reading. */
    private fun drawEgg(c: Canvas, w: Float, h: Float, t: Float) {
        if (t > 0.45f && t < 0.62f) {
            val a = (sin((t - 0.45f) / 0.17f * PI) * 200).toInt()
            c.drawColor(Color.argb(a.coerceIn(0, 200), 200, 230, 255))
            // a lightning bolt across the screen
            val path = Path(); var x = w * 0.1f; var y = h * 0.2f; path.moveTo(x, y)
            val rnd = java.util.Random(7)
            while (x < w * 0.9f) { x += w * 0.06f; y = h * 0.2f + rnd.nextFloat() * h * 0.5f; path.lineTo(x, y) }
            c.drawPath(path, neon(Color.WHITE, 6f, 18f)); c.drawPath(path, line(Color.WHITE, 3f))
        }
        if (t > 0.55f) {
            val a = ((1f - (t - 0.55f) / 0.45f) * 255).toInt().coerceIn(0, 255)
            label(c, "1.21 GIGAWATTS", w / 2f, h * 0.55f, h * 0.09f, Color.argb(a, 255, 176, 32), glowOn = true)
            label(c, "TEMPORAL DISPLACEMENT NOMINAL", w / 2f, h * 0.64f, h * 0.035f, Color.argb(a, 46, 242, 255))
        }
    }
}
