package app.layby

import android.content.Context
import org.json.JSONObject
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

/** The next game of a followed team or competition. */
data class Match(
    val home: String,
    val away: String,
    val competition: String,
    val leagueSlug: String,
    val kickoff: Instant,
    val sport: String = "soccer",
    /** ESPN ids of the two teams (to pick a team's games out of a match day). */
    val teamIds: List<String> = emptyList(),
) {
    val title get() = "$home – $away"

    /** How long a game lasts, so it stays on the card while it's on. */
    val lengthSeconds: Long get() = when (sport) {
        "soccer" -> 8100L; "basketball", "hockey" -> 9900L; "rugby" -> 7800L; else -> 12600L
    }
    fun isLive(now: Instant = Instant.now()) = !now.isBefore(kickoff) && now.isBefore(kickoff.plusSeconds(lengthSeconds))

    /** Layby doesn't guess broadcasters (they differ by country). */
    fun platforms(c: Context): List<Site> = emptyList()
    fun note(): String = ""

}

/** Next games from ESPN's public schedule, for any followed team or competition. Refreshed every hour. */
object Fixtures {
    private const val CACHE_MS = 60 * 60 * 1000L
    private const val RETRY_MS = 5 * 60_000L
    private const val ESPN = "https://site.api.espn.com/apis/site/v2/sports"

    private class Entry(@Volatile var match: Match? = null, @Volatile var fetchedAt: Long = 0L)
    private val cache = java.util.concurrent.ConcurrentHashMap<String, Entry>()

    /** Returns the cached game right away and refreshes in the background when stale. */
    fun next(c: Context, f: Follow, onUpdate: (Match?) -> Unit): Match? {
        val e = cache.getOrPut(f.key) { Entry() }
        val now = System.currentTimeMillis()
        if (now - e.fetchedAt > CACHE_MS) {
            e.fetchedAt = now
            Net.io.execute {
                val m = try { fetch(f) } catch (x: Exception) { null }
                val before = e.match
                // Nothing found (offline, off-season): try again in a few minutes, not straight away. Retrying at
                // once made the home screen redraw, ask again, and loop without end.
                if (m != null) e.match = m else e.fetchedAt = System.currentTimeMillis() - CACHE_MS + RETRY_MS
                if (e.match != before) Net.main.post { onUpdate(e.match) }
            }
        }
        e.match?.let { if (it.kickoff.plusSeconds(it.lengthSeconds).isBefore(Instant.now())) { e.match = null; e.fetchedAt = minOf(e.fetchedAt, now - CACHE_MS + RETRY_MS) } }
        return e.match
    }

    // ---------- 5.1: the score of a game being played (the clock screen's live score) ----------

    /** A game's score now: [clock] is ESPN's short status ("67'", "HT", "Q3 4:12"). */
    data class Score(val home: String, val away: String, val homeScore: String, val awayScore: String, val clock: String, val live: Boolean)

    private class ScoreEntry(@Volatile var score: Score? = null, @Volatile var at: Long = 0L)
    private val scores = java.util.concurrent.ConcurrentHashMap<String, ScoreEntry>()

    /** The score of [m] while it's on, refreshed about once a minute in the background; null before it starts. */
    fun liveScore(m: Match): Score? {
        if (!m.isLive()) return null
        val key = "${m.leagueSlug}/${m.title}/${m.kickoff.epochSecond}"
        val e = scores.getOrPut(key) { ScoreEntry() }
        val now = System.currentTimeMillis()
        if (now - e.at > 60_000L) {
            e.at = now
            Net.io.execute { try { fetchScore(m)?.let { e.score = it } } catch (_: Exception) {} }
        }
        return e.score
    }

