package app.layby.core

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import org.junit.jupiter.api.Test

class ClockGridTest {
    @Test fun defaultFillsTheGridWithoutOverlaps() {
        val l = ClockGrid.DEFAULT
        assertThat(l.all { ClockGrid.inside(it) }).isTrue()
        for (i in l.indices) for (j in i + 1 until l.size) assertThat(l[i].overlaps(l[j])).isFalse()
        assertThat(l.sumOf { it.w * it.h }).isEqualTo(ClockGrid.COLS * ClockGrid.ROWS)
    }

    @Test fun roundTrip() {
        assertThat(ClockGrid.decode(ClockGrid.encode(ClockGrid.DEFAULT))).isEqualTo(ClockGrid.DEFAULT)
    }

    @Test fun badSavesAreCleaned() {
        // unknown widget, outside the grid, overlapping the clock, duplicate
        val l = ClockGrid.decode("clock,0,0;nope,1,1;music,6,3;date,1,1;clock,4,2;temp,7,3")
        assertThat(l.map { it.id }).isEqualTo(listOf("clock", "temp"))
    }

    @Test fun noRoomMeansNull() {
        assertThat(ClockGrid.add(ClockGrid.DEFAULT, "temp")).isNull()
        assertThat(ClockGrid.add(emptyList(), "temp")).isNotNull()
    }

    @Test fun moveKeepsInsideAndRefusesOverlap() {
        val l = listOf(ClockGrid.Place("clock", 0, 0))
        // tapping the last cell puts the 4×2 clock as far right and down as it fits
        assertThat(ClockGrid.moveTo(l, "clock", 7, 3)!!.single()).isEqualTo(ClockGrid.Place("clock", 4, 2))
        val two = l + ClockGrid.Place("music", 4, 0)
        assertThat(ClockGrid.moveTo(two, "music", 1, 0)).isNull()
        assertThat(ClockGrid.moveTo(two, "music", 0, 2)).isNotNull()
    }

    @Test fun gridOnlyWithALayout() {
        assertThat(ClockGrid.usesGrid("grid", "")).isFalse()
        assertThat(ClockGrid.usesGrid("classic", ClockGrid.encode(ClockGrid.DEFAULT))).isFalse()
        assertThat(ClockGrid.usesGrid("grid", ClockGrid.encode(ClockGrid.DEFAULT))).isTrue()
    }
}
