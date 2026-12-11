package app.layby

import android.annotation.SuppressLint
import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.text.TextUtils
import android.util.TypedValue
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView

/**
 * The music strip under the cockpit: the song's name, previous, play/pause and next, nothing else, so the cockpit
 * stays in view. The full player (artwork, progress, the music app's own buttons) is in the driving screen.
 * It follows the same sound as the other players and the steering wheel (Layby's own, or the music app playing).
 */
@SuppressLint("ViewConstructor")
class CockpitPlayer(ctx: Context) : LinearLayout(ctx) {

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
    private fun rounded(c: Int, r: Float, stroke: Int = 0) = GradientDrawable().apply {
        setColor(c); cornerRadius = r; if (stroke != 0) setStroke(dp(1), stroke)
    }

    private val chip = 0x26FFFFFF
    private val accent = 0xFFE94560.toInt()

    private val note = TextView(ctx).apply { text = "♫"; setTextColor(0xB3FFFFFF.toInt()); setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f) }
    private val title = TextView(ctx).apply {
        setTextSize(TypedValue.COMPLEX_UNIT_SP, 15f); setTextColor(Color.WHITE); maxLines = 1; ellipsize = TextUtils.TruncateAt.END
        setTypeface(typeface, android.graphics.Typeface.BOLD)
    }
    private val prev = button(R.drawable.ms_prev, tr("Previous"), chip) { key(skip = -1) }
    private val play = button(R.drawable.ms_play, tr("Play/Pause"), accent) { key() }
    private val next = button(R.drawable.ms_next, tr("Next"), chip) { key(skip = 1) }

    /** Re-sizes the strip when the cockpit changes width; added once per attach and removed on detach. */
    private val parentResize = View.OnLayoutChangeListener { _, l, _, r, _, ol, _, orr, _ -> if (r - l != orr - ol) size() }
    private var listenedTo: View? = null

    override fun onDetachedFromWindow() {
        listenedTo?.removeOnLayoutChangeListener(parentResize); listenedTo = null
        super.onDetachedFromWindow()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        (parent as? View)?.let { p -> p.removeOnLayoutChangeListener(parentResize); p.addOnLayoutChangeListener(parentResize); listenedTo = p }
        size()
    }

    init {
        gravity = Gravity.CENTER_VERTICAL
        background = rounded(0xD9101218.toInt(), dp(99).toFloat(), 0x33FFFFFF)
        elevation = dp(6).toFloat()
        setPadding(dp(16), dp(5), dp(6), dp(5))
        addView(note, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { rightMargin = dp(8) })
        addView(title, LayoutParams(0, LayoutParams.WRAP_CONTENT, 1f).apply { rightMargin = dp(10) })
        val b = dp(40)
        addView(prev, LayoutParams(b, b))
        addView(play, LayoutParams(b, b).apply { leftMargin = dp(6); rightMargin = dp(6) })
        addView(next, LayoutParams(b, b))
        visibility = GONE
    }

    private fun button(res: Int, desc: String, bg: Int, act: () -> Unit) = ImageView(context).apply {
        setImageResource(res); imageTintList = ColorStateList.valueOf(Color.WHITE)
        background = rounded(bg, dp(99).toFloat()); contentDescription = desc; isFocusable = true
        scaleType = ImageView.ScaleType.CENTER_INSIDE
        setPadding(dp(10), dp(10), dp(10), dp(10))
        setOnClickListener { act(); postDelayed({ refresh() }, 350) }
    }

    private fun key(play: Boolean? = null, skip: Int = 0) { CarController.ui?.carKey(play, skip) }

    /** About half the cockpit's width (smaller than the screen when Android Auto shows a side panel). */
    private fun size() {
        val lp = layoutParams as? FrameLayout.LayoutParams ?: return
        val room = (parent as? View)?.width?.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
        val w = (room * 0.5f).toInt().coerceIn(dp(320), dp(560)).coerceAtMost(room - dp(24))
        if (lp.width != w) { lp.width = w; layoutParams = lp }
    }

    /** The strip is the same parked and moving. */
    @Suppress("UNUSED_PARAMETER")
    fun setDriving(driving: Boolean, animate: Boolean = true) { size() }

    /** Called about once a second while the cockpit is on screen. */
    fun refresh() {
        val ui = CarController.ui
        if (ui == null) { visibility = GONE; return }
        ui.soundSource { own, ext ->
            when {
                own != null -> show(own.title, own.subtitle, own.playing)
                ext != null -> showApp(ext)
                else -> visibility = GONE
            }
        }
    }

    private fun showApp(c: MediaController) {
        val m = c.metadata ?: run { visibility = GONE; return }
        val t = m.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
        val a = m.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: m.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST) ?: ""
        show(t, a, c.playbackState?.state == PlaybackState.STATE_PLAYING)
    }

    private fun show(t: String, artist: String, playing: Boolean) {
        visibility = VISIBLE
        val line = if (artist.isNotBlank()) "$t · $artist" else t
        if (title.text.toString() != line) title.text = line
        play.setImageResource(if (playing) R.drawable.ms_pause else R.drawable.ms_play)
    }
}
