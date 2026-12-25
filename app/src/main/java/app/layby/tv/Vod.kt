package app.layby.tv

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.util.JsonReader
import android.util.JsonToken
import app.layby.Net
import app.layby.Prefs
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/*
 * 5.1: films and series that some IPTV playlists offer besides live channels (Xtream "VOD" and "Series", or the
 * /movie/ and /series/ links of an M3U). Layby only reads what the user's own playlist lists; it adds information
 * (genres, plot, ratings) from TMDB and IMDb through Layby's server, which receives only the title. Part of Premium.
 * Written for Layby (MIT).
 */

/** A film or a series as one playlist lists it. For a film, [url] is the file; a series has episodes. */
data class VodItem(
    val sourceId: String, val kind: String, val id: String, val name: String, val poster: String, val category: String,
    val year: String, val rating: String, val plot: String, val tmdb: String, val url: String, val added: Long,
) {
    val key: String get() = "vod:$sourceId:$kind:$id"
    val isSeries: Boolean get() = kind == SERIES
    companion object { const val MOVIE = "movie"; const val SERIES = "series" }
}

data class Episode(val season: Int, val num: Int, val title: String, val url: String, val plot: String, val image: String, val secs: Int) {
    fun label() = "S%02d E%02d".format(season, num)
}

/** What TMDB (and IMDb, when the server has an OMDb key) says about a title. */
data class TitleInfo(
    val found: Boolean, val title: String = "", val year: String = "", val overview: String = "", val genres: List<String> = emptyList(),
    val poster: String = "", val backdrop: String = "", val runtime: Int = 0, val cast: List<String> = emptyList(),
    val tmdbRating: String = "", val imdbId: String = "", val imdbRating: String = "", val source: String = "",
)

object VodRepo {
    @Volatile var movies: List<VodItem> = emptyList(); private set
    @Volatile var series: List<VodItem> = emptyList(); private set
    @Volatile var loading = false; private set
    @Volatile var lastError = ""; private set
    @Volatile private var lastRefresh = 0L
    private const val REFRESH_MS = 24 * 3600_000L
    private val listeners = mutableListOf<() -> Unit>()
    fun addListener(l: () -> Unit) { listeners += l }
    fun removeListener(l: () -> Unit) { listeners -= l }
    private fun changed() = Net.main.post { listeners.toList().forEach { it() } }

    /** M3U films and episodes, kept by the live-channel loader while it reads the same file (no second download). */
    internal val fromM3u = java.util.concurrent.ConcurrentHashMap<String, List<RawChannel>>()
    /** Keep M3U films and episodes only for Premium (the hub is Premium): everyone else's playlists stay light. */
    @Volatile internal var collect = false

    fun all(): List<VodItem> = movies + series
    fun find(key: String) = movies.firstOrNull { it.key == key } ?: series.firstOrNull { it.key == key }

    // ---------- 5.1: which categories each playlist loads ----------
    // Big playlists list 50,000 films and 10,000 series: only the categories the user picks are loaded (for an
    // Xtream playlist only those are even downloaded). A category is "movie|<name>" or "series|<name>". Nothing
    // picked yet: the categories of the phone's own country (from the "IT | …" prefix), or all when none is marked.

    /** A category a playlist offers, with how many titles it had the last time it was read (-1 = not known). */
    data class Cat(val kind: String, val name: String, val count: Int) {
        val key get() = "$kind|$name"
        val country: String get() = countryOf(name)
        /** The name without its country prefix: "IT | Azione" → "Azione" (often the genre). */
        val label: String get() = labelOf(name)
    }

    private val countryCache = java.util.concurrent.ConcurrentHashMap<String, String>()
    fun countryOf(category: String): String = countryCache.getOrPut(category) { Countries.detect(category, "", "") }
    private val PREFIX = Regex("^\\W*[A-Za-z]{2,3}\\W*[|:\\-\\]]\\s*")
    fun labelOf(category: String): String = if (countryOf(category) == "OTHER") category.trim() else category.replace(PREFIX, "").trim().ifBlank { category.trim() }

