package app.layby

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder

/** The last thing watched on one platform. */
data class WatchEntry(
    val platform: String,
    val url: String,
    val title: String,
    val poster: String,
    val position: Int,
    val duration: Int,
    val time: Long,
) {
    /** Link that resumes playback. YouTube gets the timestamp; the paid services remember it themselves. */
    val resumeUrl: String
        get() {
            if (!url.contains("youtube.com/watch")) return url
            val u = Uri.parse(url)
            val b = u.buildUpon().clearQuery()
            u.queryParameterNames.filter { it != "t" }.forEach { k -> b.appendQueryParameter(k, u.getQueryParameter(k)) }
            return b.appendQueryParameter("t", "${position}s").build().toString()
        }

    val progress: Float get() = if (duration > 0) position.toFloat() / duration else 0f

    fun toJson(): JSONObject = JSONObject().put("platform", platform).put("url", url).put("title", title)
        .put("poster", poster).put("position", position).put("duration", duration).put("time", time)

    companion object {
        fun from(o: JSONObject) = WatchEntry(
            o.getString("platform"), o.getString("url"), o.optString("title"), o.optString("poster"),
            o.optInt("position"), o.optInt("duration"), o.optLong("time"),
        )
    }
}

object WatchStore {
    private const val KEY = "watched_v1"
    private val lock = Any()
    @Volatile var onChange: (() -> Unit)? = null

    fun all(c: Context): List<WatchEntry> = synchronized(lock) {
        val raw = Prefs.sp(c).getString(KEY, null) ?: return emptyList()
        try {
            val a = JSONArray(raw)
            (0 until a.length()).map { WatchEntry.from(a.getJSONObject(it)) }.sortedByDescending { it.time }
        } catch (e: Exception) { emptyList() }
    }

    private fun save(c: Context, list: List<WatchEntry>) {
        val a = JSONArray()
        list.forEach { a.put(it.toJson()) }
        Prefs.sp(c).edit().putString(KEY, a.toString()).apply()
    }

    fun remove(c: Context, platform: String) = synchronized(lock) {
        save(c, all(c).filter { it.platform != platform })
    }

    /** Called from the page every 15 s while something is playing. Keeps one entry per platform. */
    fun report(c: Context, url: String, rawTitle: String, subtitle: String, art: String, position: Int, duration: Int) {
        val site = Sites.forUrl(c, url) ?: return
        val title = cleanTitle(rawTitle, site.name).ifBlank { cleanTitle(subtitle, site.name) }
        if (title.isBlank()) return

        val previous = all(c).firstOrNull { it.platform == site.name }
        val sameShow = previous != null && previous.title == title
        val isYouTube = site.host == "youtube.com"

        // Poster: keep the one we already found for this show; otherwise look it up.
        val poster = when {
            sameShow && previous!!.poster.isNotBlank() -> previous.poster
            isYouTube -> art.ifBlank { youTubeThumb(url) }
            else -> art // the page's own artwork (no third-party lookups)
        }

        val entry = WatchEntry(site.name, url, title, poster, position, duration, System.currentTimeMillis())
        synchronized(lock) {
            save(c, listOf(entry) + all(c).filter { it.platform != site.name })
        }
        Net.main.post { onChange?.invoke() }
    }

    private fun cleanTitle(t: String, platform: String): String {
        var s = t.trim()
        // Drop platform suffixes like " - YouTube", " | Netflix", "Watch ... | Disney+"
        for (sep in listOf(" | ", " - ", " – ", " · ")) {
            val i = s.lastIndexOf(sep)
            if (i > 0) {
                val tail = s.substring(i + sep.length).lowercase()
                if (tail.contains(platform.lowercase().take(4)) || tail.length <= 14) s = s.substring(0, i)
            }
        }
        s = s.removePrefix("Watch ").removePrefix("Guarda ").trim()
        // Generic page titles are useless.
        if (s.equals(platform, true) || s.length < 2) return ""
        return s
    }

    private fun youTubeThumb(url: String): String {
        val id = Uri.parse(url).getQueryParameter("v") ?: return ""
        return "https://i.ytimg.com/vi/$id/hqdefault.jpg"
    }

    /** No external poster lookups in the public version. */
    fun posterFor(title: String): String? = null
}
