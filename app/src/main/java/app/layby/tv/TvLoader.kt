package app.layby.tv

import app.layby.tr
import org.json.JSONArray
import org.json.JSONObject

/** Downloads one source and turns it into raw channels. */
object TvLoader {

    class Result(val channels: List<RawChannel>, val epgUrl: String)

    fun load(s: SourceCfg): Result {
        val tries = listOf(s) + s.mirrors.map { m -> s.copy(url = if (s.type == "xtream") m else TvSources.swapBase(s.url, m)) }
        var first: Exception? = null
        for (t in tries) {
            try { return if (t.type == "xtream") loadXtream(t) else loadM3u(t) } catch (e: Exception) {
                if (first == null) first = e
                // 6.0: an M3U link that is really an Xtream "get.php" link, refused (e.g. HTTP 403) by servers that
                // only allow the Xtream list: try that list with the same login.
                if (t.type != "xtream" && TvSources.xtreamOf(t) != null) try { return loadXtream(t) } catch (_: Exception) {}
            }
        }
        throw first ?: java.io.IOException(tr("not reachable"))
    }

    /** Same channel list, but with this account's login in each link (accounts on the same server share stream IDs). */
    fun reuseFor(s: SourceCfg, from: SourceCfg, r: Result): Result? {
        val a = TvSources.xtreamOf(from) ?: return null
        val b = TvSources.xtreamOf(s) ?: return null
        if (a.base != b.base) return null
        val oldPart = "/${TvSources.enc(a.user)}/${TvSources.enc(a.pass)}/"
        val newPart = "/${TvSources.enc(b.user)}/${TvSources.enc(b.pass)}/"
        val auth = "username=${TvSources.enc(b.user)}&password=${TvSources.enc(b.pass)}"
        return Result(r.channels.map { it.copy(sourceId = s.id, url = it.url.replace(oldPart, newPart)) },
            s.epgUrl.ifBlank { "${b.base}/xmltv.php?$auth" })
    }

    /** One download, retried once after a pause; errors say which step failed. */
    private fun fetch(step: String, url: String, timeout: Int): String = try {
        TvNet.text(url, timeout)
    } catch (e: Exception) {
        Thread.sleep(4000)
        try { TvNet.text(url, timeout) } catch (e2: Exception) { throw java.io.IOException("$step: ${e2.message ?: "error"}") }
    }

    // ---------- M3U ----------

    private val ATTR = Regex("([a-zA-Z0-9-]+)=\"([^\"]*)\"")

    /** 5.1: only the films and episodes of an M3U playlist (when the channel pass hasn't kept them yet). */
    fun vodOnly(s: SourceCfg): List<RawChannel> { loadM3u(s, keepVod = true); return VodRepo.fromM3u.remove(s.id).orEmpty() }

    private fun loadM3u(s: SourceCfg, keepVod: Boolean = VodRepo.collect && s.type != "xtream" && TvSources.xtreamOf(s) == null): Result {
        val out = ArrayList<RawChannel>()
        val vod = ArrayList<RawChannel>()
        var epg = s.epgUrl
        TvNet.open(s.url, 120_000) { input ->
            var info: String? = null
            var groupFromExtgrp = ""
            // Request headers the playlist asks for, VLC style (#EXTVLCOPT:http-user-agent=…), for the next link.
            val opts = LinkedHashMap<String, String>()
            input.bufferedReader().forEachLine { raw ->
                val line = raw.trim()
                when {
                    line.startsWith("#EXTM3U") -> if (epg.isBlank()) {
                        val attrs = ATTR.findAll(line).associate { it.groupValues[1].lowercase() to it.groupValues[2] }
                        epg = (attrs["url-tvg"] ?: attrs["x-tvg-url"] ?: "").split(',').firstOrNull()?.trim().orEmpty()
                    }
                    line.startsWith("#EXTINF") -> { info = line; opts.clear() }
                    line.startsWith("#EXTVLCOPT:", true) -> {
                        val kv = line.substringAfter(':')
                        val k = kv.substringBefore('=').trim().lowercase(); val v = kv.substringAfter('=', "").trim()
                        when (k) {
                            "http-user-agent" -> opts["User-Agent"] = v
                            "http-referrer", "http-referer" -> opts["Referer"] = v
                            "http-origin" -> opts["Origin"] = v
                        }
                    }
                    line.startsWith("#EXTHTTP:", true) -> try {
                        val o = JSONObject(line.substringAfter(':'))
                        o.keys().forEach { k -> o.optString(k).takeIf { it.isNotBlank() }?.let { opts[k] = it } }
                    } catch (_: Exception) {}
                    line.startsWith("#EXTGRP:") -> groupFromExtgrp = line.removePrefix("#EXTGRP:").trim()
                    line.isEmpty() || line.startsWith("#") -> {}
                    else -> {
                        val inf = info
                        if (inf != null) {
                            val attrs = ATTR.findAll(inf).associate { it.groupValues[1].lowercase() to it.groupValues[2] }
                            // An odd quote before the comma leaves no title: the old reading, then tvg-name (5.2.0-beta3).
                            val title = M3uTitle.of(inf).ifBlank { if (',' in inf) M3uTitle.legacy(inf) else "" }.ifBlank { attrs["tvg-name"].orEmpty() }
                            val legacyTitle = M3uTitle.legacy(inf).ifBlank { attrs["tvg-name"].orEmpty() }
                            val group = attrs["group-title"]?.ifBlank { null } ?: groupFromExtgrp
                            // Skip films/series libraries: this section is for live channels.
                            val isVod = Regex("(?i)/(movie|series)/").containsMatchIn(line) ||
                                Regex("\\.(mkv|mp4|avi)$", RegexOption.IGNORE_CASE).containsMatchIn(line)
                            // Some lines carry the next entry glued on ("…m3u8#EXTINF:-1,Name"): keep the link only.
                            val link = TvLink.withHeaders(line.substringBefore("#EXTINF").trim(), opts.toMap())
                            val raw = RawChannel(s.id, title, attrs["tvg-logo"].orEmpty(), attrs["tvg-id"].orEmpty(), group, link, legacyTitle)
                            if (!isVod) out += raw else if (keepVod) vod += raw // films and series: kept for the Films & series hub
                        }
                        // A glued next entry starts here.
                        info = line.substringAfter("#EXTINF", "").takeIf { it.isNotEmpty() }?.let { "#EXTINF$it" }
                        groupFromExtgrp = ""; opts.clear()
                    }
                }
            }
        }
        if (keepVod) VodRepo.fromM3u[s.id] = vod
        return Result(out, epg)
    }

