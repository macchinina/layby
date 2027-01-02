package app.layby.tv

import app.layby.tr
import android.content.Context
import app.layby.Net
import app.layby.Prefs
import app.layby.WatchStore
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap

/** Everything the TV screens need: merged channels, guide, favourites, folders, recents. */
object TvRepo {
    /** What the lists show: the user's hidden channels left out, moved ones in their place (6.2 channel editor). */
    @Volatile var channels: List<Channel> = emptyList(); private set
    /** Every channel from the playlists, hidden ones included (saved to the cache and shown in the editor). */
    @Volatile var everything: List<Channel> = emptyList(); private set
    private var appCtx: Context? = null

    private fun publish(c: Context, list: List<Channel>) {
        appCtx = c.applicationContext
        ChannelEdits.applyLooks(c, list)
        everything = list
        channels = ChannelEdits.visible(c, list)
    }

    /** The editor changed something: show it everywhere at once. */
    fun editsChanged(c: Context) { publish(c, everything); notifyChanged() }
    @Volatile var loading = false; private set
    @Volatile var lastError: String = ""; private set
    private val listeners = mutableListOf<() -> Unit>()
    private var lastRefresh = 0L
    /** The source the on-screen player is using (recordings prefer another one). */
    @Volatile var playingSource: String? = null

    fun loadCacheNow(c: Context) { if (channels.isEmpty()) loadCache(c) }
    private const val REFRESH_MS = 6 * 3600_000L

    fun addListener(l: () -> Unit) { listeners += l }
    fun removeListener(l: () -> Unit) { listeners -= l }
    private fun notifyChanged() = Net.main.post { listeners.toList().forEach { it() } }

    /** Countries in display order with their channels. */
    fun byCountry(): List<Pair<String, List<Channel>>> {
        val g = channels.groupBy { it.country }
        val pref = Countries.PREFERRED.filter { g.containsKey(it) }
        val rest = g.keys.filter { it !in pref && it != "OTHER" }.sortedByDescending { g[it]!!.size }
        return (pref + rest + listOfNotNull("OTHER".takeIf { g.containsKey(it) })).map { it to g[it]!! }
    }

    fun find(key: String) = channels.firstOrNull { it.key == key }

    fun search(q: String): List<Channel> {
        val n = Epg.norm(q)
        if (n.isEmpty()) return emptyList()
        return channels.filter { Epg.norm(it.name).contains(n) || Epg.now(it)?.title?.let { t -> Epg.norm(t).contains(n) } == true }.take(400)
    }

    fun preferredQuality(c: Context, key: String): String? = app.layby.Prefs.sp(c).getString("tv_q_$key", null)
    fun setPreferredQuality(c: Context, key: String, q: String?) = app.layby.Prefs.sp(c).edit().putString("tv_q_$key", q).apply()

    /**
     * Links to try, in order: the chosen quality first (on each playlist in backup order), then the others,
     * best quality first. Failing playlists go last.
     */
    fun streamsFor(c: Context, ch: Channel): List<Pair<String, String>> {
        if (ch.variants.isEmpty()) return streamsBySource(c, ch)
        val order = TvSources.all(c).map { it.id }
        val st = TvSources.status(c)
        val want = preferredQuality(c, ch.key)
        return ch.variants.sortedWith(compareBy(
            { if (want != null && it.quality == want) 0 else 1 },
            { st[it.sourceId]?.ok == false },
            { Countries.qualityRank(it.quality) },
            { order.indexOf(it.sourceId).let { i -> if (i < 0) 99 else i } },
        )).map { it.sourceId to it.url }
    }

    private fun streamsBySource(c: Context, ch: Channel): List<Pair<String, String>> {
        val order = TvSources.all(c).map { it.id }
        val st = TvSources.status(c)
        return ch.streams.entries
            .sortedWith(compareBy({ st[it.key]?.ok == false }, { order.indexOf(it.key).let { i -> if (i < 0) 99 else i } }))
            .map { it.key to it.value }
    }

    // ---------- loading ----------

    /** Shows cached channels right away, then refreshes in the background if stale. */
    fun ensureLoaded(c: Context) {
        val app = c.applicationContext
        val due = System.currentTimeMillis() - lastRefresh > REFRESH_MS
        // The saved list first, then the refresh: run side by side, the refresh could start from an empty list and,
        // with a provider that didn't answer, leave that provider's channels out of the guide.
        if (channels.isEmpty()) Net.io.execute { loadCache(app); notifyChanged(); if (due) refresh(app) }
        else if (due) refresh(app)
    }

