package app.layby

import android.os.Bundle
import android.widget.LinearLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

/**
 * 6.0 (experimental): choose an OBD-II Bluetooth LE adapter and see what the car gives through it.
 * Nothing is sent anywhere; Layby only reads (see Obd).
 */
class ObdActivity : AppCompatActivity() {
    private lateinit var ui: PhoneUi
    private lateinit var col: LinearLayout
    private val found = LinkedHashMap<String, String>() // address -> name
    private var searching = false
    private val tick: Runnable = object : Runnable { override fun run() { if (!isFinishing) { render(); col.postDelayed(this, 1000) } } }

    private val ask = registerForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        // An empty answer (a second tap while Android is already asking) must not start the search again: it looped forever.
        if (r.isNotEmpty() && Obd.permitted(this)) search() else render()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = tr("OBD adapter")
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        ui = PhoneUi(this)
        col = ui.page()
        render()
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }
    override fun onResume() { super.onResume(); Obd.chosen(this)?.let { Obd.start(this) }; col.post(tick) }
    override fun onPause() {
        super.onPause(); col.removeCallbacks(tick); Obd.stopSearch(this)
        // Outside the car the adapter isn't needed: the car session starts it again.
        if (CarController.ui == null) Obd.stop()
    }

    private fun search() {
        if (!Obd.permitted(this)) { ask.launch(Obd.permissions()); return }
        found.clear(); searching = true; render()
        Obd.search(this, 12_000, { name, addr -> found[addr] = name; render() }) { searching = false; render() }
    }

    private fun f(v: Double?, unit: String, dec: Int = 0) = v?.let { "%.${dec}f".format(it) + unit } ?: "—"

    private fun render() {
        col.removeAllViews()
        col.addView(ui.note(tr("Experimental. A small OBD-II Bluetooth LE adapter in the car's diagnostic socket lets the cockpits show the engine's revs, coolant temperature, throttle and the battery voltage. Layby only reads: it never changes or clears anything in the car. The readings stay on your phone.")))

        val chosen = Obd.chosen(this)
        if (chosen != null) {
            val l = Obd.live
            col.addView(ui.section(Prefs.sp(this).getString(Obd.PREF_NAME, null) ?: tr("Your adapter")))
            val c = ui.card()
            ui.addRow(c, ui.row(null, l.status.ifBlank { tr("Not connected") }, tr("Turn the ignition on, with the adapter in the socket")))
            ui.addRow(c, ui.row(null, tr("Engine revs"), f(l.rpm, " rpm")))
            ui.addRow(c, ui.row(null, tr("Coolant"), f(l.coolantC, " °C")))
            ui.addRow(c, ui.row(null, tr("Throttle"), f(l.throttlePct, "%")))
            ui.addRow(c, ui.row(null, tr("Engine load"), f(l.loadPct, "%")))
            ui.addRow(c, ui.row(null, tr("Fuel level"), f(l.fuelPct, "%")))
            ui.addRow(c, ui.row(null, tr("Outside air"), f(l.airC, " °C")))
            ui.addRow(c, ui.row(null, tr("Battery"), f(l.volts, " V", 1)))
            ui.addRow(c, ui.row(null, tr("Forget this adapter"), null, { Obd.forget(this); render() }))
            col.addView(c)
            col.addView(ui.note(tr("A reading the car doesn't give stays at —. Many cars give revs and coolant; fuel level and outside air depend on the car.")))
        }

        col.addView(ui.section(tr("Find an adapter")))
        val s = ui.card()
        ui.addRow(s, ui.row(null, if (searching) tr("Searching…") else tr("Search nearby"),
            if (Obd.permitted(this)) tr("With the ignition on and the adapter's light on") else tr("Layby asks to find and connect to nearby Bluetooth devices"),
            { if (!searching) search() }, ui.chevron()))
        found.entries.sortedByDescending { Obd.looksLikeObd(it.value) }.forEach { (addr, name) ->
            ui.addRow(s, ui.row(null, name, if (addr == chosen) tr("In use") else if (Obd.looksLikeObd(name)) tr("Looks like an OBD adapter") else addr,
                { Obd.choose(this, name, addr); render() }))
        }
        col.addView(s)
        col.addView(ui.note(tr("Made for Bluetooth LE adapters with an ELM327 chip; recommended: Vgate iCar Pro BLE 4.0. Leave one in the socket only if it sleeps by itself when the car is off.")))
    }
}
