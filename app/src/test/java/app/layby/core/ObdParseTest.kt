package app.layby.core

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import org.junit.jupiter.api.Test

class ObdParseTest {
    @Test fun revsCoolantThrottle() {
        assertThat(ObdParse.value("0C", "410C1AF8\r\r>")!!.v).isEqualTo(1726.0)
        assertThat(ObdParse.value("0C", "41 0C 1A F8 \r>")!!.v).isEqualTo(1726.0)
        assertThat(ObdParse.value("05", "SEARCHING...\r41057B\r>")!!.v).isEqualTo(83.0)
        assertThat(ObdParse.value("11", "4111FF>")!!.v).isEqualTo(100.0)
        assertThat(ObdParse.value("46", "014641461E>")!!.v).isEqualTo(-10.0) // with the command echoed
    }

    @Test fun missingOrCut() {
        assertThat(ObdParse.value("0C", "NO DATA\r>")).isNull()
        assertThat(ObdParse.value("0C", "410C1A>")).isNull()
        assertThat(ObdParse.unsupported("NO DATA\r\r>")).isTrue()
        assertThat(ObdParse.unsupported("?\r>")).isTrue()
        assertThat(ObdParse.unsupported("410C1AF8>")).isFalse()
    }

    @Test fun voltage() {
        assertThat(ObdParse.volts("12.6V\r>")).isEqualTo(12.6)
        assertThat(ObdParse.volts("ATRV\r14.2V>")).isEqualTo(14.2)
        assertThat(ObdParse.volts("?>")).isNull()
    }

    @Test fun onlyReading() {
        assertThat(ObdParse.allowed("010C")).isTrue()
        assertThat(ObdParse.allowed("ATZ")).isTrue()
        assertThat(ObdParse.allowed("04")).isFalse()      // clear trouble codes: never
        assertThat(ObdParse.allowed("2E F1 90")).isFalse() // write data: never
        assertThat(ObdParse.allowed("ATSH7E0")).isFalse()
    }
}
