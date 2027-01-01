package app.layby

import android.app.Presentation
import android.content.Context
import android.hardware.display.DisplayManager
import android.hardware.display.VirtualDisplay
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.Display
import android.view.InputDevice
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import androidx.car.app.SurfaceContainer
import kotlin.math.abs

/** Shows our view tree on the Android Auto screen through an off-screen display. */
class CarPresentation(ctx: Context, display: Display) : Presentation(ctx, display) {
    private var ui: CarUi? = null
    val uiOrNull: CarUi? get() = ui

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val v = CarUi(context) // context here has the car screen's size and density
        ui = v
        setContentView(v)
        // "Play on the car" was pressed on the phone before connecting: the screensaver starts now (parked only).
        v.postDelayed({ if (!v.isDriving && SaverLibrary.takeStartOnConnect(context)) v.showSaver() }, 1500)
        window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }
}

object CarController {
    private const val TAG = "CarHub"
    private val handler = Handler(Looper.getMainLooper())

    private var display: VirtualDisplay? = null
    private var presentation: CarPresentation? = null
    private var w = 0
    private var h = 0
    private var dpi = 0

    /** The part of the car screen Android Auto leaves free (null = all of it). */
    private var visibleArea: android.graphics.Rect? = null

    /**
     * Android Auto doesn't shrink a navigation app's screen when it opens a side panel (the media card, a widget):
     * it draws the panel on top and says which part stays free. Layby moves its content into that part.
     * Narrow columns at the side (Android Auto's own buttons) are left as before: Layby's layout already makes room
     * for them. A bar above or below is always kept clear.
     */
    fun setVisibleArea(r: android.graphics.Rect) {
        visibleArea = android.graphics.Rect(r)
        handler.post { applyVisibleArea() }
    }

    /** Settings › Car screen margins changed: apply them now. */
    fun refreshMargins() { handler.post { applyVisibleArea() } }

    private fun applyVisibleArea() {
        val v = presentation?.uiOrNull ?: return
        val p = paddingFor(w, h, v.resources.displayMetrics.density, Prefs.carMargins(v.context), visibleArea)
        if (v.paddingLeft != p.left || v.paddingTop != p.top || v.paddingRight != p.right || v.paddingBottom != p.bottom) {
            v.setPadding(p.left, p.top, p.right, p.bottom)
            v.post { v.refreshVideoArea() } // a full-screen video follows what Android Auto covers now
        }
    }

    /**
     * How far Layby's content stays in from each edge of a [w]×[h] car screen: the user's own margins (Settings ›
     * Car screen margins, in dp), added to what Android Auto reports as free ([r], null = all of it). The margins are a
     * safety net for Android Auto versions that cover part of the screen without saying so (the new beta's side bar).
     * Kept apart from the car screen so the emulator's screen-size test checks the very same sums.
     */
    fun paddingFor(w: Int, h: Int, density: Float, m: IntArray, r: android.graphics.Rect?): android.graphics.Rect {
        val ml = (m[0] * density).toInt(); val mt = (m[1] * density).toInt(); val mr = (m[2] * density).toInt(); val mb = (m[3] * density).toInt()
        if (r == null || w <= 0 || h <= 0 || r.isEmpty) return android.graphics.Rect(ml, mt, mr, mb)
        val panel = w / 5 // a side panel, not a column of buttons
        val left = r.left.takeIf { it >= panel } ?: 0
        val right = (w - r.right).takeIf { it >= panel } ?: 0
        // A strip along the bottom is Android Auto's own bar (on wide, short screens its buttons sit at the bottom
        // over Layby's picture): Layby's layout only makes room for a column at the side, so a bar below is kept
        // clear, whatever its height. The top is left alone: some cars (Dacia, 3.2.1-beta13) report a strip there
        // that nothing covers, and keeping it clear left an empty black band above Layby.
        val bottom = (h - r.bottom).coerceIn(0, h / 2)
        return android.graphics.Rect(left + ml, mt, right + mr, bottom + mb)
    }

    /** What the speed says (the developer menu's "pretend" is kept apart, so turning it off restores this). */
    private var driving = false
    /**
     * Developer menu: treat the car as moving whatever the speed says, to test the driving screens while parked.
     * It can only hide things, never show them while moving. Not saved: off again when Layby restarts.
     */
    @Volatile var pretendDriving = false
        set(v) { field = v; handler.post { applyDriving() } }
    /** The car is moving (the picture is hidden). */
    val isDriving: Boolean get() = driving || pretendDriving
    private var speedUnknown = true
    /** True when neither the car nor the phone's GPS gives a speed now (video stays allowed, with a note). */
    val isSpeedUnknown: Boolean get() = speedUnknown
    /** A dropped connection while moving: the next session starts as "driving" if it comes back soon. */
    private var carryDriving = false
    private var releasedAt = 0L
    private var watchStartedAt = 0L

