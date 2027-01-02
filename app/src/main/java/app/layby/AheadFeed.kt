package app.layby

import android.content.Context
import app.layby.core.Ahead
import app.layby.core.FuelKinds
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * 5.0 Clock screen: the stops ahead (next fuel station, next motorway service area) while driving in Italy, from
 * Layby's server (MIMIT open data). Only when the user turned it on (Settings › Your car › While driving). Sends a
 * position rounded to about 1 km, the heading rounded to 10°, the fuel and self/served; nothing is stored.
 */
object AheadFeed {
    private const val FN = "https://lbxoiugztewxuozsrwda.supabase.co/rest/v1/rpc/fuel_ahead"
    @Volatile var stops: List<Ahead.Stop> = emptyList(); private set
    @Volatile private var busy = false
    private var qLat: Double? = null; private var qLon: Double? = null; private var qHeading: Double? = null; private var qAt = 0L

    /** For the guide pictures on the emulator only. */
    @Volatile private var demoShown: List<Ahead.Shown>? = null
    internal fun demo() {
        demoShown = listOf(Ahead.Shown(Ahead.Stop("Q8", "Fiano Romano", false, 1.789, 0.0, 0.0), 3.2),
            Ahead.Shown(Ahead.Stop("Area di servizio Flaminia Est", "Roma", true, 1.899, 0.0, 0.0), 14.0))
    }

    /** Call often (every couple of seconds) while the Clock screen shows; asks the server only when it should. */
    fun tick(c: Context) {
        val (lat, lon, heading) = CockpitData.course() ?: return
        if (!FuelKinds.inItaly(lat, lon) && !FuelKinds.inFrance(lat, lon)) { stops = emptyList(); return } // stops ahead: Italy and France (Spain's data isn't on Layby's server)
        if (busy) return
        val now = System.currentTimeMillis()
        if (!Ahead.refetch(qLat, qLon, qHeading, qAt, lat, lon, heading, now)) return
        busy = true; qLat = lat; qLon = lon; qHeading = heading; qAt = now
        val kind = Fuel.kind(c); val self = Fuel.self(c)
        Net.io.execute {
            try { stops = fetch(FuelKinds.coarse(lat), FuelKinds.coarse(lon), Math.round(heading / 10.0) * 10.0, kind, self) }
            catch (_: Exception) {} finally { busy = false }
        }
    }

    /** What to show now: live distances from the car, passed stops dropped. */
    fun shown(): List<Ahead.Shown> {
        demoShown?.let { return it }
        val now = System.currentTimeMillis()
        // No course for a moment (slow traffic, a tunnel, a GPS gap): keep what was on screen for a minute rather
        // than making the card blink away and back.
        val (lat, lon, heading) = CockpitData.course() ?: return if (now - lastAt < 60_000) last else emptyList()
        fast = Ahead.fast(fast, CockpitData.freshGpsSpeed() ?: 0f) // motorway speed, with some slack
        val r = Ahead.shown(stops, lat, lon, heading, fast, last.map { it.stop }.toSet())
        last = r; lastAt = now
        return r
    }
    @Volatile private var last: List<Ahead.Shown> = emptyList()
    @Volatile private var lastAt = 0L
    @Volatile private var fast = false
    private fun fetch(lat: Double, lon: Double, heading: Double, kind: String, self: Boolean): List<Ahead.Stop> {
        val conn = URL(FN).openConnection() as HttpURLConnection
        conn.requestMethod = "POST"; conn.doOutput = true; conn.connectTimeout = 10_000; conn.readTimeout = 12_000
        conn.setRequestProperty("apikey", Premium.KEY)
        conn.setRequestProperty("Content-Type", "application/json")
        conn.outputStream.use {
            it.write(JSONObject().put("p_lat", lat).put("p_lon", lon).put("p_heading", heading).put("p_kind", kind).put("p_self", self).toString().toByteArray())
        }
        val a = try {
            if (conn.responseCode !in 200..299) throw java.io.IOException("ahead ${conn.responseCode}")
            JSONArray(conn.inputStream.bufferedReader().use { it.readText() })
        } finally { conn.disconnect() }
        return (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            val motorway = o.optString("road").startsWith("Autostrad", ignoreCase = true)
            val brand = o.optString("brand").trim(); val name = o.optString("name").trim()
            val title = if (motorway) name.ifBlank { brand } else brand.takeIf { it.isNotBlank() && !it.equals("Pompe Bianche", true) } ?: name
            Ahead.Stop(title.ifBlank { tr("Fuel station") }, o.optString("comune").trim(), motorway,
                o.optDouble("price").takeIf { !it.isNaN() }, o.optDouble("lat"), o.optDouble("lon"))
        }
    }
}
