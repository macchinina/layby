package app.layby

import android.app.Activity
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.drawable.Drawable
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.media.projection.MediaProjection
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.view.Surface
import android.widget.Toast
import androidx.core.app.NotificationCompat
import androidx.core.app.ServiceCompat

/**
 * Shows the phone's screen on the car screen (for example a game-streaming app played with a Bluetooth
 * controller connected to the phone, using the car display as the monitor). Parked use only.
 */
object Mirror {

    @Volatile var projection: MediaProjection? = null; private set
    private var display: VirtualDisplay? = null
    private var surface: Surface? = null
    private var w = 1280; private var h = 720; private var dpi = 160

    /** Told when mirroring starts or stops (each car screen shows a hint while waiting). */
    val listeners = java.util.concurrent.CopyOnWriteArrayList<(Boolean) -> Unit>()

    val isRunning get() = projection != null

    /** The phone's screen is off or locked while sharing: the car shows a hint instead of a black picture. */
    @Volatile var locked = false; internal set
    /** When sharing last ended while it was running (0 = never), and the app it was showing, to offer a restart. */
    @Volatile var endedAt = 0L; private set
    @Volatile var lastApp: String? = null; private set
    /** The last attempt got permission but couldn't create the picture. */
    @Volatile var failed = false; private set
    internal fun markFailed() { failed = true; notifyListeners() }

    internal fun notifyListeners() { Net.main.post { listeners.forEach { it(isRunning) } } }

    /** After the phone is unlocked: points the picture at the car screen again (some phones leave it frozen). */
    @Synchronized
    internal fun kick() {
        val d = display ?: return
        try { d.surface = null; d.resize(w, h, dpi); d.surface = surface } catch (_: Exception) {}
    }

    /** Set by the service so it can end itself when mirroring stops. */
    internal var serviceStop: (() -> Unit)? = null

    /** Opens the phone-side step: Android asks permission to share the screen. */
    fun start(c: Context, openApp: String? = null): Boolean = try {
        lastApp = openApp
        c.startActivity(Intent(c, MirrorActivity::class.java).putExtra("open", openApp).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)); true
    } catch (e: Exception) { false }

    /** The car screen gives us where to draw. Null when it goes away. */
    @Synchronized
    fun setSurface(s: Surface?, width: Int, height: Int, densityDpi: Int) {
        surface = s
        if (s != null) { w = width; h = height; dpi = densityDpi }
        attach()
    }

    @Synchronized
    internal fun started(p: MediaProjection) {
        projection = p; endedAt = 0L; locked = false
        p.registerCallback(object : MediaProjection.Callback() {
            // Only for this session: a late "stopped" from an earlier session must not end the new one.
            override fun onStop() {
                synchronized(this@Mirror) { if (projection === p) stopped() }
            }
        }, Net.main)
        attach()
        if (display == null) {
            // Android gave permission but the picture couldn't be created: say so on the car instead of a black screen.
            failed = true
            try { p.stop() } catch (_: Exception) {}
            stopped()
            return
        }
        failed = false
        Net.main.post { listeners.forEach { it(true) } }
    }

    @Synchronized
    private fun attach() {
        val p = projection ?: return
        val d = display
        if (d == null) {
            // Android allows one virtual display per permission, so it is created once and then re-pointed.
            display = try {
                p.createVirtualDisplay(tr("Layby mirror"), w, h, dpi, DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR, surface, null, Net.main)
            } catch (e: Exception) { null }
        } else {
            try { d.resize(w, h, dpi); d.surface = surface } catch (e: Exception) {}
        }
    }

    @Synchronized
    fun stop() {
        val p = projection
        endedAt = -1L
        if (p != null) try { p.stop() } catch (e: Exception) {}
        stopped()
    }

    @Synchronized
    private fun stopped() {
        if (projection != null && endedAt != -1L) endedAt = System.currentTimeMillis()
        locked = false
        try { display?.release() } catch (e: Exception) {}
        display = null
        projection = null
        val s = serviceStop; serviceStop = null
        Net.main.post { s?.invoke(); listeners.forEach { it(false) } }
    }
}

/** Phone screen: asks Android for permission to share the screen, then goes to the home screen to pick an app. */
class MirrorActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val mpm = getSystemService(MediaProjectionManager::class.java)
        @Suppress("DEPRECATION")
        startActivityForResult(mpm.createScreenCaptureIntent(), 1)
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        @Suppress("DEPRECATION")
        super.onActivityResult(requestCode, resultCode, data)
        if (resultCode == RESULT_OK && data != null) {
            val i = Intent(this, MirrorService::class.java).putExtra("code", resultCode).putExtra("data", data)
            if (Build.VERSION.SDK_INT >= 26) startForegroundService(i) else startService(i)
            val app = intent.getStringExtra("open")
            if (app == null || !PhoneApps.launch(this, app)) {
                Toast.makeText(this, tr("Your phone screen is now on the car display. Open the app you want."), Toast.LENGTH_LONG).show()
                startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        } else {
            Toast.makeText(this, tr("Screen sharing not allowed"), Toast.LENGTH_SHORT).show()
        }
        finish()
    }
}

