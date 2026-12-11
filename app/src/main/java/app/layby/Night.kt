package app.layby

import android.content.Context
import android.location.LocationManager
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.sin

/**
 * Night mode for the car screen and the cockpit: darker, softer colours after dark where you're driving.
 * "Automatic" follows the sun at the phone's last known position (no internet needed); without a position it
 * uses the clock (20:00–07:00). It can also be fixed to day or night in Help & settings.
 */
object Night {
    const val AUTO = 0; const val DAY = 1; const val NIGHT = 2

    fun mode(c: Context): Int = Prefs.sp(c).getInt("night_mode", AUTO)
    fun setMode(c: Context, m: Int) { Prefs.sp(c).edit().putInt("night_mode", m).apply(); listeners.forEach { it() } }

    /** Told when the setting changes (the car screen re-checks every minute anyway). */
    val listeners = java.util.concurrent.CopyOnWriteArrayList<() -> Unit>()

    fun isNight(c: Context): Boolean = when (mode(c)) {
        DAY -> false
        NIGHT -> true
        else -> where(c)?.let { (lat, lon) -> sunElevation(lat, lon, System.currentTimeMillis()) < -3.0 }
            ?: Calendar.getInstance().get(Calendar.HOUR_OF_DAY).let { it >= 20 || it < 7 }
    }

    /** The phone's last known position (only if location is already allowed; nothing is asked or sent). */
    // The last known position, asked of Android at most every 10 minutes (the launchpad asks every second).
    private var whereAt = 0L
    private var whereCached: Pair<Double, Double>? = null

    private fun where(c: Context): Pair<Double, Double>? {
        CockpitData.lastLatLon()?.let { return it }
        val now = android.os.SystemClock.elapsedRealtime()
        if (whereAt != 0L && now - whereAt < 600_000) return whereCached
        whereAt = now
        whereCached = whereNow(c)
        return whereCached
    }

    private fun whereNow(c: Context): Pair<Double, Double>? {
        if (!CockpitData.hasLocation(c)) return null
        return try {
            val lm = c.getSystemService(LocationManager::class.java)
            listOf(LocationManager.PASSIVE_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.GPS_PROVIDER)
                .mapNotNull { p -> try { @Suppress("MissingPermission") lm.getLastKnownLocation(p) } catch (_: Exception) { null } }
                .maxByOrNull { it.time }?.let { it.latitude to it.longitude }
        } catch (_: Exception) { null }
    }

    /** The sun's height above the horizon in degrees (NOAA's simplified formulas; accurate to well under a degree). */
    fun sunElevation(lat: Double, lon: Double, timeMs: Long): Double {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = timeMs }
        val day = cal.get(Calendar.DAY_OF_YEAR)
        val hours = cal.get(Calendar.HOUR_OF_DAY) + cal.get(Calendar.MINUTE) / 60.0 + cal.get(Calendar.SECOND) / 3600.0
        val g = 2 * PI / 365.0 * (day - 1 + (hours - 12) / 24)
        val eqTime = 229.18 * (0.000075 + 0.001868 * cos(g) - 0.032077 * sin(g) - 0.014615 * cos(2 * g) - 0.040849 * sin(2 * g))
        val decl = 0.006918 - 0.399912 * cos(g) + 0.070257 * sin(g) - 0.006758 * cos(2 * g) + 0.000907 * sin(2 * g) -
            0.002697 * cos(3 * g) + 0.00148 * sin(3 * g)
        val trueSolarMin = hours * 60 + eqTime + 4 * lon
        val ha = Math.toRadians(trueSolarMin / 4 - 180)
        val la = Math.toRadians(lat)
        return Math.toDegrees(asin(sin(la) * sin(decl) + cos(la) * cos(decl) * cos(ha)))
    }
}
