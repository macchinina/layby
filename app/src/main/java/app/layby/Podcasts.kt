package app.layby

import android.content.Context
import android.util.Xml
import app.layby.core.Rss
import app.layby.core.db.Episode
import app.layby.core.db.Feed
import app.layby.core.db.LaybyDb
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest

/**
 * Podcasts (5.0): search (Apple's free podcast directory, no key), any RSS address pasted on the phone, follow,
 * refresh. Feeds are read on the phone; nothing about what you follow is sent anywhere but to the podcast itself.
 * Call everything here off the main thread.
 */
object Podcasts {
    class Found(val title: String, val author: String, val art: String, val feedUrl: String)

    /** Apple's directory: title search, in your country's store. */
    /** Podcast Index through Layby's server function; the key lives only on the server (503 until it's set). */
    private const val INDEX_FN = "https://lbxoiugztewxuozsrwda.supabase.co/functions/v1/podcast-search"

    /**
     * Searches Apple's free directory and Podcast Index, Apple first, the same show only once. Either can be down:
     * this fails only when both do.
     */
    fun search(query: String, country: String = Radio.homeCountry()): List<Found> {
        val q = URLEncoder.encode(query.trim(), "UTF-8")
        var failed = 0
        val apple = try { apple(q, country) } catch (_: Exception) { failed++; emptyList() }
        val index = try { index(q) } catch (_: Exception) { failed++; emptyList() }
        if (failed == 2) throw java.io.IOException("no directory")
        val seen = HashSet<String>()
        return (apple + index).filter { f ->
            seen.add("u:" + app.layby.core.Rss.feedKey(f.feedUrl)) and seen.add("t:" + (f.title + "|" + f.author).lowercase().trim())
        }.take(40)
    }

    private fun apple(q: String, country: String): List<Found> {
        val url = "https://itunes.apple.com/search?media=podcast&entity=podcast&limit=30&country=${country.lowercase()}&term=$q"
        val o = JSONObject(Net.getText(url))
        val a = o.optJSONArray("results") ?: return emptyList()
        return (0 until a.length()).mapNotNull { i ->
            val r = a.getJSONObject(i)
            val feed = r.optString("feedUrl").takeIf { it.startsWith("https://") || it.startsWith("http://") } ?: return@mapNotNull null
            Found(r.optString("collectionName"), r.optString("artistName"), r.optString("artworkUrl600").ifBlank { r.optString("artworkUrl100") }, feed)
        }
    }

    private fun index(q: String): List<Found> {
        val conn = (URL("$INDEX_FN?q=$q").openConnection() as HttpURLConnection).apply {
            connectTimeout = 10_000; readTimeout = 15_000
            setRequestProperty("apikey", Premium.KEY) // the public app key: the server answers only Layby
        }
        val body = try {
            if (conn.responseCode !in 200..299) throw java.io.IOException("index ${conn.responseCode}")
            conn.inputStream.bufferedReader().use { it.readText() }
        } finally { conn.disconnect() }
        val a = JSONObject(body).optJSONArray("feeds") ?: return emptyList()
        return (0 until a.length()).mapNotNull { i ->
            val r = a.getJSONObject(i)
            val feed = r.optString("feedUrl").takeIf { it.startsWith("https://") || it.startsWith("http://") } ?: return@mapNotNull null
            Found(r.optString("title"), r.optString("author"), r.optString("art").takeIf { it.startsWith("https://") }.orEmpty(), feed)
        }
    }

    fun idFor(url: String): String = MessageDigest.getInstance("SHA-1").digest(url.trim().toByteArray()).joinToString("") { "%02x".format(it) }.take(20)

