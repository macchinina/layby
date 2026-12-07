package app.layby

import android.content.Context
import org.json.JSONObject
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

/** One session of a Formula 1 weekend. */
data class F1Session(val name: String, val start: Instant, val minutes: Int) {
    val end: Instant get() = start.plusSeconds(minutes * 60L)
    fun isLive(now: Instant = Instant.now()) = !now.isBefore(start) && now.isBefore(end)
    fun isOver(now: Instant = Instant.now()) = !now.isBefore(end)
}

data class F1Weekend(val race: String, val circuit: String, val sessions: List<F1Session>) {
    /** The session on now, or else the next one. */
    fun current(now: Instant = Instant.now()) = sessions.firstOrNull { !it.isOver(now) }
}

/**
 * Formula 1 timetable (practice, sprint, qualifying, race) from the free Jolpica F1 database.
 * Times shown in the phone's time zone.
 */
object F1Schedule {
    private const val CACHE_MS = 60 * 60 * 1000L
    @Volatile private var cached: F1Weekend? = null
    @Volatile private var fetchedAt = 0L

    /** Returns the cached weekend right away and refreshes in the background when stale. */
    fun next(c: Context, onUpdate: (F1Weekend?) -> Unit): F1Weekend? {
        val now = System.currentTimeMillis()
        val stale = cached?.current() == null
        if (now - fetchedAt > CACHE_MS || (stale && now - fetchedAt > 5 * 60_000L)) {
            fetchedAt = now
            Net.io.execute {
                val w = try { fetch() } catch (e: Throwable) { null }
                val before = cached
                // On failure try again in five minutes (the "stale" rule above), not at once: that looped.
                if (w != null) cached = w
                if (cached != before) Net.main.post { onUpdate(cached) }
            }
        }
        return cached?.takeIf { it.current() != null }
    }

    private fun fetch(): F1Weekend? {
        val year = ZonedDateTime.now(ZoneId.of("UTC")).year
        return season(year.toString()) ?: season((year + 1).toString())
    }

    /** First weekend of the season that isn't over yet. */
    private fun season(year: String): F1Weekend? {
        val races = JSONObject(Net.getText("https://api.jolpi.ca/ergast/f1/$year.json?limit=40"))
            .getJSONObject("MRData").getJSONObject("RaceTable").optJSONArray("Races") ?: return null
        val now = Instant.now()
        for (i in 0 until races.length()) {
            val w = parse(races.getJSONObject(i)) ?: continue
            if (w.sessions.any { !it.isOver(now) }) return w
        }
        return null
    }

    private fun parse(r: JSONObject): F1Weekend? {
        fun at(o: JSONObject?): Instant? {
            o ?: return null
            val d = o.optString("date").ifBlank { return null }
            val t = o.optString("time").ifBlank { "12:00:00Z" }
            return try { Instant.parse("${d}T$t".let { if (it.endsWith("Z")) it else it + "Z" }) } catch (e: Exception) { null }
        }
        val list = listOfNotNull(
            at(r.optJSONObject("FirstPractice"))?.let { F1Session("Practice 1", it, 60) },
            at(r.optJSONObject("SecondPractice"))?.let { F1Session("Practice 2", it, 60) },
            at(r.optJSONObject("ThirdPractice"))?.let { F1Session("Practice 3", it, 60) },
            at(r.optJSONObject("SprintQualifying") ?: r.optJSONObject("SprintShootout"))?.let { F1Session("Sprint Qualifying", it, 45) },
            at(r.optJSONObject("Sprint"))?.let { F1Session("Sprint", it, 60) },
            at(r.optJSONObject("Qualifying"))?.let { F1Session("Qualifying", it, 60) },
            at(r)?.let { F1Session("Race", it, 120) },
        ).sortedBy { it.start }
        if (list.isEmpty()) return null
        val circuit = r.optJSONObject("Circuit")?.let { c ->
            listOf(c.optString("circuitName"), c.optJSONObject("Location")?.optString("country").orEmpty()).filter { it.isNotBlank() }.joinToString(", ")
        }.orEmpty()
        return F1Weekend(r.optString("raceName", "Grand Prix"), circuit, list)
    }
}
