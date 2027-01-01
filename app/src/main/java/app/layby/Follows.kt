package app.layby

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * The teams and competitions shown on the car's home screen, each with its next game.
 * A follow is a team (Inter, Lakers…) or a whole competition (all Serie A games, Formula 1).
 * Formula 1 has its own timetable; picking a team there (Ferrari…) only changes the name and colour.
 */
data class Follow(
    val sport: String,        // ESPN sport ("soccer", "basketball"…) or "f1"
    val league: String,       // ESPN league slug ("ita.1", "nba"…)
    val leagueName: String,
    val teamId: String?,      // null = the whole competition
    val name: String,         // what the card shows: "Inter", "Ferrari", "Serie A"
    val color: Int,
    val logo: String = "",
) {
    val key get() = "$sport/$league/${teamId ?: "*"}/$name"
    val isF1 get() = sport == "f1"
}

/** A sport and competition you can pick teams from. */
class League(val sport: String, val slug: String, val name: String, val group: String)

object Follows {
    private const val KEY = "follows_v1"

    val LEAGUES = listOf(
        League("soccer", "ita.1", tr("Serie A"), "Football"),
        League("soccer", "ita.2", tr("Serie B"), "Football"),
        League("soccer", "eng.1", tr("Premier League"), "Football"),
        League("soccer", "esp.1", "LaLiga", "Football"),
        League("soccer", "ger.1", "Bundesliga", "Football"),
        League("soccer", "fra.1", tr("Ligue 1"), "Football"),
        League("soccer", "uefa.champions", tr("Champions League"), "Football"),
        // 6.1: more leagues (#63). Same ESPN schedule as the ones above.
        League("soccer", "uefa.europa", "Europa League", "Football"),
        League("soccer", "por.1", "Liga Portugal", "Football"),
        League("soccer", "ned.1", "Eredivisie", "Football"),
        League("soccer", "sco.1", "Scottish Premiership", "Football"),
        League("soccer", "tur.1", "Süper Lig", "Football"),
        League("soccer", "usa.1", "MLS", "Football"),
        League("soccer", "mex.1", "Liga MX", "Football"),
        League("soccer", "bra.1", "Brasileirão", "Football"),
        League("soccer", "arg.1", "Liga Profesional", "Football"),
        League("soccer", "aus.1", "A-League Men", "Football"),
        League("f1", "f1", tr("Formula 1"), "Motorsport"),
        League("basketball", "nba", "NBA", "Basketball"),
        League("basketball", "wnba", "WNBA", "Basketball"),
        League("football", "nfl", "NFL", tr("American football")),
        League("hockey", "nhl", "NHL", tr("Ice hockey")),
        League("baseball", "mlb", "MLB", "Baseball"),
        // 6.1 (#63): rugby and cricket. ESPN gives their games by match day only (see Fixtures.byCalendar).
        League("rugby", "180659", "Six Nations", "Rugby"),
        League("rugby", "244293", "The Rugby Championship", "Rugby"),
        League("rugby", "271937", "Champions Cup", "Rugby"),
        League("rugby", "267979", "Premiership Rugby", "Rugby"),
        League("rugby", "270557", "United Rugby Championship", "Rugby"),
        League("rugby", "270559", "Top 14", "Rugby"),
        League("rugby", "242041", "Super Rugby Pacific", "Rugby"),
        League("cricket", "8044", "Big Bash League", "Cricket"),
        League("cricket", "8048", "Indian Premier League", "Cricket"),
    )

    /** The 2026 grid; any of them follows the same Formula 1 timetable. */
    val F1_TEAMS = listOf(
        "Ferrari" to 0xFFDC0000.toInt(), "McLaren" to 0xFFFF8000.toInt(), "Mercedes" to 0xFF00A19C.toInt(),
        "Red Bull Racing" to 0xFF1E41FF.toInt(), "Aston Martin" to 0xFF00594F.toInt(), "Williams" to 0xFF005AFF.toInt(),
        "Alpine" to 0xFF0090FF.toInt(), "Racing Bulls" to 0xFF6692FF.toInt(), "Haas" to 0xFFB6BABD.toInt(),
        "Audi" to 0xFFBB0A30.toInt(), "Cadillac" to 0xFF1D1D1B.toInt(),
    )

    val DEFAULTS = emptyList<Follow>()

    fun all(c: Context): List<Follow> {
        val raw = Prefs.sp(c).getString(KEY, null) ?: return DEFAULTS
        return try {
            val a = JSONArray(raw)
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                Follow(o.getString("sport"), o.getString("league"), o.optString("leagueName"),
                    o.optString("team").takeIf { it.isNotBlank() }, o.getString("name"), o.optInt("color", 0xFF262935.toInt()), o.optString("logo"))
            }
        } catch (e: Exception) { DEFAULTS }
    }

    fun save(c: Context, l: List<Follow>) {
        val a = JSONArray()
        l.distinctBy { it.key }.forEach {
            a.put(JSONObject().put("sport", it.sport).put("league", it.league).put("leagueName", it.leagueName)
                .put("team", it.teamId ?: "").put("name", it.name).put("color", it.color).put("logo", it.logo))
        }
        Prefs.sp(c).edit().putString(KEY, a.toString()).apply()
    }

    fun add(c: Context, f: Follow) = save(c, all(c) + f)
    fun remove(c: Context, key: String) = save(c, all(c).filterNot { it.key == key })

    fun move(c: Context, key: String, delta: Int) {
        val l = all(c).toMutableList()
        val i = l.indexOfFirst { it.key == key }; val j = i + delta
        if (i < 0 || j !in l.indices) return
        val t = l[i]; l[i] = l[j]; l[j] = t
        save(c, l)
    }

    /** Teams of a competition from ESPN (name, id, colour, logo). Runs on a background thread. */
    fun teams(l: League): List<Follow> = try {
        val o = JSONObject(Net.getText("https://site.api.espn.com/apis/site/v2/sports/${l.sport}/${l.slug}/teams?limit=100"))
        val a = o.getJSONArray("sports").getJSONObject(0).getJSONArray("leagues").getJSONObject(0).getJSONArray("teams")
        (0 until a.length()).map { i ->
            val t = a.getJSONObject(i).getJSONObject("team")
            val color = t.optString("color").takeIf { it.length == 6 }?.let { (0xFF000000 or it.toLong(16)).toInt() } ?: 0xFF262935.toInt()
            val logo = t.optJSONArray("logos")?.optJSONObject(0)?.optString("href").orEmpty()
            Follow(l.sport, l.slug, l.name, t.getString("id"), t.optString("displayName").replace("Internazionale", "Inter"), darken(color), logo)
        }.sortedBy { it.name }
    } catch (e: Exception) { emptyList() }

    /** Team colours can be bright; the card needs white text to stay readable. */
    fun darken(c: Int): Int {
        val r = (c shr 16 and 0xFF); val g = (c shr 8 and 0xFF); val b = (c and 0xFF)
        val lum = 0.299 * r + 0.587 * g + 0.114 * b
        val k = if (lum > 110) 110.0 / lum else 1.0
        return (0xFF shl 24) or ((r * k).toInt() shl 16) or ((g * k).toInt() shl 8) or (b * k).toInt()
    }
}
