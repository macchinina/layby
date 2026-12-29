package app.layby.core

/** 6.0: what counts as a YouTube link when one is shared to Layby (pure, tested in YtLinkTest). */
object YtLink {
    /** youtube.com itself or one of its subdomains (www., m., music.); never a look-alike such as notyoutube.com. */
    fun isYouTube(host: String): Boolean = host == "youtube.com" || host.endsWith(".youtube.com")
    /** A real video ID only: letters, digits, - and _. */
    fun id(s: String?): String? = s?.takeIf { it.matches(Regex("[A-Za-z0-9_-]{6,20}")) }
    /** A start time as YouTube writes it (90, 1m30s, 1h2m3s). */
    fun time(s: String?): String? = s?.takeIf { it.matches(Regex("[0-9hms]{1,12}")) }

    private val LIST = Regex("[A-Za-z0-9_-]{10,64}")
    private val HANDLE = Regex("@[A-Za-z0-9._-]{3,30}")
    private val CHANNEL = Regex("UC[A-Za-z0-9_-]{22}")

    /**
     * 6.0, screensaver: a YouTube video, live, playlist or channel link turned into a clean m.youtube.com address
     * that Layby's web player opens (a channel opens its live, if it has one now). Anything else: null.
     */
    fun saverUrl(link: String): String? {
        val u = try { java.net.URI(link.trim()) } catch (_: Exception) { return null }
        val scheme = u.scheme?.lowercase()
        if (scheme != "https" && scheme != "http") return null
        val host = u.host.orEmpty().lowercase()
        val seg = u.rawPath.orEmpty().split('/').filter { it.isNotEmpty() }
        val q = u.rawQuery.orEmpty().split('&').mapNotNull { p -> p.split('=', limit = 2).takeIf { it.size == 2 }?.let { it[0] to it[1] } }.toMap()
        val list = q["list"]?.takeIf { it.matches(LIST) }
        fun watch(v: String) = "https://m.youtube.com/watch?v=$v" + (list?.let { "&list=$it" } ?: "")
        if (host == "youtu.be") return id(seg.firstOrNull())?.let { watch(it) }
        if (!isYouTube(host)) return null
        val first = seg.firstOrNull()
        return when {
            first == "watch" -> id(q["v"])?.let { watch(it) } ?: list?.let { "https://m.youtube.com/watch?list=$it" }
            first == "shorts" || first == "live" || first == "embed" -> id(seg.getOrNull(1))?.let { watch(it) }
            first == "playlist" -> list?.let { "https://m.youtube.com/watch?list=$it" }
            first != null && first.matches(HANDLE) -> "https://m.youtube.com/$first/live"
            first == "channel" -> seg.getOrNull(1)?.takeIf { it.matches(CHANNEL) }?.let { "https://m.youtube.com/channel/$it/live" }
            else -> null
        }
    }

    /** A screensaver video saved as a YouTube address (plays in the web player, not in the cross-fade). */
    fun isSaverYouTube(uri: String) = uri.startsWith("https://m.youtube.com/")
}
