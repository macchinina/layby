package app.layby

import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.OnBackPressedCallback
import androidx.car.app.AppManager
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.CarToast
import androidx.car.app.Screen
import androidx.car.app.ScreenManager
import androidx.car.app.constraints.ConstraintManager
import androidx.car.app.model.CarIcon
import androidx.car.app.model.ListTemplate
import androidx.car.app.model.Row
import androidx.core.graphics.drawable.IconCompat
import app.layby.tv.Epg
import app.layby.tv.TvRepo
import androidx.car.app.Session
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.hardware.CarHardwareManager
import androidx.car.app.hardware.common.CarValue
import androidx.car.app.hardware.common.OnCarDataAvailableListener
import androidx.car.app.hardware.info.EnergyLevel
import androidx.car.app.hardware.info.Mileage
import androidx.car.app.hardware.info.Speed
import androidx.car.app.model.Action
import androidx.car.app.model.ActionStrip
import androidx.car.app.model.ItemList
import androidx.car.app.model.SearchTemplate
import androidx.car.app.model.Template
import androidx.car.app.navigation.model.NavigationTemplate
import androidx.car.app.validation.HostValidator
import androidx.core.content.ContextCompat
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

class CarHubService : CarAppService() {
    // Personal sideloaded app: accept any Android Auto host.
    override fun createHostValidator(): HostValidator = HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
    override fun onCreateSession(): Session { CrashLog.install(this); AdBlock.init(this); Vpn.init(this); return CarHubSession() }
    // Cars that offer the screen behind the steering wheel ask for a second session for it.
    override fun onCreateSession(info: androidx.car.app.SessionInfo): Session =
        if (info.displayType == androidx.car.app.SessionInfo.DISPLAY_TYPE_CLUSTER) ClusterSession() else onCreateSession()
}

class CarHubSession : Session() {
    // Simple controls (cars with a knob) now open Layby's normal car screen, with a highlight the knob moves;
    // Android Auto's own lists stay one button away (the menu button).
    override fun onCreateScreen(intent: Intent): Screen = BrowserScreen(carContext, simple = Prefs.simpleControls(carContext))
}

class BrowserScreen(carContext: CarContext, private val simple: Boolean = false) : Screen(carContext), SurfaceCallback {

    private var speedListener: OnCarDataAvailableListener<Speed>? = null
    private var mileageListener: OnCarDataAvailableListener<Mileage>? = null
    private var energyListener: OnCarDataAvailableListener<EnergyLevel>? = null