    fun refresh(c: Context) {
        if (loading) return
        val app = c.applicationContext
        loading = true; lastRefresh = System.currentTimeMillis(); notifyChanged()
        Net.io.execute {
            try { doRefresh(app) } catch (e: Throwable) { lastError = e.message ?: "Error" }
            loading = false
            notifyChanged()
        }
    }

    private fun doRefresh(c: Context) {
        val sources = TvSources.all(c)
        if (sources.isEmpty()) { publish(c, emptyList()); return }
        val merged = LinkedHashMap<String, Channel>()
        val epgUrls = ArrayList<String>()
        val loaded = ArrayList<Pair<SourceCfg, TvLoader.Result>>()
        val previous = everything // hidden channels too, so a failed refresh doesn't lose them
        val renamed = HashMap<String, String>()
        for ((i, s) in sources.withIndex()) {
            val acct = try { TvSources.checkXtream(s) } catch (e: Exception) { null }
            val old = TvSources.status(c)[s.id]
            try {
                // Accounts on the same server have the same channels: download the big list once.
                val r = loaded.firstNotNullOfOrNull { (f, fr) -> TvLoader.reuseFor(s, f, fr) }
                    ?: run { if (i > 0) Thread.sleep(2500); TvLoader.load(s) }
                loaded += s to r
                if (r.epgUrl.isNotBlank()) epgUrls += r.epgUrl
                // Only what this playlist is set to load (all, some countries, or chosen channels).
                val keep = if (s.filterMode == "all") null else s.filterKeys.toHashSet()
                var kept = 0
                for (raw in r.channels) {
                    if (isSeparator(raw.name)) continue
                    val country = Countries.detect(raw.group, raw.name, raw.tvgId)
                    if (keep != null && s.filterMode == "countries" && country !in keep) continue
                    val clean = Countries.cleanName(raw.name)
                    val key = Countries.keyOf(clean, country)
                    // 5.2.0-beta2: titles keep their commas; a channel saved under its old, cut title keeps its place.
                    val oldKey = if (raw.legacyName == raw.name) key
                        else Countries.keyOf(Countries.cleanName(raw.legacyName), Countries.detect(raw.group, raw.legacyName, raw.tvgId))
                    if (oldKey != key) renamed[oldKey] = key
                    if (keep != null && s.filterMode == "channels" && key !in keep && oldKey !in keep) continue
                    kept++
                    val ch = merged.getOrPut(key) { Channel(key, clean, country, Countries.cleanGroup(raw.group)) }
                    ch.groups += Countries.cleanGroup(raw.group)
                    if (ch.variants.none { it.url == raw.url }) ch.variants += Variant(s.id, Countries.quality(raw.name), raw.url)
                    if (ch.logo.isBlank()) ch.logo = raw.logo
                    if (ch.tvgId.isBlank()) ch.tvgId = raw.tvgId
                    ch.streams.putIfAbsent(s.id, raw.url)
                }
                val base = acct ?: SourceStatus(true, "Working", 0)
                TvSources.setStatus(c, s.id, base.copy(checkedAt = System.currentTimeMillis(), channels = kept,
                    hasEpg = r.epgUrl.isNotBlank(), failures = if (base.ok) 0 else (old?.failures ?: 0) + 1))
            } catch (e: Exception) {
                // Keep this source's channels from the last good download so backups still work.
                for (pc in previous) {
                    val url = pc.streams[s.id] ?: continue
                    merged.getOrPut(pc.key) { Channel(pc.key, pc.originalName, pc.country, pc.group).also { it.logo = pc.originalLogo; it.tvgId = pc.tvgId; it.groups += pc.groups } }
                        .also { m -> pc.variants.filter { v -> v.sourceId == s.id && m.variants.none { it.url == v.url } }.forEach { m.variants += it } }
                        .streams.putIfAbsent(s.id, url)
                }
                val loginOk = acct?.ok == true
                TvSources.setStatus(c, s.id, (acct ?: SourceStatus(false, "", 0)).copy(
                    ok = loginOk,
                    message = if (loginOk) tr("Account working · channel list didn't refresh (%1\$s), using the saved one", e.message ?: "error")
                              else tr("Not reachable: %1\$s", e.message ?: "error"),
                    checkedAt = System.currentTimeMillis(),
                    channels = old?.channels ?: 0, hasEpg = old?.hasEpg ?: false,
                    failures = if (loginOk) 0 else (old?.failures ?: 0) + 1))
            }
        }
        if (merged.isNotEmpty()) {
            publish(c, merged.values.toList())
            moveKeys(c, renamed.filterKeys { it !in merged })
            saveCache(c)
            notifyChanged()
        }
        Logos.load(c)
        notifyChanged()
        loadEpg(c, epgUrls.distinct())
    }

