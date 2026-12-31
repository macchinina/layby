package app.layby

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

/**
 * Internet radio from Radio Browser (radio-browser.info), a free, open, community directory of stations whose
 * servers check the streams regularly. Layby ships no stations: the list comes from the directory, the sound from
 * each station's own server. Only searches go to Radio Browser (the country, a genre or the words typed); Layby
 * never uses its "click" or "vote" counters, so it isn't told which stations you play.
 */
object Radio {
    class Station(
        val id: String, val name: String, val url: String, val logo: String = "",
        val country: String = "", val countryCode: String = "", val tags: String = "",
        val codec: String = "", val bitrate: Int = 0, val hls: Boolean = false,
    ) {
        /** 6.1: the stream also has a picture (Radio Browser records a video codec such as H.264 at its last check). */
        val hasVideo: Boolean get() = VIDEO_CODEC.containsMatchIn(codec)

        /** "Italy · 128 kbps MP3 · pop, rock" */
        val details: String get() = listOfNotNull(
            country.takeIf { it.isNotBlank() },
            if (bitrate > 0 || codec.isNotBlank()) listOf(if (bitrate > 0) "$bitrate kbps" else "", codec).filter { it.isNotBlank() }.joinToString(" ") else null,
            tags.split(',').map { it.trim() }.filter { it.isNotBlank() }.take(3).joinToString(", ").takeIf { it.isNotBlank() },
        ).joinToString(" · ")

        fun toJson() = JSONObject().put("id", id).put("name", name).put("url", url).put("logo", logo).put("country", country)
            .put("cc", countryCode).put("tags", tags).put("codec", codec).put("br", bitrate).put("hls", hls)

        companion object {
            fun fromJson(o: JSONObject) = Station(o.optString("id"), o.optString("name"), o.optString("url"), o.optString("logo"),
                o.optString("country"), o.optString("cc"), o.optString("tags"), o.optString("codec"), o.optInt("br"), o.optBoolean("hls"))
        }
    }

    private val VIDEO_CODEC = Regex("H\\.?26[45]|HEVC|\\bAVC\\b|VP[89]|AV1|THEORA|MPEG-?4 ?VIDEO", RegexOption.IGNORE_CASE)

    /** Genres offered as chips (Radio Browser tags). */
    val GENRES = listOf("news", "talk", "pop", "rock", "dance", "jazz", "classical", "80s", "90s", "chillout", "hits", "sport", "country", "hiphop", "electronic", "oldies")

    /** The directory's servers. Asked in a random order; the next one is tried if one doesn't answer. */
    private val SERVERS = listOf("de1", "de2", "nl1", "at1", "fi1")
    @Volatile private var good: String? = null

    /**
     * 6.1: the country for "Top stations in …": one picked in Radio, otherwise the same as Free TV and Find (the
     * mobile network's country, then the phone's region). Before, only the phone's region was used, so a phone set
     * to English (United States) showed American stations everywhere. Nothing is looked up from the location.
     */
    @Volatile private var app: Context? = null
    fun init(c: Context) { app = c.applicationContext }
    fun homeCountry(): String = app?.let { c -> prefs(c).getString("country", null)?.takeIf { it.length == 2 } ?: WhereToWatch.country(c) }
        ?: Locale.getDefault().country.uppercase().takeIf { it.length == 2 } ?: "IT"
    fun chosenCountry(c: Context): String = prefs(c).getString("country", null).orEmpty()
    fun setCountry(c: Context, cc: String) = prefs(c).edit().apply { if (cc.isBlank()) remove("country") else putString("country", cc) }.apply()
    fun countryName(cc: String): String = Locale("", cc).getDisplayCountry(Locale(L10n.lang)).ifBlank { cc }

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")

    private fun get(path: String): String {
        val order = listOfNotNull(good) + SERVERS.shuffled().filter { it != good }
        var last: Exception? = null
        for (s in order) {
            try {
                val c = URL("https://$s.api.radio-browser.info$path").openConnection() as HttpURLConnection
                c.connectTimeout = 6000; c.readTimeout = 10000
                c.setRequestProperty("User-Agent", "Layby (+https://getlayby.com)")
                try {
                    if (c.responseCode != 200) throw java.io.IOException("HTTP ${c.responseCode}")
                    val t = c.inputStream.bufferedReader().readText()
                    good = s
                    return t
                } finally { c.disconnect() }
            } catch (e: Exception) { last = e; if (good == s) good = null }
        }
        throw last ?: java.io.IOException("no server")
    }

    private fun list(path: String): List<Station> = try {
        val a = JSONArray(get(path))
        (0 until a.length()).mapNotNull { parse(a.getJSONObject(it)) }.distinctBy { it.name.lowercase() + "|" + it.countryCode }
    } catch (e: Exception) { emptyList() }

    private fun parse(o: JSONObject): Station? {
        val url = o.optString("url_resolved").ifBlank { o.optString("url") }.trim()
        if (!url.startsWith("http")) return null
        val name = o.optString("name").trim().ifBlank { return null }
        return Station(
            o.optString("stationuuid"), name, url, logoOf(o.optString("favicon"), o.optString("homepage")),
            o.optString("country"), o.optString("countrycode"), o.optString("tags"), o.optString("codec"),
            o.optInt("bitrate"), o.optInt("hls") == 1,
        )
    }

