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
    @Test fun saver() {
        assertThat(YtLink.saverUrl("https://www.youtube.com/watch?v=dQw4w9WgXcQ&t=10")).isEqualTo("https://m.youtube.com/watch?v=dQw4w9WgXcQ")
        assertThat(YtLink.saverUrl("https://youtu.be/dQw4w9WgXcQ")).isEqualTo("https://m.youtube.com/watch?v=dQw4w9WgXcQ")
        assertThat(YtLink.saverUrl("https://www.youtube.com/live/dQw4w9WgXcQ?si=x")).isEqualTo("https://m.youtube.com/watch?v=dQw4w9WgXcQ")
        assertThat(YtLink.saverUrl("https://www.youtube.com/playlist?list=PLabcdefghij123")).isEqualTo("https://m.youtube.com/watch?list=PLabcdefghij123")
        assertThat(YtLink.saverUrl("https://www.youtube.com/@Relaxing.Aquarium/videos")).isEqualTo("https://m.youtube.com/@Relaxing.Aquarium/live")
        assertThat(YtLink.saverUrl("https://youtube.com/channel/UC1234567890abcdefghijkl")).isEqualTo("https://m.youtube.com/channel/UC1234567890abcdefghijkl/live")
        listOf("https://notyoutube.com/watch?v=dQw4w9WgXcQ", "javascript:alert(1)", "https://www.youtube.com/@a\"b", "https://www.youtube.com/feed/trending", "not a link")
            .forEach { assertThat(YtLink.saverUrl(it)).isNull() }
        assertThat(YtLink.isSaverYouTube("https://m.youtube.com/watch?v=dQw4w9WgXcQ")).isTrue()
        assertThat(YtLink.isSaverYouTube("https://example.com/a.mp4")).isFalse()
    }
}
