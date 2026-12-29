package app.layby.core

/** 6.0: what counts as a YouTube link when one is shared to Layby (pure, tested in YtLinkTest). */
object YtLink {
    /** youtube.com itself or one of its subdomains (www., m., music.); never a look-alike such as notyoutube.com. */
    fun isYouTube(host: String): Boolean = host == "youtube.com" || host.endsWith(".youtube.com")
    /** A real video ID only: letters, digits, - and _. */
    fun id(s: String?): String? = s?.takeIf { it.matches(Regex("[A-Za-z0-9_-]{6,20}")) }
    /** A start time as YouTube writes it (90, 1m30s, 1h2m3s). */
    fun time(s: String?): String? = s?.takeIf { it.matches(Regex("[0-9hms]{1,12}")) }
}