    /** Playlist lines like "###### CINEMA ######" are headings, not channels. */
    private fun isSeparator(n: String) = n.contains("###") || n.contains("===") || n.contains("***") ||
        Regex("^[#=*~_|•+.\\- ]{3,}").containsMatchIn(n.trim())

    private fun loadEpg(c: Context, urls: List<String>) {
        if (urls.isEmpty()) return
        val ids = channels.map { it.tvgId.lowercase() }.filter { it.isNotEmpty() }.toSet()
        val names = channels.map { Epg.norm(it.name) }.toSet()
        val into = HashMap<String, MutableList<Programme>>()
        val nm = HashMap<String, String>()
        for (u in urls) try { Epg.parse(u, ids, names, into, nm) } catch (e: Exception) { /* next guide */ }
        if (into.isNotEmpty()) {
            Epg.finish(into, nm)
            try { Epg.write(File(c.filesDir, "tv_epg.json")) } catch (e: Throwable) {}
        }
    }

    /** Written piece by piece: the full list (40,000+ channels) is too big to build as one text in memory. */
    private fun saveCache(c: Context) {
        val f = File(c.filesDir, "tv_channels.json"); val tmp = File(c.filesDir, "tv_channels.tmp")
        try {
            android.util.JsonWriter(tmp.bufferedWriter()).use { w ->
                w.beginArray()
                for (ch in everything) {
                    w.beginObject()
                    w.name("k").value(ch.key); w.name("n").value(ch.originalName); w.name("c").value(ch.country); w.name("g").value(ch.group)
                    w.name("l").value(ch.originalLogo); w.name("t").value(ch.tvgId)
                    w.name("s").beginObject(); ch.streams.forEach { (k, v) -> w.name(k).value(v) }; w.endObject()
                    w.name("gs").beginArray(); ch.groups.forEach { w.value(it) }; w.endArray()
                    w.name("v").beginArray(); ch.variants.forEach { w.beginArray(); w.value(it.sourceId); w.value(it.quality); w.value(it.url); w.endArray() }; w.endArray()
                    w.endObject()
                }
                w.endArray()
            }
            tmp.renameTo(f)
        } catch (e: Throwable) { tmp.delete() }
    }

    private fun loadCache(c: Context) {
        try {
            val out = ArrayList<Channel>()
            android.util.JsonReader(File(c.filesDir, "tv_channels.json").bufferedReader()).use { r ->
                r.beginArray()
                while (r.hasNext()) {
                    var k = ""; var n = ""; var cc = ""; var g = ""; var l = ""; var t = ""
                    val st = LinkedHashMap<String, String>()
                    val gs = ArrayList<String>()
                    val vs = ArrayList<Variant>()
                    r.beginObject()
                    while (r.hasNext()) when (r.nextName()) {
                        "k" -> k = r.nextString(); "n" -> n = r.nextString(); "c" -> cc = r.nextString(); "g" -> g = r.nextString()
                        "l" -> l = r.nextString(); "t" -> t = r.nextString()
                        "s" -> { r.beginObject(); while (r.hasNext()) st[r.nextName()] = r.nextString(); r.endObject() }
                        "gs" -> { r.beginArray(); while (r.hasNext()) gs += r.nextString(); r.endArray() }
                        "v" -> { r.beginArray(); while (r.hasNext()) { r.beginArray(); vs += Variant(r.nextString(), r.nextString(), r.nextString()); while (r.hasNext()) r.skipValue(); r.endArray() }; r.endArray() }
                        else -> r.skipValue()
                    }
                    r.endObject()
                    if (isSeparator(n)) continue
                    out += Channel(k, n, cc, g).apply { logo = l; tvgId = t; streams.putAll(st); groups += gs; variants += vs }
                }
                r.endArray()
            }
            if (channels.isEmpty()) publish(c, out)
        } catch (e: Throwable) {}
        if (Epg.byId.isEmpty()) try { Epg.read(File(c.filesDir, "tv_epg.json")) } catch (e: Throwable) {}
        Logos.load(c)
    }

