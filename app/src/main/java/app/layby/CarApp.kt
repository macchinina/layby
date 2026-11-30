package app.layby

import android.content.Intent
import android.content.pm.PackageManager
import androidx.activity.OnBackPressedCallback
import androidx.car.app.AppManager
import androidx.car.app.CarAppService
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.car.app.SurfaceCallback
import androidx.car.app.SurfaceContainer
import androidx.car.app.hardware.CarHardwareManager
import androidx.car.app.hardware.common.CarValue
import androidx.car.app.hardware.common.OnCarDataAvailableListener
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
    override fun onCreateSession(): Session { CrashLog.install(this); AdBlock.init(this); return CarHubSession() }
}

class CarHubSession : Session() {
    override fun onCreateScreen(intent: Intent): Screen = BrowserScreen(carContext)
}

class BrowserScreen(carContext: CarContext) : Screen(carContext), SurfaceCallback {

    private var speedListener: OnCarDataAvailableListener<Speed>? = null

    init {
        carContext.getCarService(AppManager::class.java).setSurfaceCallback(this)
        CarController.leaveApp = { carContext.finishCarApp() }
        CarController.openKeyboard = { screenManager.push(TypeScreen(carContext)) }
        carContext.onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() { CarController.back() }
        })
        lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onDestroy(owner: LifecycleOwner) {
                stopSpeed()
                CarController.leaveApp = null
                CarController.openKeyboard = null
                CarController.release()
            }
        })
        startSpeedWithPermission()
    }

    override fun onGetTemplate(): Template {
        fun act(title: String, onClick: () -> Unit) =
            Action.Builder().setTitle(title).setOnClickListener { onClick() }.build()

        // Android Auto requires at least one button here; the real controls are in CarHub's own sidebar.
        val strip = ActionStrip.Builder()
            .addAction(act("⌂") { CarController.home() })
            .build()

        return NavigationTemplate.Builder()
            .setActionStrip(strip)
            .setMapActionStrip(ActionStrip.Builder().addAction(Action.PAN).build())
            .setPanModeListener { }
            .build()
    }

    // ---------- surface ----------
    override fun onSurfaceAvailable(surfaceContainer: SurfaceContainer) =
        CarController.attachSurface(carContext, surfaceContainer)

    override fun onSurfaceDestroyed(surfaceContainer: SurfaceContainer) = CarController.detachSurface()
    override fun onClick(x: Float, y: Float) = CarController.onClick(x, y)
    override fun onScroll(distanceX: Float, distanceY: Float) = CarController.onScroll(distanceX, distanceY)
    override fun onScale(focusX: Float, focusY: Float, scaleFactor: Float) = CarController.onScale(scaleFactor)

    // ---------- speed (to hide the picture while moving) ----------
    private fun startSpeedWithPermission() {
        val perm = "com.google.android.gms.permission.CAR_SPEED"
        if (ContextCompat.checkSelfPermission(carContext, perm) == PackageManager.PERMISSION_GRANTED) {
            startSpeed()
        } else {
            try {
                carContext.requestPermissions(listOf(perm)) { granted, _ ->
                    if (granted.contains(perm)) startSpeed() else CarController.setSpeed(null)
                }
            } catch (e: Exception) {
                CarController.setSpeed(null)
            }
        }
    }

    private fun startSpeed() {
        try {
            val info = carContext.getCarService(CarHardwareManager::class.java).carInfo
            val l = OnCarDataAvailableListener<Speed> { s ->
                val v = s.displaySpeedMetersPerSecond.takeIf { it.status == CarValue.STATUS_SUCCESS }?.value
                    ?: s.rawSpeedMetersPerSecond.takeIf { it.status == CarValue.STATUS_SUCCESS }?.value
                CarController.setSpeed(v)
            }
            info.addSpeedListener(ContextCompat.getMainExecutor(carContext), l)
            speedListener = l
        } catch (e: Exception) {
            CarController.setSpeed(null)
        }
    }

    private fun stopSpeed() {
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
            .setSearchHint("Text, web address or search")
            .setItemList(ItemList.Builder().setNoItemsMessage("Press search on the keyboard to send").build())
            .build()
}