    /** The categories picked for this playlist, or null when nothing was picked yet. */
    fun picked(c: Context, sourceId: String): Set<String>? = Prefs.sp(c).getString("vod_pick_$sourceId", null)?.let { s ->
        try { JSONArray(s).let { a -> (0 until a.length()).map { a.getString(it) }.toSet() } } catch (_: Exception) { null }
    }

    fun setPicked(c: Context, sourceId: String, keys: Set<String>) {
        Prefs.sp(c).edit().putString("vod_pick_$sourceId", JSONArray(keys.toList()).toString()).apply()
    }

    /** The categories that load for this playlist, out of [all] it offers. */
    fun loadedKeys(c: Context, sourceId: String, all: Collection<Cat>): Set<String> {
        picked(c, sourceId)?.let { return it }
        val home = Countries.PREFERRED.firstOrNull()
        val mine = all.filter { it.country == home }.map { it.key }.toSet()
        return if (mine.isNotEmpty()) mine else all.map { it.key }.toSet()
    }

    private fun catsFile(c: Context, sourceId: String) = File(File(c.filesDir, "vod").apply { mkdirs() }, "cats_$sourceId.json")

    /** The categories last seen for a playlist (kept on the phone, so the picker opens at once). */
    fun knownCats(c: Context, sourceId: String): List<Cat> = try {
        val a = JSONArray(catsFile(c, sourceId).readText())
        (0 until a.length()).map { a.getJSONArray(it).let { e -> Cat(e.getString(0), e.getString(1), e.optInt(2, -1)) } }
    } catch (_: Exception) { emptyList() }

    private fun saveCats(c: Context, sourceId: String, cats: Collection<Cat>) { try {
        catsFile(c, sourceId).writeText(JSONArray(cats.map { JSONArray(listOf(it.kind, it.name, it.count)) }).toString())
    } catch (_: Exception) {} }

    /**
     * Every category a playlist offers, for the picker. Xtream: two small lists from the server (counts kept from
     * the last load); M3U: the whole file is read (its films and episodes are in it). Call off the main thread.
     */
    fun fetchCats(c: Context, src: SourceCfg): List<Cat> {
        val known = knownCats(c, src.id).associateBy { it.key }
        val x = TvSources.xtreamOf(src)
        val out = if (x != null) {
            val api = "${x.base}/player_api.php?username=${TvSources.enc(x.user)}&password=${TvSources.enc(x.pass)}"
            cats(api, "get_vod_categories").values.map { Cat(VodItem.MOVIE, it, known["${VodItem.MOVIE}|$it"]?.count ?: -1) } +
                cats(api, "get_series_categories").values.map { Cat(VodItem.SERIES, it, known["${VodItem.SERIES}|$it"]?.count ?: -1) }
        } else {
            val (m, s) = fromM3uRaws(src.id, TvLoader.vodOnly(src))
            countCats(m, s)
        }
        if (out.isNotEmpty()) saveCats(c, src.id, mergeCounts(out, known))
        return mergeCounts(out, known)
    }

    private fun countCats(m: List<VodItem>, s: List<VodItem>): List<Cat> =
        m.groupingBy { it.category }.eachCount().map { Cat(VodItem.MOVIE, it.key, it.value) } +
            s.groupingBy { it.category }.eachCount().map { Cat(VodItem.SERIES, it.key, it.value) }

    private fun mergeCounts(fresh: List<Cat>, known: Map<String, Cat>) =
        fresh.map { f -> if (f.count < 0) known[f.key]?.let { f.copy(count = it.count) } ?: f else f }.distinctBy { it.key }

