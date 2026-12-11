package app.layby

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.media.MediaMetadata
import android.os.Handler
import android.os.Looper
import android.service.notification.StatusBarNotification
import android.app.Notification
import androidx.car.app.AppManager
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.Template
import androidx.car.app.navigation.NavigationManager
import androidx.car.app.navigation.NavigationManagerCallback
import androidx.car.app.navigation.model.NavigationTemplate
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Turn-by-turn from the navigation app running on the phone (Google Maps, Waze…), read from its ongoing
 * navigation notification (needs the same "notification access" as Spotify lyrics).
 */
object NavInfo {
    private val APPS = setOf("com.google.android.apps.maps", "com.waze", "com.here.app.maps", "com.sygic.aura")

    class Step(val pkg: String, val title: String, val text: String, val icon: Bitmap?)

    @Volatile var current: Step? = null; private set

    fun posted(c: Context, sbn: StatusBarNotification) {
        if (sbn.packageName !in APPS) return
        val n = sbn.notification ?: return
        val nav = n.category == Notification.CATEGORY_NAVIGATION || (sbn.isOngoing && sbn.packageName == "com.google.android.apps.maps")
        if (!nav) return
        val e = n.extras
        val title = e.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = (e.getCharSequence(Notification.EXTRA_TEXT) ?: e.getCharSequence(Notification.EXTRA_BIG_TEXT))?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return
        val icon = try { n.getLargeIcon()?.loadDrawable(c)?.let { toBitmap(it) } } catch (_: Exception) { null }
        current = Step(sbn.packageName, title, text, icon)
    }

    fun removed(sbn: StatusBarNotification) {
        if (current?.pkg == sbn.packageName && (sbn.isOngoing || sbn.notification?.category == Notification.CATEGORY_NAVIGATION)) current = null
    }

    private fun toBitmap(d: Drawable): Bitmap {
        if (d is BitmapDrawable && d.bitmap != null) return d.bitmap
        val w = d.intrinsicWidth.coerceAtLeast(1); val h = d.intrinsicHeight.coerceAtLeast(1)
        val b = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val cv = Canvas(b); d.setBounds(0, 0, w, h); d.draw(cv); return b
    }
}

/** The screen behind the steering wheel (instrument cluster), on cars whose Android Auto offers it. */
class ClusterSession : Session() {
    override fun onCreateScreen(intent: Intent): Screen = ClusterScreen(carContext)
}

class ClusterScreen(carContext: CarContext) : Screen(carContext), SurfaceCallback {
    private var container: SurfaceContainer? = null
    private var area: Rect? = null
    private val h = Handler(Looper.getMainLooper())
    private val tick = object : Runnable { override fun run() { draw(); h.postDelayed(this, 1000) } }
    private var claimed = false

    init {
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(this)
        Cluster.active = true
        // Optional (setting): tell Android Auto that Layby is "navigating", which is what most cars wait for
        // before giving an app the cluster. It stops another app's navigation (Google Maps) on the car.
        if (Prefs.sp(carContext).getBoolean("cluster_claim", false)) try {
            val nm = carContext.getCarService(NavigationManager::class.java)
            nm.setNavigationManagerCallback(object : NavigationManagerCallback { override fun onStopNavigation() { claimed = false } })
            nm.navigationStarted(); claimed = true
        } catch (_: Exception) {}
        lifecycle.addObserver(object : androidx.lifecycle.DefaultLifecycleObserver {
            override fun onDestroy(owner: androidx.lifecycle.LifecycleOwner) {
                h.removeCallbacks(tick); Cluster.active = false
                if (claimed) try { carContext.getCarService(NavigationManager::class.java).navigationEnded() } catch (_: Exception) {}
            }
        })
    }

    override fun onGetTemplate(): Template = NavigationTemplate.Builder()
        .setActionStrip(ActionStrip.Builder().addAction(Action.Builder().setTitle(appName.ifBlank { "Layby" }).setOnClickListener {}.build()).build())
        .build()