    // ---------- favourites, folders, recents ----------

    fun favourites(c: Context): List<String> = list(c, "tv_fav")
    fun isFavourite(c: Context, key: String) = key in favourites(c)
    fun toggleFavourite(c: Context, key: String) {
        val l = favourites(c).toMutableList()
        if (!l.remove(key)) l.add(0, key)
        putList(c, "tv_fav", l)
    }

    fun recents(c: Context): List<String> = list(c, "tv_recent")
    fun markWatched(c: Context, key: String) = putList(c, "tv_recent", (listOf(key) + recents(c).filter { it != key }).take(20))

    /** Folder name -> channel keys, in the user's order. */
    fun folders(c: Context): LinkedHashMap<String, List<String>> {
        val out = LinkedHashMap<String, List<String>>()
        try {
            val a = JSONArray(Prefs.sp(c).getString("tv_folders", "[]"))
            for (i in 0 until a.length()) {
                val o = a.getJSONObject(i); val k = o.getJSONArray("k")
                out[o.getString("n")] = (0 until k.length()).map { k.getString(it) }
            }
        } catch (e: Exception) {}
        return out
    }

    fun saveFolders(c: Context, f: Map<String, List<String>>) {
        val a = JSONArray()
        f.forEach { (n, keys) -> a.put(JSONObject().put("n", n).put("k", JSONArray(keys))) }
        Prefs.sp(c).edit().putString("tv_folders", a.toString()).apply()
    }

    private fun list(c: Context, k: String): List<String> = try {
        val a = JSONArray(Prefs.sp(c).getString(k, "[]")); (0 until a.length()).map { a.getString(it) }
    } catch (e: Exception) { emptyList() }

    /**
     * 5.2.0-beta2: channels whose title has commas got a longer, correct name, so a new key. Favourites, recents,
     * folders and the chosen quality saved under the old key move to the new one (once: afterwards nothing matches).
     */
    private fun moveKeys(c: Context, moved: Map<String, String>) {
        if (moved.isEmpty()) return
        fun swap(l: List<String>) = l.map { moved[it] ?: it }.distinct()
        list(c, "tv_fav").let { l -> if (l.any { it in moved }) putList(c, "tv_fav", swap(l)) }
        list(c, "tv_recent").let { l -> if (l.any { it in moved }) putList(c, "tv_recent", swap(l)) }
        val f = folders(c)
        if (f.values.any { keys -> keys.any { it in moved } }) saveFolders(c, LinkedHashMap(f.mapValues { swap(it.value) }))
        val sp = Prefs.sp(c); val e = sp.edit(); var changed = false
        for ((old, new) in moved) sp.getString("tv_q_$old", null)?.let { q ->
            if (sp.getString("tv_q_$new", null) == null) e.putString("tv_q_$new", q)
            e.remove("tv_q_$old"); changed = true
        }
        if (changed) e.apply()
        // 5.2.0-beta3 (review): recordings scheduled under the old key keep their channel.
        TvRecorder.all(c).filter { it.status == TvRecorder.SCHEDULED && it.channelKey in moved }.forEach { r ->
            TvRecorder.update(c, r.id) { it.copy(channelKey = moved[it.channelKey] ?: it.channelKey) }
        }
    }

    private fun putList(c: Context, k: String, l: List<String>) = Prefs.sp(c).edit().putString(k, JSONArray(l).toString()).apply()

    // ---------- tile pictures ----------

    private val posterCache = ConcurrentHashMap<String, String>()

    /**
     * Best picture for a channel tile: the programme's own image from the guide, else a film/series
     * poster looked up by title, else "" (the tile then shows the channel logo).
     */
    fun pictureFor(ch: Channel, onLate: (String) -> Unit): String {
        val p = Epg.now(ch) ?: return ""
        if (p.icon.isNotBlank()) return p.icon
        if (!p.isFilmOrSeries || p.title.isBlank()) return ""
        posterCache[p.title]?.let { return it }
        Net.io.execute {
            val url = WatchStore.posterFor(p.title).orEmpty()
            posterCache[p.title] = url
            if (url.isNotEmpty()) Net.main.post { onLate(url) }
        }
        return ""
    }
}
