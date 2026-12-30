package app.layby.core

import assertk.assertThat
import assertk.assertions.isEqualTo
import org.junit.jupiter.api.Test

class PremiumCodeTest {
    @Test fun translated() {
        assertThat(PremiumCode.normalize("PAGO A PLAZOS-C332-49EE-C806")).isEqualTo("LAYBY-C332-49EE-C806")
        assertThat(PremiumCode.normalize("C332-49EE-C806")).isEqualTo("LAYBY-C332-49EE-C806")
        assertThat(PremiumCode.normalize(" layby-c332-49ee-c806 ")).isEqualTo("LAYBY-C332-49EE-C806")
        assertThat(PremiumCode.normalize("LAYBY - C332 49EE C806.")).isEqualTo("LAYBY-C332-49EE-C806")
        assertThat(PremiumCode.normalize("LAYBY-TEST-0000-0001")).isEqualTo("LAYBY-TEST-0000-0001")
    }
    @Test fun otherInputStaysAsTyped() {
        assertThat(PremiumCode.normalize("abc")).isEqualTo("ABC")
    }
}
