package app.layby

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.BatteryManager
import android.os.SystemClock
import android.webkit.JavascriptInterface
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sqrt

/**
 * Spaceship mode: a just-for-fun cockpit made of the phone's own sensors and the car's speed, in 17 looks.
 * The drawing is a web page (assets/cockpit); this view collects the numbers and sends them to it:
 * speed (from the car, or the phone's GPS when the car doesn't share it), G-force, horizon, compass, altitude,
 * the car's odometer/fuel/range, the weather and air quality, and what's playing. All metric.
 * While the car moves it becomes a calm drive view (fewer updates, no animations).
 */
@SuppressLint("SetJavaScriptEnabled", "ViewConstructor")
class SpaceshipView(ctx: Context) : FrameLayout(ctx), SensorEventListener {

    // ---------- live values ----------
    private var gX = 0f; private var gY = 0f; private var gZ = 1f
    private var gPeak = 0f
    private val trail = ArrayDeque<Pair<Float, Float>>()
    private var pitch = 0f; private var roll = 0f; private var heading = 0f
    private var rotRate = 0f
    private var pressure = Float.NaN; private var baroAltitude = Float.NaN
    /** Barometer altitude minus a good GPS altitude, learnt while both are there: the barometer then follows changes smoothly. */
    private var baroOffset = Float.NaN

    /** Altitude in metres: GPS-anchored barometer, else good GPS, else the barometer alone (standard atmosphere, approximate); NaN = none. */
    private fun altitude(): Float {
        val gps = CockpitData.freshGpsAltitude()?.toFloat()
        val justIn = CockpitData.freshGpsAltitude(1500)?.toFloat()   // only a new fix moves the anchor
        if (justIn != null && !baroAltitude.isNaN()) {
            val off = justIn - baroAltitude
            baroOffset = if (baroOffset.isNaN()) off else baroOffset + (off - baroOffset) * 0.02f   // slow: GPS altitude is noisy
        }
        return when {
            !baroAltitude.isNaN() && !baroOffset.isNaN() -> baroAltitude + baroOffset
            gps != null -> gps
            else -> baroAltitude
        }
    }
    private var lux = Float.NaN; private var magField = Float.NaN
    private var battery = -1
    private var tripMeters = 0.0
    val tripKm: Double get() = tripMeters / 1000.0
    private var lastSpeedAt = 0L
    private val departed = System.currentTimeMillis()
    private var bootAt = 0L

    private val sm = ctx.getSystemService(Context.SENSOR_SERVICE) as SensorManager
    private var listening = false
    private var driving = false
    fun setDriving(on: Boolean) { if (on != driving) { driving = on; player.setDriving(on); push() } }

    /** The music player over the cockpit: big when parked, essential when moving. */
    private val player = CockpitPlayer(ctx)
    private var playerAt = 0L

    private var web: WebView = newWeb()

