package app.layby

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isNull
import org.junit.jupiter.api.Test

/** Which announced texts look like "Artist - Title" and are looked up for a cover. */
class SongArtTest {
    @Test fun artistAndTitle() { assertThat(SongArt.split("TAYLOR SWIFT - PATIENT ZERO")).isEqualTo("TAYLOR SWIFT" to "PATIENT ZERO") }
    @Test fun enDash() { assertThat(SongArt.split("Måneskin – Beggin'")).isEqualTo("Måneskin" to "Beggin'") }
    @Test fun dropsRadioEdit() { assertThat(SongArt.split("Dua Lipa - Houdini (Radio Edit)")).isEqualTo("Dua Lipa" to "Houdini") }
    @Test fun hyphenInsideAName() { assertThat(SongArt.split("Jay-Z - Empire State of Mind")).isEqualTo("Jay-Z" to "Empire State of Mind") }
    @Test fun noSeparator() { assertThat(SongArt.split("Radio Monaco 98.2")).isNull() }
    @Test fun website() { assertThat(SongArt.split("www.radio.com - listen live")).isNull() }
    @Test fun stationName() { assertThat(SongArt.split("Radio Monaco - The best music", "Radio Monaco")).isNull() }
    @Test fun news() { assertThat(SongArt.split("Notizie - Edizione delle 9")).isNull() }
    @Test fun empty() { assertThat(SongArt.split(null)).isNull() }
}
