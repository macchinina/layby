package app.layby.desk

import android.Manifest
import android.accessibilityservice.AccessibilityService
import android.accessibilityservice.GestureDescription
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Path
import android.graphics.PixelFormat
import android.location.Location
import android.location.LocationListener
import android.location.LocationManager
import android.media.ImageReader
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import app.layby.Mirror
import java.io.ByteArrayOutputStream

/** The phone's real screen size in pixels. */
internal fun realSize(c: Context): Pair<Int, Int> {
    val wm = c.getSystemService(WindowManager::class.java)
    return if (Build.VERSION.SDK_INT >= 30) wm.maximumWindowMetrics.bounds.let { it.width() to it.height() }
    else android.util.DisplayMetrics().also { @Suppress("DEPRECATION") wm.defaultDisplay.getRealMetrics(it) }.let { it.widthPixels to it.heightPixels }
}

/** The phone's screen as JPEG pictures, about 15 a second, longest side 1280 px. Uses Layby's screen sharing. */
object DeskCapture {
    private var reader: ImageReader? = null
    private var thread: HandlerThread? = null
    private var last = 0L
    private var w = 0; private var h = 0
    private var bmp: Bitmap? = null

    fun size() = w to h

    fun start(c: Context) {
        val (rw, rh) = realSize(c)
        val sc = minOf(1f, 1280f / maxOf(rw, rh))
        w = ((rw * sc).toInt() / 2) * 2; h = ((rh * sc).toInt() / 2) * 2
        val t = HandlerThread("desk-capture").apply { start() }; thread = t
        val r = ImageReader.newInstance(w, h, PixelFormat.RGBA_8888, 2); reader = r
        r.setOnImageAvailableListener({ rd ->
            val img = try { rd.acquireLatestImage() } catch (_: Exception) { null } ?: return@setOnImageAvailableListener
            try {
                val now = SystemClock.elapsedRealtime()
                if (now - last >= 66 && Desk.wantsFrames()) { last = now; Desk.frame(jpeg(img)) }
            } catch (_: Exception) {
            } finally { img.close() }
        }, Handler(t.looper))
        Mirror.setSurface(r.surface, w, h, c.resources.displayMetrics.densityDpi)
    }

    private fun jpeg(img: android.media.Image): ByteArray {
        val p = img.planes[0]
        val rowW = p.rowStride / p.pixelStride
        val b = bmp?.takeIf { it.width == rowW && it.height == h } ?: Bitmap.createBitmap(rowW, h, Bitmap.Config.ARGB_8888).also { bmp = it }
        b.copyPixelsFromBuffer(p.buffer)
        val pic = if (rowW == w) b else Bitmap.createBitmap(b, 0, 0, w, h)
        return ByteArrayOutputStream(96 * 1024).also { pic.compress(Bitmap.CompressFormat.JPEG, 60, it) }.toByteArray()
    }

    fun stop() {
        Mirror.setSurface(null, w, h, 160)
        try { reader?.close() } catch (_: Exception) {}
        reader = null; thread?.quitSafely(); thread = null; bmp = null
    }
}

/**
 * Moving or stopped, from the phone's GPS, with the app's thresholds (CarSafety): moving above 2.5 m/s, stopped below
 * 0.5 m/s, the last state kept in between. No speed at all (no permission, no fix): allowed, the page shows a note.
 */
object DeskDrive {
    @Volatile var moving = false; private set
    @Volatile private var fixAt = 0L
    val known get() = SystemClock.elapsedRealtime() - fixAt < 15_000
    private var lm: LocationManager? = null
    // All four methods written out: before Android 10 the others are not default methods.
    private val l = object : LocationListener {
        override fun onLocationChanged(loc: Location) {
            if (!loc.hasSpeed()) return
            fixAt = SystemClock.elapsedRealtime()
            val was = moving
            if (loc.speed > 2.5f) moving = true else if (loc.speed < 0.5f) moving = false
            if (was != moving) Desk.driveChanged()
        }
        @Deprecated("Deprecated in Java") override fun onStatusChanged(provider: String?, status: Int, extras: android.os.Bundle?) {}
        override fun onProviderEnabled(provider: String) {}
        override fun onProviderDisabled(provider: String) {}
    }

    fun start(c: Context) {
        if (c.checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != PackageManager.PERMISSION_GRANTED) return
        val m = c.getSystemService(LocationManager::class.java) ?: return
        try { m.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000L, 0f, l, Looper.getMainLooper()); lm = m } catch (_: Exception) {}
    }

    fun stop() { try { lm?.removeUpdates(l) } catch (_: Exception) {}; lm = null; moving = false }
}

/**
 * Taps from the car's browser, played on the phone. An Accessibility service the user turns on once in Android's
 * settings: it only performs gestures and Back/Home/Recents, and reads nothing on the screen.
 */
class DeskInput : AccessibilityService() {
    override fun onServiceConnected() { me = this }
    override fun onUnbind(intent: Intent?): Boolean { me = null; return super.onUnbind(intent) }
    override fun onDestroy() { me = null; super.onDestroy() }
    override fun onAccessibilityEvent(event: AccessibilityEvent?) {}
    override fun onInterrupt() {}

    companion object {
        @Volatile private var me: DeskInput? = null
        val enabled get() = me != null

        fun swipe(x1: Float, y1: Float, x2: Float, y2: Float, ms: Long): Boolean {
            val s = me ?: return false
            val (w, h) = realSize(s)
            val p = Path().apply { moveTo(x1 * w, y1 * h); lineTo(x2 * w, y2 * h) }
            return s.dispatchGesture(GestureDescription.Builder()
                .addStroke(GestureDescription.StrokeDescription(p, 0, ms.coerceIn(1, 3000))).build(), null, null)
        }

        fun key(k: String) {
            val s = me ?: return
            s.performGlobalAction(when (k) {
                "back" -> GLOBAL_ACTION_BACK; "home" -> GLOBAL_ACTION_HOME; "recents" -> GLOBAL_ACTION_RECENTS
                else -> return
            })
        }

        /** Opens an app on the phone (the window shows it). From the service when on: Android lets it start apps. */
        fun open(c: Context, pkg: String): Boolean = try {
            val ctx: Context = me ?: c
            val i = ctx.packageManager.getLaunchIntentForPackage(pkg) ?: return false
            ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
        } catch (_: Exception) { false }
    }
}