    fun ensureLoaded(c: Context) {
        val app = c.applicationContext
        collect = true
        if (lastRefresh == 0L) lastRefresh = cacheFile(app).takeIf { it.exists() }?.lastModified() ?: 0L
        val due = System.currentTimeMillis() - lastRefresh > REFRESH_MS
        if (movies.isEmpty() && series.isEmpty()) Net.io.execute { loadCache(app); changed(); if (due) refresh(app) }
        else if (due) refresh(app)
    }

    fun refresh(c: Context) {
        if (loading) return
        val app = c.applicationContext
        loading = true; lastRefresh = System.currentTimeMillis(); changed()
        Net.io.execute {
            try { doRefresh(app) } catch (e: Throwable) { lastError = e.message ?: "Error" }
            loading = false; changed()
        }
    }

    private fun doRefresh(c: Context) {
        val m = ArrayList<VodItem>(); val s = ArrayList<VodItem>()
        var err = ""
        val failed = HashSet<String>()
        for (src in TvSources.all(c)) {
            try {
                val x = TvSources.xtreamOf(src)
                if (x != null) { m += xtreamMovies(c, src, x); s += xtreamSeries(c, src, x) }
                else (fromM3u.remove(src.id) ?: TvLoader.vodOnly(src)).let { raws ->
                    val (mm, ss) = fromM3uRaws(src.id, raws)
                    val all = countCats(mm, ss)
                    saveCats(c, src.id, all) // the whole file was read: every category with its count
                    val keep = loadedKeys(c, src.id, all)
                    m += mm.filter { "${it.kind}|${it.category}" in keep }; s += ss.filter { "${it.kind}|${it.category}" in keep }
                }
            } catch (e: Exception) { err = "${src.name}: ${e.message ?: "error"}"; failed += src.id }
        }
        // A playlist that failed this time keeps what it had; a removed playlist's titles go.
        val ok = TvSources.all(c).map { it.id }.toSet()
        m += movies.filter { it.sourceId in failed }; s += series.filter { it.sourceId in failed }
        if (m.isEmpty() && s.isEmpty() && err.isNotEmpty()) { lastError = err; return }
        movies = m.distinctBy { it.key }.filter { it.sourceId in ok }
        series = s.distinctBy { it.key }.filter { it.sourceId in ok }
        lastError = err
        saveCache(c)
    }

    // ---------- Xtream ----------

    private fun cats(api: String, action: String): Map<String, String> = try {
        val a = JSONArray(TvNet.text("$api&action=$action", 60_000))
        (0 until a.length()).associate { a.getJSONObject(it).let { o -> o.optString("category_id") to o.optString("category_name") } }
    } catch (_: Exception) { emptyMap() }

    /** Reads a big JSON array of objects item by item, every value as text. */
    private fun eachObject(url: String, block: (Map<String, String>) -> Unit) = TvNet.open(url, 240_000) { inp ->
        JsonReader(inp.bufferedReader()).use { r ->
            r.isLenient = true
            if (r.peek() != JsonToken.BEGIN_ARRAY) { r.skipValue(); return@use }
            r.beginArray()
            while (r.hasNext()) {
                if (r.peek() != JsonToken.BEGIN_OBJECT) { r.skipValue(); continue }
                val o = HashMap<String, String>()
                r.beginObject()
                while (r.hasNext()) {
                    val k = r.nextName()
                    when (r.peek()) {
                        JsonToken.STRING, JsonToken.NUMBER -> o[k] = r.nextString()
                        JsonToken.BOOLEAN -> o[k] = r.nextBoolean().toString()
                        else -> r.skipValue()
                    }
                }
                r.endObject()
                block(o)
            }
            r.endArray()
        }
    }

