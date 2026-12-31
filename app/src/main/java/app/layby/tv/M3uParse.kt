package app.layby.tv

import org.json.JSONObject
import java.io.Reader

/**
 * The lines of an M3U playlist into channels (6.1: out of TvLoader, so the stress test can feed it huge and broken
 * playlists without a network). Same reading as before; the two film/series patterns are now built once instead of
 * for every channel, which made 50,000-entry playlists slow.
 */
object M3uParse {
    class Parsed(val live: List<RawChannel>, val vod: List<RawChannel>, val epg: String)

    private val ATTR = Regex("([a-zA-Z0-9-]+)=\"([^\"]*)\"")
    private val VOD_PATH = Regex("(?i)/(movie|series)/")
    private val VOD_FILE = Regex("\\.(mkv|mp4|avi)$", RegexOption.IGNORE_CASE)

    fun parse(reader: Reader, sourceId: String, epgIn: String, keepVod: Boolean): Parsed {
        val out = ArrayList<RawChannel>()
        val vod = ArrayList<RawChannel>()
        var epg = epgIn
        var info: String? = null
        var groupFromExtgrp = ""
        // Request headers the playlist asks for, VLC style (#EXTVLCOPT:http-user-agent=…), for the next link.
        val opts = LinkedHashMap<String, String>()
        reader.forEachLine { raw ->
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
                        val isVod = VOD_PATH.containsMatchIn(line) || VOD_FILE.containsMatchIn(line)
                        // Some lines carry the next entry glued on ("…m3u8#EXTINF:-1,Name"): keep the link only.
                        val link = TvLink.withHeaders(line.substringBefore("#EXTINF").trim(), opts.toMap())
                        val raw = RawChannel(sourceId, title, attrs["tvg-logo"].orEmpty(), attrs["tvg-id"].orEmpty(), group, link, legacyTitle)
                        if (!isVod) out += raw else if (keepVod) vod += raw // films and series: kept for the Films & series hub
                    }
                    // A glued next entry starts here.
                    info = line.substringAfter("#EXTINF", "").takeIf { it.isNotEmpty() }?.let { "#EXTINF$it" }
                    groupFromExtgrp = ""; opts.clear()
                }
            }
        }
    
        return Parsed(out, vod, epg)
    }
}
