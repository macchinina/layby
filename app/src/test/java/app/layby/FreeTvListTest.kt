package app.layby

import assertk.assertThat
import assertk.assertions.isEmpty
import assertk.assertions.isTrue
import org.json.JSONObject
import org.junit.jupiter.api.Test
import java.io.File

/** 6.0: Free TV is only links to official pages: https, no stream or playlist files, every entry complete. */
class FreeTvListTest {
    private val channels = JSONObject(File("src/main/assets/freetv.json").readText()).getJSONArray("channels")

    @Test fun everyEntryIsAPage() {
        val bad = (0 until channels.length()).map { channels.getJSONObject(it) }.filter { o ->
            val u = o.optString("url")
            o.optString("name").isBlank() || !u.startsWith("https://") ||
                Regex("""\.(m3u8?|mpd|ts|mp4)(\?|$)""", RegexOption.IGNORE_CASE).containsMatchIn(u) ||
                (o.optJSONArray("countries")?.length() ?: 0) == 0
        }.map { it.optString("name") }
        assertThat(bad).isEmpty()
    }

    @Test fun someForEveryone() {
        assertThat((0 until channels.length()).any { i ->
            val cs = channels.getJSONObject(i).getJSONArray("countries"); (0 until cs.length()).any { cs.getString(it) == "*" }
        }).isTrue()
    }
}
