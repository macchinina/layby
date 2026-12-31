package app.layby.core

import org.xmlpull.v1.XmlPullParser
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Reads a podcast's RSS feed. Safe by design: no DTDs or outside entities (the pull parser never fetches anything),
 * at most [MAX_ITEMS] episodes, text cleaned of HTML. The caller limits the download to [MAX_BYTES].
 */
object Rss {
    const val MAX_BYTES = 5L * 1024 * 1024
    const val MAX_ITEMS = 1000

    data class Item(val guid: String, val title: String, val url: String, val mime: String, val pubDate: Long,
                    val durationMs: Long?, val description: String, val explicit: Boolean)
    data class Channel(val title: String, val author: String, val art: String, val description: String,
                       val explicit: Boolean, val items: List<Item>)

    /** [p] has its input set; it must not process DOCDECL (Android's and kxml's default). */
    fun parse(p: XmlPullParser): Channel {
        var title = ""; var author = ""; var art = ""; var desc = ""; var explicit = false
        val items = ArrayList<Item>()
        var inItem = false
        var iTitle = ""; var iGuid = ""; var iUrl = ""; var iMime = ""; var iDate = 0L; var iDur: Long? = null; var iDesc = ""; var iExplicit = false
        var ev = p.eventType
        while (ev != XmlPullParser.END_DOCUMENT && items.size < MAX_ITEMS) {
            if (ev == XmlPullParser.START_TAG) {
                // Parsers without namespace processing (Android's default) report "itunes:author" as the name.
                val raw = p.name.lowercase(Locale.ROOT)
                val name = raw.substringAfter(':')
                val prefix = p.prefix?.lowercase(Locale.ROOT) ?: raw.substringBefore(':', "").ifEmpty { null }
                when {
                    name == "item" -> { inItem = true; iTitle = ""; iGuid = ""; iUrl = ""; iMime = ""; iDate = 0L; iDur = null; iDesc = ""; iExplicit = false }
                    name == "enclosure" && inItem -> { iUrl = p.getAttributeValue(null, "url").orEmpty().trim(); iMime = p.getAttributeValue(null, "type").orEmpty() }
                    name == "image" && prefix == "itunes" && !inItem -> art = p.getAttributeValue(null, "href").orEmpty()
                    name == "url" && !inItem && art.isEmpty() -> art = text(p)
                    name == "title" && prefix == null -> if (inItem) iTitle = text(p) else if (title.isEmpty()) title = text(p)
                    name == "guid" && inItem -> iGuid = text(p)
                    name == "pubdate" && inItem -> iDate = date(text(p))
                    name == "duration" && prefix == "itunes" && inItem -> iDur = duration(text(p))
                    name == "explicit" && prefix == "itunes" -> { val e = text(p).lowercase(Locale.ROOT).let { it == "yes" || it == "true" }; if (inItem) iExplicit = e else explicit = e }
                    name == "author" && prefix == "itunes" && !inItem -> author = text(p)
                    (name == "description" || name == "summary") && !inItem && desc.isEmpty() -> desc = clean(text(p))
                    (name == "description" || name == "summary") && inItem && iDesc.isEmpty() -> iDesc = clean(text(p))
                }
            } else if (ev == XmlPullParser.END_TAG && p.name.substringAfter(':').equals("item", true)) {
                inItem = false
                if (iUrl.startsWith("https://") || iUrl.startsWith("http://")) {
                    // No guid: the address of the audio stands in for it.
                    items += Item(iGuid.ifBlank { iUrl }, iTitle.ifBlank { "Episode" }, iUrl, iMime, iDate, iDur, iDesc.take(2000), iExplicit)
                }
            }
            ev = p.next()
        }
        return Channel(title.ifBlank { "Podcast" }, author, art, desc.take(2000), explicit, items)
    }

    /** All text inside the current element, also when a feed puts raw HTML tags in it; ends on its END_TAG. */
    private fun text(p: XmlPullParser): String = try {
        val sb = StringBuilder(); var depth = 1
        while (depth > 0) {
            when (p.next()) {
                XmlPullParser.TEXT, XmlPullParser.CDSECT, XmlPullParser.ENTITY_REF -> sb.append(p.text ?: "")
                XmlPullParser.START_TAG -> { depth++; sb.append(' ') }
                XmlPullParser.END_TAG -> { depth--; if (depth > 0) sb.append(' ') }
                XmlPullParser.END_DOCUMENT -> depth = 0
            }
        }
        sb.toString().replace(Regex("\\s+"), " ").trim()
    } catch (_: Exception) { "" }

    /** HTML to plain text: tags dropped, common entities decoded, spaces squeezed. */
    // 6.1: a YouTube link hidden behind its text ("Watch the full episode") is kept, so Layby can offer the video.
    private val YT_HREF = Regex("""<a\s[^>]*href\s*=\s*["'](https?://(?:www\.|m\.)?(?:youtube\.com|youtu\.be)/[^"']+)["'][^>]*>""", RegexOption.IGNORE_CASE)
    fun clean(s: String): String = s.replace(YT_HREF) { " " + it.groupValues[1].replace("&amp;", "&") + " " }.replace(Regex("<[^>]*>"), " ")
        .replace("&amp;", "&").replace("&lt;", "<").replace("&gt;", ">").replace("&quot;", "\"").replace("&#39;", "'").replace("&nbsp;", " ")
        .replace(Regex("\\s+"), " ").trim()

    /** "3600", "59:30" or "1:02:03" → milliseconds; null when it can't be read. */
    fun duration(s: String): Long? {
        val parts = s.trim().split(":").map { it.toLongOrNull() ?: return null }
        if (parts.isEmpty() || parts.size > 3) return null
        return parts.fold(0L) { acc, n -> acc * 60 + n } * 1000
    }

    private val FORMATS = listOf("EEE, dd MMM yyyy HH:mm:ss Z", "EEE, dd MMM yyyy HH:mm:ss zzz", "dd MMM yyyy HH:mm:ss Z", "EEE, dd MMM yyyy HH:mm Z")
    fun date(s: String): Long {
        for (f in FORMATS) try { return SimpleDateFormat(f, Locale.US).parse(s.trim())?.time ?: continue } catch (_: Exception) {}
        return 0L
    }

    /** Episode completion: 95% heard, or under a minute left after at least five minutes. */
    /** The same feed under http/https, www or a trailing slash counts once. */
    fun feedKey(url: String): String = url.trim().lowercase(Locale.ROOT)
        .removePrefix("https://").removePrefix("http://").removePrefix("www.").trimEnd('/')

    fun finished(positionMs: Long, durationMs: Long?): Boolean {
        val d = durationMs ?: return false
        if (d <= 0) return false
        return positionMs >= d * 95 / 100 || (positionMs >= 5 * 60_000 && d - positionMs < 60_000)
    }
}
