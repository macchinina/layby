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

    /** One at a time (the saved list and the refresh both call this), and the file is replaced whole, never half-written. */
    @Synchronized
    fun load(c: Context) {
        val f = File(c.filesDir, "tv_logos.json")
        try {
            if (!f.exists() || System.currentTimeMillis() - f.lastModified() > MAX_AGE) {
                val tmp = File(c.filesDir, "tv_logos.json.tmp")
                tmp.writeText(TvNet.text(URL, 120_000))
                if (!tmp.renameTo(f)) { f.writeText(tmp.readText()); tmp.delete() }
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
        // 6.2: a logo the user picked in the channel editor comes first.
        if (ch.logo.isNotBlank() && ch.logo != ch.originalLogo) return ch.logo
        // The public database's logos are cleaner than most playlist icons, so they come first.
        val id = ch.tvgId.substringBefore('@').lowercase()
        if (id.isNotEmpty()) map[id]?.let { return it }
        if (ch.logo.isNotBlank()) return ch.logo
        val cc = if (ch.country == "UK") "uk" else ch.country.lowercase()
        val guess = ch.originalName.replace(Regex("[^A-Za-z0-9]"), "").lowercase() + "." + cc
        return map[guess].orEmpty()
    }
}
