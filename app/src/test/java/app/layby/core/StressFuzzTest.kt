package app.layby.core

import app.layby.tv.M3uTitle
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Assertions.fail
import org.junit.jupiter.api.Test
import org.kxml2.io.KXmlParser
import org.xmlpull.v1.XmlPullParserException
import java.io.StringReader
import kotlin.random.Random

/**
 * Stress test of Layby's pure rules (see tools/stress/README.md): hundreds of thousands of random inputs from fixed
 * seeds, so a failure names the seed and the input that broke it. Weird text: empty, spaces, 300 letters, emoji,
 * Arabic, quotes, HTML, cut links, huge, zero and negative numbers, NaN.
 */
class StressFuzzTest {
    private val seeds = listOf(1L, 2L, 3L, 42L, 2027L)

    private val weird = listOf("", " ", "   ", "a", "x".repeat(300), "😀🚗🎬", "مرحبا بالعالم", "\"'\"", "<b>x</b><script>alert(1)</script>",
        "http://exa", "https://", "99999999999999999999", "0", "-1", "-0", "NaN", "Infinity", "1e309", "\u0000", "\n\r\t", "%00%20",
        "#EXTM3U", "#EXTINF:-1 tvg-name=\"", ",", ",,,,", "tvg-logo=\"http://", "LAYBY-", "LAYBY-0000-0000-0000", "layby 0000 0000 0000.",
        "<", "]]>", "&amp;&", "&#x0;", "\uFFFF", "\uD800", "\u200B\u200B", "👨‍👩‍👧‍👦", "abc שלום def", "' OR 1=1 --", "../../etc/passwd",
        "9223372036854775808", "-9223372036854775809", "1,5.3", "{\"a\":", "x".repeat(50_000))

    private fun Random.text(): String = when (nextInt(4)) {
        0 -> weird[nextInt(weird.size)]
        1 -> weird[nextInt(weird.size)] + weird[nextInt(weird.size)]
        2 -> String(CharArray(nextInt(0, 60)) { (nextInt(0x20, 0x7F)).toChar() })
        else -> String(CharArray(nextInt(0, 30)) { nextInt(0, 0xFFFF).toChar() })
    }

    private fun Random.speed(): Float? = when (nextInt(12)) {
        0 -> null; 1 -> Float.NaN; 2 -> Float.POSITIVE_INFINITY; 3 -> Float.NEGATIVE_INFINITY; 4 -> -nextFloat() * 40
        5 -> 0f; 6 -> CarSafety.CAR_MOVING; 7 -> CarSafety.GPS_MOVING; 8 -> CarSafety.CAR_STOPPED
        else -> nextFloat() * 45
    }

    /** The driving rule: whenever the car or the GPS says it's moving, the verdict is "driving", in every sequence. */
    @Test fun drivingRuleHoldsForRandomSequences() {
        for (seed in seeds) {
            val r = Random(seed)
            var driving = r.nextBoolean()
            repeat(200_000) { i ->
                val reading = CarSafety.Reading(r.speed(), r.speed(), r.nextBoolean(), r.nextInt(5) == 0)
                val v = CarSafety.evaluate(reading, driving)
                val car = reading.carSpeed?.let { kotlin.math.abs(it) }
                val gps = reading.gpsSpeed
                val movingNow = (car != null && car > CarSafety.CAR_MOVING) || (gps != null && gps > CarSafety.GPS_MOVING)
                if (movingNow && !v.driving) fail<Unit>("seed $seed step $i: moving but not driving, $reading")
                // Never "parked" while one source still clearly moves, and never parked from nothing at all.
                val noSpeed = car == null && gps == null
                if (noSpeed && v.driving != driving) fail<Unit>("seed $seed step $i: no speed changed the state, $reading")
                if (car != null && car.isNaN() && (gps == null || gps.isNaN()) && v.driving != driving) fail<Unit>("seed $seed step $i: NaN changed the state, $reading")
                val state = CarSafety.state(true, v.driving, v.speedUnknown)
                if (v.driving) assertEquals(ParkState.DRIVING, state)
                driving = v.driving
            }
        }
    }

