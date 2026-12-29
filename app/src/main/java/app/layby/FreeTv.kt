package app.layby

import android.content.Context
import org.json.JSONObject

/**
 * 6.0: Free TV, the third way to watch beside Streaming services and Live TV: the official live pages of broadcasters
 * that anyone can watch for free (assets/freetv.json). Layby keeps only the links and opens them in its web player,
 * like a streaming service, so the broadcaster's own player, ads and country rules stay as they are. No streams or
 * playlists are bundled. Free TV doesn't count toward the 3 free streaming services.
 */
object FreeTv {
    data class Channel(val name: String, val url: String, val countries: List<String>, val account: Boolean)

    @Volatile private var cache: List<Channel>? = null

    fun all(c: Context): List<Channel> = cache ?: try {
        val a = JSONObject(c.assets.open("freetv.json").bufferedReader().use { it.readText() }).getJSONArray("channels")
        (0 until a.length()).mapNotNull { i ->
            val o = a.getJSONObject(i)
            val url = o.optString("url")
            if (!url.startsWith("https://")) null
            else Channel(o.optString("name"), url,
                o.optJSONArray("countries")?.let { cs -> (0 until cs.length()).map { cs.getString(it).uppercase() } } ?: listOf("*"),
                o.optBoolean("account"))
        }
    } catch (_: Exception) { emptyList() }.also { cache = it }

    /** The channels for the phone's country (as Find a film or series uses it) first, then those for everyone. */
    fun forCountry(c: Context, cc: String = WhereToWatch.country(c)): List<Channel> {
        val l = all(c)
        return l.filter { cc in it.countries } + l.filter { "*" in it.countries && cc !in it.countries }
    }

    /** In the UK any live TV needs a TV Licence, also online. */
    fun note(cc: String): String? = if (cc == "GB") tr("In the UK, watching live TV online needs a TV Licence.") else null
}
