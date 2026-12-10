package app.layby

import android.app.Activity
import android.app.Application
import android.os.Bundle

/** Runs before any screen, on the phone and for the car: loads the chosen language. */
class LaybyApp : Application() {
    private var started = 0

    override fun onCreate() {
        super.onCreate()
        try { CrashLog.install(this) } catch (_: Exception) {}
        Premium.init(this)
        L10n.init(this)
        Updates.schedule(this) // new versions are announced even when Layby isn't opened
        // While any Layby screen is open on the phone, friends can see you're online and ping you.
        registerActivityLifecycleCallbacks(object : ActivityLifecycleCallbacks {
            override fun onActivityStarted(a: Activity) { if (started++ == 0) Hub.acquire(this@LaybyApp, "phone") }
            override fun onActivityStopped(a: Activity) { if (--started == 0) Hub.release("phone") }
            override fun onActivityCreated(a: Activity, b: Bundle?) {}
            override fun onActivityResumed(a: Activity) {}
            override fun onActivityPaused(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, b: Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        })
    }
}
