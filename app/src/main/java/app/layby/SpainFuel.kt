package app.layby

import android.content.Context
import android.location.Geocoder
import android.util.JsonReader
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Fuel prices in Spain (6.2), read by the phone itself from the Spanish Ministry for the Ecological Transition's open
 * data, one province at a time. The ministry's server refuses requests from cloud servers, so Layby's server can't
 * load them; a phone in Spain can. The phone sends the ministry only the province number (the first two digits of the
 * Spanish postal code), never its position: distances are worked out on the phone. Read as a stream, one station at
 * a time, and kept for an hour.
 */
object SpainFuel {
    private const val BASE = "https://sedeaplicaciones.minetur.gob.es/ServiciosRESTCarburantes/PreciosCarburantes/EstacionesTerrestres/FiltroProvincia/"

    private class Row(val brand: String, val address: String, val town: String, val lat: Double, val lon: Double, val prices: Map<String, Pair<String, Double>>)

    @Volatile private var cache: Pair<String, Pair<Long, List<Row>>>? = null
    @Volatile private var fecha: String? = null

    /** The province from the position, on the phone: "28" for Madrid. Null outside Spain. */
    fun province(c: Context, lat: Double, lon: Double): String? = try {
        @Suppress("DEPRECATION")
        // Several results: the first one often has no postal code on motorways and in the countryside.
        Geocoder(c, Locale.getDefault()).getFromLocation(lat, lon, 5)?.firstNotNullOfOrNull { a ->
            a.takeIf { it.countryCode.equals("ES", true) }?.postalCode?.takeIf { it.length == 5 && it.all(Char::isDigit) }?.take(2) }
    } catch (_: Exception) { null }

    fun nearby(prov: String, lat: Double, lon: Double, kind: String, radiusKm: Int): Fuel.Result {
        val rows = rows(prov)
        val out = rows.mapNotNull { r ->
            val best = r.prices.entries.filter { it.value.first == kind && it.value.second in 0.3..5.0 }.minByOrNull { it.value.second } ?: return@mapNotNull null
            val d = km(lat, lon, r.lat, r.lon)
            if (d > radiusKm) null else Fuel.Station(r.brand, r.brand, r.address, r.town, best.key, best.value.second, Math.round(d * 10) / 10.0, r.lat, r.lon, null, "ES")
        }.sortedWith(compareBy({ it.price }, { it.km })).take(25)
        return Fuel.Result(out, fecha)
    }

    private fun rows(prov: String): List<Row> {
        cache?.let { (p, v) -> if (p == prov && System.currentTimeMillis() - v.first < 3600_000) return v.second }
        val conn = URL(BASE + prov).openConnection() as HttpURLConnection
        conn.connectTimeout = 12_000; conn.readTimeout = 30_000
        conn.setRequestProperty("Accept", "application/json")
        val list = ArrayList<Row>()
        try {
            if (conn.responseCode !in 200..299) throw java.io.IOException("spain ${conn.responseCode}")
            JsonReader(conn.inputStream.bufferedReader()).use { r ->
                r.beginObject()
                while (r.hasNext()) when (r.nextName()) {
                    "Fecha" -> fecha = r.nextString().substringBefore(' ').split('/').let { if (it.size == 3) "${it[2]}-${it[1]}-${it[0]}" else null }
                    "ListaEESSPrecio" -> { r.beginArray(); while (r.hasNext()) station(r)?.let { list += it }; r.endArray() }
                    else -> r.skipValue()
                }
                r.endObject()
            }
        } finally { conn.disconnect() }
        cache = prov to (System.currentTimeMillis() to list)
        return list
    }

    private val FUELS = mapOf(
        "Precio Gasoleo A" to ("Gasóleo A" to "gasolio"), "Precio Gasóleo A" to ("Gasóleo A" to "gasolio"),
        "Precio Gasolina 95 E5" to ("Gasolina 95 E5" to "benzina"), "Precio Gasolina 95 E10" to ("Gasolina 95 E10" to "benzina"),
        "Precio Gasolina 98 E5" to ("Gasolina 98 E5" to "benzina"), "Precio Gases licuados del petróleo" to ("GLP" to "gpl"),
        "Precio Gas Natural Comprimido" to ("GNC" to "metano"), "Precio Gas Natural Licuado" to ("GNL" to "gnl"),
    )

    private fun station(r: JsonReader): Row? {
        var brand = ""; var address = ""; var town = ""; var lat = Double.NaN; var lon = Double.NaN; var publicSale = true
        val prices = HashMap<String, Pair<String, Double>>()
        r.beginObject()
        while (r.hasNext()) {
            val n = r.nextName()
            if (r.peek() == android.util.JsonToken.NULL) { r.nextNull(); continue }
            when (n) {
                "Rótulo" -> brand = r.nextString().trim()
                "Dirección" -> address = r.nextString().trim()
                "Localidad" -> town = r.nextString().trim()
                "Latitud" -> lat = num(r.nextString())
                "Longitud (WGS84)" -> lon = num(r.nextString())
                "Tipo Venta" -> publicSale = r.nextString() == "P"
                else -> {
                    val f = FUELS[n]
                    if (f != null) { val p = num(r.nextString()); if (p > 0) prices[f.first] = f.second to p } else r.skipValue()
                }
            }
        }
        r.endObject()
        if (!publicSale || lat.isNaN() || lon.isNaN() || prices.isEmpty()) return null
        return Row(brand, address, town, lat, lon, prices)
    }

    private fun num(s: String) = s.trim().replace(',', '.').toDoubleOrNull() ?: Double.NaN

    private fun km(a: Double, b: Double, c: Double, d: Double): Double {
        val r = Math.toRadians(c - a) / 2; val s = Math.toRadians(d - b) / 2
        return 6371 * 2 * asin(sqrt(sin(r).pow(2) + cos(Math.toRadians(a)) * cos(Math.toRadians(c)) * sin(s).pow(2)))
    }
}