    /** A link shared from the phone ("Share › Layby") while Layby wasn't on the car yet. */
    var pendingLink: Pair<String, Boolean>? = null

    /** Set while the car-screen activity (parked app) is open. */
    var activityUi: CarUi? = null
        set(v) { field = v; handler.post { applyDriving() } } // a screen that opens or closes gets the current state

    val ui: CarUi? get() = activityUi ?: presentation?.uiOrNull

    // ---------- surface ----------

    /**
     * The car screen that owns the picture now. Reconnecting while Layby was still running from the last
     * drive made the old screen and the new one fight: the old one's late clean-up closed the new picture,
     * and the car screen flashed between Layby and black until Layby was force-stopped (testers' videos).
     * A new screen takes over cleanly here, and only the owner may close it.
     */
    private var owner: Any? = null

    fun claim(who: Any) {
        if (owner === who) return
        if (owner != null || display != null) release()
        owner = who
    }

    fun isOwner(who: Any) = owner === who

    fun releaseBy(who: Any) {
        if (owner !== who) return
        release()
        owner = null
    }

    fun attachSurface(context: Context, container: SurfaceContainer) {
        CarLog.add(context, "surface ${container.width}x${container.height} dpi ${container.dpi} valid=${container.surface?.isValid} display=${display != null} Android ${android.os.Build.VERSION.SDK_INT}")
        val surface = container.surface ?: return
        // Some cars (and folding phones mid-fold) briefly report an empty screen: nothing to draw on yet.
        if (container.width <= 0 || container.height <= 0 || !surface.isValid) return
        val newDpi = (container.dpi * Prefs.carScale(context)).toInt().coerceAtLeast(80)
        var vd = display
        if (vd != null) {
            try {
                if (container.width != w || container.height != h || newDpi != dpi) { Perf.resizes++; vd.resize(container.width, container.height, newDpi) }
                vd.surface = surface
            } catch (e: Exception) {
                // The old picture couldn't follow the new screen: start a fresh one instead of a frozen or black screen.
                Log.e(TAG, "Resize failed, recreating", e)
                Perf.resizeErrors++
                val keepOwner = owner; val keepArea = visibleArea
                release(); owner = keepOwner
                visibleArea = keepArea // same car: Android Auto won't tell us its side panel again
                vd = null
            }
        }
        if (vd != null) {
            // Same session, the screen came back (e.g. after switching to Maps): keep the page playing.
            // The new surface starts empty, and a still screen (no animation) wouldn't draw again by itself:
            // returning to Layby then showed a black screen. Ask for a fresh frame now and once more shortly after.
            presentation?.window?.decorView?.let { d -> d.post { d.requestLayout(); d.invalidate() }; d.postDelayed({ d.invalidate() }, 400) }
        } else {
            val dm = context.getSystemService(DisplayManager::class.java)
            // Android may refuse the off-screen display and return null (Samsung SM-S948B, Android 17, 22 Dec 2026): the
            // clean-up below then called release() on null and Layby closed. Nothing is held yet, so just say so and
            // wait for the next surface.
            val created: VirtualDisplay? = dm.createVirtualDisplay(
                "CarHub", container.width, container.height, newDpi, surface,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY
            )
            if (created == null) {
                CarLog.error(context, "createVirtualDisplay", IllegalStateException("Android didn't create the car display"))
                (owner as? androidx.car.app.Screen)?.carContext?.let { cc ->
                    try { androidx.car.app.CarToast.makeText(cc, tr("Layby: car screen not ready, reconnect the phone"), androidx.car.app.CarToast.LENGTH_LONG).show() } catch (_: Throwable) {}
                }
                return
            }
            display = created
            sessionStart = System.currentTimeMillis()
            TeamRadio.newSession()
            Hub.acquire(context, "car")
            startDrivingWatch(context)
            AaInstall.reportResult(context) // also when Layby is first opened in the car, not on the phone
            Net.main.postDelayed({ LaybyWidget.update(context) }, 1500) // home-screen widget: "In the car"
            // First the usual way; if Android refuses, once more with a context made for the car display
            // (newer Android versions are stricter about which context may show a window on a virtual display).
            var shown: CarPresentation? = null
            var err: Throwable? = null
            for (attempt in 1..2) {
                try {
                    val ctx = if (attempt == 1) context.applicationContext else context.applicationContext.createDisplayContext(created.display)
                    val p = CarPresentation(ctx, created.display)
                    p.show()
                    shown = p
                    CarLog.add(context, "picture shown (attempt $attempt)")
                    break
                } catch (e: Throwable) {
                    err = e
                    CarLog.error(context, "show attempt $attempt", e)
                }
            }
            try {
                val p = shown ?: throw (err ?: IllegalStateException("not shown"))
                presentation = p
                Perf.sessionStarted(); Perf.watch(p.window)
                // Counted only now that the picture is really on the car screen (a black screen must not count).
                SetupCheck.carSessionStarted(context)
                Stats.track(context, "car_session_start", mapOf("width" to container.width, "height" to container.height,
                    // From 4.1.0-beta5: density and Settings › Car screen margins, to test the car screen at the sizes in use.
                    "dpi" to container.dpi, "text_scale" to Prefs.carScale(context), "margins" to Prefs.carMargins(context).joinToString(","),
                    "installed_ok" to Diagnostics.installerLooksOk(Diagnostics.installer(context))))
                AaInstall.confirmIfFixed(context)
                try { Obd.start(context) } catch (_: Exception) {} // an OBD adapter the user chose, if any
                Referral.confirmIfInvited(context)
            } catch (e: Throwable) {
                Log.e(TAG, "Could not show on car screen", e)
                (owner as? androidx.car.app.Screen)?.carContext?.let { cc ->
                    try { androidx.car.app.CarToast.makeText(cc, "Layby: " + (e.javaClass.simpleName + " " + (e.message ?: "")).take(120), androidx.car.app.CarToast.LENGTH_LONG).show() } catch (_: Throwable) {}
                }
                // Undo, so the next attempt starts clean instead of resizing a display nobody shows.
                try { shown?.uiOrNull?.destroy(); shown?.dismiss() } catch (_: Throwable) {}
                presentation = null
                created.release(); display = null; Hub.release("car"); sessionStart = 0
                // Nothing is on the car screen: no GPS watch, no steering-wheel buttons until the next attempt.
                stopDrivingWatch()
                return
            }
        }
        w = container.width; h = container.height; dpi = newDpi
        anchorX = w / 2f; anchorY = h / 2f
        // Back within a minute of a drop while moving (a wireless Android Auto hiccup): still driving until the car
        // says it stopped.
        if (carryDriving && SystemClock.elapsedRealtime() - releasedAt < 60_000) { driving = true; speedUnknown = false }
        carryDriving = false
        applyDriving()
        applyVisibleArea()
        CarMedia.start(context) // steering-wheel buttons for what plays on the car screen
    }