/** Keeps the screen sharing going (Android requires a notification while it runs). */
class MirrorService : Service() {
    override fun onBind(i: Intent?): IBinder? = null

    override fun onStartCommand(i: Intent?, flags: Int, startId: Int): Int {
        // "Stop" from the notification: end straight away (re-announcing a screen-sharing service with no
        // sharing permission is refused on newer Android).
        if (i?.action == "stop") { Mirror.stop(); stopSelf(); return START_NOT_STICKY }
        val nm = getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 26) nm.createNotificationChannel(NotificationChannel("mirror", "Car screen mirroring", NotificationManager.IMPORTANCE_LOW))
        val stop = android.app.PendingIntent.getService(this, 2, Intent(this, MirrorService::class.java).setAction("stop"), android.app.PendingIntent.FLAG_IMMUTABLE)
        val n: Notification = NotificationCompat.Builder(this, "mirror")
            .setSmallIcon(R.drawable.ic_tv)
            .setContentTitle(tr("Phone screen on the car display"))
            .setContentText(tr("Parked use only · tap Stop to end"))
            .addAction(0, "Stop", stop)
            .setOngoing(true)
            .build()
        try {
            ServiceCompat.startForeground(this, 4343, n, if (Build.VERSION.SDK_INT >= 29) ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION else 0)
        } catch (e: Exception) { Mirror.markFailed(); stopSelf(); return START_NOT_STICKY }

        val code = i?.getIntExtra("code", 0) ?: 0
        @Suppress("DEPRECATION")
        val data: Intent? = i?.getParcelableExtra("data")
        if (data == null) { stopSelf(); return START_NOT_STICKY }
        // Starting again while sharing: end the old session without letting it stop this service.
        Mirror.serviceStop = null
        Mirror.stop()
        val p = try { getSystemService(MediaProjectionManager::class.java).getMediaProjection(code, data) } catch (e: Exception) { null }
        if (p == null) { Mirror.markFailed(); stopSelf(); return START_NOT_STICKY }
        Mirror.serviceStop = { ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE); stopSelf() }
        Mirror.started(p)
        if (Mirror.isRunning) keepAwake()
        return START_NOT_STICKY
    }

    // While sharing, the phone's screen stays on (dimmed) so it doesn't lock by itself: newer Android ends
    // screen sharing when the phone locks. If it is locked anyway, the car says so and recovers on unlock.
    private var wake: android.os.PowerManager.WakeLock? = null
    private var screen: android.content.BroadcastReceiver? = null

    private fun keepAwake() {
        if (wake == null) try {
            @Suppress("DEPRECATION")
            wake = getSystemService(android.os.PowerManager::class.java)
                .newWakeLock(android.os.PowerManager.SCREEN_DIM_WAKE_LOCK, "Layby:mirror").apply { acquire(4 * 3600_000L) }
        } catch (_: Exception) {}
        if (screen == null) {
            screen = object : android.content.BroadcastReceiver() {
                override fun onReceive(c: Context, i: Intent) {
                    when (i.action) {
                        Intent.ACTION_SCREEN_OFF -> { Mirror.locked = true; Mirror.notifyListeners() }
                        Intent.ACTION_USER_PRESENT, Intent.ACTION_SCREEN_ON -> {
                            val km = getSystemService(android.app.KeyguardManager::class.java)
                            if (i.action == Intent.ACTION_USER_PRESENT || km?.isKeyguardLocked == false) {
                                Mirror.locked = false; Mirror.kick(); Mirror.notifyListeners()
                            }
                        }
                    }
                }
            }
            val f = android.content.IntentFilter().apply { addAction(Intent.ACTION_SCREEN_OFF); addAction(Intent.ACTION_SCREEN_ON); addAction(Intent.ACTION_USER_PRESENT) }
            try { registerReceiver(screen, f) } catch (_: Exception) { screen = null }
        }
    }

    override fun onDestroy() {
        // Ended by Android (not by Mirror.stop): the sharing must not go on without its service.
        Mirror.serviceStop = null
        if (Mirror.isRunning) try { Mirror.stop() } catch (_: Exception) {}
        try { wake?.let { if (it.isHeld) it.release() } } catch (_: Exception) {}
        wake = null
        screen?.let { try { unregisterReceiver(it) } catch (_: Exception) {} }
        screen = null
        super.onDestroy()
    }
}