    @Test fun podcastFeedsNeverCrash() {
        for (seed in seeds) {
            val r = Random(seed)
            repeat(4_000) { i ->
                val parts = listOf("<rss>", "<channel>", "<title>", r.text(), "</title>", "<item>", "<title>", r.text(), "</title>",
                    "<enclosure url=\"${r.text().replace("\"", "")}\" type=\"${listOf("video/mp4", "audio/mpeg", "", "x").random(r)}\"/>",
                    "<itunes:duration>${r.text()}</itunes:duration>", "<pubDate>${r.text()}</pubDate>", "<description><![CDATA[${r.text()}]]></description>",
                    "</item>", "</channel>", "</rss>")
                val xml = parts.filter { r.nextInt(8) != 0 }.joinToString("")
                try { val p = KXmlParser(); p.setInput(StringReader(xml)); Rss.parse(p) }
                catch (_: XmlPullParserException) {}
                // Any other exception is caught by every caller (Podcasts.refresh's users show "couldn't read the feed");
                // only an Error (stack or memory) would close Layby.
                catch (_: Exception) {}
                catch (e: Error) { fail<Unit>("seed $seed case $i: ${e.javaClass.simpleName} for $xml") }
                Rss.clean(r.text()); Rss.duration(r.text()); Rss.date(r.text())
            }
        }
    }

    @Test fun textHelpersNeverCrash() {
        for (seed in seeds) {
            val r = Random(seed)
            repeat(20_000) {
                val t = r.text()
                M3uTitle.of("#EXTINF:-1 " + t); M3uTitle.legacy(t)
                val code = PremiumCode.normalize(t)
                assertTrue(code.length <= t.length + 6 || code.startsWith("LAYBY-"))
                YtLink.saverUrl(t)?.let { assertTrue(it.startsWith("https://m.youtube.com/"), "seed $seed: $t -> $it") }
                YtLink.saverUrl("https://www.youtube.com/watch?v=$t")?.let { assertTrue(it.startsWith("https://m.youtube.com/")) }
                NavText.parse(listOf(t, r.text(), null, r.text()))
                ObdParse.bytes(ObdParse.PIDS.random(r), t); ObdParse.value(ObdParse.PIDS.random(r), t); ObdParse.volts(t); ObdParse.unsupported(t)
            }
        }
    }

    /** OBD: only readings may ever be sent, whatever text gets there (nothing that writes or clears the car). */
    @Test fun obdNeverAllowsAWrite() {
        val writes = listOf("04", "14", "AT MA", "ATWS", "2E", "31", "0100 04", "01 0C;04", "010C\r04", "01GG", "0104 ", "ATZ;04")
        for (w in writes) if (ObdParse.allowed(w) && !w.trim().uppercase().matches(Regex("^01[0-9A-F]{2}$")) && w.trim().uppercase() != "ATZ")
            fail<Unit>("allowed: $w")
        for (seed in seeds) {
            val r = Random(seed)
            repeat(50_000) {
                val c = r.text()
                if (ObdParse.allowed(c)) {
                    val u = c.trim().uppercase()
                    assertTrue(u in ObdParse.INIT || u == "ATRV" || u.matches(Regex("^01[0-9A-F]{2}$")), "seed $seed allowed \"$c\"")
                }
            }
        }
    }

    /** The clock layout from a broken or hand-edited setting: never outside the grid, never two widgets on one cell. */
    @Test fun clockGridFromBrokenData() {
        for (seed in seeds) {
            val r = Random(seed)
            repeat(20_000) { i ->
                val s = (0 until r.nextInt(0, 12)).joinToString(";") {
                    listOf(listOf("clock", "weather", "date", "music", "player", "x", "").random(r), r.text(), r.nextInt(-5, 15).toString(), r.nextInt(-5, 15).toString())
                        .shuffled(r).take(r.nextInt(2, 5)).joinToString(",")
                }
                val l = ClockGrid.decode(s)
                l.forEach { p -> assertTrue(ClockGrid.inside(p), "seed $seed case $i outside: $p from $s") }
                for (a in l.indices) for (b in a + 1 until l.size) assertTrue(!l[a].overlaps(l[b]), "seed $seed case $i overlap from $s")
                assertEquals(l, ClockGrid.decode(ClockGrid.encode(l)), "seed $seed case $i: not the same after saving")
            }
        }
    }
}
