package app.layby

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.os.SystemClock
import android.text.TextUtils
import android.transition.AutoTransition
import android.transition.TransitionManager
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ProgressBar
import android.widget.TextView

/**
 * The music player over the cockpit. Parked: a full player (artwork, song, artist, progress, previous / play /
 * next and the music app's own buttons). Moving: it shrinks, with a short animation, to the essentials: the song,
 * its progress and five big buttons (previous, play, next, repeat, shuffle). It follows the same sound as the other
 * players and the steering wheel (Layby's own, or the music app playing).
 */
@SuppressLint("ViewConstructor")
class CockpitPlayer(ctx: Context) : LinearLayout(ctx) {

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun rounded(c: Int, r: Float, stroke: Int = 0) = GradientDrawable().apply {
        setColor(c); cornerRadius = r; if (stroke != 0) setStroke(dp(1), stroke)
    }

    private val ink = Color.WHITE
    private val muted = 0xB3FFFFFF.toInt()
    private val chip = 0x26FFFFFF
    private val accent = 0xFFE94560.toInt()

    private val art = ImageView(ctx).apply {
        scaleType = ImageView.ScaleType.CENTER_CROP; background = rounded(chip, dp(12).toFloat()); clipToOutline = true
    }
    private val title = text(18f, true, ink)
    private val artist = text(14f, false, muted)
    private val progress = ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply {
        max = 1000; progressTintList = ColorStateList.valueOf(accent); progressBackgroundTintList = ColorStateList.valueOf(0x40FFFFFF)
    }
    private val prev = button(R.drawable.ms_prev, tr("Previous"), chip) { key(skip = -1) }
    private val play = button(R.drawable.ms_play, tr("Play/Pause"), accent) { key() }
    private val next = button(R.drawable.ms_next, tr("Next"), chip) { key(skip = 1) }
    /** The music app's own buttons: all of them (up to four) when parked, only repeat and shuffle when moving. */
    private val extras = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL }
    private val textCol = LinearLayout(ctx).apply { orientation = VERTICAL }
    private val controls = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL }

    private var compact: Boolean? = null

    /** Re-lays out the player when the cockpit changes width; added once per attach and removed on detach. */
    private val parentResize = View.OnLayoutChangeListener { _, l, _, r, _, ol, _, orr, _ -> if (r - l != orr - ol) compact?.let { c -> compact = null; setDriving(c, animate = false) } }
    private var listenedTo: View? = null

    override fun onDetachedFromWindow() {
        listenedTo?.removeOnLayoutChangeListener(parentResize); listenedTo = null
        super.onDetachedFromWindow()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        // Sized once the cockpit has its width.
        (parent as? View)?.let { p -> p.removeOnLayoutChangeListener(parentResize); p.addOnLayoutChangeListener(parentResize); listenedTo = p }
    }
    private var extrasKey = ""
    private var artKey: String? = null

    init {
        gravity = Gravity.CENTER_VERTICAL
        background = rounded(0xE6101218.toInt(), dp(22).toFloat(), 0x33FFFFFF)
        elevation = dp(8).toFloat()
        textCol.addView(title); textCol.addView(artist)
        textCol.addView(progress, LayoutParams(LayoutParams.MATCH_PARENT, dp(4)).apply { topMargin = dp(8) })
        controls.addView(prev); controls.addView(play); controls.addView(next); controls.addView(extras)
        addView(art); addView(textCol); addView(controls)
        visibility = GONE
    }

    private fun text(sp: Float, bold: Boolean, color: Int) = TextView(context).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, sp); setTextColor(color); maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        if (bold) setTypeface(typeface, android.graphics.Typeface.BOLD)
    }

    private fun button(res: Int, desc: String, bg: Int, act: () -> Unit) = ImageView(context).apply {
        setImageResource(res); imageTintList = ColorStateList.valueOf(Color.WHITE)
        background = rounded(bg, dp(99).toFloat()); contentDescription = desc; isFocusable = true
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        setOnClickListener { act(); postDelayed({ refresh() }, 350) }
    }

    private fun key(play: Boolean? = null, skip: Int = 0) { CarController.ui?.carKey(play, skip) }

    /** Big when parked, essential when moving; the change is animated. */
    fun setDriving(driving: Boolean, animate: Boolean = true) {
        if (compact == driving) return
        compact = driving
        if (animate && isAttachedToWindow && visibility == VISIBLE) {
            (parent as? ViewGroup)?.let { TransitionManager.beginDelayedTransition(it, AutoTransition().setDuration(450)) }
        }
        val btn = dp(if (driving) 56 else 52)
        val playSize = dp(if (driving) 64 else 60)
        art.visibility = if (driving) GONE else VISIBLE
        artist.visibility = if (driving) GONE else VISIBLE
        art.layoutParams = LayoutParams(dp(96), dp(96)).apply { rightMargin = dp(16) }
        textCol.layoutParams = LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(14) }
        listOf(prev, next).forEach { it.layoutParams = LayoutParams(btn, btn); it.setPadding(dp(14), dp(14), dp(14), dp(14)) }
        play.layoutParams = LayoutParams(playSize, playSize).apply { leftMargin = dp(10); rightMargin = dp(10) }
        play.setPadding(dp(16), dp(16), dp(16), dp(16))
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, if (driving) 17f else 19f)
        setPadding(dp(16), dp(if (driving) 10 else 16), dp(16), dp(if (driving) 10 else 16))
        (layoutParams as? FrameLayout.LayoutParams)?.let { lp ->
            // The cockpit's own width (smaller than the screen when Android Auto shows a side panel).
            val room = (parent as? View)?.width?.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
            lp.width = (room * if (driving) 0.62f else 0.74f).toInt()
            layoutParams = lp
        }
        extrasKey = "" // the buttons shown change with the mode
        refresh()
    }

    /** Called about once a second while the cockpit is on screen. */
    fun refresh() {
        val ui = CarController.ui
        if (ui == null) { visibility = GONE; return }
        ui.soundSource { own, ext ->
            when {
                own != null -> showOwn(own)
                ext != null -> showApp(ext)
                else -> visibility = GONE
            }
        }
    }

    private fun showOwn(n: NowInfo) {
        visibility = VISIBLE
        title.text = n.title; artist.text = n.subtitle
        progress.progress = if (n.durationMs > 0) (n.positionMs * 1000 / n.durationMs).toInt() else 0
        progress.visibility = if (n.durationMs > 0) VISIBLE else INVISIBLE
        play.setImageResource(if (n.playing) R.drawable.ms_pause else R.drawable.ms_play)
        if (artKey != "own") { artKey = "own"; art.setImageResource(R.drawable.ms_music); art.setPadding(dp(26), dp(26), dp(26), dp(26)) }
        renderExtras(null, null)
    }

    private fun showApp(c: MediaController) {
        val m = c.metadata ?: run { visibility = GONE; return }
        val st = c.playbackState
        visibility = VISIBLE
        val t = m.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
        val a = m.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: m.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: ""
        title.text = t; artist.text = a
        val dur = m.getLong(MediaMetadata.METADATA_KEY_DURATION)
        val playing = st?.state == PlaybackState.STATE_PLAYING
        var pos = st?.position ?: 0L
        if (playing && st != null && st.lastPositionUpdateTime > 0) pos += ((SystemClock.elapsedRealtime() - st.lastPositionUpdateTime) * st.playbackSpeed).toLong()
        progress.progress = if (dur > 0) (pos.coerceIn(0, dur) * 1000 / dur).toInt() else 0
        progress.visibility = if (dur > 0) VISIBLE else INVISIBLE
        play.setImageResource(if (playing) R.drawable.ms_pause else R.drawable.ms_play)
        // The picture only when the song changes (fetching it every second is slow on the car's screen).
        val key = "ext:" + c.packageName + t + a
        if (key != artKey) {
            artKey = key
            val bmp = m.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: m.getBitmap(MediaMetadata.METADATA_KEY_ART)
            if (bmp != null) { art.setPadding(0, 0, 0, 0); art.setImageBitmap(bmp) }
            else { art.setImageResource(R.drawable.ms_music); art.setPadding(dp(26), dp(26), dp(26), dp(26)) }
        }
        renderExtras(c, st)
    }

    private fun renderExtras(c: MediaController?, st: PlaybackState?) {
        val all = st?.customActions.orEmpty()
        // Moving: only repeat and shuffle (the ones you'd reach for); parked: the app's own buttons, up to four.
        val acts = if (compact == true) all.filter { a ->
            val s = (a.action + " " + a.name).lowercase()
            listOf("shuffle", "repeat", "casual", "ripeti", "aleatori", "repetir", "répét", "zufall", "wiederhol", "losow", "powtarz").any { it in s }
        }.take(2) else all.take(4)
        val key = (c?.packageName ?: "") + (c?.sessionToken?.hashCode() ?: 0) + acts.joinToString { it.action + it.icon } + compact
        if (key == extrasKey) return
        extrasKey = key
        extras.removeAllViews()
        if (c == null) return
        val pkgCtx = try { context.createPackageContext(c.packageName, 0) } catch (_: Exception) { null }
        val size = dp(if (compact == true) 56 else 48)
        acts.forEach { a ->
            extras.addView(ImageView(context).apply {
                val d = try { pkgCtx?.getDrawable(a.icon) } catch (_: Exception) { null }
                if (d != null) setImageDrawable(d) else setImageResource(R.drawable.ms_music)
                imageTintList = ColorStateList.valueOf(Color.WHITE)
                scaleType = ImageView.ScaleType.CENTER_INSIDE
                setPadding(dp(13), dp(13), dp(13), dp(13)); background = rounded(chip, dp(99).toFloat())
                contentDescription = a.name; isFocusable = true
                setOnClickListener {
                    try { c.transportControls.sendCustomAction(a, null) } catch (_: Exception) {}
                    postDelayed({ extrasKey = ""; refresh() }, 500)
                }
            }, LayoutParams(size, size).apply { leftMargin = dp(8) })
        }
    }
}