    init {
        CarController.claim(this)
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(this)
        CarController.leaveApp = { carContext.finishCarApp() }
        CarController.openKeyboard = { try { screenManager.push(TypeScreen(carContext)) } catch (_: Exception) {} } // screen already gone
        carContext.onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { CarController.back() }
        })
        if (simple) CarController.onPhoneOpen = {
            // A link sent from the phone: show the play screen, whatever menu was open.
            CarController.simpleKind = "web"
            try { screenManager.popToRoot(); invalidate() } catch (_: Exception) {}
        }
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                stopSpeed()
                // A newer car screen may already have taken over (reconnected while Layby was running):
                // then its picture and buttons are left alone.
                if (!CarController.isOwner(this@BrowserScreen)) return
                CarController.leaveApp = null
                CarController.openKeyboard = null
                CarController.requestLocation = null
                if (simple) CarController.onPhoneOpen = null
                CarController.releaseBy(this@BrowserScreen)
            }
        })
        startSpeedWithPermission()
        CarController.requestLocation = { granted -> askLocation(granted) }
    }

    private var tipShown = false

    private fun openMenu() { try { screenManager.push(SimpleHomeScreen(carContext)) } catch (_: Exception) {} }

    /**
     * Simple controls (knob or touchpad): Layby's normal screen with a highlight. ▲ ▼ ◀ ▶ move it a row or an
     * item at a time, ✓ opens what's highlighted, the menu button opens Android Auto's own lists. Turning the
     * knob only goes from button to button, so in move mode (the four-arrow pan button) turning moves the
     * highlight itself, nudging moves it up, down, left or right, and pressing opens.
     */
    private fun simpleTemplate(): Template {
        fun act(icon: Int, onClick: () -> Unit) = Action.Builder()
            .setIcon(CarIcon.Builder(IconCompat.createWithResource(carContext, icon)).build())
            .setOnClickListener { onClick() }.build()
        val strip = ActionStrip.Builder()
            .addAction(act(R.drawable.ic_focus_select) { CarController.focusSelect() })
            .addAction(act(R.drawable.ic_focus_up) { CarController.focusMove("up") })
            .addAction(act(R.drawable.ic_focus_down) { CarController.focusMove("down") })
            .addAction(act(R.drawable.ms_list) { openMenu() })
            .build()
        val map = ActionStrip.Builder()
            .addAction(Action.PAN)
            .addAction(act(R.drawable.ic_focus_left) { CarController.focusMove("left") })
            .addAction(act(R.drawable.ic_focus_right) { CarController.focusMove("right") })
            .addAction(act(R.drawable.ic_home) { CarController.home() })
            .build()
        if (!tipShown) {
            tipShown = true
            try { CarToast.makeText(carContext, tr("Knob tip: choose the move button (four arrows) and press it, then turn the knob to move the highlight and press to open."), CarToast.LENGTH_LONG).show() } catch (_: Exception) {}
        }
        return NavigationTemplate.Builder().setActionStrip(strip).setMapActionStrip(map)
            .setPanModeListener { CarController.panMode = it }.build()
    }

    override fun onGetTemplate(): Template {
        if (simple) return simpleTemplate()
        fun act(title: String, onClick: () -> Unit) =
            Action.Builder().setTitle(title).setOnClickListener { onClick() }.build()

        // Android Auto requires at least one button here; the real controls are in CarHub's own sidebar.
        val strip = ActionStrip.Builder()
            .addAction(act("⌂") { CarController.home() })
            .build()

        return NavigationTemplate.Builder()
            .setActionStrip(strip)
            .setMapActionStrip(ActionStrip.Builder().addAction(Action.PAN).build())
            .setPanModeListener { CarController.panMode = it } // a knob in move mode moves Layby's highlight
            .build()
    }

    // ---------- surface ----------
    override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) {
        CarController.claim(this)
        CarController.attachSurface(carContext, surfaceContainer)
    }

    override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) {
        if (CarController.isOwner(this)) CarController.detachSurface()
    }
    /** Android Auto covers part of the screen (a side panel with the media card or a widget): fit inside the rest. */
    override fun onVisibleAreaChanged(visibleArea: android.graphics.Rect) = CarController.setVisibleArea(visibleArea)

    override fun onClick(x: Float, y: Float) = CarController.onClick(x, y)
    override fun onScroll(distanceX: Float, distanceY: Float) = CarController.onScroll(distanceX, distanceY)
    override fun onScale(focusX: Float, focusY: Float, scaleFactor: Float) = CarController.onScale(scaleFactor)
    override fun onFling(velocityX: Float, velocityY: Float) = CarController.onFling(velocityX, velocityY)

    // ---------- speed (to hide the picture while moving) ----------
    private fun startSpeedWithPermission() {
        val perm = "com.google.android.gms.permission.CAR_SPEED"
        // For Spaceship mode's drive view: the car's odometer, and its fuel or battery level and range.
        val extra = listOf("com.google.android.gms.permission.CAR_MILEAGE", "com.google.android.gms.permission.CAR_FUEL")
        fun has(p: String) = ContextCompat.checkSelfPermission(carContext, p) == PackageManager.PERMISSION_GRANTED
        if (has(perm) && extra.all(::has)) {
            startSpeed(); startCarInfo()
        } else {
            try {
                carContext.requestPermissions(listOf(perm) + extra) { granted, _ ->
                    if (granted.contains(perm) || has(perm)) startSpeed() else CarController.setSpeed(null)
                    startCarInfo()
                }
            } catch (e: Exception) {
                if (has(perm)) startSpeed() else CarController.setSpeed(null)
            }
        }
    }

    /** Spaceship mode: GPS speed for cars that don't share theirs, and the local weather. Asked only when it opens. */
    private fun askLocation(granted: () -> Unit) {
        val perms = listOf(android.Manifest.permission.ACCESS_FINE_LOCATION, android.Manifest.permission.ACCESS_COARSE_LOCATION)
        if (perms.any { ContextCompat.checkSelfPermission(carContext, it) == PackageManager.PERMISSION_GRANTED }) { granted(); return }
        try { carContext.requestPermissions(perms) { ok, _ -> if (ok.isNotEmpty()) granted() } } catch (_: Exception) {}
    }

    private fun startSpeed() {
        try {
            val info = carContext.getCarService(CarHardwareManager::class.java).carInfo
            val l = OnCarDataAvailableListener<Speed> { s ->
                val v = s.displaySpeedMetersPerSecond.takeIf { it.status == CarValue.STATUS_SUCCESS }?.value
                    ?: s.rawSpeedMetersPerSecond.takeIf { it.status == CarValue.STATUS_SUCCESS }?.value
                if (CarController.isOwner(this@BrowserScreen)) CarController.setSpeed(v)
            }
            info.addSpeedListener(ContextCompat.getMainExecutor(carContext), l)
            speedListener = l
        } catch (e: Exception) {
            CarController.setSpeed(null)
        }
    }

    /** Odometer and energy (fuel or battery) where the car shares them; silently nothing otherwise. */
    private fun startCarInfo() {
        val info = try { carContext.getCarService(CarHardwareManager::class.java).carInfo } catch (e: Exception) { return }
        val ex = ContextCompat.getMainExecutor(carContext)
        try {
            val m = OnCarDataAvailableListener<Mileage> { d ->
                d.odometerMeters.takeIf { it.status == CarValue.STATUS_SUCCESS }?.value?.let { CarController.odometerMeters = it }
            }
            info.addMileageListener(ex, m); mileageListener = m
        } catch (_: Exception) {}
        try {
            val e = OnCarDataAvailableListener<EnergyLevel> { d ->
                (d.fuelPercent.takeIf { it.status == CarValue.STATUS_SUCCESS }?.value
                    ?: d.batteryPercent.takeIf { it.status == CarValue.STATUS_SUCCESS }?.value)?.let { CarController.energyPercent = it }
                d.rangeRemainingMeters.takeIf { it.status == CarValue.STATUS_SUCCESS }?.value?.let { CarController.rangeMeters = it }
            }
            info.addEnergyLevelListener(ex, e); energyListener = e
        } catch (_: Exception) {}
    }

    private fun stopSpeed() {
        try {
            val info = carContext.getCarService(CarHardwareManager::class.java).carInfo
            mileageListener?.let { info.removeMileageListener(it) }
            energyListener?.let { info.removeEnergyLevelListener(it) }
        } catch (_: Exception) {}
        mileageListener = null; energyListener = null
        val l = speedListener ?: return
        try { carContext.getCarService(CarHardwareManager::class.java).carInfo.removeSpeedListener(l) } catch (_: Exception) {}
        speedListener = null
    }
}

