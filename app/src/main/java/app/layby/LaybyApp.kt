package app.layby

import android.app.Application

/** Runs before any screen, on the phone and for the car: loads the chosen language. */
class LaybyApp : Application() {
    override fun onCreate() {
        super.onCreate()
        Premium.init(this)
        L10n.init(this)
    }
}
