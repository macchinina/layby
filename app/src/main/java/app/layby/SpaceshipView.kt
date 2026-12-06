package app.layby

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.BlurMaskFilter
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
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
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Spaceship mode: a just-for-fun cockpit made of the phone's own sensors and the car's speed.
 * Speed, G-force (with the peak), artificial horizon (pitch & roll), compass, altitude from the barometer,
 * rotation rate, magnetic field, light, battery, trip distance and time — drawn as glowing gauges, with a
 * start-up sweep, blinking status lights, a scanner bar and three "time circuit" clocks.
 * Tap the speed dial three times for a surprise.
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
    private val imperial = Locale.getDefault().country in setOf("US", "GB", "LR", "MM")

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

    // ---------- paints ----------
    private val mono = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
    private val p = Paint(Paint.ANTI_ALIAS_FLAG)
    private val glow = Paint(Paint.ANTI_ALIAS_FLAG)
    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = mono; color = Color.WHITE }

    private val CYAN = 0xFF2EF2FF.toInt()
    private val MAGENTA = 0xFFFF2E9A.toInt()
    private val AMBER = 0xFFFFB020.toInt()
    private val GREEN = 0xFF39FF7A.toInt()
    private val RED = 0xFFFF3B3B.toInt()
    private val DIM = 0x332EF2FF

    init {
        setBackgroundColor(0xFF04060C.toInt())
        setLayerType(LAYER_TYPE_SOFTWARE, null) // the glow (blur) needs software drawing
    }

    // ---------- lifecycle ----------

    /** Call when the screen is shown / hidden. */
    fun setActive(on: Boolean) {
        if (on && !listening) {
            listening = true
            bootAt = SystemClock.uptimeMillis()
            gPeak = 0f; trail.clear()
            listOf(Sensor.TYPE_ACCELEROMETER, Sensor.TYPE_GYROSCOPE, Sensor.TYPE_ROTATION_VECTOR,
                Sensor.TYPE_PRESSURE, Sensor.TYPE_LIGHT, Sensor.TYPE_MAGNETIC_FIELD).forEach { t ->
                sm.getDefaultSensor(t)?.let { sm.registerListener(this, it, SensorManager.SENSOR_DELAY_GAME) }
            }
            battery = readBattery()
            postInvalidateOnAnimation()
        } else if (!on && listening) {
            listening = false
            sm.unregisterListener(this)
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

    /** Speed from the car, m/s (null = the car doesn't say). Also adds up the trip. */
    private fun speedMs(): Float {
        val s = CarController.lastSpeed ?: return 0f
        val now = SystemClock.uptimeMillis()
        if (lastSpeedAt != 0L) tripMeters += s * (now - lastSpeedAt) / 1000.0
        lastSpeedAt = now
        return s
    }

    // ---------- touch: the easter egg ----------

    override fun onTouchEvent(ev: MotionEvent): Boolean {
        if (ev.action == MotionEvent.ACTION_UP && !driving) {
            val now = SystemClock.uptimeMillis()
            taps.addLast(now); while (taps.isNotEmpty() && now - taps.first() > 1200) taps.removeFirst()
            if (taps.size >= 3) { taps.clear(); eggAt = now }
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

        drawGrid(c, w, h, now)

        val ms = speedMs()
        val unitMax = if (imperial) 160f else 260f
        var target = if (imperial) ms * 2.23694f else ms * 3.6f
        if (egg >= 0f) target = if (imperial) 88f * min(1f, egg * 2.2f) else 141.6f * min(1f, egg * 2.2f)
        shownSpeed += (max(target, sweep * unitMax) - shownSpeed) * 0.18f

        // Layout: speed dial left, horizon centre, G-force right, clocks and readouts below.
        // Bands: header 0–10 %, gauges to ~60 %, readouts and clocks 63–92 %, scanner at the bottom.
        val top = h * 0.10f
        val dialR = min(w * 0.13f, h * 0.20f)
        val cy = top + h * 0.04f + dialR
        drawSpeed(c, w * 0.18f, cy, dialR, shownSpeed, unitMax, egg)
        drawHorizon(c, w * 0.5f, cy, dialR * 0.92f, sweep)
        drawGForce(c, w * 0.82f, cy, dialR * 0.92f, sweep)
        drawStatus(c, w, top, now, boot)
        val rowsTop = h * 0.63f
        drawReadouts(c, w, rowsTop, h, boot)
        drawClocks(c, w, rowsTop, h, boot)
        val np = nowPlaying(now)
        if (np != null) drawNowPlaying(c, w, h, np)
        else if (!driving) drawScanner(c, w, h, now) else label(c, "DRIVE VIEW · eyes on the road", w / 2f, h * 0.97f, h * 0.03f, 0xFF5A7080.toInt())
        if (egg >= 0f) drawEgg(c, w, h, egg)

        // About 30 frames a second when parked; a calm 4 while driving (the car sends its speed about once a second).
        if (listening) postInvalidateDelayed(if (driving) 250 else 33)
    }

    private fun neon(color: Int, stroke: Float, blur: Float = stroke * 1.6f): Paint {
        glow.reset(); glow.isAntiAlias = true
        glow.style = Paint.Style.STROKE; glow.strokeWidth = stroke * 2.2f; glow.color = color
        glow.alpha = 110; glow.strokeCap = Paint.Cap.ROUND
        glow.maskFilter = BlurMaskFilter(max(1f, blur), BlurMaskFilter.Blur.NORMAL)
        return glow
    }

    private fun line(color: Int, stroke: Float): Paint {
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.STROKE; p.strokeWidth = stroke; p.color = color; p.strokeCap = Paint.Cap.ROUND
        return p
    }

    private fun label(c: Canvas, s: String, x: Float, y: Float, size: Float, color: Int, align: Paint.Align = Paint.Align.CENTER, glowOn: Boolean = false) {
        text.textSize = size; text.textAlign = align; text.color = color
        if (glowOn) { text.setShadowLayer(size * 0.5f, 0f, 0f, color) } else text.clearShadowLayer()
        c.drawText(s, x, y, text)
    }

    private fun drawGrid(c: Canvas, w: Float, h: Float, now: Long) {
        val step = h / 12f
        val l = line(0x1A2EF2FF, 1f)
        var x = if (driving) 0f else (now / 40 % step.toLong()).toFloat()
        while (x < w) { c.drawLine(x, 0f, x, h, l); x += step }
        var y = 0f
        while (y < h) { c.drawLine(0f, y, w, y, l); y += step }
    }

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
        label(c, v.toInt().toString(), cx, cy + r * 0.18f, r * 0.55f, col, glowOn = true)
        label(c, if (imperial) "MPH" else "KM/H", cx, cy + r * 0.42f, r * 0.13f, CYAN)
        label(c, "VELOCITY", cx, cy + r * 0.95f, r * 0.12f, 0xFF7FA8B8.toInt())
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
        c.drawCircle(cx, cy, r, neon(CYAN, 3f)); c.drawCircle(cx, cy, r, line(CYAN, 3f))
        // fixed aircraft symbol
        c.drawLine(cx - r * 0.45f, cy, cx - r * 0.12f, cy, line(AMBER, 5f))
        c.drawLine(cx + r * 0.12f, cy, cx + r * 0.45f, cy, line(AMBER, 5f))
        c.drawCircle(cx, cy, 5f, line(AMBER, 5f))
        // compass tape above
        val hd = (heading + sweep * 180f) % 360f
        label(c, "HDG ${hd.toInt().toString().padStart(3, '0')}° ${compass(hd)}", cx, cy - r - r * 0.12f, r * 0.14f, GREEN, glowOn = true)
        label(c, "PITCH ${pitch.toInt()}°  ROLL ${roll.toInt()}°", cx, cy + r + r * 0.2f, r * 0.11f, 0xFF7FA8B8.toInt())
    }

    private fun compass(d: Float) = arrayOf("N", "NE", "E", "SE", "S", "SW", "W", "NW")[(((d + 22.5f) % 360f) / 45f).toInt().coerceIn(0, 7)]

    private fun drawGForce(c: Canvas, cx: Float, cy: Float, r: Float, sweep: Float) {
        for (k in 1..3) c.drawCircle(cx, cy, r * k / 3f, line(if (k == 3) CYAN else 0x552EF2FF, if (k == 3) 3f else 1.5f))
        c.drawCircle(cx, cy, r, neon(CYAN, 3f))
        c.drawLine(cx - r, cy, cx + r, cy, line(0x552EF2FF, 1.5f)); c.drawLine(cx, cy - r, cx, cy + r, line(0x552EF2FF, 1.5f))
        // 1.5 g at the edge
        val scale = r / 1.5f
        var prev: Pair<Float, Float>? = null
        trail.forEachIndexed { i, (x, y) ->
            val px = cx + (x + sweep * 0.6f) * scale; val py = cy - y * scale
            prev?.let { (ax, ay) -> c.drawLine(ax, ay, px, py, line(Color.argb(40 + i * 5, 255, 46, 154), 3f)) }
            prev = px to py
        }
        val dx = cx + (lateralX() + sweep * 0.6f).coerceIn(-1.5f, 1.5f) * scale
        val dy = cy - lateralY().coerceIn(-1.5f, 1.5f) * scale
        p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL; p.color = MAGENTA
        p.setShadowLayer(r * 0.12f, 0f, 0f, MAGENTA)
        c.drawCircle(dx, dy, r * 0.07f, p); p.clearShadowLayer()
        val total = sqrt(gX * gX + gY * gY + gZ * gZ)
        label(c, "%.2f G".format(total), cx, cy - r - r * 0.12f, r * 0.14f, MAGENTA, glowOn = true)
        label(c, "PEAK %.2f G".format(gPeak), cx, cy + r + r * 0.2f, r * 0.11f, 0xFF7FA8B8.toInt())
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
        label(c, "◢ LAYBY FLIGHT DECK ◣", w / 2f, top * 0.62f, s, CYAN, glowOn = true)
        // blinking status lights, lighting up one by one at start-up
        val names = listOf("PWR", "NAV", "GYRO", "BARO", "COMMS", "SHLD")
        val n = names.size
        names.forEachIndexed { i, nm ->
            val x = w * 0.04f + i * w * 0.045f
            val on = boot > i / n.toFloat() && (driving || i != 4 || (now / 500) % 2 == 0L)
            p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL
            p.color = if (on) (if (i % 3 == 0) GREEN else if (i % 3 == 1) CYAN else AMBER) else 0xFF1A2230.toInt()
            if (on) p.setShadowLayer(s * 0.6f, 0f, 0f, p.color)
            c.drawCircle(x, top * 0.5f, s * 0.28f, p); p.clearShadowLayer()
            label(c, nm, x, top * 0.5f + s * 0.95f, s * 0.42f, 0xFF7FA8B8.toInt())
        }
        val t = SimpleDateFormat("HH:mm:ss", Locale.getDefault()).format(System.currentTimeMillis())
        label(c, t, w * 0.96f, top * 0.62f, s, GREEN, Paint.Align.RIGHT, glowOn = true)
    }

    private fun drawReadouts(c: Canvas, w: Float, y0: Float, h: Float, boot: Float) {
        val km = !imperial
        fun dist(m: Float) = if (km) "%,.0f km".format(m / 1000f) else "%,.0f mi".format(m / 1609.34f)
        val car = listOfNotNull(
            CarController.odometerMeters?.let { "ODO" to dist(it) },
            CarController.energyPercent?.let { "FUEL" to "${it.toInt()} %" },
            CarController.rangeMeters?.let { "RANGE" to dist(it) },
        )
        val trip = "TRIP" to (if (imperial) "%.1f mi".format(tripMeters / 1609.34) else "%.1f km".format(tripMeters / 1000.0))
        val alt = "ALT" to (if (altitude.isNaN()) "—" else "${altitude.toInt()} m")
        val sensors = listOf(
            "ALT" to (if (altitude.isNaN()) "—" else "${altitude.toInt()} m"),
            "PRESS" to (if (pressure.isNaN()) "—" else "${pressure.toInt()} hPa"),
            "ROT" to "${rotRate.toInt()} °/s",
            "MAG" to (if (magField.isNaN()) "—" else "${magField.toInt()} µT"),
            "LUX" to (if (lux.isNaN()) "—" else "${lux.toInt()}"),
            "BATT" to (if (battery < 0) "—" else "$battery %"),
            "TRIP" to (if (imperial) "%.1f mi".format(tripMeters / 1609.34) else "%.1f km".format(tripMeters / 1000.0)),
        )
        // Driving: only what's useful at a glance. Parked: everything, up to 8.
        val items = if (driving) car + listOf(trip, alt) else (car + sensors).take(8)
        val colW = w * 0.46f / 2f
        val rowH = (h * 0.92f - y0) / ((items.size + 1) / 2).coerceAtLeast(1)
        items.forEachIndexed { i, (k, v) ->
            if (boot < (i + 1) / (items.size + 1f)) return@forEachIndexed
            val x = w * 0.04f + (i % 2) * colW; val y = y0 + (i / 2) * rowH + rowH * 0.7f
            label(c, k, x, y, rowH * 0.32f, 0xFF7FA8B8.toInt(), Paint.Align.LEFT)
            label(c, v, x + colW * 0.38f, y, rowH * 0.42f, CYAN, Paint.Align.LEFT, glowOn = true)
        }
    }

    /** Three clocks in coloured segment-style displays: where to, now, and when this drive began. */
    private fun drawClocks(c: Canvas, w: Float, y0: Float, h: Float, boot: Float) {
        val fmt = SimpleDateFormat("MMM dd yyyy  HH:mm", Locale.ENGLISH)
        val dest = Calendar.getInstance().apply { add(Calendar.YEAR, 1); set(Calendar.MONTH, 0); set(Calendar.DAY_OF_MONTH, 1); set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0) }
        val mins = (System.currentTimeMillis() - departed) / 60000
        val rows = listOf(
            if (driving) Triple("DRIVE TIME", "%d:%02d".format(mins / 60, mins % 60), RED)
            else Triple("DESTINATION", fmt.format(dest.time).uppercase(), RED),
            Triple("PRESENT", fmt.format(System.currentTimeMillis()).uppercase(), GREEN),
            Triple("DEPARTED", fmt.format(departed).uppercase(), AMBER),
        )
        val x0 = w * 0.52f; val bw = w * 0.44f
        val rowH = (h * 0.92f - y0) / 3f
        rows.forEachIndexed { i, (name, value, col) ->
            if (boot < 0.4f + i * 0.2f) return@forEachIndexed
            val y = y0 + i * rowH
            p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL; p.color = 0xFF0A0D14.toInt()
            val box = RectF(x0, y + rowH * 0.12f, x0 + bw, y + rowH * 0.88f)
            c.drawRoundRect(box, 8f, 8f, p)
            c.drawRoundRect(box, 8f, 8f, line(Color.argb(120, Color.red(col), Color.green(col), Color.blue(col)), 2f))
            label(c, name, x0 + bw * 0.03f, y + rowH * 0.42f, rowH * 0.2f, 0xFF7FA8B8.toInt(), Paint.Align.LEFT)
            label(c, value, x0 + bw * 0.97f, y + rowH * 0.72f, rowH * 0.38f, col, Paint.Align.RIGHT, glowOn = true)
        }
    }

    /** A row of red lights with one sweeping back and forth. */
    private fun drawScanner(c: Canvas, w: Float, h: Float, now: Long) {
        val n = 24; val y = h - h * 0.05f; val bw = w * 0.5f; val x0 = (w - bw) / 2f; val cell = bw / n
        val t = (now % 1600) / 1600f
        val pos = (if (t < 0.5f) t * 2 else 2 - t * 2) * (n - 1)
        for (i in 0 until n) {
            val d = abs(i - pos)
            val a = (255 * (1f - d / 4f)).toInt().coerceIn(18, 255)
            p.reset(); p.isAntiAlias = true; p.style = Paint.Style.FILL; p.color = Color.argb(a, 255, 40, 40)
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
