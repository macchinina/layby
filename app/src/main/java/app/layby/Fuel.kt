package app.layby

import android.annotation.SuppressLint
import android.content.Context
import android.location.Geocoder
import android.location.Location
import android.location.LocationManager
import app.layby.core.FuelKinds
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

/**
 * Fuel prices in Italy (5.0) from the Ministry's open data (MIMIT, IODL 2.0) and, since 6.2, in France
 * (prix-carburants, Licence Ouverte 2.0), loaded on Layby's server; Spain is read on the phone (see [SpainFuel]).
 * The phone sends only the fuel, self/served and a position rounded to about 1 km; nothing is stored about it.
 */
object Fuel {
    private const val FN = "https://lbxoiugztewxuozsrwda.supabase.co/rest/v1/rpc/fuel_nearby"

    data class Station(val name: String, val brand: String, val address: String, val comune: String, val fuel: String,
                       val price: Double, val km: Double, val lat: Double, val lon: Double, val reportedAt: String?, val country: String = "IT")
    data class Result(val stations: List<Station>, val extracted: String?)

    fun names() = mapOf("benzina" to tr("Petrol"), "gasolio" to tr("Diesel"), "gpl" to tr("LPG"), "metano" to tr("CNG (methane)"), "gnl" to tr("LNG"))

    fun kind(c: Context): String = Prefs.sp(c).getString(FuelKinds.PREF, null)?.takeIf { it in FuelKinds.ALL }
        ?: Prefs.sp(c).getString("fuel_kind_hint", null) ?: "benzina"
    fun self(c: Context) = Prefs.sp(c).getBoolean(FuelKinds.SELF, true)
    fun unit(kind: String) = if (FuelKinds.perKilo(kind)) "€/kg" else "€/l"

    /** The phone's last position from any provider, if location is allowed. */
    @SuppressLint("MissingPermission")
    fun here(c: Context): Location? {
        val p = app.layby.core.Permissions.all().firstOrNull { it.id == "location" } ?: return null
        if (app.layby.core.Permissions.status(c, p) != app.layby.core.Permissions.Status.GRANTED) return null
        val lm = c.getSystemService(LocationManager::class.java) ?: return null
        return listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            .mapNotNull { try { lm.getLastKnownLocation(it) } catch (_: Exception) { null } }.maxByOrNull { it.time }
            ?.takeIf { System.currentTimeMillis() - it.time < 2 * 3_600_000L } // an old position would show another town's prices
    }

    /** A town typed by the user, found with the phone's own geocoder. Off the main thread. */
    @Suppress("DEPRECATION")
    fun place(c: Context, town: String): Pair<Double, Double>? = try {
        // 6.2: Italy, France or Spain. A bare name is looked up as typed; the first match inside those countries wins.
        Geocoder(c, Locale.getDefault()).getFromLocationName(town, 5)?.firstOrNull { FuelKinds.covered(it.latitude, it.longitude) }?.let { it.latitude to it.longitude }
            ?: Geocoder(c, Locale.ITALY).getFromLocationName("$town, Italia", 1)?.firstOrNull()?.let { it.latitude to it.longitude }
    } catch (_: Exception) { null }

    private var cacheKey = ""; private var cacheAt = 0L; private var cache: Result? = null

    /** Off the main thread. Throws when the server can't be reached. */
    fun nearby(lat: Double, lon: Double, kind: String, self: Boolean, radiusKm: Int = 10, c: Context? = null): Result {
        val la = FuelKinds.coarse(lat); val lo = FuelKinds.coarse(lon)
        // Spain: read on the phone from the ministry, by province (its server refuses cloud servers like Layby's).
        if (c != null && FuelKinds.inSpain(la, lo)) SpainFuel.province(c, la, lo)?.let { return SpainFuel.nearby(it, lat, lon, kind, radiusKm) }
        val key = "$la|$lo|$kind|$self|$radiusKm"
        if (key == cacheKey && System.currentTimeMillis() - cacheAt < 10 * 60_000) cache?.let { return it }
        val conn = URL(FN).openConnection() as HttpURLConnection
        conn.requestMethod = "POST"; conn.doOutput = true; conn.connectTimeout = 12_000; conn.readTimeout = 15_000
        conn.setRequestProperty("apikey", Premium.KEY)
        conn.setRequestProperty("Content-Type", "application/json")
        conn.outputStream.use {
            it.write(JSONObject().put("p_lat", la).put("p_lon", lo).put("p_kind", kind).put("p_self", self).put("p_radius_km", radiusKm).toString().toByteArray())
        }
        val a = try {
            if (conn.responseCode !in 200..299) throw java.io.IOException("fuel ${conn.responseCode}")
            JSONArray(conn.inputStream.bufferedReader().use { it.readText() })
        } finally { conn.disconnect() }
        var extracted: String? = null
        val list = (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            extracted = o.optString("extracted").ifBlank { null }
            Station(o.optString("name").trim(), o.optString("brand").trim(), o.optString("address").trim(), o.optString("comune").trim(),
                o.optString("fuel"), o.optDouble("price"), o.optDouble("km"), o.optDouble("lat"), o.optDouble("lon"), o.optString("reported_at").ifBlank { null },
                FuelKinds.countryOfStation(o.optLong("station_id")))
        }
        return Result(list, extracted).also { cache = it; cacheKey = key; cacheAt = System.currentTimeMillis() }
    }

    fun title(s: Station) = s.brand.takeIf { it.isNotBlank() && !it.equals("Pompe Bianche", true) } ?: s.name.ifBlank { tr("Independent") }

    /** "21/12" from the reported time. */
    fun day(s: Station): String? = s.reportedAt?.let { Regex("""\d{4}-(\d{2})-(\d{2})""").find(it)?.let { m -> "${m.groupValues[2]}/${m.groupValues[1]}" } }

    fun price(v: Double) = String.format(Locale.getDefault(), "%.3f", v)
}
