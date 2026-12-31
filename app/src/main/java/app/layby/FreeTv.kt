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
    /**
     * 6.1: Free TV rows on the car's home only when the user turns them on here (Matteo, 31 Dec 2026: not shown by
     * default). The phone's Free TV page and opening a channel from it work either way.
     */
    private const val ON_HOME = "freetv_home"
    fun onHome(c: Context) = app.layby.Prefs.sp(c).getBoolean(ON_HOME, false)
    fun setOnHome(c: Context, on: Boolean) = app.layby.Prefs.sp(c).edit().putBoolean(ON_HOME, on).apply()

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

    /** 6.0: the country of Layby's language (Italian → Italy), so Italians abroad still find RaiPlay. Null if unsure. */
    fun languageCountry(): String? = when (L10n.lang.ifBlank { java.util.Locale.getDefault().language }.take(2)) {
        "it" -> "IT"; "de" -> "DE"; "fr" -> "FR"; "es" -> "ES"; "pl" -> "PL"; "tr" -> "TR"; else -> null
    }

    class Group(val country: String?, val channels: List<Channel>)

    /**
     * 6.0: every channel, by country: where you are first, then your language's country, then the other countries
     * by name, then those for everyone (country null). A channel shared by several countries shows once, in the first.
     */
    fun groups(c: Context, cc: String = WhereToWatch.country(c), allCountries: Boolean = true): List<Group> {
        val l = all(c)
        val seen = HashSet<Channel>()
        val order = ArrayList<String>()
        order += cc
        languageCountry()?.takeIf { it != cc }?.let { order += it }
        if (allCountries) order += l.flatMap { it.countries }.filter { it != "*" && it !in order }.distinct().sortedBy { WhereToWatch.countryName(it) }
        val out = ArrayList<Group>()
        for (k in order) {
            val g = l.filter { k in it.countries && it !in seen }
            seen += g
            if (g.isNotEmpty()) out += Group(k, g)
        }
        l.filter { "*" in it.countries && it !in seen }.takeIf { it.isNotEmpty() }?.let { out += Group(null, it) }
        return out
    }

    /** In the UK any live TV needs a TV Licence, also online. */
    fun note(cc: String): String? = if (cc == "GB") tr("In the UK, watching live TV online needs a TV Licence.") else null
}
