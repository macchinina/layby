package app.layby

import android.content.Context
import android.net.Uri
import org.json.JSONObject
import java.util.Locale

/**
 * "Where to watch": search a film or series across streaming services, for the phone's country, and say which
 * of the user's own services has it (or which other one does). Titles and availability come from TMDB, with
 * data by JustWatch; deep links into a service from the Streaming Availability API. Both go through Layby's
 * small server function (Supabase "where-to-watch"), which holds the API keys and caches answers.
 */
object WhereToWatch {
    private const val FN = "https://lbxoiugztewxuozsrwda.supabase.co/functions/v1/where-to-watch"

    data class Provider(val id: Int, val name: String, val logo: String?, val mine: Site?)
    data class Title(
        val type: String, val id: Int, val title: String, val year: String, val poster: String?, val overview: String,
        val providers: List<Provider>, val more: Boolean,
    ) {
        /** The services the user added that carry it, first. */
        val mine: List<Provider> get() = providers.filter { it.mine != null }
        val elsewhere: List<Provider> get() = providers.filter { it.mine == null }
    }

    /** Countries offered in the "Country for search" choice (the catalogs JustWatch covers that people use most). */
    val COUNTRIES = listOf("IT", "FR", "ES", "PT", "DE", "AT", "CH", "BE", "NL", "GB", "IE", "PL", "CZ", "GR", "TR",
        "SE", "NO", "DK", "FI", "US", "CA", "MX", "BR", "AR", "AU", "SA", "AE", "EG", "MA", "JP")

    /** The country picked by hand, or "" for automatic. */
    fun chosenCountry(c: Context): String = Prefs.sp(c).getString("wtw_country", "") ?: ""
    fun setCountry(c: Context, cc: String) = Prefs.sp(c).edit().putString("wtw_country", cc).apply()
    fun countryName(cc: String): String = Locale("", cc).getDisplayCountry(Locale(L10n.lang.ifBlank { Locale.getDefault().language })).ifBlank { cc }

    /** The country whose catalogs the search uses: the one picked by hand, else the phone's mobile network, else its region. */
    fun country(c: Context): String = chosenCountry(c).ifBlank { autoCountry(c) }

    fun autoCountry(c: Context): String {
        val tm = c.getSystemService(android.telephony.TelephonyManager::class.java)
        val net = try { tm?.networkCountryIso } catch (_: Exception) { null }
        return (net?.takeIf { it.length == 2 } ?: Locale.getDefault().country.takeIf { it.length == 2 } ?: "IT").uppercase()
    }

    private fun lang(): String = L10n.lang.ifBlank { Locale.getDefault().language }.take(2)

    /** Blocking: call from a background thread. */
    fun search(c: Context, q: String): List<Title> {
        val url = "$FN?action=search&country=${country(c)}&lang=${lang()}&q=" + Uri.encode(q.trim())
        val o = JSONObject(Net.getText(url))
        val mySites = Sites.load(c)
        val arr = o.optJSONArray("results") ?: return emptyList()
        return (0 until arr.length()).map { i ->
            val t = arr.getJSONObject(i)
            val ps = t.optJSONArray("providers")
            val providers = if (ps == null) emptyList() else (0 until ps.length()).map { k ->
                val p = ps.getJSONObject(k)
                val name = p.optString("name")
                Provider(p.optInt("id"), name, p.optString("logo").takeIf { it.startsWith("http") }, match(name, mySites))
            }.distinctBy { it.mine?.url ?: norm(it.name) }
            Title(t.optString("type"), t.optInt("id"), t.optString("title"), t.optString("year"),
                t.optString("poster").takeIf { it.startsWith("http") }, t.optString("overview"), providers, t.optBoolean("more"))
        }
    }

    /**
     * The address to open the title on one of the user's services: a deep link when the service is known to
     * Streaming Availability, else the service's own search for the title, else its home page. Blocking.
     */
    fun linkFor(c: Context, t: Title, site: Site): String {
        try {
            val o = JSONObject(Net.getText("$FN?action=links&country=${country(c)}&type=${t.type}&id=${t.id}"))
            val ls = o.optJSONArray("links")
            if (ls != null) for (i in 0 until ls.length()) {
                val l = ls.getJSONObject(i)
                val link = l.optString("link")
                if (link.startsWith("http") && (site.matches(link) || norm(l.optString("name")).let { n -> n.isNotEmpty() && sameService(n, norm(site.name)) })) return link
            }
        } catch (_: Exception) { /* no deep link: fall back to the search page */ }
        return searchUrl(site, t.title) ?: site.url
    }

    /** Each service's own search page, already filled in. */
    private fun searchUrl(site: Site, q: String): String? {
        val e = Uri.encode(q)
        return when (site.host) {
            "netflix.com" -> "https://www.netflix.com/search?q=$e"
            "primevideo.com" -> "https://www.primevideo.com/search/ref=atv_nb_sug?phrase=$e"
            "disneyplus.com" -> "https://www.disneyplus.com/search?q=$e"
            "apple.com" -> "https://tv.apple.com/search?term=$e"
            "hbomax.com" -> "https://play.hbomax.com/search?q=$e"
            "paramountplus.com" -> "https://www.paramountplus.com/search/?q=$e"
            "raiplay.it" -> "https://www.raiplay.it/ricerca.html?q=$e"
            "mediaset.it" -> "https://mediasetinfinity.mediaset.it/ricerca?query=$e"
            "nowtv.it" -> "https://www.nowtv.it/search?q=$e"
            "crunchyroll.com" -> "https://www.crunchyroll.com/search?q=$e"
            "mubi.com" -> "https://mubi.com/search/films?query=$e"
            "youtube.com" -> "https://m.youtube.com/results?search_query=$e"
            else -> null
        }
    }

    // ---------- matching TMDB's service names to the user's tiles ----------

    /** "Amazon Prime Video with Ads" -> "primevideo", "Disney Plus" -> "disneyplus", "Apple TV+" -> "appletvplus" */
    fun norm(s: String): String {
        var n = s.lowercase(Locale.ROOT).replace("+", "plus").replace(Regex("[^a-z0-9]"), "")
        for (w in listOf("withads", "basic", "standard", "amazonchannel", "channel", "amazon")) n = n.replace(w, "")
        return when (n) { "max" -> "hbomax"; "nowtv" -> "now"; "appletv" -> "appletvplus"; else -> n }
    }

    private fun sameService(a: String, b: String): Boolean =
        a == b || (a.length >= 4 && b.length >= 4 && (a.startsWith(b) || b.startsWith(a)))

    private fun match(providerName: String, sites: List<Site>): Site? {
        val p = norm(providerName)
        if (p.isEmpty()) return null
        return sites.firstOrNull { sameService(p, norm(it.name)) }
    }
}
