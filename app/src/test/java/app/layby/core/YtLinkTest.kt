package app.layby.core

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import org.junit.jupiter.api.Test

class YtLinkTest {
    @Test fun hosts() {
        listOf("youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com").forEach { assertThat(YtLink.isYouTube(it)).isTrue() }
        listOf("notyoutube.com", "youtube.com.evil.net", "evil-youtube.com", "").forEach { assertThat(YtLink.isYouTube(it)).isFalse() }
    }
    @Test fun ids() {
        assertThat(YtLink.id("dQw4w9WgXcQ")).isEqualTo("dQw4w9WgXcQ")
        assertThat(YtLink.id("abc&x=1")).isNull()
        assertThat(YtLink.id("\"><script>")).isNull()
        assertThat(YtLink.id(null)).isNull()
    }
    @Test fun times() {
        assertThat(YtLink.time("90")).isEqualTo("90")
        assertThat(YtLink.time("1m30s")).isEqualTo("1m30s")
        assertThat(YtLink.time("1&v=x")).isNull()
    }
}