    fun detachSurface() {
        display?.surface = null
    }

    private var sessionStart = 0L
    /** When the car session started (0 = none): the clock screen's trip widget. */
    val sessionStartedAt: Long get() = sessionStart

    fun release() {
        visibleArea = null // the next car tells its own
        lastSpeed = null; odometerMeters = null; energyPercent = null; rangeMeters = null // the next screen must not show the last car's numbers
        Pause.carGone(); Ambience.stop() // the charging readings belong to this car; the ambience ends with the car
        pendingUi = null; simpleKind = "web"
        carryDriving = driving; releasedAt = SystemClock.elapsedRealtime()
        driving = false; speedUnknown = true // a car that doesn't share its speed must not start behind the "driving" cover
        // The next car says for itself whether it shares its speed (left over, a car that never sends it was taken
        // for one that does: GPS couldn't unlock the picture once stopped and "Speed not available" never showed).
        carSharesSpeed = false
        handler.removeCallbacks(leaveSoon) // a music app picked just before unplugging must not close the next session
        stopDrivingWatch()
        // Ending the session must not depend on the car screen's view still being there.
        val ctx = ui?.context ?: appContext
        ctx?.let { c -> Net.main.postDelayed({ LaybyWidget.update(c) }, 1000) } // home-screen widget: "Not in the car"
        ctx?.applicationContext?.let { c -> Net.main.postDelayed({ Cluster.apply(c) }, 3000) } // a cluster choice made on the car
        if (sessionStart > 0) {
            ctx?.let { Perf.save(it) }
            ctx?.let { Stats.track(it, "car_session_end", mapOf("minutes" to (System.currentTimeMillis() - sessionStart) / 60000)) }
            Hub.release("car")
            ctx?.let { Stats.flush(it) }
        }
        sessionStart = 0
        ctx?.let { TeamRadio.stop(it) }
        try { Obd.stop() } catch (_: Exception) {}
        CarMedia.stop()
        CarFocus.clear(); panMode = false
        try { ui?.leaveTv() } catch (_: Exception) {}
        finishDrag()
        val oldUi = presentation?.uiOrNull
        try { presentation?.dismiss() } catch (_: Exception) {}
        presentation = null
        // Free its pages for good: each new session builds new ones, and these used to stay in memory (#7, #12).
        try { oldUi?.destroy() } catch (_: Exception) {}
        display?.release()
        display = null
    }

    // ---------- actions ----------

    fun home() = ui?.showHome()
    fun back() = ui?.back()
    fun toggleFill() = ui?.toggleFill()
    fun applyAudioDelay(ms: Int) = ui?.applyAudioDelay(ms)
    fun typeText(text: String) = ui?.typeText(text)