    /**
     * The station's own logo; when Radio Browser has none, the icon of the station's website (through Google's
     * favicon service, as Layby does for websites). Pure, for tests.
     */
    fun logoOf(favicon: String, homepage: String): String {
        val f = favicon.trim()
        if (f.startsWith("http")) return f
        val host = try { android.net.Uri.parse(homepage.trim()).host.orEmpty() } catch (_: Exception) { "" }
        return if (host.contains('.')) "https://www.google.com/s2/favicons?domain=$host&sz=128" else ""
    }

    /** A logo for a station saved before 5.2 without one: asked from Radio Browser once. Runs on a background thread. */
    fun logoFor(id: String): String = try {
        val a = JSONArray(get("/json/stations/byuuid/${enc(id)}"))
        if (a.length() == 0) "" else logoOf(a.getJSONObject(0).optString("favicon"), a.getJSONObject(0).optString("homepage"))
    } catch (_: Exception) { "" }

    /** Album covers for the song playing (Settings › Radio covers), on unless turned off. */
    fun coversOn(c: android.content.Context) = Prefs.sp(c).getBoolean("radio_covers", true)
    fun setCovers(c: android.content.Context, on: Boolean) { Prefs.sp(c).edit().putBoolean("radio_covers", on).apply() }

    private const val COMMON = "hidebroken=true&order=clickcount&reverse=true"

    /** The most listened stations of a country. Runs on a background thread. */
    fun top(countryCode: String, limit: Int = 60) = list("/json/stations/search?countrycode=${enc(countryCode)}&$COMMON&limit=$limit")

    /** Stations of a genre, in a country (or everywhere when [countryCode] is null). */
    fun genre(tag: String, countryCode: String?, limit: Int = 60) =
        list("/json/stations/search?tag=${enc(tag)}&tagExact=true" + (countryCode?.let { "&countrycode=${enc(it)}" } ?: "") + "&$COMMON&limit=$limit")

    /**
     * 6.1: stations that also send a picture, in a country (and genre), or everywhere when [countryCode] is null.
     * Radio Browser lists the codecs it knows: the video ones are asked one by one. Runs on a background thread.
     */
    fun withVideo(countryCode: String?, tag: String? = null, limit: Int = 60): List<Station> {
        val codecs = try {
            val a = JSONArray(get("/json/codecs"))
            (0 until a.length()).map { a.getJSONObject(it).optString("name") }.filter { VIDEO_CODEC.containsMatchIn(it) }
        } catch (_: Exception) { emptyList() }
        val extra = (countryCode?.let { "&countrycode=${enc(it)}" } ?: "") + (tag?.let { "&tag=${enc(it)}&tagExact=true" } ?: "")
        val found = codecs.take(12).flatMap { list("/json/stations/search?codec=${enc(it)}$extra&$COMMON&limit=$limit") } +
            (if (codecs.isEmpty()) list("/json/stations/search?tag=video$extra&$COMMON&limit=$limit") else emptyList())
        return found.filter { it.hasVideo }.distinctBy { it.id }.take(limit)
    }

    /** Stations whose name matches the words typed, everywhere. */
    fun search(q: String, limit: Int = 60): List<Station> {
        val t = q.trim(); if (t.isEmpty()) return emptyList()
        return list("/json/stations/search?name=${enc(t)}&$COMMON&limit=$limit")
    }

    // ---------- favourites, recent stations and your own links (kept on the phone) ----------

    private fun prefs(c: Context) = c.getSharedPreferences("radio", Context.MODE_PRIVATE)
    private fun read(c: Context, key: String): List<Station> = try {
        val a = JSONArray(prefs(c).getString(key, "[]"))
        (0 until a.length()).map { Station.fromJson(a.getJSONObject(it)) }
    } catch (e: Exception) { emptyList() }
    private fun write(c: Context, key: String, l: List<Station>) =
        prefs(c).edit().putString(key, JSONArray().apply { l.forEach { put(it.toJson()) } }.toString()).apply()

    fun favourites(c: Context) = read(c, "fav")
    fun isFavourite(c: Context, s: Station) = favourites(c).any { it.id == s.id }
    fun setFavourite(c: Context, s: Station, on: Boolean) {
        val l = favourites(c).filterNot { it.id == s.id }
        write(c, "fav", if (on) l + s else l)
        changed()
    }
    fun moveFavourite(c: Context, s: Station, delta: Int) {
        val l = favourites(c).toMutableList(); val i = l.indexOfFirst { it.id == s.id }; val j = i + delta
        if (i < 0 || j !in l.indices) return
        l[i] = l[j].also { l[j] = l[i] }; write(c, "fav", l); changed()
    }

    fun recent(c: Context) = read(c, "recent")
    fun played(c: Context, s: Station) { write(c, "recent", (listOf(s) + recent(c).filterNot { it.id == s.id }).take(12)); changed() }
    fun last(c: Context): Station? = recent(c).firstOrNull()
    fun clearRecent(c: Context) { write(c, "recent", emptyList()); changed() }

    /** A stream link added by hand (a station that isn't in the directory). It becomes a favourite. */
    fun addOwn(c: Context, name: String, url: String): Station {
        val s = Station("own:" + url.hashCode().toString(16), name.ifBlank { url.substringAfter("://").substringBefore('/') }, url.trim(),
            hls = url.contains(".m3u8", ignoreCase = true))
        setFavourite(c, s, true)
        return s
    }

    /** Told when favourites or recent stations change (the car screen redraws its lists). */
    @Volatile var onChange: (() -> Unit)? = null
    private fun changed() { onChange?.let { cb -> Net.main.post { cb() } } }
}
