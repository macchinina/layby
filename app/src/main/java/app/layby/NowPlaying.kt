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
class NowPlayingService : NotificationListenerService() {
    // The next turn from a navigation app's notification, for the screen behind the steering wheel (stays on the phone).
    override fun onNotificationPosted(sbn: android.service.notification.StatusBarNotification) { try { NavInfo.posted(this, sbn) } catch (_: Exception) {} }
    override fun onNotificationRemoved(sbn: android.service.notification.StatusBarNotification) { try { NavInfo.removed(sbn) } catch (_: Exception) {} }
    override fun onListenerConnected() { try { activeNotifications?.forEach { NavInfo.posted(this, it) } } catch (_: Exception) {} }
}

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

    /** Music apps the lyrics follow besides Spotify. */
    val MUSIC_APPS = setOf(SPOTIFY, "com.google.android.apps.youtube.music", "com.amazon.mp3", "com.apple.android.music",
        "deezer.android.app", "com.aspiro.tidal", "com.soundcloud.android", "com.qobuz.music")

    /** For the lyrics: a music app that is playing (Spotify first, then YouTube Music, Amazon Music…);
     *  else Spotify paused; else another app that is playing; else another music app paused. */
    /**
     * An app can keep more than one session (Spotify does when Android Auto is connected: one plays, an older one
     * sits paused and answers nothing). Of an app's sessions, the one that plays (or is loading) and was updated last
     * is the real one; following the stale one froze Layby's player on a paused song (3.2.1-beta15).
     */
    private fun live(st: PlaybackState?) = st?.state == PlaybackState.STATE_PLAYING || st?.state == PlaybackState.STATE_BUFFERING
    private fun fresh(list: List<MediaController>) = list.sortedWith(
        compareByDescending<MediaController> { live(it.playbackState) }.thenByDescending { it.playbackState?.lastPositionUpdateTime ?: 0L })

    fun controller(c: Context): MediaController? = try {
        val all = fresh(manager(c).getActiveSessions(component(c)).filter { it.packageName != c.packageName })
        val playing = all.filter { live(it.playbackState) }
        playing.firstOrNull { it.packageName == SPOTIFY }
            ?: playing.firstOrNull { it.packageName in MUSIC_APPS }
            ?: all.firstOrNull { it.packageName == SPOTIFY }
            ?: playing.firstOrNull()
            ?: all.firstOrNull { it.packageName in MUSIC_APPS }
    } catch (e: SecurityException) { null }

    /** For the cockpit strip: a music app that is playing (Spotify first), else a paused Spotify. Never Layby's own TV/video. */
    fun musicController(c: Context): MediaController? = try {
        val all = fresh(manager(c).getActiveSessions(component(c)).filter { it.packageName != c.packageName })
        val playing = all.filter { live(it.playbackState) }
        playing.firstOrNull { it.packageName == SPOTIFY } ?: playing.firstOrNull() ?: all.firstOrNull { it.packageName == SPOTIFY }
    } catch (e: SecurityException) { null }

    /**
     * For the players and the steering wheel: whatever is playing (Spotify, then the other music apps, then any app:
     * a podcast, an audiobook, the radio); if nothing plays, the app that played last. A paused Spotify never wins
     * over another app that is playing.
     */
    fun soundController(c: Context): MediaController? = try {
        val all = manager(c).getActiveSessions(component(c)).filter { it.packageName != c.packageName && it.metadata != null }
        // Most recently active app first (Android's order), and within one app its live session first.
        val byApp = all.groupBy { it.packageName }.values.flatMap { fresh(it) }
            .sortedBy { all.indexOfFirst { o -> o.packageName == it.packageName } }
        val playing = byApp.filter { live(it.playbackState) }
        playing.firstOrNull { it.packageName == SPOTIFY }
            ?: playing.firstOrNull { it.packageName in MUSIC_APPS }
            ?: playing.firstOrNull()
            ?: byApp.firstOrNull() // most recently active first
    } catch (e: SecurityException) { null }

    fun addSessionsListener(c: Context, l: MediaSessionManager.OnActiveSessionsChangedListener) = try {
        manager(c).addOnActiveSessionsChangedListener(l, component(c), Net.main); true
    } catch (e: SecurityException) { false }

    fun removeSessionsListener(c: Context, l: MediaSessionManager.OnActiveSessionsChangedListener) {
        try { manager(c).removeOnActiveSessionsChangedListener(l) } catch (_: Exception) {}
    }
}