    /** Set by the car screen: opens the Android Auto keyboard (used by the sidebar's keyboard icon). */
    var openKeyboard: (() -> Unit)? = null
    /** Hands a place to the driver's navigation app (set by the car screen); false if that failed. */
    @Volatile var navigate: ((Double, Double, String) -> Boolean)? = null

    /** Set by the car screen: closes CarHub so Android Auto shows the app that's now playing. */
    var leaveApp: (() -> Unit)? = null
    private val leaveSoon = Runnable { leaveApp?.invoke() }

    /** "Switch to Spotify": pause the page, start Spotify, then step out of the way. */
    fun switchToSpotify() = switchToMusic(NowPlaying.SPOTIFY)

    /** A music app picked on the car (also while driving): pause Layby's own sound, start it, then step aside for its player. */
    fun switchToMusic(pkg: String) {
        val u = ui ?: return
        u.pauseAll()
        MusicApps.play(u.context.applicationContext, pkg)
        // Give the app a moment to start, then close Layby on the car screen: Android Auto shows that app's player.
        handler.removeCallbacks(leaveSoon); handler.postDelayed(leaveSoon, 900)
    }

    /** On the driving screen: start [pkg] and stay, so its player here (progress, buttons, playlists) takes over. */
    fun playMusicHere(pkg: String) {
        val u = ui ?: return
        u.pauseAll()
        MusicApps.play(u.context.applicationContext, pkg)
    }

    /** "Open in …": hand over to the music app's own player in Android Auto (it keeps playing). */
    fun openMusicApp(@Suppress("UNUSED_PARAMETER") pkg: String) { leaveApp?.invoke() }

    // ---------- Simple controls (cars without a touchscreen) ----------

    /** What the car's play screen shows in Simple controls: "web", "tv", "video" or "other". */
    var simpleKind = "web"
    /** Set by the car screen in Simple controls: brings the play screen to the front when the phone sends a link. */
    var onPhoneOpen: (() -> Unit)? = null
    /** Something chosen in the car's menus before the picture was ready; runs once it is. */
    var pendingUi: ((CarUi) -> Unit)? = null

    fun whenUi(block: (CarUi) -> Unit) {
        val u = ui
        if (u != null) { pendingUi = null; block(u) } else pendingUi = block
    }

    /**
     * A page sent from the phone (the "On car" button, Find, Share › Layby). Null when it opened, else the reason
     * to show on the phone. While moving nothing opens: pages wait until parked.
     */
    /** A radio station picked on the phone: it plays on the car (sound only, so while driving too). */
    fun playRadioFromPhone(st: Radio.Station, from: List<Radio.Station> = emptyList()): String? {
        val u = ui ?: return tr("Open Layby on the car screen first")
        return u.playRadio(st, from)
    }

    fun openFromPhone(url: String, desktop: Boolean): String? {
        val u = ui ?: return tr("Open Layby on the car screen first")
        if (isDriving) return tr("When parked")
        if (!Tiles.on(u.context, "x:streaming") && Sites.forUrl(u.context, url) != null) return tr("Turned off in Sections")
        onPhoneOpen?.invoke()
        u.open(url, desktop)
        return null
    }

    /** 6.0: a Free TV channel picked on the phone opens on the car (parked only); not counted as a streaming service. */
    fun openFreeTvFromPhone(ch: FreeTv.Channel): String? {
        val u = ui ?: return tr("Open Layby on the car screen first")
        if (isDriving) return tr("When parked")
        if (!Tiles.on(u.context, "x:freetv")) return tr("Turned off in Sections")
        onPhoneOpen?.invoke()
        u.openFreeTv(ch)
        return null
    }

    // ---------- speed ----------

    /** m/s, or null if the car doesn't report speed. */
    /** The car's last reported speed in m/s (null = the car doesn't say), for Spaceship mode. */
    var lastSpeed: Float? = null
        private set
    /** When the car last sent its speed (SystemClock.elapsedRealtime), 0 = never. */
    @Volatile var lastSpeedAt = 0L
        private set
    /** The car's speed if it arrived in the last 3 s, else null (then Spaceship mode falls back to GPS). */
    fun freshCarSpeed(): Float? = lastSpeed?.takeIf { android.os.SystemClock.elapsedRealtime() - lastSpeedAt < 3000 }
    /** Set by the car session: asks for the phone's location (GPS speed and weather in Spaceship mode), then runs the callback if granted. */
    var requestLocation: ((() -> Unit) -> Unit)? = null
    /** From the car, where it shares them (else null): odometer, fuel/battery %, range left. */
    var odometerMeters: Float? = null
    var energyPercent: Float? = null
    var rangeMeters: Float? = null

