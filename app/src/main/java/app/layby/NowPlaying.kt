package app.layby

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.provider.Settings
import android.service.notification.NotificationListenerService
import androidx.core.app.NotificationManagerCompat

/**
 * Lets Layby see what Spotify is playing (song, artist, position) and control it.
 * Android only shares other apps' media sessions with an app that has "notification access".
 * The service itself does nothing; its presence is what grants the access.
 */
class NowPlayingService : NotificationListenerService()

object NowPlaying {
    const val SPOTIFY = "com.spotify.music"

    fun hasAccess(c: Context): Boolean =
        NotificationManagerCompat.getEnabledListenerPackages(c).contains(c.packageName)

    /** Opens Android's "notification access" screen, where Layby can be switched on. */
    fun openAccessSettings(c: Context) = try {
        c.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    } catch (e: Exception) { false }

    private fun component(c: Context) = ComponentName(c, NowPlayingService::class.java)

    fun manager(c: Context): MediaSessionManager = c.getSystemService(MediaSessionManager::class.java)

    /** Spotify's player if it's running; otherwise whichever app is playing music right now. */
    fun controller(c: Context): MediaController? = try {
        val all = manager(c).getActiveSessions(component(c))
        all.firstOrNull { it.packageName == SPOTIFY }
            ?: all.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
    } catch (e: SecurityException) { null }

    /** For the cockpit strip: a music app that is playing (Spotify first), else a paused Spotify. Never Layby's own TV/video. */
    fun musicController(c: Context): MediaController? = try {
        val all = manager(c).getActiveSessions(component(c)).filter { it.packageName != c.packageName }
        val playing = all.filter { it.playbackState?.state == PlaybackState.STATE_PLAYING }
        playing.firstOrNull { it.packageName == SPOTIFY } ?: playing.firstOrNull() ?: all.firstOrNull { it.packageName == SPOTIFY }
    } catch (e: SecurityException) { null }

    fun addSessionsListener(c: Context, l: MediaSessionManager.OnActiveSessionsChangedListener) = try {
        manager(c).addOnActiveSessionsChangedListener(l, component(c), Net.main); true
    } catch (e: SecurityException) { false }

    fun removeSessionsListener(c: Context, l: MediaSessionManager.OnActiveSessionsChangedListener) {
        try { manager(c).removeOnActiveSessionsChangedListener(l) } catch (_: Exception) {}
    }
}