    /**
     * The calls that fetch only the picked categories: one per category when few are picked, otherwise the whole
     * list once (filtered here). Records how many titles each fetched category has.
     */
    private fun xtreamPicked(c: Context, src: SourceCfg, kind: String, names: Map<String, String>, api: String, action: String, block: (Map<String, String>) -> Unit) {
        val known = knownCats(c, src.id)
        val all = names.values.map { n -> known.firstOrNull { it.kind == kind && it.name == n } ?: Cat(kind, n, -1) } + known.filter { it.kind != kind }
        val keep = loadedKeys(c, src.id, all)
        val ids = names.filter { "$kind|${it.value}" in keep }.keys
        val counts = HashMap<String, Int>()
        val count: (Map<String, String>) -> Unit = { o -> names[o["category_id"]]?.let { n -> counts[n] = (counts[n] ?: 0) + 1 } }
        if (ids.isEmpty()) { } else if (ids.size <= 25 && ids.size < names.size) ids.forEach { id ->
            eachObject("$api&action=$action&category_id=${TvSources.enc(id)}") { o -> if (o["category_id"] == null || o["category_id"] == id) { count(o); block(o) } }
        } else eachObject("$api&action=$action") { o -> count(o); if (o["category_id"] in ids) block(o) }
        saveCats(c, src.id, all.map { if (it.kind == kind && counts.containsKey(it.name)) it.copy(count = counts[it.name]!!) else it })
    }

    private fun xtreamMovies(c: Context, src: SourceCfg, x: TvSources.Xtream): List<VodItem> {
        val auth = "username=${TvSources.enc(x.user)}&password=${TvSources.enc(x.pass)}"
        val api = "${x.base}/player_api.php?$auth"
        val names = cats(api, "get_vod_categories")
        val u = TvSources.enc(x.user); val p = TvSources.enc(x.pass)
        val out = ArrayList<VodItem>()
        xtreamPicked(c, src, VodItem.MOVIE, names, api, "get_vod_streams") { o ->
            val id = o["stream_id"] ?: return@xtreamPicked
            val ext = o["container_extension"].orEmpty().ifBlank { "mp4" }
            val name = o["name"].orEmpty()
            out += VodItem(src.id, VodItem.MOVIE, id, name, o["stream_icon"].orEmpty(), names[o["category_id"]].orEmpty(),
                yearOf(name, o["year"]), o["rating"].orEmpty().takeIf { it != "0" }.orEmpty(), o["plot"].orEmpty().take(400),
                o["tmdb"].orEmpty().takeIf { it != "0" }.orEmpty(), "${x.base}/movie/$u/$p/$id.$ext", (o["added"]?.toLongOrNull() ?: 0L) * 1000)
        }
        return out
    }

    private fun xtreamSeries(c: Context, src: SourceCfg, x: TvSources.Xtream): List<VodItem> {
        val auth = "username=${TvSources.enc(x.user)}&password=${TvSources.enc(x.pass)}"
        val api = "${x.base}/player_api.php?$auth"
        val names = cats(api, "get_series_categories")
        val out = ArrayList<VodItem>()
        xtreamPicked(c, src, VodItem.SERIES, names, api, "get_series") { o ->
            val id = o["series_id"] ?: return@xtreamPicked
            val name = o["name"].orEmpty()
            out += VodItem(src.id, VodItem.SERIES, id, name, o["cover"].orEmpty(), names[o["category_id"]].orEmpty().ifBlank { o["genre"].orEmpty() },
                yearOf(name, o["releaseDate"] ?: o["release_date"]), o["rating"].orEmpty().takeIf { it != "0" }.orEmpty(), o["plot"].orEmpty().take(400),
                o["tmdb"].orEmpty().takeIf { it != "0" }.orEmpty(), "", (o["last_modified"]?.toLongOrNull() ?: 0L) * 1000)
        }
        return out
    }