    // ---------- Xtream ----------

    private fun loadXtream(s: SourceCfg): Result {
        val x = TvSources.xtreamOf(s)!!
        val auth = "username=${TvSources.enc(x.user)}&password=${TvSources.enc(x.pass)}"
        val api = "${x.base}/player_api.php?$auth"
        val info = JSONObject(fetch("login", api, 30_000))
        val formats = info.optJSONObject("user_info")?.optJSONArray("allowed_output_formats")
        val ext = if (formats == null || (0 until formats.length()).any { formats.optString(it) == "m3u8" }) "m3u8" else "ts"

        val epg = s.epgUrl.ifBlank { "${x.base}/xmltv.php?$auth" }
        val cats = HashMap<String, String>()
        try {
            val ca = JSONArray(fetch("categories", "$api&action=get_live_categories", 60_000))
            for (i in 0 until ca.length()) ca.getJSONObject(i).let { cats[it.optString("category_id")] = it.optString("category_name") }
        } catch (e: Exception) { /* channels still load, just without group names */ }

        val user = TvSources.enc(x.user); val pass = TvSources.enc(x.pass)
        fun readList(): ArrayList<RawChannel> = TvNet.open("$api&action=get_live_streams", 180_000) { inp ->
            // Read item by item: the reply can be tens of megabytes.
            val out = ArrayList<RawChannel>()
            android.util.JsonReader(inp.bufferedReader()).use { r ->
                r.beginArray()
                while (r.hasNext()) {
                    var id = ""; var name = ""; var icon = ""; var epgId = ""; var cat = ""
                    r.beginObject()
                    while (r.hasNext()) {
                        val k = r.nextName()
                        if (r.peek() == android.util.JsonToken.NULL) { r.nextNull(); continue }
                        when (k) {
                            "stream_id" -> id = r.nextString(); "name" -> name = r.nextString()
                            "stream_icon" -> icon = r.nextString(); "epg_channel_id" -> epgId = r.nextString()
                            "category_id" -> cat = r.nextString()
                            else -> r.skipValue()
                        }
                    }
                    r.endObject()
                    if (id.isNotEmpty()) out += RawChannel(s.id, name, icon, epgId, cats[cat].orEmpty(), "${x.base}/live/$user/$pass/$id.$ext")
                }
                r.endArray()
            }
            out
        }
        val out = try { readList() } catch (e: Exception) {
            Thread.sleep(4000)
            try { readList() } catch (e2: Exception) {
                // Some servers block the API list but still give the playlist file.
                val m3u = try {
                    loadM3u(s.copy(type = "m3u", url = "${x.base}/get.php?$auth&type=m3u_plus&output=$ext", epgUrl = epg))
                } catch (e3: Exception) { throw java.io.IOException(tr("channel list: %1\$s", e2.message ?: "error")) }
                return Result(m3u.channels, epg)
            }
        }
        return Result(out, epg)
    }
}