    private fun fetchScore(m: Match): Score? {
        val a = JSONObject(Net.getText("$ESPN/${m.sport}/${m.leagueSlug}/scoreboard")).optJSONArray("events") ?: return null
        for (i in 0 until a.length()) {
            val comp = a.getJSONObject(i).optJSONArray("competitions")?.optJSONObject(0) ?: continue
            val teams = comp.optJSONArray("competitors") ?: continue
            var home = ""; var away = ""; var hs = ""; var aws = ""
            for (j in 0 until teams.length()) {
                val t = teams.getJSONObject(j)
                val name = t.optJSONObject("team")?.let { it.optString("shortDisplayName").ifBlank { it.optString("displayName") } }.orEmpty()
                    .replace("Internazionale", "Inter")
                if (t.optString("homeAway") == "home") { home = name; hs = t.optString("score") } else { away = name; aws = t.optString("score") }
            }
            if (home != m.home || away != m.away) continue
            val type = comp.optJSONObject("status")?.optJSONObject("type")
            val clock = type?.optString("shortDetail").orEmpty().ifBlank { comp.optJSONObject("status")?.optString("displayClock").orEmpty() }
            return Score(home, away, hs.ifBlank { "0" }, aws.ifBlank { "0" }, clock, type?.optString("state") == "in")
        }
        return null
    }

    /** A club also plays its national cups and in Europe; ESPN lists each competition separately. */
    private fun competitions(f: Follow): List<String> {
        if (f.sport != "soccer") return listOf(f.league)
        val cups = when (f.league.substringBefore('.')) {
            "ita" -> listOf("ita.1", "ita.2", "ita.coppa_italia", "ita.super_cup")
            "eng" -> listOf("eng.1", "eng.fa", "eng.league_cup")
            "esp" -> listOf("esp.1", "esp.copa_del_rey", "esp.super_cup")
            "ger" -> listOf("ger.1", "ger.dfb_pokal")
            "fra" -> listOf("fra.1", "fra.coupe_de_france")
            else -> emptyList()
        }
        return (listOf(f.league) + cups + listOf("uefa.champions", "uefa.europa", "uefa.europa.conf")).distinct()
    }

    private fun fetch(f: Follow): Match? {
        val now = Instant.now()
        val list = if (f.teamId != null) {
            competitions(f).flatMap { slug ->
                events("$ESPN/${f.sport}/$slug/teams/${f.teamId}/schedule" + if (f.sport == "soccer") "?fixture=true" else "", f.sport, slug)
            }
        } else {
            // A whole competition: its games over the next three weeks.
            val fmt = DateTimeFormatter.BASIC_ISO_DATE
            val from = LocalDate.now(ZoneId.of("UTC")).minusDays(1)
            events("$ESPN/${f.sport}/${f.league}/scoreboard?dates=${fmt.format(from)}-${fmt.format(from.plusDays(21))}&limit=200", f.sport, f.league)
        }
        val upcoming = list.filter { it.kickoff.plusSeconds(it.lengthSeconds).isAfter(now) }
        // 6.1: rugby and cricket don't answer a team's schedule or a date range, only single match days.
        val all = if (upcoming.isEmpty() && f.sport in BY_DAY) byCalendar(f).filter { it.kickoff.plusSeconds(it.lengthSeconds).isAfter(now) } else upcoming
        return all.minByOrNull { it.kickoff }
    }

    private val BY_DAY = setOf("rugby", "cricket")