/** Android Auto keyboard: types into the field you tapped, or opens a web address / search. */
class TypeScreen(carContext: CarContext) : Screen(carContext) {
    override fun onGetTemplate(): Template =
        SearchTemplate.Builder(object : SearchTemplate.SearchCallback {
            override fun onSearchTextChanged(searchText: String) {}
            override fun onSearchSubmitted(searchText: String) {
                CarController.typeText(searchText)
                screenManager.pop()
            }
        })
            .setHeaderAction(Action.BACK)
            .setShowKeyboardByDefault(true)
            .setSearchHint(tr("Text, web address or search"))
            .setItemList(ItemList.Builder().setNoItemsMessage(tr("Press search on the keyboard to send")).build())
            .build()
}

// ---------- Simple controls: Android Auto's own lists, for cars with a knob or touchpad instead of a touchscreen ----------

/** How many rows this car shows in a list (it differs per car). */
private fun listLimit(c: CarContext): Int {
    val n = try {
        c.getCarService(ConstraintManager::class.java).getContentLimit(ConstraintManager.CONTENT_LIMIT_TYPE_LIST)
    } catch (e: Exception) { 6 }
    return n.coerceAtLeast(1)
}

private fun rowIcon(c: CarContext, res: Int) = CarIcon.Builder(IconCompat.createWithResource(c, res)).build()

/** Sends the choice to the picture and goes back to the play screen underneath. */
private fun Screen.simplePlay(kind: String, action: (CarUi) -> Unit) {
    CarController.simpleKind = kind
    CarController.whenUi(action)
    try { screenManager.popToRoot() } catch (_: Exception) {}
}

