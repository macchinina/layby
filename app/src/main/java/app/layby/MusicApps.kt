package app.layby

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.browse.MediaBrowser
import android.media.session.MediaController
import android.os.SystemClock
import android.view.KeyEvent

/**
 * Music apps that may be chosen while driving (audio only): Layby starts the one you pick, then steps aside
 * so Android Auto shows that app's own player. Video, Live TV and games stay for when you're parked.
 */
object MusicApps {
    /** In the order shown on the car. Only the installed ones appear. */
    val ORDER = listOf(NowPlaying.SPOTIFY, "com.google.android.apps.youtube.music", "com.amazon.mp3", "com.aspiro.tidal",
        "deezer.android.app", "com.apple.android.music", "com.soundcloud.android", "com.qobuz.music")

    fun installed(c: Context): List<PhoneApps.App> = ORDER.mapNotNull { PhoneApps.info(c, it) }

    /** Starts [pkg] playing what it played last: through its open session, else its media service, else a Play key. */
    fun play(c: Context, pkg: String) {
        val app = c.applicationContext
        // 1. It already has a session (needs "Music on the car" access): just press Play there.
        try {
            NowPlaying.manager(app).getActiveSessions(ComponentName(app, NowPlayingService::class.java))
                .firstOrNull { it.packageName == pkg }?.let { it.transportControls.play(); return }
        } catch (_: Exception) {}
        // 2. Its media service, the way Android Auto itself starts music apps.
        val svc = app.packageManager.queryIntentServices(Intent("android.media.browse.MediaBrowserService").setPackage(pkg), 0).firstOrNull()
        if (svc != null) {
            var b: MediaBrowser? = null
            b = try {
                MediaBrowser(app, ComponentName(pkg, svc.serviceInfo.name), object : MediaBrowser.ConnectionCallback() {
                    override fun onConnected() {
                        try { MediaController(app, b!!.sessionToken).transportControls.play() } catch (_: Exception) { playKey(app, pkg) }
                        Net.main.postDelayed({ try { b?.disconnect() } catch (_: Exception) {} }, 3000)
                    }
                    override fun onConnectionFailed() { playKey(app, pkg) }
                }, null)
            } catch (_: Exception) { null }
            if (b != null) { try { b.connect(); return } catch (_: Exception) {} }
        }
        // 3. A Play key sent to the app (what Spotify has always accepted).
        playKey(app, pkg)
    }

    private fun playKey(c: Context, pkg: String) {
        val now = SystemClock.uptimeMillis()
        for (action in intArrayOf(KeyEvent.ACTION_DOWN, KeyEvent.ACTION_UP)) try {
            c.sendBroadcast(Intent(Intent.ACTION_MEDIA_BUTTON).setPackage(pkg)
                .putExtra(Intent.EXTRA_KEY_EVENT, KeyEvent(now, now, action, KeyEvent.KEYCODE_MEDIA_PLAY, 0)))
        } catch (_: Exception) {}
    }
}
