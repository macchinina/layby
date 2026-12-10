package app.layby

import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.os.Bundle
import android.os.Looper
import android.os.SystemClock
import androidx.core.content.ContextCompat
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/**
 * Extra data for the cockpit screens (Spaceship mode and its themes), only while one is open:
 *  - speed from the phone's GPS, for cars that don't share their speed with Android Auto,
 *  - weather, humidity, air pressure and air quality where you are (Open-Meteo, free, no account).
 * The position sent to Open-Meteo is rounded to about 1 km and nothing is stored.
 */
object CockpitData {
    data class Weather(
        val tempC: Double, val humidity: Int?, val pressureHpa: Double, val windKmh: Double,
        val code: Int, val isDay: Boolean, val aqi: Int?, val pm25: Double?, val at: Long,
        /** The provider's valid time for these values (ISO, GMT), not when we fetched them. */
        val validTime: String? = null, val aqiValidTime: String? = null,
        // Area data (Open-Meteo model estimates for about 1 km around): null when the provider doesn't give it.
        val windFromDeg: Double? = null, val gustKmh: Double? = null, val feelsC: Double? = null, val dewC: Double? = null,
        val precipMm: Double? = null, val cloudPct: Int? = null, val visibilityM: Double? = null, val uv: Double? = null,
        val pm10: Double? = null, val no2: Double? = null, val ozone: Double? = null,
        val sunrise: String? = null, val sunset: String? = null,
    ) {
        val icon get() = when (code) {
            0 -> if (isDay) "☀️" else "🌙"
            1, 2 -> if (isDay) "⛅" else "☁️"
            3 -> "☁️"
            45, 48 -> "🌫️"
            in 51..67, in 80..82 -> "🌧️"
            in 71..77, 85, 86 -> "❄️"
            in 95..99 -> "⛈️"
            else -> "🌡️"
        }
        val sky get() = when (code) {
            0 -> "CLEAR"; 1 -> "MOSTLY CLEAR"; 2 -> "PARTLY CLOUDY"; 3 -> "OVERCAST"
            45, 48 -> "FOG"; in 51..57 -> "DRIZZLE"; in 61..67 -> "RAIN"; in 71..77 -> "SNOW"
            in 80..82 -> "SHOWERS"; 85, 86 -> "SNOW SHOWERS"; in 95..99 -> "THUNDERSTORM"; else -> "—"
        }
    }

    /** European Air Quality Index bands (0–20 good … 100+ extremely poor), with a colour for each. */
    fun aqiBand(aqi: Int): Pair<String, Int> = when {
        aqi <= 20 -> "GOOD" to 0xFF39FF7A.toInt()
        aqi <= 40 -> "FAIR" to 0xFFA6E22E.toInt()
        aqi <= 60 -> "MODERATE" to 0xFFFFD23F.toInt()
        aqi <= 80 -> "POOR" to 0xFFFF9F1C.toInt()
        aqi <= 100 -> "VERY POOR" to 0xFFFF3B3B.toInt()
        else -> "EXTREMELY POOR" to 0xFFB5179E.toInt()
    }

    @Volatile var gpsSpeed: Float? = null; private set     // m/s
    @Volatile private var gpsAt = 0L
    @Volatile var weather: Weather? = null; private set
    /** A GPS altitude in metres with good vertical accuracy (≤ 15 m), and when it came; null = none yet. */
    @Volatile var gpsAltitude: Double? = null; private set
    @Volatile private var gpsAltitudeAt = 0L
    /** True when gpsAltitude is above mean sea level (Android 14+); false = GPS ellipsoid height, which can differ by tens of metres. */
    @Volatile var gpsAltitudeIsMsl = false; private set
    fun freshGpsAltitude(maxAgeMs: Long = 60_000): Double? = gpsAltitude?.takeIf { SystemClock.elapsedRealtime() - gpsAltitudeAt < maxAgeMs }
    @Volatile private var lastFix: Location? = null
    @Volatile private var weatherAt = 0L
    private var lm: LocationManager? = null
    private var users = 0
    private var weatherUsers = 0

