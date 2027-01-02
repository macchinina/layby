package app.layby.core

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import org.junit.jupiter.api.Test

class FuelKindsTest {
    @Test fun coarsePositionOnly() {
        assertThat(FuelKinds.coarse(42.30871)).isEqualTo(42.31)
        assertThat(FuelKinds.coarse(12.4149)).isEqualTo(12.41)
    }

    @Test fun kindsAndUnits() {
        assertThat(FuelKinds.perKilo("metano")).isTrue()
        assertThat(FuelKinds.perKilo("benzina")).isFalse()
        assertThat(FuelKinds.fromCar(diesel = true, lpg = false, cng = false, lng = false, petrol = false)).isEqualTo("gasolio")
        assertThat(FuelKinds.fromCar(diesel = false, lpg = true, cng = false, lng = false, petrol = true)).isEqualTo("gpl")
        assertThat(FuelKinds.fromCar(diesel = false, lpg = false, cng = false, lng = false, petrol = false)).isNull()
        assertThat(FuelKinds.inItaly(42.3, 12.4)).isTrue()
        assertThat(FuelKinds.inItaly(43.73, 7.42)).isTrue() // Monaco sits inside the box; the server then finds Ligurian stations
        assertThat(FuelKinds.inItaly(48.85, 2.35)).isFalse()
    }

    @Test fun countriesCovered() {
        assertThat(FuelKinds.covered(48.85, 2.35)).isTrue()   // Paris
        assertThat(FuelKinds.covered(40.42, -3.70)).isTrue()  // Madrid
        assertThat(FuelKinds.covered(28.12, -15.43)).isTrue() // Las Palmas
        assertThat(FuelKinds.covered(52.52, 13.40)).isFalse() // Berlin
        assertThat(FuelKinds.inSpain(48.85, 2.35)).isFalse()
    }

    @Test fun stationCountryFromId() {
        assertThat(FuelKinds.countryOfStation(54321)).isEqualTo("IT")
        assertThat(FuelKinds.countryOfStation(100_000_000L + 25115001)).isEqualTo("FR")
        assertThat(FuelKinds.countryOfStation(200_000_000L + 4375)).isEqualTo("ES")
    }
}