    fun setSpeed(metersPerSecond: Float?) {
        lastSpeed = metersPerSecond
        lastSpeedAt = if (metersPerSecond != null) android.os.SystemClock.elapsedRealtime() else 0L
        if (metersPerSecond == null) carSharesSpeed = false else carSharesSpeed = true
        evaluateDriving()
    }

    // ---------- driving state (the picture is hidden while moving) ----------
    // Sources: the car's speed, and the phone's GPS as a backup when location is already allowed.
    // Moving if either says so. Back to "parked" only on a fresh reading that says stopped: a car that
    // stops sending its speed never unlocks the picture by itself. With no source at all (the car doesn't
    // share speed and no location), video stays allowed with the "watch only when parked" note (owner's choice).

    /** Whether the car has said it shares speed (false = it doesn't, or the permission was refused). */
    private var carSharesSpeed = false
    private var appContext: Context? = null
    private var gpsStarted = false
    private val watch = object : Runnable {
        private var n = 0
        override fun run() {
            evaluateDriving()
            if (++n % 60 == 0) appContext?.let { Perf.save(it) } // once a minute: kept for the performance report
            if (n % 60 == 1) appContext?.let { c -> ui?.setNight(Night.isNight(c)) } // night mode, checked every minute
            if (n % 60 == 30) appContext?.let { c -> radioTick(c) }
            handler.postDelayed(this, 1000)
        }
    }

    private fun startDrivingWatch(c: Context) {
        appContext = c.applicationContext
        watchStartedAt = SystemClock.elapsedRealtime()
        // Back within a minute of a drop while moving (a wireless Android Auto hiccup): still driving until a
        // fresh reading says stopped.
        if (carryDriving && watchStartedAt - releasedAt < 60_000) driving = true
        carryDriving = false
        // GPS backup only if location is already allowed: no new permission request for this.
        if (!gpsStarted && CockpitData.hasLocation(c)) { CockpitData.start(c.applicationContext, weather = false); gpsStarted = true }
        handler.removeCallbacks(watch); handler.post(watch)
    }

    /** Team radio, about once a minute while an F1 cockpit is on the car screen. */
    private fun radioTick(c: Context) {
        val u = ui ?: return
        if (!u.cockpitOnScreen || !TeamRadio.f1Look(c)) return
        val w = CockpitData.weather
        val trip = u.cockpitTripKm.let { if (Prefs.miles(c)) it * 0.621371 else it }
        TeamRadio.tick(c, energyPercent, if (sessionStart > 0) (System.currentTimeMillis() - sessionStart) / 60000 else 0,
            trip, (w?.precipMm ?: 0.0) > 0.2)
    }

    private fun stopDrivingWatch() {
        handler.removeCallbacks(watch)
        if (gpsStarted) { CockpitData.stop(weather = false); gpsStarted = false }
    }

    private fun evaluateDriving() {
        // The rule itself lives in core.CarSafety (tested there); the GPS gets a few seconds to warm up first.
        val warming = gpsStarted && SystemClock.elapsedRealtime() - watchStartedAt < 15_000
        val v = app.layby.core.CarSafety.evaluate(
            app.layby.core.CarSafety.Reading(freshCarSpeed(), CockpitData.freshGpsSpeed(), carSharesSpeed, warming), driving)
        driving = v.driving
        speedUnknown = v.speedUnknown
        applyDriving() // only touches a car screen whose state differs (the parked app and the car screen both)
        if (isDriving) removePointer() // the phone's touchpad is for when you're parked
    }

    /** Where the car is, for every screen that needs to know (5.0). */
    val parkState: app.layby.core.ParkState
        get() = app.layby.core.CarSafety.state(ui != null, isDriving, speedUnknown && !pretendDriving)

    /** Developer menu: what Layby knows about the car right now, in plain lines. */
    fun debugState(): String = buildString {
        val kmh = { v: Float? -> v?.let { "%.1f km/h".format(it * 3.6f) } ?: "none" }
        appendLine("Car on Android Auto: " + if (ui != null) "yes" else "no")
        appendLine("Driving: $driving" + if (pretendDriving) " (pretending)" else "")
        appendLine("Park state: $parkState")
        appendLine("Speed unknown: $speedUnknown")
        appendLine("Car shares its speed: $carSharesSpeed")
        appendLine("Car speed: " + kmh(freshCarSpeed()))
        appendLine("Phone GPS speed: " + kmh(CockpitData.freshGpsSpeed()))
        appendLine("GPS on: $gpsStarted")
        append("Visible area: " + (visibleArea?.toShortString() ?: "whole screen"))
    }