    /** A series' episodes: from the server (Xtream) or from the playlist's lines (M3U). Call off the main thread. */
    fun episodes(c: Context, s: VodItem): List<Episode> {
        if (s.url.startsWith("eps:")) return decodeEpisodes(s.url)
        val src = TvSources.all(c).firstOrNull { it.id == s.sourceId } ?: return emptyList()
        val x = TvSources.xtreamOf(src) ?: return emptyList()
        val auth = "username=${TvSources.enc(x.user)}&password=${TvSources.enc(x.pass)}"
        val o = JSONObject(TvNet.text("${x.base}/player_api.php?$auth&action=get_series_info&series_id=${s.id}", 60_000))
        val u = TvSources.enc(x.user); val p = TvSources.enc(x.pass)
        val out = ArrayList<Episode>()
        // Seasons by number ({"1":[…]}), or a plain list of seasons when they start from 0 ([[…],[…]]).
        val bySeason = LinkedHashMap<String, JSONArray>()
        o.optJSONObject("episodes")?.let { eo -> eo.keys().forEach { k -> eo.optJSONArray(k)?.let { bySeason[k] = it } } }
        o.optJSONArray("episodes")?.let { ea -> for (i in 0 until ea.length()) ea.optJSONArray(i)?.let { bySeason["$i"] = it } }
        bySeason.forEach { (season, arr) ->
            for (i in 0 until arr.length()) {
                val e = arr.optJSONObject(i) ?: continue
                val inf = e.optJSONObject("info")
                val id = e.optString("id"); if (id.isBlank()) continue
                out += Episode(e.optString("season", season).toIntOrNull() ?: season.toIntOrNull() ?: 0, e.optString("episode_num").toIntOrNull() ?: (i + 1),
                    e.optString("title"), "${x.base}/series/$u/$p/$id.${e.optString("container_extension").ifBlank { "mp4" }}",
                    inf?.optString("plot").orEmpty(), inf?.optString("movie_image").orEmpty(), inf?.optInt("duration_secs") ?: 0)
            }
        }
        return out.sortedWith(compareBy({ it.season }, { it.num }))
    }

    // ---------- M3U ----------

    private val SXE = Regex("(?i)^(.*?)[\\s._\\-|]*S(\\d{1,2})[\\s._\\-]*E(\\d{1,3})")

    /** M3U episodes travel inside their series' url field ("eps:" + JSON), so they are kept with the catalogue. */
    private fun encodeEpisodes(l: List<Episode>) = "eps:" + JSONArray(l.map { JSONArray(listOf(it.season, it.num, it.title, it.url, it.image)) }).toString()
    private fun decodeEpisodes(s: String): List<Episode> = try {
        JSONArray(s.removePrefix("eps:")).let { a -> (0 until a.length()).map { i -> a.getJSONArray(i).let { e ->
            Episode(e.optInt(0), e.optInt(1), e.optString(2), e.optString(3), "", e.optString(4), 0) } } }
    } catch (_: Exception) { emptyList() }

    private fun fromM3uRaws(sourceId: String, raws: List<RawChannel>): Pair<List<VodItem>, List<VodItem>> {
        val movies = ArrayList<VodItem>()
        val shows = LinkedHashMap<String, Pair<RawChannel, ArrayList<Episode>>>()
        for (r in raws) {
            val m = SXE.find(r.name)
            if (r.url.contains("/series/", true) || m != null) {
                val show = (m?.groupValues?.get(1) ?: r.name).trim().trimEnd('-', '|', ':').trim().ifBlank { r.name }
                val ep = Episode(m?.groupValues?.get(2)?.toIntOrNull() ?: 1, m?.groupValues?.get(3)?.toIntOrNull() ?: 1, r.name, r.url, "", r.logo, 0)
                shows.getOrPut(show.lowercase()) { r.copy(name = show) to ArrayList() }.second += ep
            } else movies += VodItem(sourceId, VodItem.MOVIE, Integer.toHexString(r.url.hashCode()), r.name, r.logo, r.group, yearOf(r.name, null), "", "", "", r.url, 0)
        }
        val series = shows.values.map { (first, eps) ->
            VodItem(sourceId, VodItem.SERIES, Integer.toHexString(first.name.lowercase().hashCode()), first.name, first.logo, first.group, yearOf(first.name, null), "", "", "",
                encodeEpisodes(eps.sortedWith(compareBy({ e -> e.season }, { e -> e.num }))), 0)
        }
        return movies to series
    }

