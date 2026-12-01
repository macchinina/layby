package app.layby

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.SystemClock
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Spotify on the car screen with karaoke lyrics: album art, song and controls on the left, the lyrics on
 * the right scrolling with the song and the line being sung highlighted. Tap a line to jump there.
 * Spotify keeps playing the music; this screen follows it. Hidden while driving like everything else.
 */
@SuppressLint("ViewConstructor")
class LyricsView(ctx: Context) : FrameLayout(ctx) {

    /** Opens Spotify's own app on the car screen (screen sharing), with its own lyrics view. */
    var onOpenSpotifyApp: (() -> Unit)? = null

    private var controller: MediaController? = null
    private var lyrics: Lyrics.Result? = null
    private var songKey = ""
    private var lineViews: List<TextView> = emptyList()
    private var current = -1
    private var running = false

    private val art = ImageView(ctx)
    private val title = TextView(ctx)
    private val artist = TextView(ctx)
    private val playBtn = TextView(ctx)
    private val progress = View(ctx)
    private val progressBox = FrameLayout(ctx)
    private val scroll = ScrollView(ctx)
    private val lines = LinearLayout(ctx)
    private val message = TextView(ctx)
    private val messageBtn = TextView(ctx)
    private val messageBox = LinearLayout(ctx)

    private val tick = object : Runnable {
        override fun run() { if (!running) return; update(); postDelayed(this, 150) }
    }

    private val callback = object : MediaController.Callback() {
        override fun onMetadataChanged(metadata: MediaMetadata?) = songChanged()
        override fun onPlaybackStateChanged(state: PlaybackState?) = updateButton()
        override fun onSessionDestroyed() { attach(null) }
    }

    private val sessions = MediaSessionManager.OnActiveSessionsChangedListener { if (running) attach(NowPlaying.controller(context)) }