    /**
     * Brings every car screen in line: the car-display activity and the presentation behind it. Each is updated
     * only when its state differs, so this can run on every speed sample.
     */
    fun applyDriving() {
        val d = isDriving
        val unknown = speedUnknown && !pretendDriving
        listOfNotNull(activityUi, presentation?.uiOrNull).distinct().forEach { u ->
            if (u.drivingShown != d) u.setDriving(d)
            u.setSpeedUnknown(unknown)
        }
    }

    // ---------- touch ----------
    // Android Auto gives us taps (x, y) and scroll distances, but not where a drag starts.
    // A scroll therefore starts where you last tapped.

    private var anchorX = 0f
    private var anchorY = 0f
    private var dragging = false
    private var dragDown = 0L
    private var dragX = 0f
    private var dragY = 0f
    private var dragMoved = 0f
    private val endDrag = Runnable { finishDrag() }

    // ---------- knob (cars without a touchscreen) ----------
    // In Android Auto's move mode (the car's "pan" button), the knob's nudges arrive as scrolls and its
    // turning as zoom: both move Layby's highlight instead (see CarFocus).

    /** True while the car is in move (pan) mode. */
    var panMode = false
        set(v) { field = v; if (v) CarFocus.show() }
    private var lastNudge = 0L
    private var lastTurn = 0L

    fun focusMove(dir: String) = CarFocus.move(dir)
    fun focusSelect() = CarFocus.select()

    private fun knobNudge(dx: Float, dy: Float) {
        val now = SystemClock.uptimeMillis()
        if (now - lastNudge < 220 || (abs(dx) < 1f && abs(dy) < 1f)) return
        lastNudge = now
        CarFocus.move(if (abs(dx) > abs(dy)) (if (dx > 0) "right" else "left") else (if (dy > 0) "down" else "up"))
    }

    /** A tap that comes from Layby itself (opening what the knob highlighted). */
    fun tapAt(x: Float, y: Float) = touch(x, y)

    fun onClick(x: Float, y: Float) {
        if (panMode) { CarFocus.select(); return } // the knob's press in move mode
        CarFocus.clear() // a real touch: the highlight goes away
        touch(x, y)
    }

    /**
     * Computer versions of sites (Prime Video and others) show their player's buttons (pause, skip, audio
     * language) only while the mouse moves over the picture, and pause on a click: with taps alone the
     * buttons never appeared (testers). Every tap on those pages first moves an invisible mouse there; a tap
     * on the bare picture of a playing video only does that, so the buttons show without pausing. Tapping
     * the picture again within a few seconds is a normal click (pause).
     */
    private var lastWake = 0L

    private fun touch(x: Float, y: Float) {
        val u = ui
        if (u != null && activityUi == null && u.webFront && u.webDesktop && u.web.width > 0 && u.web.height > 0) {
            hover(x, y)
            val now = SystemClock.uptimeMillis()
            if (now - lastWake > 2500) {
                val loc = IntArray(2); u.web.getLocationInWindow(loc)
                val fx = (x - loc[0]) / u.web.width; val fy = (y - loc[1]) / u.web.height
                if (fx in 0f..1f && fy in 0f..1f) {
                    u.web.evaluateJavascript(Js.onPlayingVideo(fx, fy)) { r ->
                        if (r == "true") { lastWake = SystemClock.uptimeMillis(); finishDrag(); anchorX = x; anchorY = y; tapRipple(x, y) } else realTap(x, y)
                    }
                    return
                }
            }
        }
        realTap(x, y)
    }

    /** An invisible mouse moving to this spot (a small wiggle, so the page sees movement). */
    private fun hover(x: Float, y: Float) {
        val root = presentation?.window?.decorView ?: return
        val props = arrayOf(MotionEvent.PointerProperties().apply { id = 0; toolType = MotionEvent.TOOL_TYPE_MOUSE })
        val t = SystemClock.uptimeMillis()
        for ((i, dx) in listOf(-2f, 0f).withIndex()) {
            val c = arrayOf(MotionEvent.PointerCoords().apply { this.x = x + dx; this.y = y; pressure = 0f; size = 1f })
            val ev = MotionEvent.obtain(t, t + i, MotionEvent.ACTION_HOVER_MOVE, 1, props, c, 0, 0, 1f, 1f, 0, 0, InputDevice.SOURCE_MOUSE, 0)
            try { root.dispatchGenericMotionEvent(ev) } catch (_: Exception) {}
            ev.recycle()
        }
    }

    private fun realTap(x: Float, y: Float) {
        finishDrag()
        anchorX = x; anchorY = y
        tapRipple(x, y) // the car screen can't vibrate: a quick ring shows the tap landed
        val down = SystemClock.uptimeMillis()
        downKind = "tap"
        send(MotionEvent.ACTION_DOWN, x, y, down)
        handler.postDelayed({ send(MotionEvent.ACTION_UP, x, y, down) }, 40)
    }

