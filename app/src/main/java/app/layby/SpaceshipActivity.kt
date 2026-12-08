package app.layby

import android.os.Bundle
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat

/** Spaceship mode on the phone: the same cockpit as on the car, full screen. */
class SpaceshipActivity : AppCompatActivity() {
    private lateinit var view: SpaceshipView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (!Premium.shipIncluded(this)) {
            android.widget.Toast.makeText(this, tr("Spaceship mode is part of Layby Premium."), android.widget.Toast.LENGTH_LONG).show()
            startActivity(android.content.Intent(this, PremiumActivity::class.java).putExtra("thanks", true)); finish(); return
        }
        supportActionBar?.hide()
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        WindowInsetsControllerCompat(window, window.decorView).apply {
            hide(WindowInsetsCompat.Type.systemBars())
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        }
        view = SpaceshipView(this)
        setContentView(view)
    }

    override fun onResume() { super.onResume(); view.setActive(true) }
    override fun onPause() { view.setActive(false); super.onPause() }
}
