package app.layby

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.Drawable
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.PlaybackState
import android.os.SystemClock
import android.widget.ProgressBar
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import app.layby.core.Split
import java.text.DateFormat
import java.util.Date
import java.util.Locale

/** What the side panel's player shows. [ctrl] is the music app's own session, when the sound is a music app's. */
class DockNow(val title: String, val sub: String, val playing: Boolean, val ctrl: MediaController? = null)

/**
 * 5.0 MultiView: Layby's own panel beside the main area of the car screen. It shows one thing at a time (what is
 * playing, the clock with the break timer, the charge), chosen by tapping its title. Written for Layby (MIT).
 */
class SideDock(
    ctx: Context,
    /** What is playing — or nothing (empty title). */
    private val now: ((DockNow) -> Unit) -> Unit,
    private val playPause: () -> Unit,
    private val skip: (Boolean) -> Unit,
    private val onRatio: () -> Unit,
    private val onClose: () -> Unit,
) : LinearLayout(ctx) {
    private val title = TextView(ctx)
    private val ratio = TextView(ctx)
    private val body = FrameLayout(ctx)
    private var panel = "now"
    private var running = false
    private val tick = object : Runnable { override fun run() { update(); if (running) postDelayed(this, 1000) } }

    private val big = text(40f, bold = true)
    private val line1 = text(18f, bold = true)
    private val line2 = text(15f, color = 0xFFB8B8C8.toInt())
    private val line3 = text(15f, color = 0xFFFFC46B.toInt())
    private val controls = LinearLayout(ctx).apply { gravity = Gravity.CENTER }
    // 5.1 player: the album cover, the app that plays (its own icon and name, from the phone), progress, and the
    // app's own extra buttons (like, shuffle, repeat… when the app offers them to other apps).
    private val art = ImageView(ctx).apply { scaleType = ImageView.ScaleType.CENTER_CROP; clipToOutline = true
        outlineProvider = object : android.view.ViewOutlineProvider() {
            override fun getOutline(v: View, o: android.graphics.Outline) { o.setRoundRect(0, 0, v.width, v.height, dp(14).toFloat()) } } }
    private val appIcon = ImageView(ctx)
    private val appName = text(13f, color = 0xFFB8B8C8.toInt()).apply { maxLines = 1; gravity = Gravity.START or Gravity.CENTER_VERTICAL }
    private val appRow = LinearLayout(ctx).apply { gravity = Gravity.CENTER; visibility = GONE }
    private val bar = ProgressBar(ctx, null, android.R.attr.progressBarStyleHorizontal).apply {
        max = 1000; progressTintList = android.content.res.ColorStateList.valueOf(0xFF8FB8FF.toInt())
        progressBackgroundTintList = android.content.res.ColorStateList.valueOf(0x33FFFFFF) }
    private val times = LinearLayout(ctx)
    private val tPos = text(12f, color = 0xFFB8B8C8.toInt()).apply { gravity = Gravity.START }
    private val tDur = text(12f, color = 0xFFB8B8C8.toInt()).apply { gravity = Gravity.END }
    private val progress = LinearLayout(ctx).apply { orientation = VERTICAL; visibility = GONE }
    private val extras = LinearLayout(ctx).apply { gravity = Gravity.CENTER; visibility = GONE }
    private var artKey: Any? = null
    private var extrasKey = ""
    private val bg = GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, intArrayOf(0xFF0E1220.toInt(), 0xFF0E1220.toInt()))
    private val playBtn = button(R.drawable.ms_play) { playPause(); postDelayed({ update() }, 400) }

    init {
        orientation = VERTICAL
        background = bg
        isClickable = true
        val head = LinearLayout(ctx).apply { gravity = Gravity.CENTER_VERTICAL; setPadding(dp(14), dp(10), dp(8), dp(4)) }
        title.apply {
            textSize = 15f; setTextColor(0xFF8FB8FF.toInt()); setTypeface(typeface, Typeface.BOLD); maxLines = 1
            ellipsize = TextUtils.TruncateAt.END
            setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, R.drawable.ic_chevron, 0); compoundDrawablePadding = dp(4)
            setOnClickListener { onTitle?.invoke() }
            contentDescription = tr("Change what the side panel shows")
        }
        head.addView(title, LayoutParams(0, WRAP, 1f))
        ratio.apply {
            textSize = 13f; setTextColor(Color.WHITE); setPadding(dp(10), dp(6), dp(10), dp(6))
            background = GradientDrawable().apply { setColor(0xFF1C1C26.toInt()); cornerRadius = dp(14).toFloat() }
            setOnClickListener { onRatio() }
            contentDescription = tr("Change the size of the side panel")
        }
        head.addView(ratio, LayoutParams(WRAP, WRAP).apply { marginEnd = dp(6) })
        head.addView(button(R.drawable.ic_close) { onClose() }.apply { contentDescription = tr("Close the side panel") }, LayoutParams(dp(40), dp(40)))
        addView(head, LayoutParams(MATCH, WRAP))

        val col = LinearLayout(ctx).apply { orientation = VERTICAL; gravity = Gravity.CENTER; setPadding(dp(16), dp(8), dp(16), dp(16)) }
        col.addView(art, LayoutParams(dp(140), dp(140)).apply { bottomMargin = dp(10) })
        appRow.addView(appIcon, LayoutParams(dp(18), dp(18)).apply { marginEnd = dp(6) })
        appRow.addView(appName, LayoutParams(WRAP, WRAP))
        col.addView(appRow, LayoutParams(MATCH, WRAP))
        col.addView(big); col.addView(line1, LayoutParams(MATCH, WRAP).apply { topMargin = dp(6) })
        col.addView(line2, LayoutParams(MATCH, WRAP).apply { topMargin = dp(4) })
        col.addView(line3, LayoutParams(MATCH, WRAP).apply { topMargin = dp(8) })
        times.addView(tPos, LayoutParams(0, WRAP, 1f)); times.addView(tDur, LayoutParams(0, WRAP, 1f))
        progress.addView(bar, LayoutParams(MATCH, dp(6)))
        progress.addView(times, LayoutParams(MATCH, WRAP).apply { topMargin = dp(2) })
        col.addView(progress, LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) })
        controls.addView(button(R.drawable.ms_prev) { skip(false) }, LayoutParams(dp(56), dp(56)))
        controls.addView(playBtn, LayoutParams(dp(64), dp(64)).apply { marginStart = dp(12); marginEnd = dp(12) })
        controls.addView(button(R.drawable.ms_next) { skip(true) }, LayoutParams(dp(56), dp(56)))
        col.addView(controls, LayoutParams(MATCH, WRAP).apply { topMargin = dp(14) })
        col.addView(extras, LayoutParams(MATCH, WRAP).apply { topMargin = dp(10) })
        // 6.1: scrolls when the panel is short (under the main area on a tall screen); fills it otherwise, as before.
        body.addView(android.widget.ScrollView(ctx).apply { isFillViewport = true; isVerticalScrollBarEnabled = false
            addView(col, FrameLayout.LayoutParams(MATCH, WRAP)) }, FrameLayout.LayoutParams(MATCH, MATCH))
        addView(body, LayoutParams(MATCH, 0, 1f))
    }

    /** Tapping the title: set by CarUi, which knows which panels this car offers. */
    var onTitle: (() -> Unit)? = null

    fun setPanel(p: String) { panel = p; update() }
    fun setRatio(r: Int) { ratio.text = "$r/${100 - r}" }

    /** Under the main area (tall screens): a smaller cover so what plays and the buttons fit the lower band. */
    fun setStacked(on: Boolean) {
        val size = dp(if (on) 88 else 140)
        (art.layoutParams as? LayoutParams)?.let { if (it.width != size) { it.width = size; it.height = size; art.layoutParams = it } }
        big.textSize = if (on) 32f else 40f
    }

    fun start() { if (running) return; running = true; removeCallbacks(tick); post(tick) }
    fun stop() { running = false; removeCallbacks(tick) }

    private fun update() {
        title.text = when (panel) { "clock" -> tr("Clock and break"); "charge" -> tr("Charging"); else -> tr("Now playing") }
        controls.visibility = if (panel == "now") VISIBLE else GONE
        if (panel != "now") { art.visibility = GONE; appRow.visibility = GONE; progress.visibility = GONE; extras.visibility = GONE; tint(null) }
        when (panel) {
            "clock" -> {
                big.text = DateFormat.getTimeInstance(DateFormat.SHORT).format(Date())
                line1.text = DateFormat.getDateInstance(DateFormat.FULL).format(Date())
                val left = if (Pause.running(context)) app.layby.core.BreakTimer.clock(Pause.remainingMs(context)) else null
                line2.text = left?.let { tr("Break: %1\$s left", it) } ?: tr("No break timer running")
                val sleep = app.layby.core.SleepTimer.minutesLeft()
                line3.text = if (sleep > 0) tr("Sleep timer: %1\$s min", sleep.toString()) else ""
            }
            "charge" -> {
                val k = Pause.card(context)
                big.text = k.percent?.let { "${it.toInt()}%" } ?: "—"
                line1.text = k.minutesToTarget?.let { m -> if (m == 0) tr("Target reached") else tr("%1\$s%% in about %2\$s min", Pause.target(context).toString(), m.toString()) }
                    ?: if (k.percent == null) tr("Waiting for the car's battery reading") else ""
                line2.text = k.rangeKm?.let { km -> tr("Range: %1\$s", if (Prefs.miles(context)) "%d mi".format((km * 0.621371f).toInt()) else "%d km".format(km.toInt())) }.orEmpty()
                line3.text = k.kwh?.let { tr("About %1\$s kWh added (estimate)", "%.1f".format(Locale.getDefault(), it)) }.orEmpty()
            }
            else -> now { n ->
                big.text = ""
                line1.text = n.title.ifBlank { tr("Nothing playing") }
                line2.text = n.sub
                line3.text = ""
                playBtn.setImageResource(if (n.playing) R.drawable.ms_pause else R.drawable.ms_play)
                playBtn.contentDescription = if (n.playing) tr("Pause") else tr("Play media")
                showPlayer(n.ctrl?.takeIf { n.title.isNotBlank() })
            }
        }
        big.visibility = if (big.text.isNullOrEmpty()) GONE else VISIBLE
    }

    private fun showPlayer(c: MediaController?) {
        val md = try { c?.metadata } catch (_: Exception) { null }
        // Cover: the bitmap the app shares; the colours of the panel follow it.
        val bmp: Bitmap? = md?.let { it.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: it.getBitmap(MediaMetadata.METADATA_KEY_ART)
            ?: it.getBitmap(MediaMetadata.METADATA_KEY_DISPLAY_ICON) }
        if (bmp !== artKey) {
            artKey = bmp
            art.setImageBitmap(bmp)
            tint(bmp?.let { average(it) })
        }
        art.visibility = if (bmp != null && height > dp(380)) VISIBLE else GONE
        // The app that plays, by its own icon and name on this phone.
        val pkg = c?.packageName
        if (pkg != null) {
            val pm = context.packageManager
            val label = try { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() } catch (_: Exception) { null }
            if (label != null) {
                if (appName.text != label) {
                    appName.text = label
                    appIcon.setImageDrawable(try { pm.getApplicationIcon(pkg) } catch (_: Exception) { null })
                }
                appRow.visibility = VISIBLE
            } else appRow.visibility = GONE
        } else appRow.visibility = GONE
        // Progress, when the app says how long the track is.
        val dur = md?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
        val st: PlaybackState? = try { c?.playbackState } catch (_: Exception) { null }
        if (dur > 0 && st != null && st.position >= 0) {
            var pos = st.position
            if (st.state == PlaybackState.STATE_PLAYING && st.lastPositionUpdateTime > 0)
                pos += ((SystemClock.elapsedRealtime() - st.lastPositionUpdateTime) * st.playbackSpeed).toLong()
            pos = pos.coerceIn(0L, dur)
            bar.progress = (pos * 1000 / dur).toInt()
            tPos.text = clock(pos); tDur.text = clock(dur)
            progress.visibility = VISIBLE
        } else progress.visibility = GONE
        // The app's own extra buttons, up to three.
        val acts = st?.customActions.orEmpty().take(3)
        val key = pkg + acts.joinToString { it.action + it.icon }
        if (key != extrasKey) {
            extrasKey = key
            extras.removeAllViews()
            val res = try { pkg?.let { context.packageManager.getResourcesForApplication(it) } } catch (_: Exception) { null }
            for (a in acts) {
                val d: Drawable? = try { res?.getDrawable(a.icon, null) } catch (_: Exception) { null }
                val b = ImageView(context).apply {
                    setImageDrawable(d); scaleType = ImageView.ScaleType.CENTER_INSIDE; setPadding(dp(10), dp(10), dp(10), dp(10))
                    imageTintList = android.content.res.ColorStateList.valueOf(Color.WHITE)
                    background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0x33FFFFFF) }
                    contentDescription = a.name
                    setOnClickListener { try { c?.transportControls?.sendCustomAction(a, null) } catch (_: Exception) {}; postDelayed({ extrasKey = ""; update() }, 500) }
                }
                if (d != null) extras.addView(b, LayoutParams(dp(44), dp(44)).apply { marginStart = dp(6); marginEnd = dp(6) })
            }
        }
        extras.visibility = if (extras.childCount > 0) VISIBLE else GONE
    }

    /** The panel's background: from the cover's colour, darkened, to the usual navy. */
    private fun tint(color: Int?) {
        val top = color?.let { blend(it, 0xFF0E1220.toInt(), 0.55f) } ?: 0xFF0E1220.toInt()
        bg.colors = intArrayOf(top, 0xFF0E1220.toInt())
    }
    private fun average(b: Bitmap): Int? = try { Bitmap.createScaledBitmap(b, 1, 1, true).getPixel(0, 0) } catch (_: Exception) { null }
    private fun blend(a: Int, b: Int, t: Float): Int {
        fun ch(sh: Int) = (((a shr sh) and 0xFF) * (1 - t) + ((b shr sh) and 0xFF) * t).toInt()
        return (0xFF shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
    private fun clock(ms: Long): String { val s = ms / 1000; return if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60) }

    override fun onSizeChanged(w: Int, h: Int, ow: Int, oh: Int) {
        super.onSizeChanged(w, h, ow, oh)
        // The cover is as big as the panel allows: at most a third of its height, within its width.
        val side = minOf(w - dp(48), h / 3, dp(220)).coerceAtLeast(dp(80))
        val lp = art.layoutParams as LayoutParams
        if (lp.width != side) post { art.layoutParams = lp.apply { width = side; height = side } }
    }

    private fun text(size: Float, bold: Boolean = false, color: Int = Color.WHITE) = TextView(context).apply {
        textSize = size; setTextColor(color); gravity = Gravity.CENTER; maxLines = 3; ellipsize = TextUtils.TruncateAt.END
        if (bold) setTypeface(typeface, Typeface.BOLD)
    }

    private fun button(res: Int, onClick: () -> Unit) = ImageView(context).apply {
        setImageResource(res); scaleType = ImageView.ScaleType.CENTER_INSIDE; setPadding(dp(12), dp(12), dp(12), dp(12))
        background = GradientDrawable().apply { shape = GradientDrawable.OVAL; setColor(0xFF1C1C26.toInt()) }
        setOnClickListener { onClick() }
    }

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    private companion object { const val MATCH = LayoutParams.MATCH_PARENT; const val WRAP = LayoutParams.WRAP_CONTENT }
}

/** For [SideDock.setPanel] checks: the panel list as the car offers it. */
internal fun splitPanels(c: Context) = Split.panels(Pause.kind(c).charging)