    private fun yearOf(name: String, given: String?): String =
        given?.take(4)?.takeIf { it.length == 4 && it.all(Char::isDigit) } ?: Regex("\\((19|20)\\d{2}\\)").find(name)?.value?.trim('(', ')').orEmpty()

    /** The title without the playlist's noise ("IT | Matrix (1999) [4K]" → "Matrix"). */
    private val CN = listOf(Regex("^\\s*[A-Z]{2,3}\\s*[|:\\-]\\s*"), Regex("\\((19|20)\\d{2}\\)"), Regex("\\[[^\\]]*\\]"),
        Regex("(?i)\\b(4K|UHD|FHD|HD|SD|HEVC|MULTI)\\b"))
    private val SPACES = Regex("\\s{2,}")
    fun cleanName(n: String): String = CN.fold(n) { acc, r -> acc.replace(r, "") }.replace(SPACES, " ").trim().ifBlank { n }

    // ---------- the user's lists ----------

    fun favourites(c: Context) = list(c, "vod_fav")
    fun isFavourite(c: Context, key: String) = key in favourites(c)
    fun toggleFavourite(c: Context, key: String) { val l = favourites(c); putList(c, "vod_fav", if (key in l) l - key else listOf(key) + l) }
    /** "Watch later": the queue, in the order it was added. */
    fun later(c: Context) = list(c, "vod_later")
    fun isLater(c: Context, key: String) = key in later(c)
    fun toggleLater(c: Context, key: String) { val l = later(c); putList(c, "vod_later", if (key in l) l - key else l + key) }
    fun recents(c: Context) = list(c, "vod_recent")
    fun markWatched(c: Context, key: String) = putList(c, "vod_recent", (listOf(key) + recents(c).filter { it != key }).take(30))
    /** Where a film or episode was left, to resume it. */
    fun position(c: Context, url: String) = Prefs.sp(c).getLong("vod_pos_" + url.hashCode(), 0L)
    fun savePosition(c: Context, url: String, ms: Long, dur: Long) {
        val done = dur > 0 && ms > dur - 120_000 // the last two minutes: watched
        Prefs.sp(c).edit().apply { if (done || ms < 30_000) remove("vod_pos_" + url.hashCode()) else putLong("vod_pos_" + url.hashCode(), ms) }.apply()
    }

    private fun list(c: Context, k: String): List<String> = try {
        JSONArray(Prefs.sp(c).getString(k, "[]")).let { a -> (0 until a.length()).map { a.getString(it) } }
    } catch (_: Exception) { emptyList() }
    private fun putList(c: Context, k: String, l: List<String>) = Prefs.sp(c).edit().putString(k, JSONArray(l).toString()).apply()

    // ---------- cache ----------

    private fun cacheFile(c: Context) = File(File(c.filesDir, "vod").apply { mkdirs() }, "catalog.json")

    private fun saveCache(c: Context) { try {
        val f = cacheFile(c); val tmp = File(f.path + ".tmp")
        android.util.JsonWriter(tmp.bufferedWriter()).use { w ->
            w.beginArray()
            for (v in movies + series) {
                w.beginArray()
                listOf(v.sourceId, v.kind, v.id, v.name, v.poster, v.category, v.year, v.rating, v.plot.take(400), v.tmdb, v.url, v.added.toString()).forEach { w.value(it) }
                w.endArray()
            }
            w.endArray()
        }
        tmp.renameTo(f)
    } catch (_: Exception) {} }

