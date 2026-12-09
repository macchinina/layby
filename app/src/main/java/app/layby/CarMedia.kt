package app.layby

import android.content.Context
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.os.Handler
import android.os.Looper

/**
 * The steering-wheel and car media buttons (play/pause, next, previous) for whatever plays on Layby's car
 * screen: a web page's video, Live TV, an audiobook, a phone video or Spotify on the lyrics screen.
 * Layby only claims the buttons while something of its own is actually playing, so it never takes them
 * away from Spotify or the radio when it's idle.
 */
object CarMedia {
    private var session: MediaSession? = null
    private val handler = Handler(Looper.getMainLooper())
    private var lastPlaying = false
    private var lastTitle = ""

    private val poll = object : Runnable {
        override fun run() {
            val ui = CarController.ui
            if (ui == null) { setState(false, ""); return }
            ui.mediaStatus { playing, title -> setState(playing, title) }
            handler.postDelayed(this, 2000)
        }
    }

    fun start(c: Context) {
        handler.removeCallbacks(poll)
        handler.postDelayed(poll, 1500)
        if (session != null) return
        session = MediaSession(c.applicationContext, "Layby").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() { carPausedAt = 0L; CarController.ui?.mediaPlayPause(wantPlaying = true) }
                override fun onPause() { carPaused(); CarController.ui?.mediaPlayPause(wantPlaying = false) }
                override fun onStop() { carPaused(); CarController.ui?.mediaPlayPause(wantPlaying = false) }
                // Some cars' mute button pauses on the first press but sends only a "mute" key on the second
                // (feedback: Dacia Jogger). If the car paused the video, that second key plays it again.
                override fun onMediaButtonEvent(i: android.content.Intent): Boolean {
                    val k = (if (android.os.Build.VERSION.SDK_INT >= 33) i.getParcelableExtra(android.content.Intent.EXTRA_KEY_EVENT, android.view.KeyEvent::class.java)
                             else @Suppress("DEPRECATION") i.getParcelableExtra<android.view.KeyEvent>(android.content.Intent.EXTRA_KEY_EVENT)) ?: return super.onMediaButtonEvent(i)
                    val mute = k.keyCode == android.view.KeyEvent.KEYCODE_MUTE || k.keyCode == android.view.KeyEvent.KEYCODE_VOLUME_MUTE
                    if (!mute) return super.onMediaButtonEvent(i)
                    if (k.action == android.view.KeyEvent.ACTION_UP) {
                        if (lastPlaying) onPause()
                        else if (carPausedAt != 0L && System.currentTimeMillis() - carPausedAt < 30 * 60_000L) onPlay()
                    }
                    return true
                }
                override fun onSkipToNext() { CarController.ui?.mediaSkip(forward = true) }
                override fun onSkipToPrevious() { CarController.ui?.mediaSkip(forward = false) }
                override fun onFastForward() { CarController.ui?.mediaSkip(forward = true) }
                override fun onRewind() { CarController.ui?.mediaSkip(forward = false) }
            })
        }
    }

    /** When the car (not a tap on the screen) last paused the page; 0 = it didn't. */
    @Volatile private var carPausedAt = 0L
    private fun carPaused() { if (lastPlaying) carPausedAt = System.currentTimeMillis() }

    fun stop() {
        handler.removeCallbacks(poll)
        session?.let { try { it.isActive = false; it.release() } catch (_: Exception) {} }
        session = null
        lastPlaying = false; lastTitle = ""
    }

    private fun setState(playing: Boolean, title: String) {
        val s = session ?: return
        if (playing == lastPlaying && title == lastTitle) return
        lastPlaying = playing; lastTitle = title
        val actions = PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_STOP
        s.setPlaybackState(PlaybackState.Builder()
            .setActions(actions)
            .setState(if (playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED, PlaybackState.PLAYBACK_POSITION_UNKNOWN, 1f)
            .build())
        s.setMetadata(MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, title.ifBlank { "Layby" })
            .putString(MediaMetadata.METADATA_KEY_ARTIST, "Layby")
            .build())
        // Active only while playing: when paused for good, the buttons go back to the last app that played.
        if (playing) s.isActive = true
    }
}
