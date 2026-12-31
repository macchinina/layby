package app.layby

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.RenderEffect
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.media.MediaMetadata
import android.media.browse.MediaBrowser
import android.service.media.MediaBrowserService
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView

/**
 * The player on the driving screen: what plays now (Layby's own sound, or Spotify, YouTube Music, Amazon Music,
 * Tidal, Deezer…), with its picture, progress, previous / play-pause / next, the app's own extra buttons
 * (shuffle, repeat, like…), and its library (playlists, albums) when the app shares it.
 * "Open in …" hands over to the app's own player in Android Auto for everything else.
 */
@SuppressLint("ViewConstructor")
class DriveMusicView(ctx: Context, private val ui: CarUi) : FrameLayout(ctx) {
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun rounded(color: Int, r: Int) = GradientDrawable().apply { setColor(color); cornerRadius = dp(r).toFloat() }

    private val player = LinearLayout(ctx).apply { orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER }
    private val art = ImageView(ctx).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP; background = rounded(0xFF22263A.toInt(), 18); clipToOutline = true; elevation = dp(14).toFloat()
    }
    /** The cover again, blown up and blurred behind everything, under a dark veil: the screen takes the album's look. */
    private val backdrop = ImageView(ctx).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP; alpha = 0.55f
        if (Build.VERSION.SDK_INT >= 31) setRenderEffect(RenderEffect.createBlurEffect(dp(40).toFloat(), dp(40).toFloat(), Shader.TileMode.CLAMP))
    }
    private val veil = View(ctx).apply {
        background = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0x66000000, 0x33000000, 0xAA000000.toInt()))
    }
    private val source = TextView(ctx)
    private val title = TextView(ctx)
    private val artist = TextView(ctx)
    private val seek = SeekBar(ctx)
    private val timeL = TextView(ctx)
    private val timeR = TextView(ctx)
    private val playBtn = ImageView(ctx)
    private val extras = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL }
    private val libraryBtn = TextView(ctx)
    private val openBtn = TextView(ctx)
    private val message = TextView(ctx)
    private val library = LinearLayout(ctx).apply { orientation = LinearLayout.VERTICAL }
    private val libraryScroll = ScrollView(ctx).apply { addView(library); visibility = GONE }

    private var controller: MediaController? = null
    private var own: NowInfo? = null          // Layby's own sound, when that's what plays
    private var seeking = false

    // Declared before init: build() runs inside init and uses them (declared after, they were still null/0 —
    // the Lyrics button crashed the whole car screen in 3.2.2-beta6…3.2.3-beta2).
    private val glass = 0x30FFFFFF
    private val glassDark = 0x66000000
    private val lyricsBtn = TextView(ctx)

    private var lyricsAllowed = Tiles.on(ctx, "b:spotify")
    private var parkedNow = false
    init {
        build()
        addView(backdrop, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(veil, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(player, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(libraryScroll, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
        addView(message.apply { textSize = 16f; setTextColor(0xFFB8B8C8.toInt()); gravity = Gravity.CENTER; visibility = GONE; setPadding(dp(24), 0, dp(24), 0) },
            LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT))
    }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        // The cover as big as the height allows; the whole player sits in the middle of the screen.
        val side = (h * 0.62f).toInt().coerceIn(dp(120), dp(280))
        post {
            art.layoutParams = (art.layoutParams as LinearLayout.LayoutParams).apply { width = side; height = side }
            // The library list stays a readable width in the middle, not a bar across the whole screen.
            val side2 = ((w - dp(680)) / 2).coerceAtLeast(dp(16))
            libraryScroll.setPadding(side2, dp(8), side2, dp(16))
            art.requestLayout()
        }
    }


    private fun icon(res: Int, sizeDp: Int, onClick: () -> Unit) = ImageView(context).apply {
        setImageResource(res); scaleType = ImageView.ScaleType.CENTER_INSIDE
        setPadding(dp(10), dp(10), dp(10), dp(10)); background = rounded(glass, 999)
        setColorFilter(Color.WHITE)
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(dp(sizeDp), dp(sizeDp)).apply { setMargins(dp(6), 0, dp(6), 0) }
    }

    private fun pill(t: String, onClick: () -> Unit) = TextView(context).apply {
        text = t; textSize = 14f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
        background = rounded(0xFF2E3242.toInt(), 999); setPadding(dp(14), dp(8), dp(14), dp(8))
        setOnClickListener { onClick() }
    }

    /** Lyrics are for when you're parked: the button hides while driving. */
    fun setParked(parked: Boolean) { parkedNow = parked; lyricsBtn.visibility = if (parked && lyricsAllowed) VISIBLE else GONE }
    /** "Music · lyrics" turned on or off in Sections. */
    fun setLyricsAllowed(on: Boolean) { lyricsAllowed = on; setParked(parkedNow) }

    private fun build() {
        player.setPadding(dp(24), dp(12), dp(24), dp(12))
        player.addView(art, LinearLayout.LayoutParams(dp(200), dp(200)).apply { rightMargin = dp(32) })
        val col = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        col.addView(source.apply { textSize = 12f; setTextColor(0xFF9C9EAD.toInt()); maxLines = 1 })
        col.addView(title.apply { textSize = 22f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD; maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
        col.addView(artist.apply { textSize = 15f; setTextColor(0xFFCCCCDD.toInt()); maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
        // Progress: a bar you can drag (when the app allows it) with the times either side.
        col.addView(LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(timeL.apply { textSize = 12f; setTextColor(0xFF9C9EAD.toInt()) })
            addView(seek.apply {
                max = 1000
                setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(b: SeekBar, p: Int, user: Boolean) {}
                    override fun onStartTrackingTouch(b: SeekBar) { seeking = true }
                    override fun onStopTrackingTouch(b: SeekBar) {
                        seeking = false
                        val c = controller ?: return
                        val d = c.metadata?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0
                        if (d > 0) c.transportControls.seekTo(d * b.progress / 1000)
                    }
                })
            }, LinearLayout.LayoutParams(dp(380), LinearLayout.LayoutParams.WRAP_CONTENT))
            addView(timeR.apply { textSize = 12f; setTextColor(0xFF9C9EAD.toInt()) })
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) })
        // Buttons: previous, play/pause, next, then the app's own (shuffle, repeat, like…), library and "Open in".
        col.addView(LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(icon(R.drawable.ms_prev, 56) { prev() })
            addView(playBtn.apply {
                setImageResource(R.drawable.ms_play); scaleType = ImageView.ScaleType.CENTER_INSIDE
                setPadding(dp(14), dp(14), dp(14), dp(14)); background = rounded(0xFF1DB954.toInt(), 999); setColorFilter(Color.BLACK)
                setOnClickListener { playPause() }
            }, LinearLayout.LayoutParams(dp(68), dp(68)).apply { setMargins(dp(6), 0, dp(6), 0) })
            addView(icon(R.drawable.ms_next, 56) { next() })
            addView(extras, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(10) })
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) })
        col.addView(LinearLayout(context).apply {
            addView(libraryBtn.apply {
                text = tr("Playlists and library"); textSize = 14f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
                background = rounded(glass, 999); setPadding(dp(16), dp(9), dp(16), dp(9))
                setOnClickListener { openLibrary() }
            })
            // Parked: straight to the lyrics screen (and its own button comes back here).
            addView(lyricsBtn.apply {
                text = tr("Lyrics"); textSize = 14f; setTextColor(Color.WHITE); typeface = Typeface.DEFAULT_BOLD
                background = rounded(glass, 999); setPadding(dp(16), dp(9), dp(16), dp(9))
                setOnClickListener { ui.lyricsFromPlayer() }
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(8) })
            addView(openBtn.apply {
                textSize = 13f; setTextColor(0xFFB8B8C8.toInt()); setPadding(dp(14), dp(8), dp(14), dp(8))
                setOnClickListener { controller?.packageName?.let { CarController.openMusicApp(it) } }
            }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(8) })
        }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(8) })
        player.addView(col, LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT))
    }

    // ---------- following what plays ----------

    private val sessions = MediaSessionManager.OnActiveSessionsChangedListener { refresh() }
    private val cb = object : MediaController.Callback() {
        override fun onMetadataChanged(m: MediaMetadata?) { render() }
        override fun onPlaybackStateChanged(s: PlaybackState?) { render() }
        override fun onSessionDestroyed() { refresh() }
    }
    private val tick = object : Runnable {
        override fun run() { refresh(); postDelayed(this, 1000) }
    }
    private var running = false

    /** Shown: follow the music. Hidden: stop following. */
    fun setActive(on: Boolean) {
        // 6.1 (stress test): a late call after the car screen closed must not start following the music again; that
        // left this screen (and the whole closed car screen with its pages) held by Android's media sessions.
        if (on && !isAttachedToWindow) return
        if (on == running) return
        running = on
        if (on) { NowPlaying.addSessionsListener(context, sessions); post(tick) }
        else { removeCallbacks(tick); NowPlaying.removeSessionsListener(context, sessions); attach(null); closeLibrary() }
    }

    override fun onDetachedFromWindow() { setActive(false); super.onDetachedFromWindow() }

    /** Layby's own sound first (a page, Live TV, a book…); otherwise the music app that plays (or last played). */
    private fun refresh() {
        // Layby's own sound stays here also when paused (e.g. a video whose picture is hidden while driving), so it can
        // be paused, started again and moved back or forward like music; a music app takes over only while it plays.
        ui.soundSource { o, app ->
            if (!running) return@soundSource
            own = o
            attach(if (o != null) null else (app ?: NowPlaying.controller(context)))
            render()
        }
    }

    private fun attach(c: MediaController?) {
        if (c?.sessionToken == controller?.sessionToken) return
        try { controller?.unregisterCallback(cb) } catch (_: Exception) {}
        controller = c
        try { c?.registerCallback(cb, Net.main) } catch (_: Exception) {}
    }

    private fun appName(pkg: String) = PhoneApps.label(context, pkg)

    private fun fmt(ms: Long): String { val s = (ms / 1000).coerceAtLeast(0); return "%d:%02d".format(s / 60, s % 60) }

    private var artKey: Any? = null

    private fun render() {
        if (libraryScroll.visibility == VISIBLE) return
        val o = own
        val c = controller
        if (o == null && c == null) {
            player.visibility = GONE; message.visibility = VISIBLE
            message.text = if (!NowPlaying.hasAccess(context))
                tr("To control your music here, on the phone open Layby › Help & settings › Music on the car and allow access.")
            else tr("Pick a music app below to start listening.")
            return
        }
        player.visibility = VISIBLE; message.visibility = GONE
        if (o != null) {
            source.text = "Layby"
            title.text = o.title; artist.text = o.subtitle
            setProgress(o.positionMs, o.durationMs); seek.isEnabled = false
            playBtn.setImageResource(if (o.playing) R.drawable.ms_pause else R.drawable.ms_play)
            extras.removeAllViews(); extrasKey = ""; libraryBtn.visibility = GONE; openBtn.visibility = GONE
            if (artKey != o.art) { artKey = o.art; art.setImageDrawable(null); tintFrom(null); o.art?.let { u -> Images.load(u, art) { b -> tintFrom(b) } } }
            return
        }
        c!!
        val m = c.metadata
        val st = c.playbackState
        source.text = appName(c.packageName)
        title.text = m?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: m?.description?.title ?: ""
        artist.text = m?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: m?.description?.subtitle ?: ""
        val dur = m?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0
        var pos = st?.position ?: 0
        if (st?.state == PlaybackState.STATE_PLAYING && st.lastPositionUpdateTime > 0)
            pos += ((SystemClock.elapsedRealtime() - st.lastPositionUpdateTime) * st.playbackSpeed).toLong()
        setProgress(pos, dur)
        seek.isEnabled = dur > 0 && (st?.actions ?: 0) and PlaybackState.ACTION_SEEK_TO != 0L
        playBtn.setImageResource(if (st?.state == PlaybackState.STATE_PLAYING) R.drawable.ms_pause else R.drawable.ms_play)
        libraryBtn.visibility = VISIBLE
        openBtn.visibility = VISIBLE; openBtn.text = tr("Open in %1\$s  ›", appName(c.packageName))
        // The picture only when the song changes (fetching it every second is slow on the car's screen).
        val key = "ext:" + c.packageName + title.text + artist.text + dur
        if (key != artKey) {
            artKey = key
            val bmp: Bitmap? = m?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: m?.getBitmap(MediaMetadata.METADATA_KEY_ART) ?: m?.description?.iconBitmap
            if (bmp != null) art.setImageBitmap(bmp) else art.setImageDrawable(null)
            tintFrom(bmp)
        }
        renderExtras(c, st)
    }

    /** The screen's background takes the album's main colour, darkened so the text stays readable. */
    private fun tintFrom(bmp: Bitmap?) {
        val c = bmp?.let { dominant(it) }
        background = if (c == null) null else GradientDrawable(GradientDrawable.Orientation.TL_BR, intArrayOf(c, darker(c, 0.35f), Color.BLACK))
        // Older Android can't blur: there the colour gradient alone does the job.
        if (bmp != null && Build.VERSION.SDK_INT >= 31) backdrop.setImageBitmap(bmp) else backdrop.setImageDrawable(null)
    }

    private fun darker(c: Int, f: Float) = Color.rgb((Color.red(c) * f).toInt(), (Color.green(c) * f).toInt(), (Color.blue(c) * f).toInt())

    /** The most present colourful tone of a picture (greys count less), toned down to a dark background colour. */
    private fun dominant(b: Bitmap): Int? = try {
        val small = Bitmap.createScaledBitmap(b, 24, 24, true)
        val buckets = HashMap<Int, FloatArray>() // hue bucket -> weight, r, g, b
        val hsv = FloatArray(3)
        for (y in 0 until small.height) for (x in 0 until small.width) {
            val px = small.getPixel(x, y)
            Color.colorToHSV(px, hsv)
            if (hsv[2] < 0.12f) continue // near black: says nothing about the cover's colour
            val w = 0.15f + hsv[1] * hsv[2]
            val k = (hsv[0] / 30f).toInt() * 4 + (hsv[1] * 3.99f).toInt()
            val a = buckets.getOrPut(k) { FloatArray(4) }
            a[0] += w; a[1] += Color.red(px) * w; a[2] += Color.green(px) * w; a[3] += Color.blue(px) * w
        }
        if (small !== b) small.recycle()
        buckets.values.maxByOrNull { it[0] }?.let { a ->
            val c = Color.rgb((a[1] / a[0]).toInt(), (a[2] / a[0]).toInt(), (a[3] / a[0]).toInt())
            Color.colorToHSV(c, hsv)
            hsv[2] = hsv[2].coerceAtMost(0.42f) // dark enough for white text
            Color.HSVToColor(hsv)
        }
    } catch (_: Throwable) { null }

    private fun setProgress(pos: Long, dur: Long) {
        if (!seeking) seek.progress = if (dur > 0) (pos * 1000 / dur).toInt().coerceIn(0, 1000) else 0
        timeL.text = if (dur > 0) fmt(pos) + "  " else ""
        timeR.text = if (dur > 0) "  " + fmt(dur) else ""
    }

    private var extrasKey = ""

    /** The app's own buttons (Spotify: shuffle, repeat, like…), with the app's own icons. At most four. */
    private fun renderExtras(c: MediaController, st: PlaybackState?) {
        val acts = st?.customActions.orEmpty().take(4)
        val key = c.packageName + c.sessionToken.hashCode() + acts.joinToString { it.action + it.icon }
        if (key == extrasKey) return
        extrasKey = key
        extras.removeAllViews()
        val pkgCtx = try { context.createPackageContext(c.packageName, 0) } catch (_: Exception) { null }
        acts.forEach { a ->
            extras.addView(ImageView(context).apply {
                try { setImageDrawable(pkgCtx?.getDrawable(a.icon)) } catch (_: Exception) {}
                contentDescription = a.name
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                setPadding(dp(10), dp(10), dp(10), dp(10)); background = rounded(glass, 999)
                setColorFilter(Color.WHITE)
                setOnClickListener { try { c.transportControls.sendCustomAction(a, null) } catch (_: Exception) {} }
            }, LinearLayout.LayoutParams(dp(48), dp(48)).apply { setMargins(dp(4), 0, dp(4), 0) })
        }
    }

    // ---------- buttons ----------

    private fun playPause() {
        if (own != null) { ui.mediaPlayPause(null); post { refresh() }; return }
        val c = controller ?: return
        if (c.playbackState?.state == PlaybackState.STATE_PLAYING) c.transportControls.pause() else c.transportControls.play()
    }

    private fun next() { if (own != null) ui.mediaSkip(true) else controller?.transportControls?.skipToNext() }
    private fun prev() { if (own != null) ui.mediaSkip(false) else controller?.transportControls?.skipToPrevious() }

    // ---------- library (playlists, albums) through the app's own media service ----------

    private var browser: MediaBrowser? = null
    private val path = ArrayList<Pair<String, String>>()

    private fun openLibrary(recentOnly: Boolean = false) {
        val c = controller ?: return
        val pkg = c.packageName
        player.visibility = GONE; libraryScroll.visibility = VISIBLE
        library.removeAllViews()
        library.addView(libraryRow("‹  " + tr("Back to the player"), null) { closeLibrary() })
        library.addView(note(tr("Opening the library…")))
        try { browser?.disconnect() } catch (_: Exception) {}
        val svc = context.packageManager.queryIntentServices(Intent("android.media.browse.MediaBrowserService").setPackage(pkg), 0).firstOrNull()
        if (svc == null) { showLibraryError(pkg); return }
        browser = MediaBrowser(context, ComponentName(pkg, svc.serviceInfo.name), object : MediaBrowser.ConnectionCallback() {
            override fun onConnected() {
                val b = browser ?: return
                path.clear(); path += b.root to (if (recentOnly) tr("Recently played") else tr("Library"))
                load()
            }
            // Some apps (Spotify) only open their whole library to the car's own system, but do hand anyone the songs
            // played recently, the list Android shows to resume music. Ask for that before giving up.
            override fun onConnectionFailed() { if (!recentOnly) post { openLibrary(true) } else showLibraryError(pkg) }
        }, if (recentOnly) Bundle().apply { putBoolean(MediaBrowserService.BrowserRoot.EXTRA_RECENT, true) } else Bundle())
        try { browser?.connect() } catch (_: Exception) { showLibraryError(pkg) }
    }

    private fun showLibraryError(pkg: String) {
        library.removeAllViews()
        library.addView(libraryRow("‹  " + tr("Back to the player"), null) { closeLibrary() })
        library.addView(note(tr("%1\$s doesn't share its library with other apps. Open it to choose a playlist:", appName(pkg))))
        library.addView(libraryRow(tr("Open in %1\$s  ›", appName(pkg)), null) { CarController.openMusicApp(pkg) })
    }

    private fun load() {
        val b = browser ?: return
        val id = path.lastOrNull()?.first ?: return
        try {
            b.subscribe(id, object : MediaBrowser.SubscriptionCallback() {
                override fun onChildrenLoaded(parentId: String, children: MutableList<MediaBrowser.MediaItem>) {
                    if (path.lastOrNull()?.first != parentId) return
                    try { b.unsubscribe(parentId) } catch (_: Exception) {}
                    library.removeAllViews()
                    library.addView(libraryRow("‹  " + if (path.size > 1) path[path.size - 2].second else tr("Back to the player"), null) {
                        if (path.size > 1) { path.removeAt(path.size - 1); load() } else closeLibrary()
                    })
                    library.addView(note(path.last().second))
                    if (children.isEmpty()) library.addView(note(tr("Nothing here.")))
                    children.take(60).forEach { item ->
                        val d = item.description
                        library.addView(libraryRow(d.title?.toString().orEmpty(), d.iconBitmap) {
                            when {
                                item.isBrowsable && !item.isPlayable -> { path += (item.mediaId ?: return@libraryRow) to d.title.toString(); load() }
                                item.mediaId != null -> {
                                    val c = controller ?: MediaController(context, b.sessionToken)
                                    c.transportControls.playFromMediaId(item.mediaId, Bundle())
                                    closeLibrary()
                                }
                            }
                        })
                    }
                }
                override fun onError(parentId: String) { showLibraryError(controller?.packageName ?: "") }
            })
        } catch (_: Exception) { showLibraryError(controller?.packageName ?: "") }
    }

    private fun closeLibrary() {
        try { browser?.disconnect() } catch (_: Exception) {}
        browser = null
        libraryScroll.visibility = GONE
        if (running) render()
    }

    private fun note(t: String) = TextView(context).apply { text = t; textSize = 14f; setTextColor(0xFFDDDDE6.toInt()); setPadding(dp(8), dp(10), dp(8), dp(6)) }

    /** A big row (easy to hit while driving): a small picture and a name. */
    private fun libraryRow(t: String, icon: Bitmap?, onClick: () -> Unit): View = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        background = rounded(glassDark, 14)
        setPadding(dp(14), dp(8), dp(14), dp(8))
        if (icon != null) addView(ImageView(context).apply { setImageBitmap(icon); scaleType = ImageView.ScaleType.CENTER_CROP },
            LinearLayout.LayoutParams(dp(44), dp(44)).apply { rightMargin = dp(12) })
        addView(TextView(context).apply { text = t; textSize = 17f; setTextColor(Color.WHITE); maxLines = 1; ellipsize = TextUtils.TruncateAt.END })
        minimumHeight = dp(60)
        isClickable = true
        setOnClickListener { onClick() }
        layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(6) }
    }
}