    init {
        background = GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF0E2A1A.toInt(), 0xFF0B0B12.toInt()))
        isClickable = true

        // Left: art, song, controls
        val left = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(24), dp(20), dp(12), dp(16))
            addView(art.apply {
                scaleType = ImageView.ScaleType.CENTER_CROP
                background = rounded(0xFF1DB954.toInt(), 14); clipToOutline = true
            }, LinearLayout.LayoutParams(dp(170), dp(170)))
            addView(title.apply {
                textSize = 20f; setTypeface(typeface, Typeface.BOLD); setTextColor(Color.WHITE)
                gravity = Gravity.CENTER; maxLines = 2; ellipsize = TextUtils.TruncateAt.END; setPadding(0, dp(12), 0, 0)
            }, LinearLayout.LayoutParams(dp(220), WRAP))
            addView(artist.apply {
                textSize = 15f; setTextColor(0xFFB3B3B3.toInt()); gravity = Gravity.CENTER
                maxLines = 1; ellipsize = TextUtils.TruncateAt.END
            }, LinearLayout.LayoutParams(dp(220), WRAP))
            addView(progressBox.apply {
                background = rounded(0x33FFFFFF, 2)
                addView(progress.apply { background = rounded(0xFF1DB954.toInt(), 2) }, LayoutParams(0, MATCH))
            }, LinearLayout.LayoutParams(dp(200), dp(4)).apply { topMargin = dp(12) })
            addView(LinearLayout(ctx).apply {
                gravity = Gravity.CENTER
                addView(button("⏮") { controller?.transportControls?.skipToPrevious() })
                addView(playBtn.also { styleButton(it, big = true); it.setOnClickListener { playPause() } },
                    LinearLayout.LayoutParams(dp(68), dp(68)).apply { setMargins(dp(10), 0, dp(10), 0) })
                addView(button("⏭") { controller?.transportControls?.skipToNext() })
            }, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(14) })
            addView(TextView(ctx).apply {
                text = "Spotify's own lyrics  ›"; textSize = 14f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
                background = rounded(0x33FFFFFF, 999); setPadding(dp(16), dp(9), dp(16), dp(9))
                setOnClickListener { onOpenSpotifyApp?.invoke() }
            }, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(14) })
        }

        // Right: lyrics
        lines.orientation = LinearLayout.VERTICAL
        scroll.apply {
            isVerticalScrollBarEnabled = false
            addView(lines, LayoutParams(MATCH, WRAP))
        }
        val right = FrameLayout(ctx).apply {
            addView(scroll, LayoutParams(MATCH, MATCH))
            addView(messageBox.apply {
                orientation = LinearLayout.VERTICAL; gravity = Gravity.CENTER; visibility = GONE
                addView(message.apply { textSize = 20f; setTextColor(0xFFDDDDDD.toInt()); gravity = Gravity.CENTER; setPadding(dp(20), 0, dp(20), 0) })
                addView(messageBtn.apply {
                    textSize = 18f; setTextColor(Color.BLACK); setTypeface(typeface, Typeface.BOLD); gravity = Gravity.CENTER
                    background = rounded(0xFF1DB954.toInt(), 999); setPadding(dp(26), dp(12), dp(26), dp(12)); visibility = GONE
                }, LinearLayout.LayoutParams(WRAP, WRAP).apply { topMargin = dp(16) })
            }, LayoutParams(MATCH, MATCH))
        }

        addView(LinearLayout(ctx).apply {
            addView(left, LinearLayout.LayoutParams(dp(270), MATCH))
            addView(right, LinearLayout.LayoutParams(0, MATCH, 1f))
        }, LayoutParams(MATCH, MATCH))
    }

    // ---------- lifecycle ----------

    fun start() {
        if (running) return
        running = true
        NowPlaying.addSessionsListener(context, sessions)
        attach(NowPlaying.controller(context))
        if (controller == null && NowPlaying.hasAccess(context) && Spotify.isInstalled(context)) Spotify.play(context)
        post(tick)
    }

    fun stop() {
        running = false
        removeCallbacks(tick)
        NowPlaying.removeSessionsListener(context, sessions)
        attach(null)
    }

    private fun attach(c: MediaController?) {
        if (c?.sessionToken == controller?.sessionToken && c != null) return
        controller?.unregisterCallback(callback)
        controller = c
        c?.registerCallback(callback, Net.main)
        songKey = ""
        songChanged()
    }

    // ---------- song & lyrics ----------

    private fun songChanged() {
        val c = controller
        if (!NowPlaying.hasAccess(context)) {
            showInfo("To follow Spotify, Layby needs “notification access”.\n\nOn the phone, open Layby → Spotify lyrics and switch it on.",
                "Open the setting on the phone") { NowPlaying.openAccessSettings(context) }
            setSong(null); return
        }
        if (c == null) {
            showInfo("Nothing is playing on Spotify.", if (Spotify.isInstalled(context)) "▶  Play Spotify" else null) { Spotify.play(context) }
            setSong(null); return
        }
        val m = c.metadata
        setSong(m)
        val t = m?.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
        val a = m?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: m?.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST).orEmpty()
        val al = m?.getString(MediaMetadata.METADATA_KEY_ALBUM).orEmpty()
        val dur = ((m?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L) / 1000).toInt()
        val key = "$a|$t"
        if (t.isEmpty() || key == songKey) return
        songKey = key
        lyrics = null; lineViews = emptyList(); current = -1; lines.removeAllViews()
        showInfo("Looking for the lyrics…", null) {}
        Net.io.execute {
            val r = try { Lyrics.find(a, t, al, dur) } catch (e: Exception) { null }
            Net.main.post { if (songKey == key) showLyrics(r) }
        }
    }

    private fun setSong(m: MediaMetadata?) {
        title.text = m?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: "Spotify"
        artist.text = m?.getString(MediaMetadata.METADATA_KEY_ARTIST).orEmpty()
        val bmp: Bitmap? = m?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: m?.getBitmap(MediaMetadata.METADATA_KEY_ART)
        if (bmp != null) art.setImageBitmap(bmp)
        else {
            art.setImageDrawable(null)
            val uri = m?.getString(MediaMetadata.METADATA_KEY_ALBUM_ART_URI) ?: m?.getString(MediaMetadata.METADATA_KEY_ART_URI)
            if (uri != null && uri.startsWith("http")) Images.load(uri, art)
        }
        updateButton()
    }

    private fun showLyrics(r: Lyrics.Result?) {
        lyrics = r
        lines.removeAllViews(); current = -1
        when {
            r == null -> { showInfo("Couldn't reach the lyrics service. Check the phone's connection.", null) {}; return }
            r.instrumental -> { showInfo("♪  Instrumental", null) {}; return }
            !r.found -> { showInfo("No lyrics found for this song.", null) {}; return }
        }
        messageBox.visibility = GONE
        scroll.visibility = VISIBLE
        lines.setPadding(dp(16), dp(140), dp(28), dp(220))
        if (r!!.synced.isNotEmpty()) {
            lineViews = r.synced.map { l ->
                lineView(l.text.ifBlank { "♪" }).apply { setOnClickListener { controller?.transportControls?.seekTo(l.timeMs) } }
            }
        } else {
            lineViews = emptyList()
            lines.addView(lineView("Lyrics without timings for this song:", small = true))
            r.plain.lines().forEach { lines.addView(lineView(it.ifBlank { " " }).apply { setTextColor(0xFFE0E0E0.toInt()) }) }
        }
        lineViews.forEach { lines.addView(it) }
        scroll.scrollTo(0, 0)
        update()
    }

    private fun lineView(t: String, small: Boolean = false) = TextView(context).apply {
        text = t; textSize = if (small) 14f else 24f
        setTextColor(if (small) 0xFF9A9A9A.toInt() else 0x66FFFFFF)
        setTypeface(typeface, Typeface.BOLD)
        setPadding(0, dp(7), 0, dp(7))
    }

    private fun showInfo(text: String, button: String?, onClick: () -> Unit) {
        scroll.visibility = GONE
        messageBox.visibility = VISIBLE
        message.text = text
        messageBtn.visibility = if (button != null) VISIBLE else GONE
        messageBtn.text = button.orEmpty()
        messageBtn.setOnClickListener { onClick() }
    }

    // ---------- timing ----------

    /** Where the song is now: Spotify reports a position and when; we move it on by the time since. */
    private fun positionMs(): Long {
        val s = controller?.playbackState ?: return 0
        var p = s.position
        if (s.state == PlaybackState.STATE_PLAYING && s.lastPositionUpdateTime > 0)
            p += ((SystemClock.elapsedRealtime() - s.lastPositionUpdateTime) * s.playbackSpeed).toLong()
        return p.coerceAtLeast(0)
    }

    private fun update() {
        val c = controller ?: return
        val pos = positionMs()
        val dur = c.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        if (dur > 0 && progressBox.width > 0)
            progress.layoutParams = progress.layoutParams.apply { width = (progressBox.width * (pos.toFloat() / dur)).toInt().coerceIn(0, progressBox.width) }
        val synced = lyrics?.synced ?: return
        if (synced.isEmpty()) return
        // A little early, so the highlight lands as the line starts rather than after.
        val i = synced.indexOfLast { it.timeMs <= pos + 250 }
        if (i == current) return
        lineViews.getOrNull(current)?.apply { setTextColor(0x66FFFFFF); textSize = 24f }
        current = i
        val v = lineViews.getOrNull(i) ?: return
        v.setTextColor(Color.WHITE); v.textSize = 30f
        v.post { scroll.smoothScrollTo(0, (v.top - scroll.height / 2 + v.height / 2).coerceAtLeast(0)) }
    }

    private fun playPause() {
        val c = controller ?: run { Spotify.play(context); return }
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause() else c.transportControls.play()
    }

    private fun updateButton() {
        playBtn.text = if (controller?.playbackState?.state == PlaybackState.STATE_PLAYING) "❚❚" else "▶"
    }

    // ---------- helpers ----------

    private fun button(t: String, onClick: () -> Unit) = TextView(context).apply {
        text = t; styleButton(this, big = false); setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(dp(54), dp(54))
    }

    private fun styleButton(v: TextView, big: Boolean) {
        v.textSize = if (big) 26f else 20f; v.gravity = Gravity.CENTER
        v.setTextColor(if (big) Color.BLACK else Color.WHITE)
        v.background = rounded(if (big) 0xFF1DB954.toInt() else 0x33FFFFFF, 999)
    }

    private fun rounded(color: Int, radiusDp: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(radiusDp).toFloat() }
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    companion object {
        private const val MATCH = LayoutParams.MATCH_PARENT
        private const val WRAP = LayoutParams.WRAP_CONTENT
    }
}