    private fun newWeb(): WebView = WebView(context).apply {
        setBackgroundColor(Color.BLACK)
        settings.javaScriptEnabled = true
        settings.domStorageEnabled = true
        webViewClient = object : SafeWebClient({
            // The web engine was ended: a fresh cockpit page, loaded again if the cockpit is on screen.
            ready = false; loaded = false
            web = newWeb(); addView(web, 0, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
            if (listening) { loaded = true; web.loadUrl("file:///android_asset/cockpit/cockpit.html") }
        }) {
            override fun onPageFinished(view: WebView?, url: String?) { ready = true; sentInset = -1; push(); view?.evaluateJavascript("C.boot()", null); fitAbovePlayer() }
        }
        addJavascriptInterface(Bridge(), "LaybyCockpit")
    }

    /** The car session is over for good: free the page. */
    fun destroy() { setActive(false); WebViews.dispose(web) }

    private var ready = false
    private var loaded = false

    private inner class Bridge {
        @JavascriptInterface fun setTheme(id: String) { if (id.length < 24) Prefs.sp(context).edit().putString("cockpit_theme", id).apply() }
    }

    init {
        setBackgroundColor(Color.BLACK)
        addView(web, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(player, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, android.view.Gravity.BOTTOM or android.view.Gravity.CENTER_HORIZONTAL)
            .apply { bottomMargin = (12 * resources.displayMetrics.density).toInt() })
        player.setDriving(driving, animate = false)
    }

    // ---------- lifecycle ----------

    private val tick = object : Runnable {
        override fun run() {
            if (!listening) return
            push()
            val now = SystemClock.uptimeMillis()
            if (now - playerAt > 1000) { playerAt = now; try { player.refresh() } catch (_: Exception) {}; fitAbovePlayer() }
            postDelayed(this, if (driving) 250 else 50)
        }
    }

    /** The dials and look picker stay above the music strip, never under it. 6.2.1: the page keeps the whole screen
     *  and its picture goes on under the strip (no more black band); only its layout is told how tall the strip is. */
    private var sentInset = -1
    private fun fitAbovePlayer() {
        val d = resources.displayMetrics.density
        val gap = (12 * d).toInt()
        val want = if (player.visibility == VISIBLE && player.height > 0) player.height + gap * 2 else 0
        val lp = web.layoutParams as? LayoutParams ?: return
        if (lp.bottomMargin != 0) { lp.bottomMargin = 0; web.layoutParams = lp }
        val css = Math.round(want / d)
        if (ready && css != sentInset) { sentInset = css; web.evaluateJavascript("window.C&&C.setInset&&C.setInset($css)", null) }
    }

    /** Call when the screen is shown / hidden. */
    fun setActive(on: Boolean) {
        if (on && !listening) {
            listening = true
            bootAt = SystemClock.uptimeMillis()
            gPeak = 0f; trail.clear()
            if (!loaded) { loaded = true; web.loadUrl("file:///android_asset/cockpit/cockpit.html") } else web.evaluateJavascript("C.boot()", null)
            web.onResume()
            // Each sensor only as often as its dial needs (all at game rate was ~300 readings a second).
            mapOf(Sensor.TYPE_ACCELEROMETER to 40_000, Sensor.TYPE_GYROSCOPE to 40_000, Sensor.TYPE_ROTATION_VECTOR to 40_000, // 25 a second
                Sensor.TYPE_MAGNETIC_FIELD to 200_000, Sensor.TYPE_PRESSURE to 500_000, Sensor.TYPE_LIGHT to 1_000_000).forEach { (t, us) ->
                sm.getDefaultSensor(t)?.let { sm.registerListener(this, it, us) }
            }
            battery = readBattery()
            // GPS speed (for cars that don't share theirs) and the weather: ask for location once if needed.
            if (CockpitData.hasLocation(context)) CockpitData.start(context)
            else CarController.requestLocation?.invoke { if (listening) CockpitData.start(context) }
                ?: (context as? android.app.Activity)?.requestPermissions(arrayOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION), 41)
            removeCallbacks(tick); post(tick)
        } else if (!on && listening) {
            listening = false
            removeCallbacks(tick)
            sm.unregisterListener(this)
            CockpitData.stop()
            web.onPause()
        }
    }

    override fun onDetachedFromWindow() { setActive(false); super.onDetachedFromWindow() }

    private fun readBattery(): Int = try {
        val i = context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val l = i?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val s = i?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        if (l >= 0) l * 100 / s else -1
    } catch (e: Exception) { -1 }

    /** How each sensor is doing, for the cockpit's status lights: "ok", "weak" or "none". */
    private val accuracy = HashMap<Int, Int>()
    override fun onAccuracyChanged(sensor: Sensor?, acc: Int) { sensor?.let { accuracy[it.type] = acc } }

    private fun sensorStatus(type: Int): String = when {
        sm.getDefaultSensor(type) == null -> "none"
        (accuracy[type] ?: SensorManager.SENSOR_STATUS_ACCURACY_HIGH) <= SensorManager.SENSOR_STATUS_ACCURACY_LOW -> "weak"
        else -> "ok"
    }

