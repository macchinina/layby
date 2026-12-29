package app.layby

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast

/**
 * "Share › Layby" from any app (YouTube, a browser, a streaming app's share button): opens the link on the
 * car screen. If Layby isn't on the car yet, the link waits and opens as soon as it is.
 */
class ShareActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val text = when (intent?.action) {
            Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT) ?: intent.getStringExtra(Intent.EXTRA_SUBJECT)
            Intent.ACTION_VIEW -> intent.dataString
            else -> null
        }
        val url = text?.let { ShareLinks.firstUrl(it) }
        if (url == null) {
            Toast.makeText(this, tr("No link to send to the car"), Toast.LENGTH_SHORT).show()
        } else {
            val (u, desktop) = ShareLinks.forCar(this, url)
            if (!Tiles.on(this, "x:streaming") && Sites.forUrl(this, u) != null) { // Streaming turned off: nothing is queued
                Toast.makeText(this, tr("Turned off in Sections"), Toast.LENGTH_LONG).show(); finish(); return
            }
            Stats.track(this, "share_to_car", mapOf("service" to Stats.serviceName(u), "car_connected" to (CarController.ui != null)))
            val why = CarController.openFromPhone(u, desktop)
            if (why == null) {
                Toast.makeText(this, tr("Opened on the car screen"), Toast.LENGTH_SHORT).show()
            } else if (CarController.ui != null) {
                CarController.pendingLink = u to desktop // moving: it opens once parked
                Toast.makeText(this, tr("It opens on the car once you're parked"), Toast.LENGTH_LONG).show()
            } else {
                CarController.pendingLink = u to desktop
                Toast.makeText(this, tr("It opens on the car as soon as Layby is on the car screen"), Toast.LENGTH_LONG).show()
            }
        }
        finish()
    }
}

object ShareLinks {
    private val URL = Regex("""https?://[^\s<>"']+""")

    fun firstUrl(text: String): String? = URL.find(text)?.value?.trimEnd('.', ',', ')', ']', '!', '?')

    /**
     * The address to open on the car and whether as the computer version: a service you added keeps its own
     * setting; YouTube links go to the phone version of YouTube (which Layby uses); anything else as a computer.
     */
    fun forCar(c: android.content.Context, url: String): Pair<String, Boolean> {
        val uri = Uri.parse(url)
        val host = uri.host.orEmpty().lowercase()
        // 6.0: only youtube.com and its subdomains, and only a real video ID goes into the address (see core.YtLink).
        val isYt = app.layby.core.YtLink.isYouTube(host)
        val yt = when {
            host == "youtu.be" -> uri.pathSegments.firstOrNull()
            isYt && uri.path == "/watch" -> uri.getQueryParameter("v")
            isYt && uri.path.orEmpty().startsWith("/shorts/") -> uri.pathSegments.getOrNull(1)
            isYt && uri.path.orEmpty().startsWith("/live/") -> uri.pathSegments.getOrNull(1)
            else -> null
        }.let { app.layby.core.YtLink.id(it) }
        if (yt != null) {
            val t = app.layby.core.YtLink.time(uri.getQueryParameter("t"))?.let { "&t=$it" } ?: ""
            return "https://m.youtube.com/watch?v=$yt$t" to false
        }
        val mine = Sites.load(c).firstOrNull { it.matches(url) }
        return url to (mine?.desktop ?: true)
    }
}
