package app.layby.core

import assertk.assertThat
import assertk.assertions.isEqualTo
import assertk.assertions.isFalse
import assertk.assertions.isNull
import assertk.assertions.isTrue
import org.junit.jupiter.api.Test
import org.kxml2.io.KXmlParser
import java.io.StringReader

class RssTest {
    private fun parse(xml: String): Rss.Channel {
        val p = KXmlParser(); p.setInput(StringReader(xml)); return Rss.parse(p)
    }

    private val feed = """<?xml version="1.0"?>
<rss xmlns:itunes="http://www.itunes.com/dtds/podcast-1.0.dtd" version="2.0"><channel>
<title>Slow Travel</title><itunes:author>Example Studio</itunes:author>
<itunes:image href="https://example.com/art.jpg"/><description><![CDATA[<p>Trips &amp; stops</p>]]></description>
<item><title>Ep 2</title><guid>g2</guid><pubDate>Mon, 21 Dec 2026 08:00:00 +0000</pubDate><itunes:duration>1:02:03</itunes:duration>
<enclosure url="https://example.com/2.mp3" type="audio/mpeg" length="1"/><description>Two <b>bold</b></description></item>
<item><title>No audio</title><guid>g9</guid></item>
<item><title>Ep 1</title><enclosure url="https://example.com/1.mp3" type="audio/mpeg"/><itunes:explicit>yes</itunes:explicit></item>
</channel></rss>"""

    @Test fun readsChannelAndItems() {
        val c = parse(feed)
        assertThat(c.title).isEqualTo("Slow Travel")
        assertThat(c.author).isEqualTo("Example Studio")
        assertThat(c.art).isEqualTo("https://example.com/art.jpg")
        assertThat(c.description).isEqualTo("Trips & stops")
        assertThat(c.items.size).isEqualTo(2) // the item without audio is skipped
        assertThat(c.items[0].durationMs).isEqualTo(3723_000L)
        assertThat(c.items[0].description).isEqualTo("Two bold")
        assertThat(c.items[1].guid).isEqualTo("https://example.com/1.mp3") // no guid: the audio address
        assertThat(c.items[1].explicit).isTrue()
        assertThat(c.items[0].pubDate > 0).isTrue()
    }

    @Test fun durations() {
        assertThat(Rss.duration("3600")).isEqualTo(3_600_000L)
        assertThat(Rss.duration("59:30")).isEqualTo(3_570_000L)
        assertThat(Rss.duration("abc")).isNull()
    }

    @Test fun finished() {
        assertThat(Rss.finished(95_000, 100_000)).isTrue()
        assertThat(Rss.finished(10 * 60_000, 10 * 60_000 + 30_000)).isTrue()
        assertThat(Rss.finished(30_000, 100_000)).isFalse()
        assertThat(Rss.finished(30_000, null)).isFalse()
    }

    @Test fun sameFeedOnce() {
        assertThat(Rss.feedKey("https://www.Example.com/feed/")).isEqualTo(Rss.feedKey("http://example.com/feed"))
    }

    @Test fun keepsYoutubeLinkBehindText() {
        val d = Rss.clean("""Guarda <a href="https://www.youtube.com/watch?v=abcdefghijk&amp;t=1">l'episodio completo</a> e <a href="https://example.com/x">altro</a>""")
        assertThat(d.contains("https://www.youtube.com/watch?v=abcdefghijk&t=1")).isTrue()
        assertThat(d.contains("example.com")).isFalse()
    }
}
