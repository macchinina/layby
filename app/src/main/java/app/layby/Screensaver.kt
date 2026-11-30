package app.layby

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.TextureView
import android.widget.FrameLayout
import android.widget.TextClock
import android.widget.TextView
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import java.util.Calendar

/**
 * Apple TV–style screensaver: slow aerial videos that cross-fade into each other, with daytime scenes
 * during the day, golden-hour scenes around sunrise and sunset, and night scenes after dark (by the
 * phone's clock). Nothing to set up. Videos are free-licence clips from Mixkit, streamed.
 */
@SuppressLint("ViewConstructor")
class ScreensaverView(ctx: Context, private val onExit: () -> Unit) : FrameLayout(ctx) {

    private class Slot(val view: TextureView, val player: ExoPlayer)

    private val slots = List(2) {
        val tv = TextureView(ctx)
        val p = ExoPlayer.Builder(ctx).build().apply { volume = 0f; setVideoTextureView(tv); repeatMode = Player.REPEAT_MODE_OFF }
        Slot(tv, p)
    }
    private var front = 0
    private var queue = ArrayList<String>()
    private var running = false
    private val clock = TextClock(ctx)
    private val caption = TextView(ctx)

    private val next = Runnable { advance() }

    /** null = by the clock; otherwise forced by the user from the controls. */
    private var forced: Phase? = null
    private val controls = android.widget.LinearLayout(ctx)
    private val modeBtn = TextView(ctx)
    private val hideControls = Runnable { controls.animate().alpha(0f).setDuration(300).withEndAction { controls.visibility = GONE }.start() }

