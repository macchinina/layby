package app.layby

import android.app.Activity
import android.app.Application
import android.os.Bundle

/** Runs before any screen, on the phone and for the car: loads the chosen language. */
class LaybyApp : Application() {
    private var started = 0

    override fun onCreate() {
        super.onCreate()
        Radio.init(this)
        // 5.0: first, before anything else saves a setting (an empty store is how a new install is recognised).
        try { app.layby.core.Migrate5.run(Prefs.sp(this)) } catch (_: Exception) {}
        LaybyMediaService.sync(this)
        // Later, never while Android Auto may be starting the car service in this very process.
        Net.main.postDelayed({ try { Cluster.apply(this) } catch (_: Exception) {} }, 10_000)
        try { Pause.restore(this) } catch (_: Exception) {}
        try { CrashLog.install(this) } catch (_: Exception) {}
        Premium.init(this)
        L10n.init(this)
        Premium.schedule(this) // time codes: until when, offers and end reminders, twice a day
        Premium.refresh(this) { try { Premium.remind(this); Premium.lastDaysNotice(this) } catch (_: Exception) {} }
        Updates.schedule(this) // new versions are announced even when Layby isn't opened
        // While any Layby screen is open on the phone, friends can see you're online and ping you.
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(a: Activity) { note(a, "started"); if (started++ == 0) Hub.acquire(this@LaybyApp, "phone") }
            override fun onActivityStopped(a: Activity) { note(a, "stopped"); if (--started == 0) Hub.release("phone") }
            override fun onActivityPreCreated(a: Activity, b: Bundle?) { capFont(a) }
            override fun onActivityCreated(a: Activity, b: Bundle?) {
                note(a, "created")
                if (android.os.Build.VERSION.SDK_INT < 29) capFont(a)
                // Any phone screen can be the first one (Live TV's own icon, sharing a link, a screen Android brings
                // back after closing Layby in the background): ad blocking and the VPN start there too, not only
                // from the main screen. Both start once; later calls do nothing.
                try { AdBlock.init(a); Vpn.init(a) } catch (_: Exception) {}
            }
            override fun onActivityResumed(a: Activity) { note(a, "resumed") }
            override fun onActivityPaused(a: Activity) { note(a, "paused") }
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
            override fun onActivityDestroyed(a: Activity) { note(a, "destroyed") }
            private fun note(a: Activity, what: String) { try { CrashLog.note(a.javaClass.simpleName + " " + what) } catch (_: Exception) {} }
        })
    }

    /**
     * 6.1: on the phone, Layby's text grows with the phone's font size up to 1.3x and then stops. With huge fonts
     * (up to 2x on Android 14+) rows and buttons no longer fit and get cut. Only Layby's own phone screens;
     * the rest of the phone and the car screen are unchanged.
     */
    private fun capFont(a: Activity) {
        try {
            val r = a.resources
            if (r.configuration.fontScale <= MAX_FONT) return
            val cfg = android.content.res.Configuration(r.configuration).apply { fontScale = MAX_FONT }
            @Suppress("DEPRECATION") r.updateConfiguration(cfg, r.displayMetrics)
        } catch (_: Exception) {}
    }

    private companion object { const val MAX_FONT = 1.3f }
}