    /** Car screens report small scroll steps: a little more distance makes lists and pages feel less sluggish. */
    private const val SCROLL_GAIN = 1.3f
    private var lastMoveAt = 0L
    private var lastDx = 0f
    private var lastDy = 0f

    fun onScroll(distanceX: Float, distanceY: Float) {
        if (panMode) { knobNudge(distanceX, distanceY); return }
        drag(distanceX, distanceY)
    }

    private fun drag(distanceX: Float, distanceY: Float) {
        if (!dragging) {
            dragging = true
            dragDown = SystemClock.uptimeMillis()
            // Some screens say where a swipe should go (e.g. the Spotify song list), whatever was tapped last.
            val t = ui?.scrollTarget(anchorX, anchorY)
            dragX = t?.x ?: anchorX; dragY = t?.y ?: anchorY; dragMoved = 0f
            downKind = "swipe"
            send(MotionEvent.ACTION_DOWN, dragX, dragY, dragDown)
        }
        lastDx = distanceX * SCROLL_GAIN; lastDy = distanceY * SCROLL_GAIN
        dragX -= lastDx
        dragY -= lastDy
        dragMoved += abs(distanceX) + abs(distanceY)
        lastMoveAt = SystemClock.uptimeMillis()
        send(MotionEvent.ACTION_MOVE, dragX, dragY, dragDown, lastMoveAt)
        handler.removeCallbacks(endDrag)
        handler.postDelayed(endDrag, 80)
    }

    /** A fast swipe: let the list or page keep going, like a flick on a phone. */
    fun onFling(velocityX: Float, velocityY: Float) {
        if (panMode || !dragging) return
        handler.removeCallbacks(endDrag)
        // Two quick steps in the swipe's direction teach the page the speed, then the finger lifts.
        var t = lastMoveAt
        for (k in 1..2) {
            t += 8
            dragX += velocityX * 0.008f; dragY += velocityY * 0.008f
            send(MotionEvent.ACTION_MOVE, dragX, dragY, dragDown, t)
        }
        dragging = false
        send(MotionEvent.ACTION_UP, dragX, dragY, dragDown, t + 4)
    }

    fun onScale(factor: Float) {
        if (panMode) {
            val now = SystemClock.uptimeMillis()
            if (factor == 1f || now - lastTurn < 90) return
            lastTurn = now
            CarFocus.move(if (factor > 1f) "next" else "prev")
            return
        }
        ui?.web?.zoomBy(factor.coerceIn(0.5f, 2f))
    }

    private fun finishDrag() {
        if (!dragging) return
        dragging = false
        handler.removeCallbacks(endDrag)
        // A tiny movement must not count as a tap.
        if (dragMoved < 12f) { send(MotionEvent.ACTION_CANCEL, dragX, dragY, dragDown); return }
        // Lift the finger right after the last move (not when the timer ran), so a swipe keeps its momentum.
        val t = lastMoveAt + 12
        dragX -= lastDx * 0.5f; dragY -= lastDy * 0.5f
        send(MotionEvent.ACTION_MOVE, dragX, dragY, dragDown, t)
        send(MotionEvent.ACTION_UP, dragX, dragY, dragDown, t + 4)
    }

    // ---------- touchpad on the phone (issue #42) ----------
    // The phone's TouchpadActivity moves a pointer drawn over the car screen; a tap there taps where the pointer is.
    // Parked only: while driving every call is ignored and the pointer goes away.

    private var pointerX = -1f
    private var pointerY = -1f
    private var pointerDot: android.graphics.drawable.GradientDrawable? = null
    private var pointerHost: java.lang.ref.WeakReference<View>? = null
    private val hidePointer = Runnable { removePointer() }

    /** Car pixels per phone pixel: the pad's width covers a bit more than the car screen's width. */
    private fun padScale(root: View, padWidth: Int) = root.width * 1.4f / padWidth.coerceAtLeast(1)

    private fun pointerRoot(): View? {
        if (isDriving || activityUi != null) { removePointer(); return null }
        val root = presentation?.window?.decorView ?: return null
        return root.takeIf { it.width > 0 && it.height > 0 }
    }

    /** Moves the pointer by a finger movement on the phone's pad (phone pixels). False when there's no car screen or it's driving. */
    fun pointerMove(dx: Float, dy: Float, padWidth: Int): Boolean {
        val root = pointerRoot() ?: return false
        val s = padScale(root, padWidth)
        if (pointerX < 0) { pointerX = root.width / 2f; pointerY = root.height / 2f }
        pointerX = (pointerX + dx * s).coerceIn(0f, root.width - 1f)
        pointerY = (pointerY + dy * s).coerceIn(0f, root.height - 1f)
        drawPointer(root)
        if (ui?.webFront == true) hover(pointerX, pointerY) // computer versions of sites show their buttons on mouse movement
        return true
    }