    /**
     * The competition's calendar (its match days), then the next few of those days one by one; a team keeps only
     * its own games. Used only for [BY_DAY] sports.
     */
    private fun byCalendar(f: Follow): List<Match> {
        val base = "$ESPN/${f.sport}/${f.league}/scoreboard"
        val o = try { JSONObject(Net.getText(base)) } catch (e: Exception) { return emptyList() }
        fun mine(l: List<Match>) = if (f.teamId == null) l else l.filter { f.teamId in it.teamIds }
        val now = Instant.now()
        val today = mine(parseAll(o, f.sport, f.league))
        if (today.any { it.kickoff.plusSeconds(it.lengthSeconds).isAfter(now) }) return today
        val cal = o.optJSONArray("leagues")?.optJSONObject(0)?.optJSONArray("calendar") ?: return today
        val fmt = DateTimeFormatter.BASIC_ISO_DATE
        val from = LocalDate.now(ZoneId.of("UTC"))
        val days = (0 until cal.length()).mapNotNull { i ->
            val v = cal.opt(i)
            val d = (v as? String) ?: (v as? JSONObject)?.optString("startDate") ?: return@mapNotNull null
            instant(d)?.atZone(ZoneId.of("UTC"))?.toLocalDate()
        }.filter { !it.isBefore(from) }.distinct().sorted().take(if (f.teamId == null) 2 else 6)
        for (d in days) {
            val l = mine(events("$base?dates=${fmt.format(d)}", f.sport, f.league))
            if (l.isNotEmpty()) return l
        }
        return today
    }

    private fun instant(d: String): Instant? = try { Instant.parse(d) } catch (x: Exception) {
        try { Instant.parse(d.replace("Z", ":00Z")) } catch (y: Exception) { null }
    }

    private fun parseAll(o: JSONObject, sport: String, slug: String): List<Match> {
        val a = o.optJSONArray("events") ?: return emptyList()
        return (0 until a.length()).mapNotNull { a.optJSONObject(it)?.let { e -> parse(e, sport, slug) } }
    }

    private fun events(url: String, sport: String, slug: String): List<Match> = try {
        val a = JSONObject(Net.getText(url)).optJSONArray("events")
        if (a == null) emptyList() else (0 until a.length()).mapNotNull { parse(a.getJSONObject(it), sport, slug) }
    } catch (e: Exception) { emptyList() }

    private fun parse(e: JSONObject, sport: String, slug: String): Match? {
        val date = e.optString("date").takeIf { it.isNotBlank() } ?: return null
        val kickoff = try { Instant.parse(date) } catch (x: Exception) {
            try { Instant.parse(date.replace("Z", ":00Z")) } catch (y: Exception) { return null }
        }
        val comp = e.optJSONArray("competitions")?.optJSONObject(0) ?: return null
        val status = comp.optJSONObject("status")?.optJSONObject("type")
        if (status?.optBoolean("completed") == true) return null
        val teams = comp.optJSONArray("competitors") ?: return null
        var home = ""; var away = ""
        val ids = ArrayList<String>()
        for (i in 0 until teams.length()) {
            val t = teams.getJSONObject(i)
            (t.optString("id").ifBlank { t.optJSONObject("team")?.optString("id").orEmpty() }).takeIf { it.isNotBlank() }?.let { ids += it }
            t.optJSONObject("team")?.optString("id")?.takeIf { it.isNotBlank() && it !in ids }?.let { ids += it }
            val name = t.optJSONObject("team")?.let { it.optString("shortDisplayName").ifBlank { it.optString("displayName") } }.orEmpty()
                .replace("Internazionale", "Inter")
            if (t.optString("homeAway") == "home") home = name else away = name
        }
        if (home.isBlank() || away.isBlank()) return null
        val league = e.optJSONObject("league")
        val compName = league?.optString("abbreviation")?.takeIf { it.isNotBlank() }
            ?: league?.optString("name")?.takeIf { it.isNotBlank() }
            ?: NAMES[slug] ?: Follows.LEAGUES.firstOrNull { it.slug == slug }?.name ?: slug
        return Match(home, away, compName, slug, kickoff, sport, ids)
    }

    private val NAMES = mapOf(
        "uefa.champions" to "Champions League", "uefa.europa" to "Europa League", "uefa.europa.conf" to "Conference League",
        "ita.coppa_italia" to "Coppa Italia", "ita.super_cup" to "Supercoppa", "eng.fa" to "FA Cup", "eng.league_cup" to "League Cup",
        "esp.copa_del_rey" to "Copa del Rey", "esp.super_cup" to "Supercopa", "ger.dfb_pokal" to "DFB-Pokal", "fra.coupe_de_france" to "Coupe de France",
    )
}