    fun hasLocation(c: Context) =
        ContextCompat.checkSelfPermission(c, android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(c, android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** GPS speed if it's recent (a few seconds), else null. */
    /** Where the phone last was (kept in memory only), for night mode. */
    fun lastLatLon(): Pair<Double, Double>? = lastFix?.let { it.latitude to it.longitude }

    fun freshGpsSpeed(): Float? = gpsSpeed?.takeIf { SystemClock.elapsedRealtime() - gpsAt < 5000 }

    private val listener = object : LocationListener {
        override fun onLocationChanged(l: Location) {
            if (l.provider == LocationManager.GPS_PROVIDER || lastFix == null || l.accuracy < (lastFix?.accuracy ?: 1e9f)) lastFix = l
            if (l.provider == LocationManager.GPS_PROVIDER && l.hasSpeed()) {
                // Standing still, GPS wanders a little: below ~2 km/h count it as 0.
                gpsSpeed = if (l.speed < 0.6f) 0f else l.speed
                // The fix's own time, not when it reached us: a late or cached fix counts as old.
                gpsAt = if (l.elapsedRealtimeNanos > 0) l.elapsedRealtimeNanos / 1_000_000 else SystemClock.elapsedRealtime()
            }
            if (l.provider == LocationManager.GPS_PROVIDER && l.hasAltitude()) {
                val vAcc = if (android.os.Build.VERSION.SDK_INT >= 26 && l.hasVerticalAccuracy()) l.verticalAccuracyMeters else Float.NaN
                // Above sea level where Android gives it (14+); else GPS altitude, which can differ by tens of metres.
                val msl = if (android.os.Build.VERSION.SDK_INT >= 34 && l.hasMslAltitude()) l.mslAltitudeMeters else null
                if (!vAcc.isNaN() && vAcc <= 15f) {
                    gpsAltitude = msl ?: l.altitude
                    gpsAltitudeIsMsl = msl != null
                    gpsAltitudeAt = if (l.elapsedRealtimeNanos > 0) l.elapsedRealtimeNanos / 1_000_000 else SystemClock.elapsedRealtime()
                }
            }
            maybeFetchWeather()
        }
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
        @Deprecated("Deprecated in Java") override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    }

    @SuppressLint("MissingPermission")
    /** [weather]: this user shows the area weather (Spaceship mode); the driving-state backup only needs GPS speed. */
    fun start(c: Context, weather: Boolean = true) {
        users++
        if (weather) weatherUsers++
        if (lm != null) { maybeFetchWeather(); return }
        if (!hasLocation(c)) return
        val m = c.applicationContext.getSystemService(LocationManager::class.java) ?: return
        lm = m
        for (p in listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER)) try {
            if (m.isProviderEnabled(p)) {
                m.requestLocationUpdates(p, 1000L, 0f, listener, Looper.getMainLooper())
                m.getLastKnownLocation(p)?.let { if (lastFix == null) lastFix = it }
            }
        } catch (_: Exception) {}
        maybeFetchWeather()
    }

    fun stop(weather: Boolean = true) {
        users = (users - 1).coerceAtLeast(0)
        if (weather) weatherUsers = (weatherUsers - 1).coerceAtLeast(0)
        if (users > 0) return
        try { lm?.removeUpdates(listener) } catch (_: Exception) {}
        lm = null; gpsSpeed = null
        // Nobody needs the position any more: don't keep it in memory.
        lastFix = null; gpsAltitude = null; gpsAltitudeAt = 0L
    }

    /** Layby's own service, which asks Open-Meteo (paid plan, key kept on the server) and shares answers per area. */
    private const val AREA_FN = "https://lbxoiugztewxuozsrwda.supabase.co/functions/v1/area-data"
    @Volatile private var fetching = false
    @Volatile private var fetchedLat = Double.NaN
    @Volatile private var fetchedLon = Double.NaN
    @Volatile private var failures = 0

    /**
     * Area weather and air: every 15 minutes, or sooner after moving more than 10 km; one request at a time;
     * only with a recent position (2 minutes); after a failure it waits 2, 4, 8… minutes (at most 15).
     */
    private fun maybeFetchWeather() {
        if (weatherUsers == 0) return   // nobody is showing it: no network call
        val l = lastFix ?: return
        val fixAge = if (l.elapsedRealtimeNanos > 0) SystemClock.elapsedRealtime() - l.elapsedRealtimeNanos / 1_000_000 else 0L
        if (fixAge > 2 * 60_000L || fetching) return
        val now = System.currentTimeMillis()
        val moved = if (fetchedLat.isNaN()) Float.MAX_VALUE else FloatArray(1).also {
            Location.distanceBetween(fetchedLat, fetchedLon, l.latitude, l.longitude, it) }[0]
        val due = now - weatherAt >= 15 * 60_000L || (moved > 10_000f && now - weatherAt >= 60_000L)
        if (!due) return
        weatherAt = now; fetching = true
        val lat = "%.2f".format(Locale.ROOT, l.latitude); val lon = "%.2f".format(Locale.ROOT, l.longitude)
        Net.io.execute {
            try {
                val r = JSONObject(get("$AREA_FN?lat=$lat&lon=$lon"))
                val w = r.getJSONObject("weather")
                val a = r.optJSONObject("air")
                val d = r.optJSONObject("daily")
                fun JSONObject?.num(k: String): Double? = this?.takeIf { it.has(k) && !it.isNull(k) }?.optDouble(k)?.takeIf { !it.isNaN() }
                weather = Weather(
                    tempC = w.num("temperature_2m") ?: Double.NaN, humidity = w.num("relative_humidity_2m")?.toInt(),
                    pressureHpa = w.num("surface_pressure") ?: Double.NaN, windKmh = w.num("wind_speed_10m") ?: Double.NaN,
                    code = w.num("weather_code")?.toInt() ?: -1, isDay = (w.num("is_day") ?: 1.0) == 1.0,
                    aqi = a.num("european_aqi")?.toInt(), pm25 = a.num("pm2_5"),
                    at = System.currentTimeMillis(),
                    validTime = w.optString("time").ifBlank { null }, aqiValidTime = a?.optString("time")?.ifBlank { null },
                    windFromDeg = w.num("wind_direction_10m"), gustKmh = w.num("wind_gusts_10m"), feelsC = w.num("apparent_temperature"),
                    dewC = w.num("dew_point_2m"), precipMm = w.num("precipitation"), cloudPct = w.num("cloud_cover")?.toInt(),
                    visibilityM = w.num("visibility"), uv = w.num("uv_index") ?: a.num("uv_index"),
                    pm10 = a.num("pm10"), no2 = a.num("nitrogen_dioxide"), ozone = a.num("ozone"),
                    sunrise = d?.optString("sunrise")?.ifBlank { null }, sunset = d?.optString("sunset")?.ifBlank { null },
                )
                fetchedLat = l.latitude; fetchedLon = l.longitude; failures = 0
            } catch (_: Exception) {
                // Try again after 2, 4, 8 minutes… (never more often than every 2, never waiting more than 15).
                failures++
                val wait = (2 * 60_000L shl (failures - 1).coerceAtMost(3)).coerceAtMost(15 * 60_000L)
                weatherAt = System.currentTimeMillis() - 15 * 60_000L + wait
            } finally { fetching = false }
        }
    }

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10000; c.readTimeout = 10000
        c.setRequestProperty("User-Agent", "Layby")
        return c.inputStream.bufferedReader().use { it.readText() }
    }
}
