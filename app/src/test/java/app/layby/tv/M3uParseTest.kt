package app.layby.tv

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import java.io.StringReader
import kotlin.random.Random

/** M3U playlists as the stress test sees them: huge, empty, broken, odd characters (see tools/stress). */
class M3uParseTest {
    private fun parse(s: String, keepVod: Boolean = true) = M3uParse.parse(StringReader(s), "src", "", keepVod)

    @Test fun readsChannelsFilmsAndGuide() {
        val r = parse("#EXTM3U url-tvg=\"https://g.example/epg.xml\"\n" +
            "#EXTINF:-1 tvg-id=\"rai1\" tvg-logo=\"https://l/1.png\" group-title=\"Italia\",Rai 1\nhttps://s.example/rai1.m3u8\n" +
            "#EXTINF:-1,Film A\nhttps://s.example/movie/1/a.mp4\n" +
            "#EXTVLCOPT:http-user-agent=Test\n#EXTINF:-1,With UA\nhttps://s.example/ua.m3u8\n")
        assertEquals("https://g.example/epg.xml", r.epg)
        assertEquals(listOf("Rai 1", "With UA"), r.live.map { it.name })
        assertEquals("Italia", r.live[0].group)
        assertEquals(listOf("Film A"), r.vod.map { it.name })
        assertTrue(r.live[1].url.contains("User-Agent"))
    }

    @Test fun emptyAndBrokenPlaylists() {
        assertEquals(0, parse("").live.size)
        assertEquals(0, parse("#EXTM3U\n").live.size)
        assertEquals(0, parse("<html><body>Login</body></html>").live.size) // a captive portal's page is not a channel
        assertEquals(0, parse("https://no-extinf.example/a.m3u8\n").live.size)
        parse("#EXTINF:-1 tvg-name=\"\n#EXTHTTP:{broken\n#EXTINF\n,\n\u0000\n")
    }

    /** 50,000 channels and 50,000 films: read in well under 2 seconds (6.1 builds the film patterns once). */
    @Test fun hugePlaylistIsFast() {
        val sb = StringBuilder("#EXTM3U\n")
        for (i in 0 until 50_000) sb.append("#EXTINF:-1 tvg-id=\"c$i\" tvg-logo=\"https://l.example/$i.png\" group-title=\"G${i % 40}\",Channel $i ⚽ قناة\nhttps://s.example/live/$i.m3u8\n")
        for (i in 0 until 50_000) sb.append("#EXTINF:-1 group-title=\"Films\",Film $i\nhttps://s.example/movie/u/p/$i.mkv\n")
        val text = sb.toString()
        parse(text) // warm-up
        val t = System.nanoTime()
        val r = parse(text)
        val ms = (System.nanoTime() - t) / 1_000_000
        assertEquals(50_000, r.live.size); assertEquals(50_000, r.vod.size)
        assertTrue(ms < 2000, "100,000 entries took $ms ms")
    }

    @Test fun randomLinesNeverCrash() {
        val bits = listOf("#EXTM3U", "#EXTINF:-1", "#EXTINF:", ",", "tvg-logo=\"", "group-title=\"", "\"", "#EXTVLCOPT:http-referrer=", "#EXTHTTP:{\"a\":",
            "#EXTGRP:", "http://", "https://x/movie/", ".mp4", "|User-Agent=", "😀", "שלום", "\u200B", "\u0000", "x".repeat(300), "#EXTINF-1", "")
        for (seed in 1L..5L) {
            val r = Random(seed)
            repeat(3_000) {
                val text = (0 until r.nextInt(1, 40)).joinToString(if (r.nextBoolean()) "\n" else "") { bits[r.nextInt(bits.size)] + if (r.nextInt(4) == 0) "\n" else "" }
                val p = parse(text, r.nextBoolean())
                p.live.forEach { assertTrue(it.url.isNotBlank()) }
            }
        }
    }
}