    private fun loadCache(c: Context) { try {
        val f = cacheFile(c)
        if (f.exists()) {
            val m = ArrayList<VodItem>(); val s = ArrayList<VodItem>()
            JsonReader(f.bufferedReader()).use { r ->
                r.beginArray()
                while (r.hasNext()) {
                    r.beginArray(); val a = ArrayList<String>(12); while (r.hasNext()) a += r.nextString(); r.endArray()
                    if (a.size < 12) continue
                    val v = VodItem(a[0], a[1], a[2], a[3], a[4], a[5], a[6], a[7], a[8], a[9], a[10], a[11].toLongOrNull() ?: 0)
                    if (v.isSeries) s += v else m += v
                }
                r.endArray()
            }
            movies = m; series = s
        }
    } catch (_: Exception) {} }

    /** A film or episode as a "channel", so the same player plays it (with resume). */
    fun asChannel(title: String, url: String, sourceId: String, logo: String = ""): Channel =
        Channel("vod:" + url.hashCode(), title, "", "").apply {
            this.logo = logo; streams[sourceId] = url; variants += Variant(sourceId, "", url)
        }
}

/** Information about a title, from Layby's server (TMDB + IMDb), kept on the phone for a month. */
object VodInfo {
    private const val FN = "https://lbxoiugztewxuozsrwda.supabase.co/functions/v1/title-info"
    private val mem = java.util.concurrent.ConcurrentHashMap<String, TitleInfo>()
    private const val MONTH = 30L * 86_400_000L

    fun cached(v: VodItem): TitleInfo? = mem[v.key]

    /** One lookup at a time, on its own thread; for rows, only the latest few are kept (a fast scroll drops the rest). */
    private val rows = java.util.concurrent.ThreadPoolExecutor(1, 1, 30, java.util.concurrent.TimeUnit.SECONDS,
        java.util.concurrent.LinkedBlockingDeque<Runnable>(24), java.util.concurrent.ThreadPoolExecutor.DiscardOldestPolicy())
    private val asked = java.util.concurrent.ConcurrentHashMap<String, Long>()

    fun get(c: Context, v: VodItem, rowLookup: Boolean = false, done: (TitleInfo) -> Unit) {
        mem[v.key]?.let { done(it); return }
        val now = System.currentTimeMillis()
        // A row asks once a minute at most (in flight, failed or dropped), so scrolling back doesn't ask again.
        if (rowLookup && (asked[v.key] ?: 0L) > now - 60_000) return
        asked[v.key] = now
        val app = c.applicationContext
        val task = Runnable {
            val info = try { load(app, v) } catch (_: Exception) { TitleInfo(false) }
            mem[v.key] = info
            Net.main.post { done(info) }
        }
        if (rowLookup) rows.execute(task) else Net.io.execute(task)
    }

    private fun load(c: Context, v: VodItem): TitleInfo {
        val f = File(File(c.filesDir, "vod/info").apply { mkdirs() }, Integer.toHexString(v.key.hashCode()) + ".json")
        val text = if (f.exists() && System.currentTimeMillis() - f.lastModified() < MONTH) f.readText() else {
            val lang = java.util.Locale.getDefault().language
            val q = Uri.Builder().appendQueryParameter("kind", if (v.isSeries) "tv" else "movie")
                .apply { if (v.tmdb.isNotBlank()) appendQueryParameter("tmdb", v.tmdb) else appendQueryParameter("q", VodRepo.cleanName(v.name)) }
                .appendQueryParameter("year", v.year).appendQueryParameter("lang", lang).build().encodedQuery
            TvNet.text("$FN?$q", 20_000).also { f.writeText(it) }
        }
        val o = JSONObject(text)
        if (!o.optBoolean("found")) return TitleInfo(false)
        fun strs(k: String) = o.optJSONArray(k)?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()
        fun s(k: String) = if (o.isNull(k)) "" else o.optString(k)
        return TitleInfo(true, s("title"), s("year"), s("overview"), strs("genres"), s("poster"), s("backdrop"), o.optInt("runtime"),
            strs("cast"), s("tmdbRating"), s("imdbId"), s("imdbRating"), s("source"))
    }
}

