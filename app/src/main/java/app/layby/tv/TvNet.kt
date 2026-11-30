package app.layby.tv

import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.GZIPInputStream

/** Network helpers with long timeouts for big playlists and guides. */
object TvNet {
    const val UA = "VLC/3.0.20 LibVLC/3.0.20"

    fun <T> open(url: String, timeoutMs: Int = 60_000, block: (InputStream) -> T): T {
        var u = URL(url)
        repeat(5) {
            val c = (u.openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = timeoutMs
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", UA)
                setRequestProperty("Accept-Encoding", "gzip")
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