    private fun gpsStatus(): String = when {
        !CockpitData.hasLocation(context) -> "none"
        CockpitData.freshGpsSpeed() != null -> "ok"
        else -> "weak"
    }

    private var night = false
    /** Night colours in the cockpit (from the car screen's night mode). */
    /** The next look, as a tap on the look's name does while driving (asked from the phone's launchpad). */
    fun nextLook() { web.evaluateJavascript("window.C&&C.nextTheme&&C.nextTheme()", null) }

    fun setNight(on: Boolean) { if (on != night) { night = on; push() } }

    override fun onSensorChanged(e: SensorEvent) {
        when (e.sensor.type) {
            Sensor.TYPE_ACCELEROMETER -> {
                val k = 0.15f
                gX += (e.values[0] / 9.81f - gX) * k; gY += (e.values[1] / 9.81f - gY) * k; gZ += (e.values[2] / 9.81f - gZ) * k
                val total = sqrt(gX * gX + gY * gY + gZ * gZ)
                if (SystemClock.uptimeMillis() - bootAt > 2500) gPeak = max(gPeak, total)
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
                baroAltitude = SensorManager.getAltitude(SensorManager.PRESSURE_STANDARD_ATMOSPHERE, pressure)
            }
            Sensor.TYPE_LIGHT -> lux = e.values[0]
            Sensor.TYPE_MAGNETIC_FIELD -> magField = sqrt(e.values[0] * e.values[0] + e.values[1] * e.values[1] + e.values[2] * e.values[2])
        }
    }

    private fun lateralX() = gX
    private fun lateralY() = gZ - 1f * cos(Math.toRadians(pitch.toDouble())).toFloat()

    // ---------- sending the numbers to the page ----------

    /** Speed in km/h and where it came from: the car's if it shares it, else the phone's GPS. Also adds up the trip. */
    private fun speed(): Pair<Float?, String> {
        // The car's speed only while it keeps arriving (3 s), else the phone's GPS (5 s); none = no speed, not 0.
        val car = CarController.freshCarSpeed()
        val gps = CockpitData.freshGpsSpeed()
        val now = SystemClock.elapsedRealtime()   // keeps counting while the phone sleeps, unlike uptimeMillis
        val (ms, src) = when { car != null -> car to "car"; gps != null -> gps to "gps"; else -> { lastSpeedAt = 0L; return null to "none" } }
        // The trip adds speed × time between valid readings; a gap (no speed, > 5 s) is not bridged.
        if (lastSpeedAt != 0L && now - lastSpeedAt in 1L..5000L) tripMeters += ms * (now - lastSpeedAt) / 1000.0
        lastSpeedAt = now
        return ms * 3.6f to src
    }

    private fun push() {
        if (!ready) return
        try { pushNow() } catch (_: Exception) {} // a bad number must never take Layby down
    }

    private fun num(v: Double?): Any = if (v == null || v.isNaN() || v.isInfinite()) JSONObject.NULL else v
    private fun num(v: Float): Any = num(v.toDouble())

