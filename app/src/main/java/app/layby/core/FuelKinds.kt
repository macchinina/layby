package app.layby.core

import kotlin.math.round

/** Fuel prices (5.0): the standard fuels MIMIT publishes, compared only with the same fuel and the same service. */
object FuelKinds {
    val ALL = listOf("benzina", "gasolio", "gpl", "metano", "gnl")
    const val PREF = "fuel_kind"
    const val SELF = "fuel_self"

    /** Methane and LNG are sold by the kilo, the rest by the litre. */
    fun perKilo(kind: String) = kind == "metano" || kind == "gnl"

    /** The car's own fuel list (EnergyProfile) suggests one; null when it doesn't say. */
    fun fromCar(diesel: Boolean, lpg: Boolean, cng: Boolean, lng: Boolean, petrol: Boolean): String? = when {
        diesel -> "gasolio"
        lpg -> "gpl"   // bi-fuel cars usually fill up with the cheaper gas
        cng -> "metano"
        lng -> "gnl"
        petrol -> "benzina"
        else -> null
    }

    /** About 1 km: the server never gets the exact position. */
    fun coarse(v: Double) = round(v * 100.0) / 100.0

    /** Mostly Italy: MIMIT covers only Italian stations. */
    fun inItaly(lat: Double, lon: Double) = lat in 35.4..47.2 && lon in 6.5..18.6
    fun inFrance(lat: Double, lon: Double) = lat in 41.3..51.2 && lon in -5.2..9.6
    /** Spain with the Balearic and Canary Islands. */
    fun inSpain(lat: Double, lon: Double) = (lat in 35.9..43.9 && lon in -9.4..4.4) || (lat in 27.6..29.5 && lon in -18.2..-13.3)

    /** 6.2: where Layby has station prices (Italy, France, Spain); a rough box, the server finds what is really near. */
    fun covered(lat: Double, lon: Double) = inItaly(lat, lon) || inFrance(lat, lon) || inSpain(lat, lon)

    /** The country of a station from the server, by its id range (Italy as is, France + 100 000 000, Spain + 200 000 000). */
    fun countryOfStation(id: Long) = when { id >= 200_000_000L -> "ES"; id >= 100_000_000L -> "FR"; else -> "IT" }
}