/** The menu: your streaming services, Live TV, Phone videos and Spotify. Games and Spaceship mode need a touchscreen. */
class SimpleHomeScreen(carContext: CarContext) : Screen(carContext) {
    override fun onGetTemplate(): Template {
        val c = carContext
        val sites = Sites.load(c)
        val list = ItemList.Builder().setNoItemsMessage(tr("Add your services in Layby on your phone."))
        fun row(title: String, icon: Int, browsable: Boolean = false, onClick: () -> Unit) = Row.Builder()
            .setTitle(title.ifBlank { "Layby" }).setImage(rowIcon(c, icon)).setBrowsable(browsable).setOnClickListener { onClick() }.build()
        val rows = ArrayList<Row>()
        for (t in Tiles.visible(c)) {
            if (t.key == "b:tv") {
                rows += row(tr("Live TV"), R.drawable.ic_tv, true) { screenManager.push(SimpleTvScreen(c)) }
            } else if (t.key == "b:videos") {
                rows += row(tr("Phone videos"), R.drawable.ms_video, true) { screenManager.push(SimpleVideosScreen(c)) }
            } else if (t.key == "b:spotify") {
                if (Spotify.isInstalled(c)) rows += row(tr(t.label), R.drawable.ms_music) { simplePlay("other") { it.showLyrics() } }
            } else if (t.key.startsWith("s:")) {
                val s = sites.firstOrNull { it.url == t.key.removePrefix("s:") } ?: continue
                rows += row(s.name, R.drawable.ms_web) {
                    simplePlay("web") { it.open(s) }
                }
            }
        }
        rows.take(listLimit(c)).forEach { list.addItem(it) }
        return ListTemplate.Builder().setTitle(tr("Layby")).setHeaderAction(Action.BACK).setSingleList(list.build()).build()
    }
}

/** Live TV: favourites first, then the channels watched last, then the rest, as many as the car shows. */
class SimpleTvScreen(carContext: CarContext) : Screen(carContext) {
    private val changed: () -> Unit = { invalidate() }

    init {
        TvRepo.addListener(changed)
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) { TvRepo.removeListener(changed) }
        })
        TvRepo.ensureLoaded(carContext)
    }

    override fun onGetTemplate(): Template {
        val c = carContext
        val t = ListTemplate.Builder().setTitle(tr("Live TV")).setHeaderAction(Action.BACK)
        val all = TvRepo.channels
        if (all.isEmpty() && TvRepo.loading) return t.setLoading(true).build()
        val byKey = all.associateBy { it.key }
        val chans = ((TvRepo.favourites(c) + TvRepo.recents(c)).mapNotNull { byKey[it] } + all).distinctBy { it.key }.take(listLimit(c))
        val keys = chans.map { it.key }
        val list = ItemList.Builder().setNoItemsMessage(tr("No channels yet. Add a TV playlist in Layby on your phone."))
        chans.forEach { ch ->
            val r = Row.Builder().setTitle(ch.name.ifBlank { tr("Live TV") })
            val now = try { Epg.now(ch)?.title } catch (e: Exception) { null }
            if (!now.isNullOrBlank()) r.addText(now)
            list.addItem(r.setOnClickListener { simplePlay("tv") { it.simplePlayTv(ch.key, keys) } }.build())
        }
        return t.setSingleList(list.build()).build()
    }
}

/** Phone videos, newest first, as many as the car shows. */
class SimpleVideosScreen(carContext: CarContext) : Screen(carContext) {
    private var videos: List<VideosView.Video>? = null

    init {
        val app = carContext.applicationContext
        Net.io.execute {
            val v = if (VideosView.hasAccess(app)) VideosView.load(app) else emptyList()
            Net.main.post { videos = v; invalidate() }
        }
    }

    override fun onGetTemplate(): Template {
        val c = carContext
        val t = ListTemplate.Builder().setTitle(tr("Phone videos")).setHeaderAction(Action.BACK)
        val vids = videos ?: return t.setLoading(true).build()
        val list = ItemList.Builder().setNoItemsMessage(
            if (VideosView.hasAccess(c)) tr("No videos saved on this phone yet.")
            else tr("On the phone, open Layby › Phone videos on the car and tap Allow, so Layby can show the videos saved on your phone."))
        vids.take(listLimit(c)).forEach { v ->
            val s = v.durationMs / 1000
            val r = Row.Builder().setTitle(v.name.ifBlank { "Video" })
            if (s > 0) r.addText(if (s >= 3600) "%d:%02d:%02d".format(s / 3600, s / 60 % 60, s % 60) else "%d:%02d".format(s / 60, s % 60))
            list.addItem(r.setOnClickListener { simplePlay("video") { it.simplePlayVideo(v.id) } }.build())
        }
        return t.setSingleList(list.build()).build()
    }
}
