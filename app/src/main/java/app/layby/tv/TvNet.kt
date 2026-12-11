package app.layby.tv

import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream

/** Network helpers with long timeouts for big playlists and guides. */
object TvNet {
    const val UA = "VLC/3.0.20 LibVLC/3.0.20"

    fun <T> open(url: String, timeoutMs: Int = 60_000, block: (InputStream) -> T): T {
        val (bare, headers) = TvLink.split(url)
        var u = URL(bare)
        repeat(5) {
            val c = (u.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = timeoutMs
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", UA)
                setRequestProperty("Accept-Encoding", "gzip")
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            val code = c.responseCode
            if (code in 300..399) {
                val loc = c.getHeaderField("Location") ?: throw java.io.IOException("Redirect without location")
                c.disconnect(); u = URL(u, loc); return@repeat
            }
            if (code !in 200..299) { c.disconnect(); throw java.io.IOException("HTTP $code") }
            try {
                var input: InputStream = c.inputStream.buffered()
                val gz = c.contentEncoding == "gzip" || u.path.endsWith(".gz")
                if (gz) input = GZIPInputStream(input) else {
                    // Some servers send gzip without saying so: check the magic bytes.
                    input.mark(2)
                    val b1 = input.read(); val b2 = input.read()
                    input.reset()
                    if (b1 == 0x1f && b2 == 0x8b) input = GZIPInputStream(input)
                }
                return input.use(block)
            } finally { c.disconnect() }
        }
        throw java.io.IOException("Too many redirects")
    }

    fun text(url: String, timeoutMs: Int = 60_000): String = open(url, timeoutMs) { it.bufferedReader().readText() }
}

/**
 * A stream link can carry the request headers its playlist asks for, the way Kodi and many playlists write it:
 * "https://host/live.mpd|User-Agent=HbbTV%2F1.6.1&Referer=https%3A%2F%2Fsite%2F". VLC-style lines
 * (#EXTVLCOPT:http-user-agent=…) are turned into this form when the playlist is read.
 */
object TvLink {
    private val NAMES = mapOf("user-agent" to "User-Agent", "referer" to "Referer", "referrer" to "Referer", "origin" to "Origin", "cookie" to "Cookie")

    /** The bare link and its headers (empty when it has none). */
    fun split(url: String): Pair<String, Map<String, String>> {
        val i = url.indexOf('|')
        if (i < 0) return url to emptyMap()
        val tail = url.substring(i + 1)
        if (!tail.contains('=')) return url to emptyMap()
        val h = LinkedHashMap<String, String>()
        tail.split('&').forEach { kv ->
            val k = kv.substringBefore('=').trim(); val v = kv.substringAfter('=', "")
            if (k.isEmpty() || v.isEmpty()) return@forEach
            val name = NAMES[k.lowercase()] ?: k
            h[name] = try { java.net.URLDecoder.decode(v, "UTF-8") } catch (_: Exception) { v }
        }
        return url.substring(0, i) to h
    }

    fun bare(url: String) = split(url).first

    /** Adds headers to a link (those already on it win). */
    fun withHeaders(url: String, add: Map<String, String>): String {
        if (add.isEmpty()) return url
        val (b, h) = split(url)
        val all = LinkedHashMap(add.mapKeys { NAMES[it.key.lowercase()] ?: it.key }); all.putAll(h)
        return b + "|" + all.entries.joinToString("&") { it.key + "=" + java.net.URLEncoder.encode(it.value, "UTF-8") }
    }

    /**
     * A link to a web page that redirects to the stream (Rai's "relinkerServlet.htm?cont=…", .php/.aspx pages):
     * it must be followed first. Plain stream links are never opened twice (many accounts allow one connection).
     */
    fun needsResolve(url: String): Boolean {
        val b = bare(url)
        val path = try { android.net.Uri.parse(b).path.orEmpty() } catch (_: Exception) { "" }
        // Only relinkers and web pages: a .php or .aspx link is often the stream itself, and opening it twice can
        // count as a second connection on one-connection accounts ("account in use").
        return b.contains("relinker", true) || Regex("(?i)\\.html?$").containsMatchIn(path)
    }

    class Resolved(val url: String, val mime: String?)

    /**
     * Follows redirects by hand to find the real stream behind a link such as Rai's
     * "relinkerServlet.htm?cont=…", and what kind it is. Network: call off the main thread.
     */
    fun resolve(url: String): Resolved {
        val (bare, headers) = split(url)
        var u = URL(bare)
        repeat(6) {
            val c = (u.openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000; readTimeout = 10_000; instanceFollowRedirects = false
                setRequestProperty("User-Agent", TvNet.UA)
                headers.forEach { (k, v) -> setRequestProperty(k, v) }
            }
            try {
                val code = c.responseCode
                if (code in 300..399) {
                    val loc = c.getHeaderField("Location") ?: return Resolved(url, null)
                    u = URL(u, loc); return@repeat
                }
                val type = c.contentType.orEmpty().lowercase()
                val mime = when {
                    "mpegurl" in type -> androidx.media3.common.MimeTypes.APPLICATION_M3U8
                    "dash+xml" in type -> androidx.media3.common.MimeTypes.APPLICATION_MPD
                    else -> null
                }
                val found = u.toString()
                return Resolved(if (headers.isEmpty()) found else withHeaders(found, headers), mime)
            } finally { c.disconnect() }
        }
        return Resolved(url, null)
    }
}