    /**
     * Downloads and reads a feed, saving new episodes (existing ones keep their position). Uses the feed's own
     * ETag / Last-Modified so an unchanged feed costs almost nothing. Returns the saved feed.
     */
    fun refresh(c: Context, url: String, subscribe: Boolean? = null): Feed {
        val dao = LaybyDb.get(c).podcasts()
        val id = idFor(url)
        val old = dao.feed(id)
        // Redirects followed by hand, so an http:// address moved to https:// (common in Apple's list) still works.
        var target = url
        var conn: HttpURLConnection
        var hops = 0
        while (true) {
            conn = (URL(target).openConnection() as HttpURLConnection).apply {
                connectTimeout = 10_000; readTimeout = 20_000; instanceFollowRedirects = false
                setRequestProperty("User-Agent", "Layby (+https://getlayby.com)")
                old?.etag?.let { setRequestProperty("If-None-Match", it) }
                old?.lastModified?.let { setRequestProperty("If-Modified-Since", it) }
            }
            val code = conn.responseCode
            val next = conn.getHeaderField("Location")
            if (code in listOf(301, 302, 303, 307, 308) && next != null && hops < 5) {
                conn.disconnect(); hops++
                target = URL(URL(target), next).toString()
                if (!target.startsWith("https://") && !target.startsWith("http://")) throw java.io.IOException("Bad redirect")
                continue
            }
            break
        }
        try {
            if (conn.responseCode == 304 && old != null) {
                val f = old.copy(refreshedAt = System.currentTimeMillis(), subscribed = subscribe ?: old.subscribed)
                dao.saveFeed(f); return f
            }
            if (conn.responseCode !in 200..299) throw java.io.IOException("HTTP ${conn.responseCode}")
            val bytes = conn.inputStream.use { readLimited(it, Rss.MAX_BYTES) }
            val p = Xml.newPullParser()
            p.setFeature(org.xmlpull.v1.XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            p.setInput(ByteArrayInputStream(bytes), null)
            val ch = Rss.parse(p)
            val f = Feed(id, url, ch.title, ch.author, ch.art, ch.description, conn.getHeaderField("ETag"), conn.getHeaderField("Last-Modified"),
                System.currentTimeMillis(), subscribe ?: old?.subscribed ?: false, ch.explicit)
            val eps = ch.items.map { Episode("$id|${it.guid}", id, it.guid, it.title, it.url, it.mime, it.pubDate, it.durationMs, it.description, it.explicit) }
            LaybyDb.get(c).runInTransaction {
                dao.saveFeed(f)
                dao.addEpisodes(eps)
                eps.forEach { dao.updateEpisode(it.id, it.title, it.audioUrl, it.durationMs) } // a moved file or new title, progress kept
            }
            return f
        } finally { conn.disconnect() }
    }

    private fun readLimited(i: java.io.InputStream, max: Long): ByteArray {
        val out = java.io.ByteArrayOutputStream(); val buf = ByteArray(16 * 1024); var total = 0L
        while (true) { val n = i.read(buf); if (n < 0) break; total += n; if (total > max) throw java.io.IOException("Feed too large"); out.write(buf, 0, n) }
        return out.toByteArray()
    }

    fun subscribe(c: Context, url: String) = refresh(c, url, subscribe = true)
    fun unsubscribe(c: Context, feedId: String) = LaybyDb.get(c).podcasts().setSubscribed(feedId, false)
    fun subscriptions(c: Context) = LaybyDb.get(c).podcasts().subscriptions()
    fun episodes(c: Context, feedId: String) = LaybyDb.get(c).podcasts().episodes(feedId)
    fun latest(c: Context) = LaybyDb.get(c).podcasts().latest()

    /** Every followed feed, at most once every 12 hours each. */
    fun refreshAll(c: Context) {
        subscriptions(c).filter { System.currentTimeMillis() - it.refreshedAt > 12 * 3_600_000L }.forEach { try { refresh(c, it.url) } catch (_: Exception) {} }
    }

    private val YT = Regex("""https?://(?:www\.|m\.)?(?:youtube\.com/(?:watch\?[^\s"'<>]*v=|live/|shorts/)|youtu\.be/)([A-Za-z0-9_-]{11})""")

    /** 6.1: the episode's own YouTube video, if its description links one (a channel link alone doesn't count). */
    fun youtubeLink(e: Episode): String? = YT.find(e.description)?.groupValues?.get(1)?.let { "https://www.youtube.com/watch?v=$it" }

    /**
     * 6.1: where to watch the episode on YouTube: its own video when the description links one, otherwise a YouTube
     * search for the podcast's name and the episode's title (with its number, e.g. "Tintoria #328"), so feeds that
     * only carry the audio still lead to the video. Second value: true when it's the episode's own video.
     */
    fun youtubeFor(e: Episode, podcast: String): Pair<String, Boolean> = youtubeLink(e)?.let { it to true }
        ?: ("https://m.youtube.com/results?search_query=" + java.net.URLEncoder.encode("$podcast ${e.title}".trim(), "UTF-8") to false)

    /** 6.1: the episode's file is a video (shown when parked; while driving only its sound plays). */
    fun isVideo(e: Episode): Boolean {
        val m = e.mime.lowercase()
        if (m.startsWith("video/")) return true
        if (m.startsWith("audio/")) return false
        val path = e.audioUrl.substringBefore('?').lowercase()
        return path.endsWith(".mp4") || path.endsWith(".m4v") || path.endsWith(".mov") || path.endsWith(".webm")
    }

    fun asItem(e: Episode, feed: Feed?): Listen.Item = Listen.Item(Listen.PODCAST + e.id, e.title, feed?.title.orEmpty(), e.audioUrl, feed?.art?.ifBlank { null }, e.durationMs, e.positionMs.takeIf { !e.played } ?: 0)
}
