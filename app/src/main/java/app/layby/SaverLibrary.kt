package app.layby

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import app.layby.ScreensaverView.Clip
import app.layby.ScreensaverView.Phase

/**
 * Which screensaver videos play: the built-in ones you haven't switched off, plus videos you added
 * (files from the phone or web links), each tied to a time of day or "any time".
 */
object SaverLibrary {
    private const val PREFS = "screensaver"
    private const val OFF = "off_ids"
    private const val MINE = "my_videos"

    /** A video you added. [time] is "any", "day", "golden" or "night". */
    data class Mine(val id: String, val title: String, val uri: String, val time: String) {
        fun clip() = Clip("my:$id", title, listOf(uri))
        fun fits(p: Phase) = time == "any" || time == p.name.lowercase()
    }

    val TIMES = listOf("any" to "Any time", "day" to "Day", "golden" to "Sunrise and sunset", "night" to "Night")
    fun timeLabel(t: String) = tr(TIMES.firstOrNull { it.first == t }?.second ?: "Any time")
    fun phaseLabel(p: Phase) = tr(when (p) { Phase.DAY -> "Day"; Phase.GOLDEN -> "Sunrise and sunset"; Phase.NIGHT -> "Night" })

    fun builtIn(p: Phase): List<Clip> = when (p) {
        Phase.DAY -> ScreensaverView.DAY; Phase.GOLDEN -> ScreensaverView.GOLDEN; Phase.NIGHT -> ScreensaverView.NIGHT
    }

    private fun prefs(c: Context) = c.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun off(c: Context): Set<String> = prefs(c).getStringSet(OFF, emptySet())!!.toSet()
    fun isOn(c: Context, id: String) = id !in off(c)

    fun setOn(c: Context, ids: Collection<String>, on: Boolean) {
        val s = off(c).toMutableSet()
        if (on) s.removeAll(ids.toSet()) else s.addAll(ids)
        prefs(c).edit().putStringSet(OFF, s).apply()
    }

    fun mine(c: Context): List<Mine> = try {
        val a = JSONArray(prefs(c).getString(MINE, "[]"))
        (0 until a.length()).map { i ->
            val o = a.getJSONObject(i)
            Mine(o.getString("id"), o.getString("title"), o.getString("uri"), o.optString("time", "any"))
        }
    } catch (e: Exception) { emptyList() }

    private fun saveMine(c: Context, l: List<Mine>) {
        val a = JSONArray()
        l.forEach { a.put(JSONObject().put("id", it.id).put("title", it.title).put("uri", it.uri).put("time", it.time)) }
        prefs(c).edit().putString(MINE, a.toString()).apply()
    }

    fun add(c: Context, title: String, uri: String, time: String) =
        saveMine(c, mine(c) + Mine(System.nanoTime().toString(36), title, uri, time))

    fun remove(c: Context, id: String) = saveMine(c, mine(c).filterNot { it.id == id })

    fun setTime(c: Context, id: String, time: String) =
        saveMine(c, mine(c).map { if (it.id == id) it.copy(time = time) else it })

    /**
     * Videos for this time of day. If you've switched them all off, any video that is on plays instead,
     * and if everything is off, the built-in ones for this time of day.
     */
    /** One video chosen to play on its own (null = a mix by the time of day). */
    fun pinned(c: Context): String? = prefs(c).getString("pinned", null)
    fun pin(c: Context, id: String?) { prefs(c).edit().putString("pinned", id).apply() }
    fun allClips(c: Context): List<Clip> = Phase.values().flatMap { builtIn(it) } + mine(c).map { it.clip() }
    fun pinnedClip(c: Context): Clip? = pinned(c)?.let { id -> allClips(c).firstOrNull { it.id == id } }
    private fun Clip.isYouTube() = urls.singleOrNull()?.let { app.layby.core.YtLink.isSaverYouTube(it) } == true
    /** 6.0: the YouTube address to open in the web player, when the chosen screensaver video is a YouTube link. */
    fun pinnedYouTube(c: Context): String? = pinnedClip(c)?.takeIf { it.isYouTube() }?.urls?.single()

    /** "Play on the car" pressed while the phone wasn't connected: the screensaver opens when the car connects. */
    fun startOnConnect(c: Context, on: Boolean) { prefs(c).edit().putBoolean("start_on_connect", on).apply() }
    fun takeStartOnConnect(c: Context): Boolean = prefs(c).getBoolean("start_on_connect", false).also { if (it) startOnConnect(c, false) }

    fun pool(c: Context, p: Phase): List<Clip> {
        pinnedClip(c)?.takeIf { !it.isYouTube() }?.let { return listOf(it) }
        val off = off(c); val mine = mine(c).filterNot { app.layby.core.YtLink.isSaverYouTube(it.uri) } // YouTube plays on its own (6.0)
        val now = builtIn(p).filter { it.id !in off } + mine.filter { it.fits(p) && it.clip().id !in off }.map { it.clip() }
        if (now.isNotEmpty()) return now
        val any = Phase.values().flatMap { builtIn(it) }.filter { it.id !in off } + mine.filter { it.clip().id !in off }.map { it.clip() }
        return any.ifEmpty { builtIn(p) }
    }
}
