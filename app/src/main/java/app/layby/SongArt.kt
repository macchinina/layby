package app.layby

import org.json.JSONObject
import java.net.URLEncoder

/**
 * The album cover for the song a radio station announces ("Artist - Title"), from Apple's free iTunes Search
 * (the directory Layby already uses for podcasts). Only the announced artist and title are sent, nothing about
 * the listener or the station. Remembered per song, so a song is looked up once. Off in Settings › Radio covers.
 */
object SongArt {
    private val cache by lazy { android.util.LruCache<String, String>(200) }
    private val pending = HashSet<String>()

    /** "Artist - Title" (also "–" and "|"), or null when the text doesn't look like a song. Pure, for tests. */
    fun split(song: String?, station: String = ""): Pair<String, String>? {
        val s = song?.trim().orEmpty()
        if (s.length < 5 || s.length > 160) return null
        val low = s.lowercase()
        if (listOf("http", "www.", ".com", ".it ", "advert", "pubblicit", "jingle", "news", "notizie", "meteo").any { it in low }) return null
        if (station.isNotBlank() && low.contains(station.lowercase())) return null
        val parts = s.split(Regex("\\s+[-–—|]\\s+"), limit = 2)
        if (parts.size < 2) return null
        val artist = parts[0].trim(); val title = parts[1].trim().replace(Regex("\\s*\\((radio edit|edit|live|official.*)\\)$", RegexOption.IGNORE_CASE), "")
        if (artist.length < 2 || title.length < 2) return null
        return artist to title
    }

    private fun norm(s: String) = s.lowercase().replace(Regex("[^\\p{L}\\p{N}]"), "")

    /** The cover's address if known now; otherwise looks it up off the main thread and calls [done] when found. */
    fun get(song: String?, station: String, done: () -> Unit): String? {
        val (artist, title) = split(song, station) ?: return null
        val key = norm(artist) + "|" + norm(title)
        cache.get(key)?.let { return it.ifBlank { null } }
        synchronized(pending) { if (!pending.add(key)) return null }
        Net.io.execute {
            val url = try { find(artist, title) } catch (_: Exception) { null }
            cache.put(key, url.orEmpty()) // "" = no cover: not asked again
            synchronized(pending) { pending.remove(key) }
            if (url != null) Net.main.post(done)
        }
        return null
    }

    private fun find(artist: String, title: String): String? {
        val q = URLEncoder.encode("$artist $title", "UTF-8")
        val j = JSONObject(Net.getText("https://itunes.apple.com/search?media=music&entity=song&limit=5&term=$q"))
        val a = j.optJSONArray("results") ?: return null
        val na = norm(artist)
        for (i in 0 until a.length()) {
            val r = a.getJSONObject(i)
            val ra = norm(r.optString("artistName"))
            if (ra.isEmpty() || !(ra.contains(na.take(12)) || na.contains(ra.take(12)))) continue
            val art = r.optString("artworkUrl100").takeIf { it.startsWith("https://") } ?: continue
            return art.replace("100x100bb", "600x600bb")
        }
        return null
    }
}