    override fun onSurfaceAvailable(c: SurfaceContainer) { container = c; h.removeCallbacks(tick); h.post(tick) }
    override fun onSurfaceDestroyed(c: SurfaceContainer) { container = null; h.removeCallbacks(tick) }
    override fun onVisibleAreaChanged(r: Rect) { area = r; draw() }
    override fun onStableAreaChanged(r: Rect) { if (area == null) area = r }

    private val text = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    private val dim = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFB0B4C0.toInt() }
    private val fill = Paint(Paint.ANTI_ALIAS_FLAG)
    private val img = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    private val clock = SimpleDateFormat("HH:mm", Locale.getDefault())
    /** The app's own name and icon, shown at the top so it's clear whose screen this is. */
    private val appName: String = try { carContext.applicationInfo.loadLabel(carContext.packageManager).toString() } catch (_: Exception) { "" }
    private val appIcon: Bitmap? = try {
        carContext.packageManager.getApplicationIcon(carContext.packageName).let { d ->
            val b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888); val cv = Canvas(b); d.setBounds(0, 0, 96, 96); d.draw(cv); b }
    } catch (_: Exception) { null }
    private var artKey: Any? = null
    private var artColor = 0xFF1E2230.toInt()

    private fun draw() {
        val s = container?.surface ?: return
        if (!s.isValid) return
        val cv = try { s.lockCanvas(null) } catch (_: Exception) { return }
        try { paint(cv, cv.width, cv.height) } finally { try { s.unlockCanvasAndPost(cv) } catch (_: Exception) {} }
    }

    /**
     * Like a music app's card on the cluster: the app's name and the time on top, the next turn when a navigation
     * app shows one, and what plays (cover, title, artist, progress) on a background taken from the cover.
     */
    private fun paint(cv: Canvas, w: Int, hgt: Int) {
        val r = area?.takeIf { it.width() > 0 && it.height() > 0 } ?: Rect(0, 0, w, hgt)
        val mc = NowPlaying.musicController(carContext)
        val md = mc?.metadata
        val art = md?.let { it.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: it.getBitmap(MediaMetadata.METADATA_KEY_ART) }
        if (art !== artKey) { artKey = art; artColor = art?.let { tone(it) } ?: 0xFF1E2230.toInt() }
        // Background: the cover's colour fading to black.
        cv.drawColor(Color.BLACK)
        fill.shader = android.graphics.LinearGradient(r.left.toFloat(), r.top.toFloat(), r.left.toFloat(), r.bottom.toFloat(),
            artColor, Color.BLACK, android.graphics.Shader.TileMode.CLAMP)
        cv.drawRect(r, fill); fill.shader = null

        val u = r.height() / 10f
        val pad = u * 0.6f
        // Header: app icon and name, clock on the right.
        val hy = r.top + pad
        val ib = u * 1.1f
        appIcon?.let { cv.drawBitmap(it, null, RectF(r.left + pad, hy, r.left + pad + ib, hy + ib), img) }
        text.textSize = u * 0.8f; text.typeface = Typeface.DEFAULT_BOLD
        cv.drawText(appName, r.left + pad + (if (appIcon != null) ib + u * 0.35f else 0f), hy + ib * 0.75f, text)
        val t = clock.format(Date())
        cv.drawText(t, r.right - pad - text.measureText(t), hy + ib * 0.75f, text)
        var y = hy + ib + pad

        // Next turn, when a navigation app is guiding.
        NavInfo.current?.let { nav ->
            val box = u * 2.2f
            nav.icon?.let { cv.drawBitmap(it, null, RectF(r.left + pad, y, r.left + pad + box, y + box), img) }
            val x = r.left + pad + (if (nav.icon != null) box + pad else 0f)
            text.textSize = u * 1.1f
            cv.drawText(fit(nav.title, text, r.right - x - pad), x, y + u * 1.05f, text)
            dim.textSize = u * 0.75f
            cv.drawText(fit(nav.text, dim, r.right - x - pad), x, y + u * 2f, dim)
            y += box + pad
        }

        if (md == null) {
            dim.textSize = u * 0.8f
            val msg = "♪"
            cv.drawText(msg, r.exactCenterX() - dim.measureText(msg) / 2, (y + r.bottom) / 2, dim)
            return
        }
        // Now playing: cover, title, artist, progress.
        val title = md.getString(MediaMetadata.METADATA_KEY_TITLE).orEmpty()
        val artist = (md.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: md.getString(MediaMetadata.METADATA_KEY_ALBUM_ARTIST)).orEmpty()
        val box = (r.bottom - pad - y).coerceAtMost(u * 4.2f)
        if (box < u) return
        val top = r.bottom - pad - box
        var x = r.left + pad
        art?.let {
            val rr = RectF(x, top, x + box, top + box)
            cv.save(); val path = android.graphics.Path().apply { addRoundRect(rr, u * 0.25f, u * 0.25f, android.graphics.Path.Direction.CW) }
            cv.clipPath(path); cv.drawBitmap(it, null, rr, img); cv.restore()
            x += box + pad
        }
        val maxW = r.right - x - pad
        text.textSize = u * 1.0f
        cv.drawText(fit(title, text, maxW), x, top + u * 1.25f, text)
        dim.textSize = u * 0.75f
        cv.drawText(fit(artist, dim, maxW), x, top + u * 2.25f, dim)
        // Progress bar.
        val dur = md.getLong(MediaMetadata.METADATA_KEY_DURATION)
        val st = mc.playbackState
        if (dur > 0 && st != null) {
            var pos = st.position
            if (st.state == android.media.session.PlaybackState.STATE_PLAYING && st.lastPositionUpdateTime > 0)
                pos += ((android.os.SystemClock.elapsedRealtime() - st.lastPositionUpdateTime) * st.playbackSpeed).toLong()
            val by = top + box - u * 0.35f
            val bh = u * 0.18f
            fill.color = 0x40FFFFFF; cv.drawRoundRect(RectF(x, by, x + maxW, by + bh), bh, bh, fill)
            fill.color = Color.WHITE; cv.drawRoundRect(RectF(x, by, x + maxW * (pos.coerceIn(0, dur).toFloat() / dur), by + bh), bh, bh, fill)
        }
    }

    /** The cover's main colour, darkened to a background. */
    private fun tone(b: Bitmap): Int = try {
        val small = Bitmap.createScaledBitmap(b, 16, 16, true)
        var rs = 0f; var gs = 0f; var bs = 0f; var ws = 0f
        val hsv = FloatArray(3)
        for (yy in 0 until 16) for (xx in 0 until 16) {
            val px = small.getPixel(xx, yy); Color.colorToHSV(px, hsv)
            val wgt = 0.1f + hsv[1] * hsv[2]
            rs += Color.red(px) * wgt; gs += Color.green(px) * wgt; bs += Color.blue(px) * wgt; ws += wgt
        }
        Color.colorToHSV(Color.rgb((rs / ws).toInt(), (gs / ws).toInt(), (bs / ws).toInt()), hsv)
        hsv[2] = hsv[2].coerceAtMost(0.4f)
        Color.HSVToColor(hsv)
    } catch (_: Throwable) { 0xFF1E2230.toInt() }

    private fun fit(s: String, p: Paint, max: Float): String {
        if (max <= 0 || p.measureText(s) <= max) return s
        var t = s
        while (t.isNotEmpty() && p.measureText("$t…") > max) t = t.dropLast(1)
        return "$t…"
    }
}

object Cluster {
    /** True while the car is showing Layby behind the steering wheel. */
    @Volatile var active = false
}
