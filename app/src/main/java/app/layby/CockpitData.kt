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
        val tempC: Double, val humidity: Int, val pressureHpa: Double, val windKmh: Double,
        val code: Int, val isDay: Boolean, val aqi: Int?, val pm25: Double?, val at: Long,
        /** The provider's valid time for these values (ISO, GMT), not when we fetched them. */
        val validTime: String? = null, val aqiValidTime: String? = null,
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
    fun freshGpsAltitude(maxAgeMs: Long = 60_000): Double? = gpsAltitude?.takeIf { SystemClock.elapsedRealtime() - gpsAltitudeAt < maxAgeMs }
    @Volatile private var lastFix: Location? = null
    @Volatile private var weatherAt = 0L
    private var lm: LocationManager? = null
    private var users = 0

    fun hasLocation(c: Context) =
        ContextCompat.checkSelfPermission(c, android.Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED ||
            ContextCompat.checkSelfPermission(c, android.Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED

    /** GPS speed if it's recent (a few seconds), else null. */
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
                if (!vAcc.isNaN() && vAcc <= 15f) { gpsAltitude = msl ?: l.altitude; gpsAltitudeAt = SystemClock.elapsedRealtime() }
            }
            maybeFetchWeather()
        }
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
        @Deprecated("Deprecated in Java") override fun onStatusChanged(provider: String?, status: Int, extras: Bundle?) {}
    }

    @SuppressLint("MissingPermission")
    fun start(c: Context) {
        users++
        if (users > 1) { maybeFetchWeather(); return }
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

    fun stop() {
        users = (users - 1).coerceAtLeast(0)
        if (users > 0) return
        try { lm?.removeUpdates(listener) } catch (_: Exception) {}
        lm = null; gpsSpeed = null
    }

    /** At most every 15 minutes, and only with a position. */
    private fun maybeFetchWeather() {
        val l = lastFix ?: return
        val now = System.currentTimeMillis()
        if (now - weatherAt < 15 * 60_000L) return
        weatherAt = now
        val lat = "%.2f".format(Locale.ROOT, l.latitude); val lon = "%.2f".format(Locale.ROOT, l.longitude)
        Net.io.execute {
            try {
                val w = JSONObject(get("https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
                    "&current=temperature_2m,relative_humidity_2m,surface_pressure,wind_speed_10m,weather_code,is_day&wind_speed_unit=kmh")).getJSONObject("current")
                val a = try {
                    JSONObject(get("https://air-quality-api.open-meteo.com/v1/air-quality?latitude=$lat&longitude=$lon&current=european_aqi,pm2_5")).getJSONObject("current")
                } catch (_: Exception) { null }
                weather = Weather(
                    tempC = w.optDouble("temperature_2m"), humidity = w.optInt("relative_humidity_2m"),
                    pressureHpa = w.optDouble("surface_pressure"), windKmh = w.optDouble("wind_speed_10m"),
                    code = w.optInt("weather_code", -1), isDay = w.optInt("is_day", 1) == 1,
                    aqi = a?.takeIf { it.has("european_aqi") && !it.isNull("european_aqi") }?.optInt("european_aqi"),
                    pm25 = a?.takeIf { it.has("pm2_5") && !it.isNull("pm2_5") }?.optDouble("pm2_5"),
                    at = System.currentTimeMillis(),
                    validTime = w.optString("time").ifBlank { null }, aqiValidTime = a?.optString("time")?.ifBlank { null },
                )
            } catch (_: Exception) { weatherAt = 0L.coerceAtLeast(System.currentTimeMillis() - 13 * 60_000L) } // retry in ~2 min
        }
    }

    private fun get(url: String): String {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10000; c.readTimeout = 10000
        c.setRequestProperty("User-Agent", "Layby")
        return c.inputStream.bufferedReader().use { it.readText() }
    }
}
