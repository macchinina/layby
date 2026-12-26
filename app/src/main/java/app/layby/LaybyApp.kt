package app.layby

import android.app.Activity
import android.app.Application
import android.os.Bundle

/** Runs before any screen, on the phone and for the car: loads the chosen language. */
class LaybyApp : Application() {
    private var started = 0

    override fun onCreate() {
        super.onCreate()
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
        Premium.refresh(this) { try { Premium.remind(this) } catch (_: Exception) {} }
        Updates.schedule(this) // new versions are announced even when Layby isn't opened
        // While any Layby screen is open on the phone, friends can see you're online and ping you.
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(a: Activity) { note(a, "started"); if (started++ == 0) Hub.acquire(this@LaybyApp, "phone") }
            override fun onActivityStopped(a: Activity) { note(a, "stopped"); if (--started == 0) Hub.release("phone") }
            override fun onActivityCreated(a: Activity, b: Bundle?) {
                note(a, "created")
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
}