    private fun pushNow() {
        val (kmh, src) = speed()
        val mi = Prefs.miles(context)
        val k = if (mi) 0.621371 else 1.0   // km -> miles when the user drives in miles
        val o = JSONObject()
            .put("units", if (mi) "mph" else "kmh")
            .put("speed", num(kmh?.toDouble()?.coerceAtLeast(0.0)?.times(k))).put("src", src).put("hasLoc", CockpitData.hasLocation(context))
            .put("pitch", num(pitch)).put("roll", num(roll)).put("heading", num(heading))
            .put("g", num(sqrt(gX * gX + gY * gY + gZ * gZ))).put("gPeak", num(gPeak))
            .put("lx", num(lateralX())).put("ly", num(lateralY()))
            .put("trail", JSONArray(trail.filter { it.first.isFinite() && it.second.isFinite() }.map { JSONArray(listOf(it.first.toDouble(), it.second.toDouble())) }))
            .put("alt", altitude().let { if (it.isNaN()) JSONObject.NULL else it.toDouble() })
            .put("altMsl", CockpitData.gpsAltitudeIsMsl)
            .put("press", if (pressure.isNaN()) JSONObject.NULL else pressure.toDouble())
            .put("lux", if (lux.isNaN()) JSONObject.NULL else lux.toDouble())
            .put("mag", if (magField.isNaN()) JSONObject.NULL else magField.toDouble())
            .put("rot", num(rotRate)).put("batt", if (battery < 0) JSONObject.NULL else battery)
            .put("odo", CarController.odometerMeters?.let { it / 1000.0 * k } ?: JSONObject.NULL)
            .put("fuel", CarController.energyPercent?.toDouble() ?: JSONObject.NULL)
            .put("range", CarController.rangeMeters?.let { it / 1000.0 * k } ?: JSONObject.NULL)
            .put("obd", Obd.fresh()?.let { l -> JSONObject().put("rpm", num(l.rpm)).put("coolant", num(l.coolantC)).put("throttle", num(l.throttlePct))
                .put("load", num(l.loadPct)).put("fuel", num(l.fuelPct)).put("air", num(l.airC)).put("volts", num(l.volts)) } ?: JSONObject.NULL)
            .put("trip", tripMeters / 1000.0 * k).put("driveMin", (System.currentTimeMillis() - departed) / 60000)
            .put("driving", driving)
            .put("night", night)
            .put("status", JSONObject().put("gps", gpsStatus()).put("gyro", sensorStatus(Sensor.TYPE_GYROSCOPE)).put("baro", sensorStatus(Sensor.TYPE_PRESSURE)))
            .put("theme", Prefs.sp(context).getString("cockpit_theme", "ship"))
        // The player over the cockpit shows the music now; the page's own strip stays as the fallback.
        if (player.visibility == VISIBLE) o.put("np", JSONObject.NULL).put("npOverlay", true)
        else { o.put("npOverlay", false); nowPlaying(SystemClock.uptimeMillis())?.let { (l, t) -> o.put("np", JSONObject().put("label", l).put("time", t)) } ?: o.put("np", JSONObject.NULL) }
        CockpitData.weather?.let { w ->
            o.put("wx", JSONObject().put("icon", w.icon).put("temp", num(w.tempC)).put("sky", w.sky).put("hum", w.humidity ?: JSONObject.NULL)
                .put("press", num(w.pressureHpa)).put("wind", num(w.windKmh * k))
                .put("aqi", w.aqi ?: JSONObject.NULL).put("pm25", num(w.pm25))
                // Area data (model estimates for the area, not the car): null = not given.
                .put("windFrom", num(w.windFromDeg)).put("gust", num(w.gustKmh?.times(k))).put("feels", num(w.feelsC))
                .put("dew", num(w.dewC)).put("precip", num(w.precipMm)).put("cloud", w.cloudPct ?: JSONObject.NULL)
                .put("vis", num(w.visibilityM?.let { it / 1000.0 * k })).put("uv", num(w.uv))
                .put("pm10", num(w.pm10)).put("no2", num(w.no2)).put("o3", num(w.ozone))
                .put("sunrise", w.sunrise ?: JSONObject.NULL).put("sunset", w.sunset ?: JSONObject.NULL)
                .put("validTime", w.validTime ?: JSONObject.NULL).put("aqiValidTime", w.aqiValidTime ?: JSONObject.NULL)
                .put("ageMin", (System.currentTimeMillis() - w.at) / 60000))
        } ?: o.put("wx", JSONObject.NULL)
        web.evaluateJavascript("window.C&&C.update($o)", null)
    }

    // ---- what's playing (Spotify or any music app): asked from Android once a second ----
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
}