    init {
        setBackgroundColor(Color.BLACK)
        slots.forEach { s -> addView(s.view, LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT)); s.view.alpha = 0f }
        addView(caption.apply { setTextColor(0xCCFFFFFF.toInt()); textSize = 14f; setShadowLayer(8f, 0f, 0f, Color.BLACK) },
            LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.START).apply { setMargins(dp(28), 0, 0, dp(22)) })
        addView(clock.apply {
            format24Hour = "HH:mm"; format12Hour = "h:mm"; textSize = 34f; setTextColor(0xEEFFFFFF.toInt())
            setShadowLayer(10f, 0f, 0f, Color.BLACK)
        }, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.END).apply { setMargins(0, 0, dp(28), dp(16)) })
        buildControls()
        // Tap: show the controls (next video, day/night, exit). They hide again after a few seconds.
        setOnClickListener { if (controls.visibility == VISIBLE) hideControls.run() else showControls() }
        slots.forEachIndexed { i, s ->
            s.player.addListener(object : Player.Listener {
                override fun onPlayerError(error: PlaybackException) = retry(i)
                override fun onPlaybackStateChanged(state: Int) {
                    if (state == Player.STATE_READY && i != front && s.view.alpha == 0f) crossfadeTo(i)
                    if (state == Player.STATE_ENDED && i == front) advance()
                }
                override fun onVideoSizeChanged(size: VideoSize) = fill(s.view, size)
            })
        }
    }

    private fun buildControls() {
        fun btn(t: String, onClick: () -> Unit) = TextView(context).apply {
            text = t; textSize = 16f; setTextColor(Color.WHITE); gravity = Gravity.CENTER
            background = android.graphics.drawable.GradientDrawable().apply { setColor(0x66000000); cornerRadius = dp(999).toFloat(); setStroke(dp(1), 0x55FFFFFF) }
            setPadding(dp(18), dp(12), dp(18), dp(12))
            setOnClickListener { onClick(); showControls() }
        }
        controls.apply {
            gravity = Gravity.CENTER_VERTICAL
            visibility = GONE
            addView(modeBtn.also { m ->
                m.textSize = 16f; m.setTextColor(Color.WHITE); m.gravity = Gravity.CENTER
                m.background = android.graphics.drawable.GradientDrawable().apply { setColor(0x66000000); cornerRadius = dp(999).toFloat(); setStroke(dp(1), 0x55FFFFFF) }
                m.setPadding(dp(18), dp(12), dp(18), dp(12))
                m.setOnClickListener { cycleMode(); showControls() }
            })
            addView(btn("Next  ›") { advance() }, android.widget.LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(10) })
            addView(btn("✕") { onExit() }, android.widget.LinearLayout.LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { leftMargin = dp(10) })
        }
        addView(controls, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT, Gravity.BOTTOM or Gravity.END).apply { setMargins(0, 0, dp(24), dp(80)) })
        updateModeLabel()
    }

    private fun showControls() {
        removeCallbacks(hideControls)
        controls.animate().cancel()
        controls.alpha = 1f; controls.visibility = VISIBLE
        postDelayed(hideControls, 5000)
    }

    /** Auto → Day → Sunset → Night → Auto. Changing it moves to a fitting video straight away. */
    private fun cycleMode() {
        forced = when (forced) { null -> Phase.DAY; Phase.DAY -> Phase.GOLDEN; Phase.GOLDEN -> Phase.NIGHT; Phase.NIGHT -> null }
        updateModeLabel()
        recent.clear()
        advance()
    }

    private fun updateModeLabel() {
        modeBtn.text = when (forced) { null -> "◐  Auto (${label(phase())})"; Phase.DAY -> "☀  Day"; Phase.GOLDEN -> "🌅  Sunset"; Phase.NIGHT -> "🌙  Night" }
    }

    private fun label(p: Phase) = when (p) { Phase.DAY -> "day"; Phase.GOLDEN -> "sunset"; Phase.NIGHT -> "night" }

    fun start() {
        if (running) return
        running = true
        queue.clear()
        front = 1 // so the first clip fades in
        load(0, nextClip())
    }

    fun stop() {
        running = false
        removeCallbacks(next)
        gen++ // pending retries from before are dropped
        controls.visibility = GONE
        slots.forEach { it.player.stop(); it.view.alpha = 0f }
    }

    override fun onDetachedFromWindow() {
        stop()
        slots.forEach { it.player.release() }
        super.onDetachedFromWindow()
    }

    // ---------- playback ----------

    /** Each clip is tried in 1080p, then 720p, then 360p. */
    private val tries = HashMap<Int, ArrayList<String>>()
    private val names = HashMap<Int, String>()

    private fun load(slot: Int, clip: Clip) {
        tries[slot] = ArrayList(clip.urls)
        names[slot] = clip.title
        playNextTry(slot)
    }

    /** Clips in a row that wouldn't play (no internet, or a file of yours that was moved): pause before trying more. */
    private var failedClips = 0
    private var gen = 0

    private fun playNextTry(slot: Int) {
        if (!running) return
        val url = tries[slot]?.removeFirstOrNull() ?: run {
            failedClips++
            val g = gen
            if (failedClips >= 4) { failedClips = 0; postDelayed({ if (running && g == gen) load(slot, nextClip()) }, 20_000) }
            else load(slot, nextClip())
            return
        }
        slots[slot].player.apply { setMediaItem(MediaItem.fromUri(url)); prepare(); playWhenReady = true }
    }

    private fun retry(slot: Int) { val g = gen; if (running) post { if (g == gen) playNextTry(slot) } }

    private fun crossfadeTo(i: Int) {
        failedClips = 0
        val old = front
        front = i
        caption.text = names[i].orEmpty()
        slots[i].view.animate().alpha(1f).setDuration(1800).start()
        slots[old].view.animate().alpha(0f).setDuration(1800).withEndAction { slots[old].player.stop() }.start()
        removeCallbacks(next)
        postDelayed(next, 40_000) // clips are short; move on after ~40 s at most
    }

    private fun advance() {
        if (!running) return
        removeCallbacks(next)
        load(1 - front, nextClip())
    }

    /** Fill the screen like a TV screensaver: crop rather than show black bars. */
    private fun fill(v: TextureView, size: VideoSize) {
        if (size.width == 0 || size.height == 0 || width == 0 || height == 0) return
        val vr = size.width.toFloat() / size.height; val sr = width.toFloat() / height
        val m = android.graphics.Matrix()
        if (vr > sr) m.setScale(vr / sr, 1f, width / 2f, height / 2f) else m.setScale(1f, sr / vr, width / 2f, height / 2f)
        v.setTransform(m)
    }

    // ---------- choosing clips ----------

    private val recent = ArrayDeque<String>()
    private var queueSize = 0

    private fun nextClip(): Clip {
        val pool = SaverLibrary.pool(context, forced ?: phase())
        val fresh = pool.filter { it.id !in recent }.ifEmpty { pool }
        val c = fresh.random()
        queueSize = pool.size
        recent.addLast(c.id); while (recent.isNotEmpty() && recent.size > minOf(6, pool.size - 1)) recent.removeFirst()
        return c
    }

    enum class Phase { DAY, GOLDEN, NIGHT }

    /**
     * Rough sunrise and sunset from the date and the phone's time zone (no location needed): day length
     * from the sun's angle for a mid latitude, solar noon from the clock (plus summer time).
     * Golden hour = the hour around each.
     */
    private fun phase(): Phase {
        val cal = Calendar.getInstance()
        val tz = cal.timeZone
        val h = cal.get(Calendar.HOUR_OF_DAY) + cal.get(Calendar.MINUTE) / 60.0
        val south = listOf("Australia/", "Pacific/Auckland", "America/Argentina", "America/Sao_Paulo", "America/Santiago",
            "Africa/Johannesburg", "America/Montevideo", "America/Lima").any { tz.id.startsWith(it) }
        val lat = Math.toRadians(if (south) -35.0 else 45.0)
        val n = cal.get(Calendar.DAY_OF_YEAR)
        val decl = Math.toRadians(23.44 * Math.sin(2 * Math.PI * (284 + n) / 365.0))
        val cosH = (-Math.tan(lat) * Math.tan(decl)).coerceIn(-1.0, 1.0)
        val dayLen = 2 * Math.toDegrees(Math.acos(cosH)) / 15.0
        val noon = 12.3 + (if (tz.inDaylightTime(cal.time)) 1.0 else 0.0)
        val rise = noon - dayLen / 2; val set = noon + dayLen / 2
        return when {
            h < rise - 0.6 || h > set + 0.7 -> Phase.NIGHT
            h < rise + 0.8 || h > set - 1.0 -> Phase.GOLDEN
            else -> Phase.DAY
        }
    }

    /** One screensaver video: tried in order (e.g. 1080p, 720p, 360p, or a single file of yours). */
    class Clip(val id: String, val title: String, val urls: List<String>)

    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()

    companion object {
        private fun v(n: Int, t: String) = Clip("$n", t, listOf(1080, 720, 360).map { "https://assets.mixkit.co/videos/$n/$n-$it.mp4" })
        private fun a(path: String, t: String) = Clip(path, t, listOf(1080, 720, 360).map { "https://assets.mixkit.co/active_storage/video_items/$path-$it.mp4" })

        val DAY = listOf(
            v(41537, "Winding road over wooded hills"), v(4266, "Rocks by the sea"), v(41389, "A road through nature"),
            v(5012, "Rocky cape"), v(3371, "Snowy hills and clouds"), v(36615, "Coastline from above"),
            v(5363, "Boats along the coast"), v(5008, "Turquoise bay"), v(51501, "Mangroves and mountains"),
            v(1954, "Waves in a small bay"), v(41401, "A green canyon"), v(15919, "River valley and snowy peaks"),
            v(2789, "Rocks in the countryside"), v(2788, "Forest with cabins"), v(49334, "Jungle river"),
            v(51502, "Waves on a rocky shore"), v(2408, "Clouds and blue sky"),
            a("100415/1724198576/100415-video", "Green mountains under clouds"),
            a("100416/1724198612/100416-video", "Valley with mountains"),
            a("100409/1724196594/100409-video", "Mountains in the mist"),
            a("100408/1724196459/100408-video", "Green hills"),
        )
        val GOLDEN = listOf(
            v(2168, "Orange sunset on the beach"), v(5002, "Lake at red sunset"), v(4999, "Sunset over a bay"),
            v(4998, "Large lake at sunset"), v(27028, "Mountain valley at sunrise"), v(41375, "High above a city at dusk"),
        )
        val NIGHT = listOf(
            v(49878, "Big city at night"), v(42048, "Night traffic from above"), v(42343, "City lights from the air"),
            v(42342, "A city at night"), v(40654, "Skyscrapers at night"), v(50998, "Roundabout at night"),
            v(16125, "Night timelapse over a city"), v(1610, "Stars in space"), v(41161, "A main avenue at night"),
        )
    }
}

/** The screensaver full screen on the phone. Tap to close. */
class ScreensaverActivity : androidx.appcompat.app.AppCompatActivity() {
    private lateinit var view: ScreensaverView
    override fun onCreate(savedInstanceState: android.os.Bundle?) {
        super.onCreate(savedInstanceState)
        supportActionBar?.hide()
        window.addFlags(android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        androidx.core.view.WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = androidx.core.view.WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(androidx.core.view.WindowInsetsCompat.Type.systemBars())
        }
        view = ScreensaverView(this) { finish() }
        setContentView(view)
    }
    override fun onResume() { super.onResume(); view.start() }
    override fun onPause() { super.onPause(); view.stop() }
}
