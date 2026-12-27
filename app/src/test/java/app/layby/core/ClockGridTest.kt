package app.layby.core

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNotNull
import assertk.assertions.isNull
import assertk.assertions.isTrue
import org.junit.jupiter.api.Test

class ClockGridTest {
    @Test fun defaultFitsWithRoomToSpare() {
        val l = ClockGrid.DEFAULT
        assertThat(l.all { ClockGrid.inside(it) }).isTrue()
        for (i in l.indices) for (j in i + 1 until l.size) assertThat(l[i].overlaps(l[j])).isFalse()
        assertThat(l.sumOf { it.w * it.h }).isEqualTo(ClockGrid.COLS * ClockGrid.ROWS - 10)
    }

    @Test fun tallPlayerFitsOnlyFullHeight() {
        assertThat(ClockGrid.kind("player")!!.h).isEqualTo(ClockGrid.ROWS)
        assertThat(ClockGrid.decode("player,6,0").single()).isEqualTo(ClockGrid.Place("player", 6, 0))
        assertThat(ClockGrid.decode("player,6,1")).isEqualTo(emptyList())
        // next to the ready layout: the two free columns on the right
        assertThat(ClockGrid.add(ClockGrid.DEFAULT, "player")).isNull()
        assertThat(ClockGrid.add(ClockGrid.DEFAULT.filter { it.id != "weather" }, "player")!!.last()).isEqualTo(ClockGrid.Place("player", 6, 0))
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
        val full = ClockGrid.DEFAULT + listOf(ClockGrid.Place("speed", 2, 2), ClockGrid.Place("eta", 4, 2), ClockGrid.Place("score", 6, 2),
            ClockGrid.Place("energy", 4, 3), ClockGrid.Place("match", 6, 3))
        assertThat(ClockGrid.add(full, "temp")).isNull()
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

    @Test fun dropShiftsByOneRowOverItsOwnCells() {
        // the 4×2 clock moves down one row: only the row below must be free, its own row counts as free
        val l = listOf(ClockGrid.Place("clock", 0, 0))
        assertThat(ClockGrid.drop(l, "clock", 0, 1).list!!.single()).isEqualTo(ClockGrid.Place("clock", 0, 1))
        assertThat(ClockGrid.drop(l, "clock", 1, 0).list!!.single()).isEqualTo(ClockGrid.Place("clock", 1, 0))
    }

    @Test fun dropOnAnotherWidgetSwaps() {
        val l = listOf(ClockGrid.Place("turns", 4, 0), ClockGrid.Place("weather", 6, 0))
        val d = ClockGrid.drop(l, "turns", 6, 0)
        assertThat(d.swapped).isEqualTo("weather")
        assertThat(d.list!!.toSet()).isEqualTo(setOf(ClockGrid.Place("turns", 6, 0), ClockGrid.Place("weather", 4, 0)))
    }

    @Test fun dropOverTwoWidgetsSaysWho() {
        val l = listOf(ClockGrid.Place("clock", 0, 0), ClockGrid.Place("date", 0, 2), ClockGrid.Place("trip", 2, 2),
            ClockGrid.Place("music", 4, 0), ClockGrid.Place("speed", 4, 1), ClockGrid.Place("eta", 6, 1),
            ClockGrid.Place("score", 4, 2), ClockGrid.Place("match", 6, 2), ClockGrid.Place("energy", 0, 3),
            ClockGrid.Place("temp", 2, 3),
            ClockGrid.Place("compass", 3, 3))
        val d = ClockGrid.drop(l, "clock", 0, 2)
        assertThat(d.list).isNull()
        assertThat(d.blockers.toSet()).isEqualTo(setOf("date", "trip", "energy", "temp", "compass"))
    }
}