    /** Taps where the pointer is. */
    fun pointerTap(): Boolean {
        val root = pointerRoot() ?: return false
        if (pointerX < 0) { pointerX = root.width / 2f; pointerY = root.height / 2f }
        drawPointer(root)
        CarFocus.clear()
        touch(pointerX, pointerY)
        return true
    }

    /** Two fingers on the pad: the page under the pointer follows them. */
    fun pointerScroll(dx: Float, dy: Float, padWidth: Int): Boolean {
        val root = pointerRoot() ?: return false
        val s = padScale(root, padWidth)
        if (pointerX < 0) { pointerX = root.width / 2f; pointerY = root.height / 2f }
        if (!dragging) { anchorX = pointerX; anchorY = pointerY }
        drawPointer(root)
        drag(-dx * s / SCROLL_GAIN, -dy * s / SCROLL_GAIN)
        return true
    }

    private fun drawPointer(root: View) {
        val d = pointerDot ?: android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.OVAL
            setColor(0xEEFFFFFF.toInt()); setStroke((root.resources.displayMetrics.density * 2.5f).toInt(), 0xFF1565C0.toInt())
        }.also { pointerDot = it }
        if (pointerHost?.get() !== root) {
            pointerHost?.get()?.overlay?.remove(d)
            root.overlay.add(d); pointerHost = java.lang.ref.WeakReference(root)
        }
        val r = root.resources.displayMetrics.density * 9
        d.setBounds((pointerX - r).toInt(), (pointerY - r).toInt(), (pointerX + r).toInt(), (pointerY + r).toInt())
        root.invalidate()
        handler.removeCallbacks(hidePointer)
        handler.postDelayed(hidePointer, 6000)
    }

    /** Hides the pointer (it comes back where it was on the next movement). */
    fun removePointer() {
        handler.removeCallbacks(hidePointer)
        val d = pointerDot ?: return
        pointerHost?.get()?.let { it.overlay.remove(d); it.invalidate() }
        pointerHost = null
    }

    private fun tapRipple(x: Float, y: Float) {
        val root = presentation?.window?.decorView ?: return
        val d = android.graphics.drawable.GradientDrawable().apply {
            shape = android.graphics.drawable.GradientDrawable.OVAL
            setColor(0x00FFFFFF); setStroke((root.resources.displayMetrics.density * 3).toInt(), 0xCCFFFFFF.toInt())
        }
        root.overlay.add(d)
        android.animation.ValueAnimator.ofFloat(0f, 1f).apply {
            duration = 260
            addUpdateListener { a ->
                val f = a.animatedValue as Float
                val r = (18 + 30 * f) * root.resources.displayMetrics.density
                d.setBounds((x - r).toInt(), (y - r).toInt(), (x + r).toInt(), (y + r).toInt())
                d.alpha = ((1f - f) * 255).toInt()
            }
            addListener(object : android.animation.AnimatorListenerAdapter() {
                override fun onAnimationEnd(a: android.animation.Animator) { root.overlay.remove(d) }
            })
            start()
        }
    }

    private fun send(action: Int, x: Float, y: Float, downTime: Long, at: Long = SystemClock.uptimeMillis()) {
        val root = presentation?.window?.decorView ?: return
        val ev = MotionEvent.obtain(downTime, at, action, x, y, 0)
        ev.source = InputDevice.SOURCE_TOUCHSCREEN
        val taken = root.dispatchTouchEvent(ev)
        ev.recycle()
        if (action == MotionEvent.ACTION_DOWN && CarLog.watchingTaps())
            CarLog.tap(root.context, "$downKind ${x.toInt()},${y.toInt()} ${if (taken) "taken by" else "NOT taken, under it"}: ${viewAt(root, x, y)}")
    }

    /** For the diary: whether the last finger-down was a tap or the start of a swipe. */
    private var downKind = "tap"

    /** For the diary: the innermost visible view under a point (its type and label), to see what a tap landed on. */
    private fun viewAt(root: View, x: Float, y: Float): String {
        var v: View = root
        val loc = IntArray(2)
        while (true) {
            val g = v as? android.view.ViewGroup ?: break
            val child = (g.childCount - 1 downTo 0).map { g.getChildAt(it) }.firstOrNull { ch ->
                ch.visibility == View.VISIBLE && ch.alpha > 0f && run { ch.getLocationInWindow(loc); x >= loc[0] && x < loc[0] + ch.width && y >= loc[1] && y < loc[1] + ch.height }
            } ?: break
            v = child
        }
        val name = v.javaClass.simpleName
        val label = (v.contentDescription ?: (v as? android.widget.TextView)?.text)?.toString()?.take(24)
        return name + (label?.let { " \"$it\"" } ?: "") + if (v.isClickable) " (clickable)" else ""
    }
}
