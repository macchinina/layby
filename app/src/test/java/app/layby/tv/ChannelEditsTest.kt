package app.layby.tv

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

class ChannelEditsTest {
    private fun arrange(list: List<String>, hidden: Set<String> = emptySet(), orders: Map<String, List<String>> = emptyMap()) =
        ChannelEdits.arrange(list, { it }, { it in hidden }, orders)

    @Test fun nothingEditedKeepsPlaylistOrder() = assertEquals(listOf("a", "b", "c"), arrange(listOf("a", "b", "c")))

    @Test fun hiddenAreLeftOut() = assertEquals(listOf("a", "c"), arrange(listOf("a", "b", "c"), hidden = setOf("b")))

    @Test fun movedComeFirstInChosenOrderRestAfter() =
        assertEquals(listOf("c", "a", "b", "d"), arrange(listOf("a", "b", "c", "d"), orders = mapOf("IT" to listOf("c", "a"))))

    @Test fun movedButHiddenStaysHidden() =
        assertEquals(listOf("a", "b"), arrange(listOf("a", "b", "c"), hidden = setOf("c"), orders = mapOf("IT" to listOf("c"))))

    @Test fun orderKeysNoLongerInPlaylistAreIgnored() =
        assertEquals(listOf("b", "a"), arrange(listOf("a", "b"), orders = mapOf("IT" to listOf("gone", "b"))))
}
