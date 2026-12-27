package app.layby

import app.layby.core.Playback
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
    private var last: NowInfo? = null
    /** The picture for the current item, once loaded; [artFor] says which item it belongs to. */
    private var art: android.graphics.Bitmap? = null
    private var artFor: NowInfo? = null

    private val poll = object : Runnable {
        override fun run() {
            val ui = CarController.ui
            if (ui == null) {
                // No car screen: Android Auto's media list may still be playing the radio (5.0).
                if (!LaybyMediaService.running) { setState(NowInfo.NONE); return }
                setState((if (Playback.owner == "listen") Listen.nowInfo else RadioPlayer.nowInfo) ?: RadioPlayer.nowInfo ?: Listen.nowInfo ?: NowInfo.NONE)
            } else ui.nowInfo { setState(it) }
            handler.postDelayed(this, 2000)
        }
    }

    fun start(c: Context) {
        handler.removeCallbacks(poll)
        handler.postDelayed(poll, 1500)
        ensure(c)
    }

    /** The session, also for [LaybyMediaService] (Android Auto's media card next to navigation). */
    fun token(c: Context): MediaSession.Token = ensure(c).sessionToken

    private var app: Context? = null
    private fun listenOwns() = Playback.owner == "listen"

    private fun ensure(c: Context): MediaSession {
        app = c.applicationContext
        session?.let { return it }
        return MediaSession(c.applicationContext, "Layby").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() { carPausedAt = 0L; if (playIdle()) return; val u = CarController.ui; if (u != null) u.carKey(play = true) else if (listenOwns()) Listen.setPlaying(true) else app?.let { RadioPlayer.setPlaying(it, true) } }
                override fun onPause() { carPaused(); val u = CarController.ui; if (u != null) u.carKey(play = false) else { RadioPlayer.pause(); Listen.pause() } }
                override fun onStop() { carPaused(); val u = CarController.ui; if (u != null) u.carKey(play = false) else { RadioPlayer.pause(); Listen.pause() } }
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
                override fun onPlayFromMediaId(mediaId: String?, extras: android.os.Bundle?) {
                    // A station picked in Android Auto's media list (5.0).
                    val c = app
                    val found = if (c != null) LaybyMediaService.station(c, mediaId) else null
                    if (c != null && found == null && LaybyMediaService.playListen(c, mediaId)) return
                    if (c == null || found == null) { onPlay(); return }
                    val u = CarController.ui
                    if (u != null) u.playRadio(found.first, found.second) else RadioPlayer.play(c, found.first, found.second)
                }
                override fun onSkipToNext() { val u = CarController.ui; if (u != null) u.carKey(skip = 1) else if (listenOwns()) Listen.skip(true) else app?.let { RadioPlayer.step(it, true) } }
                override fun onSkipToPrevious() { val u = CarController.ui; if (u != null) u.carKey(skip = -1) else if (listenOwns()) Listen.skip(false) else app?.let { RadioPlayer.step(it, false) } }
                override fun onFastForward() { CarController.ui?.carKey(skip = 1) }
                override fun onRewind() { CarController.ui?.carKey(skip = -1) }
            })
        }.also { session = it }
    }

    /** When the car (not a tap on the screen) last paused the page; 0 = it didn't. */
    @Volatile private var carPausedAt = 0L
    private fun carPaused() { if (lastPlaying) carPausedAt = System.currentTimeMillis() }

    fun stop() {
        handler.removeCallbacks(poll)
        if (LaybyMediaService.running) handler.postDelayed(poll, 2000) // the media list goes on with the radio
        // Kept (inactive) while the media service uses it, so Android Auto's media card keeps a valid session.
        session?.let { try { it.isActive = false; if (!LaybyMediaService.running) { it.release(); session = null } } catch (_: Exception) {} }
        lastPlaying = false; last = null; art = null; artFor = null
    }

    /** Nothing of Layby's is playing: the card shows the last radio station (▶ plays it), else Layby itself, never an empty grey card. */
    @Volatile private var idleStation: Radio.Station? = null
    private fun idle(n: NowInfo): NowInfo {
        if (n.title.isNotBlank()) { idleStation = null; return n }
        val c = app ?: return n
        val st = try { Radio.last(c) ?: Radio.favourites(c).firstOrNull() } catch (_: Exception) { null }
        idleStation = st
        return if (st != null) NowInfo(false, st.name, tr("Radio · press ▶ to listen"), st.logo.ifBlank { null })
        else NowInfo(false, appName(c), tr("Nothing playing"))
    }
    private fun appName(c: Context) = try { c.applicationInfo.loadLabel(c.packageManager).toString() } catch (_: Exception) { "Layby" }

    /** ▶ on the card while idle: start the last station (on the car screen if it's open). */
    private fun playIdle(): Boolean {
        val c = app ?: return false
        val st = idleStation ?: return false
        if (lastPlaying) return false
        val u = CarController.ui
        if (u == null) { RadioPlayer.play(c, st); return true }
        // 5.2.0-beta3: a music app paused under Layby (Spotify…) is resumed by ▶, not replaced by the radio.
        u.soundSource { own, ext -> if (own == null && ext == null) u.playRadio(st) else u.carKey(play = true) }
        return true
    }

    private fun setState(raw: NowInfo) {
        val s = session ?: return
        val n = idle(raw)
        val prev = last
        val sameItem = n.sameItem(prev)
        // Progress the car can't work out by itself: a jump (seek) or a change of play/pause.
        val drift = prev != null && prev.playing && n.playing && kotlin.math.abs(n.positionMs - (prev.positionMs + 2000)) > 3000
        if (sameItem && n.playing == lastPlaying && !drift && !(n.positionMs > 0 && prev?.positionMs == 0L)) { last = n; return }
        lastPlaying = n.playing; last = n
        val actions = PlaybackState.ACTION_PLAY or PlaybackState.ACTION_PAUSE or PlaybackState.ACTION_PLAY_PAUSE or
            PlaybackState.ACTION_SKIP_TO_NEXT or PlaybackState.ACTION_SKIP_TO_PREVIOUS or PlaybackState.ACTION_STOP
        s.setPlaybackState(PlaybackState.Builder()
            .setActions(actions)
            .setState(if (n.playing) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED,
                if (n.durationMs > 0) n.positionMs else PlaybackState.PLAYBACK_POSITION_UNKNOWN, if (n.playing) 1f else 0f,
                android.os.SystemClock.elapsedRealtime())
            .build())
        if (!sameItem) {
            if (!n.sameItem(artFor)) { art = null; artFor = null; loadArt(n) }
            publish(s, n)
        }
        // Active only while playing: when paused for good, the buttons go back to the last app that played.
        if (n.playing) s.isActive = true
    }

    /** Title, second line, length and picture: what the car's media card and (on cars that show it) the cluster draw. */
    private fun publish(s: MediaSession, n: NowInfo) {
        val b = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, n.title.ifBlank { "Layby" })
            .putString(MediaMetadata.METADATA_KEY_ARTIST, n.subtitle.ifBlank { "Layby" })
            .putString(MediaMetadata.METADATA_KEY_DISPLAY_TITLE, n.title.ifBlank { "Layby" })
            .putString(MediaMetadata.METADATA_KEY_DISPLAY_SUBTITLE, n.subtitle.ifBlank { "Layby" })
            .putString(MediaMetadata.METADATA_KEY_ALBUM, "Layby")
        if (n.durationMs > 0) b.putLong(MediaMetadata.METADATA_KEY_DURATION, n.durationMs)
        val a = art?.takeIf { n.sameItem(artFor) } ?: appIcon()
        if (a != null) {
            b.putBitmap(MediaMetadata.METADATA_KEY_ART, a)
            b.putBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART, a)
            b.putBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON, a)
        }
        try { s.setMetadata(b.build()) } catch (_: Exception) {}
    }

    /** The app's own icon, for items without a picture of their own (the card is never left grey). */
    private var icon: android.graphics.Bitmap? = null
    private fun appIcon(): android.graphics.Bitmap? = icon ?: try {
        val c = app ?: return null
        val d = c.packageManager.getApplicationIcon(c.packageName)
        val b = android.graphics.Bitmap.createBitmap(256, 256, android.graphics.Bitmap.Config.ARGB_8888)
        val cv = android.graphics.Canvas(b); d.setBounds(0, 0, 256, 256); d.draw(cv); icon = b; b
    } catch (_: Exception) { null }

    /** The item's picture: a poster, logo or cover from the web, or a phone video's thumbnail. Sent once it's here. */
    private fun loadArt(n: NowInfo) {
        val done: (android.graphics.Bitmap?) -> Unit = { bmp ->
            if (bmp != null && n.sameItem(last)) { art = bmp; artFor = n; session?.let { publish(it, n) } }
        }
        val url = n.art
        val uri = n.artUri
        if (url != null) Images.bitmap(url, done)
        else if (uri != null && android.os.Build.VERSION.SDK_INT >= 29) Net.thumbs.execute {
            val ctx = CarController.ui?.context
            val bmp = try { ctx?.contentResolver?.loadThumbnail(uri, android.util.Size(512, 288), null) } catch (_: Exception) { null }
            Net.main.post { done(bmp) }
        }
    }
}