/** Films and episodes saved on the phone (Layby's own space: removed with the app). Part of Premium. */
object VodDownloads {
    data class Item(val key: String, val title: String, val file: String, val id: Long, val poster: String)

    fun dir(c: Context): File = File(c.getExternalFilesDir(null) ?: c.filesDir, "downloads").apply { mkdirs() }

    /** Only whole files can be saved (a film or episode link), not streamed playlists (.m3u8). */
    fun canSave(url: String) = !TvLink.bare(url).substringBefore('?').endsWith(".m3u8", true)

    fun all(c: Context): List<Item> = try {
        JSONArray(Prefs.sp(c).getString("vod_downloads", "[]")).let { a ->
            (0 until a.length()).map { a.getJSONObject(it).let { o -> Item(o.getString("k"), o.getString("t"), o.getString("f"), o.getLong("id"), o.optString("p")) } }
        }
    } catch (_: Exception) { emptyList() }

    private fun save(c: Context, l: List<Item>) = Prefs.sp(c).edit().putString("vod_downloads", JSONArray(l.map {
        JSONObject().put("k", it.key).put("t", it.title).put("f", it.file).put("id", it.id).put("p", it.poster)
    }).toString()).apply()

    fun has(c: Context, key: String) = all(c).any { it.key == key }

    fun start(c: Context, key: String, title: String, url: String, poster: String): Boolean {
        if (!canSave(url) || has(c, key)) return false
        val link = TvLink.bare(url)
        val ext = link.substringBefore('?').substringAfterLast('.', "mp4").take(4).ifBlank { "mp4" }
        val safe = title.replace(Regex("[^\\p{L}\\p{N} ._-]"), "").trim().take(80).ifBlank { "video" }
        val f = File(dir(c), "$safe-${Integer.toHexString(key.hashCode())}.$ext")
        if (!link.startsWith("http", true)) return false
        val dm = c.getSystemService(DownloadManager::class.java) ?: return false
        return try {
            val headers = TvLink.split(url).second
            val req = DownloadManager.Request(Uri.parse(link)).setTitle(title)
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationUri(Uri.fromFile(f)).setAllowedOverMetered(true)
            // The same name the player uses (many providers refuse unknown apps).
            if (headers.keys.none { it.equals("User-Agent", true) }) req.addRequestHeader("User-Agent", TvNet.UA)
            headers.forEach { (k, v) -> req.addRequestHeader(k, v) }
            val id = dm.enqueue(req)
            save(c, all(c) + Item(key, title, f.path, id, poster))
            true
        } catch (_: Exception) { false }
    }

    /** "Saved", "45%", "Waiting", "Failed". */
    fun status(c: Context, it: Item): Pair<String, Boolean> {
        val dm = c.getSystemService(DownloadManager::class.java) ?: return "" to false
        dm.query(DownloadManager.Query().setFilterById(it.id))?.use { q ->
            if (q.moveToFirst()) {
                val st = q.getInt(q.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                val done = q.getLong(q.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                val tot = q.getLong(q.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                return when (st) {
                    DownloadManager.STATUS_SUCCESSFUL -> app.layby.tr("Saved") to true
                    DownloadManager.STATUS_FAILED -> app.layby.tr("Failed") to false
                    DownloadManager.STATUS_RUNNING -> (if (tot > 0) "${done * 100 / tot}%" else app.layby.tr("Downloading")) to false
                    else -> app.layby.tr("Waiting") to false
                }
            }
        }
        return (if (File(it.file).exists()) app.layby.tr("Saved") to true else app.layby.tr("Failed") to false)
    }

    fun remove(c: Context, key: String) {
        val l = all(c); val it = l.firstOrNull { it.key == key } ?: return
        try { c.getSystemService(DownloadManager::class.java)?.remove(it.id) } catch (_: Exception) {}
        File(it.file).delete()
        save(c, l.filter { x -> x.key != key })
    }
}
