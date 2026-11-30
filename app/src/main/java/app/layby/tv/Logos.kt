package app.layby.tv

import android.content.Context
import org.json.JSONArray
import java.io.File

/**
 * Fallback channel logos from the public iptv-org database (github.com/iptv-org), used when a
 * playlist has no logo. Matched by guide id ("Rai1.it"), or by a guessed id from the channel name.
 */
object Logos {
    private const val URL = "https://iptv-org.github.io/api/logos.json"
    private const val MAX_AGE = 7L * 24 * 3600_000
    @Volatile private var map: Map<String, String> = emptyMap()

    fun load(c: Context) {
        val f = File(c.filesDir, "tv_logos.json")
        try {
            if (!f.exists() || System.currentTimeMillis() - f.lastModified() > MAX_AGE) {
                f.writeText(TvNet.text(URL, 120_000))
            }
            val a = JSONArray(f.readText())
            val m = HashMap<String, Pair<String, Int>>()
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i)
                val id = o.optString("channel").lowercase()
                val w = o.optInt("width")
                if (o.optString("url").endsWith(".svg", true)) continue
                val best = m[id]
                if (best == null || w > best.second) m[id] = o.optString("url") to w
            }
            map = m.mapValues { it.value.first }
        } catch (e: Exception) { /* keep whatever we had */ }
    }

    fun forChannel(ch: Channel): String {
        // The public database's logos are cleaner than most playlist icons, so they come first.
        val id = ch.tvgId.substringBefore('@').lowercase()
        if (id.isNotEmpty()) map[id]?.let { return it }
        if (ch.logo.isNotBlank()) return ch.logo
        val cc = if (ch.country == "UK") "uk" else ch.country.lowercase()
        val guess = ch.name.replace(Regex("[^A-Za-z0-9]"), "").lowercase() + "." + cc
        return map[guess].orEmpty()
    }
}
