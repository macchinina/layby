package app.layby

import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.LinearLayout
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import app.layby.core.DriveModes

/** Settings › Car screen › Clock screen: the calm clock shown while driving — its style, pieces and background. */
class ClockScreenActivity : AppCompatActivity() {
    private lateinit var ui: PhoneUi
    private lateinit var col: LinearLayout

    private val pickPhoto = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@registerForActivityResult
        try { contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) } catch (_: Exception) {}
        Prefs.sp(this).edit().putString(DriveModes.PHOTO, uri.toString()).putString(DriveModes.BG, "photo").apply()
        render()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = tr("While driving")
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        ui = PhoneUi(this)
        col = ui.page()
        render()
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }

    override fun onResume() { super.onResume(); if (::col.isInitialized) render() } // back from "Your own layout"

    private fun render() {
        col.removeAllViews()
        val u = ui
        val sp = Prefs.sp(this)
        col.addView(u.note(tr("While driving, the car screen can show the home, the music bar, the cockpit or this calm clock. Switch with the four buttons at the top of the car screen.")))

        // Which screen opens when you start driving
        col.addView(u.section(tr("When you start driving")))
        val mc = u.card()
        val cockpit = Tiles.on(this, "b:spaceship")
        val cur = DriveModes.valid(sp.getString(DriveModes.PREF, null), cockpit)
        for (m in DriveModes.modes(cockpit)) {
            val name = when (m) { "home" -> tr("Home"); "cockpit" -> tr("Cockpit"); "clock" -> tr("Clock"); else -> tr("Music") }
            u.addRow(mc, u.row(null, name, null, { sp.edit().putString(DriveModes.PREF, m).apply(); render() },
                u.pill(if (m == cur) "✓" else tr("Choose"), if (m == cur) PhoneUi.GREEN else PhoneUi.BLUE, filled = m == cur) { sp.edit().putString(DriveModes.PREF, m).apply(); render() }))
        }
        col.addView(mc)

        // 5.1: the layout — the classic clock with its pieces, or your own grid of widgets
        col.addView(u.section(tr("Layout")))
        val lc = u.card()
        val kind = sp.getString(app.layby.core.ClockGrid.KIND_PREF, null)
        val hasGrid = app.layby.core.ClockGrid.decode(sp.getString(app.layby.core.ClockGrid.GRID_PREF, null)).isNotEmpty()
        val gridOn = app.layby.core.ClockGrid.usesGrid(kind, sp.getString(app.layby.core.ClockGrid.GRID_PREF, null))
        fun edit() = startActivity(Intent(this, ClockLayoutActivity::class.java))
        u.addRow(lc, u.row(null, tr("Classic"), tr("The big clock with the pieces chosen below"), { sp.edit().putString(app.layby.core.ClockGrid.KIND_PREF, "classic").apply(); render() },
            u.pill(if (!gridOn) "✓" else tr("Choose"), if (!gridOn) PhoneUi.GREEN else PhoneUi.BLUE, filled = !gridOn) { sp.edit().putString(app.layby.core.ClockGrid.KIND_PREF, "classic").apply(); render() }))
        u.addRow(lc, u.row(null, tr("Your own layout"), tr("Place the clock, weather, music, next turns, live score and more on a grid, with a preview"), { edit() },
            u.pill(tr("Edit"), PhoneUi.BLUE) { edit() },
            u.pill(if (gridOn) "✓" else tr("Choose"), if (gridOn) PhoneUi.GREEN else PhoneUi.BLUE, filled = gridOn) {
                if (hasGrid) { sp.edit().putString(app.layby.core.ClockGrid.KIND_PREF, "grid").apply(); render() } else edit()
            }))
        col.addView(lc)

        // Clock style
        col.addView(u.section(tr("Clock style")))
        val sc = u.card()
        val style = DriveModes.style(sp.getString(DriveModes.STYLE, null))
        for (s in DriveModes.STYLES) {
            val name = when (s) { "bold" -> tr("Bold"); "mono" -> tr("Digital"); "serif" -> tr("Classic"); else -> tr("Light") }
            u.addRow(sc, u.row(null, name, null, { sp.edit().putString(DriveModes.STYLE, s).apply(); render() },
                u.pill(if (s == style) "✓" else tr("Choose"), if (s == style) PhoneUi.GREEN else PhoneUi.BLUE, filled = s == style) { sp.edit().putString(DriveModes.STYLE, s).apply(); render() }))
        }
        col.addView(sc)

        // Pieces under the clock
        col.addView(u.section(tr("What it shows") + (if (gridOn) " · " + tr("Classic") else "")))
        val wc = u.card()
        for (w in DriveModes.WIDGETS) {
            val key = DriveModes.widgetKey(w)
            val on = sp.getBoolean(key, w in DriveModes.DEFAULT_ON)
            val (name, sub) = when (w) {
                "date" -> tr("Date") to null
                "weather" -> tr("Weather") to tr("A small picture and the temperature where you are (Open-Meteo, uses your location)")
                "stops" -> tr("Stops ahead") to tr("The next fuel station and motorway service area in your direction, with the price, in Italy and France. Sends Layby's server your position rounded to about 1 km and your direction; nothing is kept.")
                "nav" -> tr("Next direction") to tr("From Google Maps or Waze on the phone (needs notification access)")
                "music" -> tr("What's playing") to tr("Song and artist, in a small bar")
                else -> tr("Battery") to tr("Electric and plug-in cars")
            }
            u.addRow(wc, u.row(null, name, sub, null,
                u.pill(if (on) tr("On") else tr("Off"), if (on) PhoneUi.GREEN else PhoneUi.MUTED, filled = on) { sp.edit().putBoolean(key, !on).apply(); render() }))
        }
        col.addView(wc)

        // Background
        col.addView(u.section(tr("Background")))
        val bc = u.card()
        val photo = sp.getString(DriveModes.PHOTO, null)
        val bg = DriveModes.bg(sp.getString(DriveModes.BG, null), photo != null)
        fun pick(b: String) { sp.edit().putString(DriveModes.BG, b).apply(); render() }
        u.addRow(bc, u.row(null, tr("Layby's moving background"), null, { pick("animated") },
            u.pill(if (bg == "animated") "✓" else tr("Choose"), if (bg == "animated") PhoneUi.GREEN else PhoneUi.BLUE, filled = bg == "animated") { pick("animated") }))
        u.addRow(bc, u.row(null, tr("A plain colour"), null, { pick("color") },
            u.pill(if (bg == "color") "✓" else tr("Choose"), if (bg == "color") PhoneUi.GREEN else PhoneUi.BLUE, filled = bg == "color") { pick("color") }))
        if (bg == "color") {
            val chosen = sp.getInt(DriveModes.COLOR, DriveModes.COLORS[0])
            val row = FlowRow(this, ui.dp(10), ui.dp(10)).apply { setPadding(ui.dp(12), ui.dp(4), ui.dp(12), ui.dp(12)) }
            for (c in DriveModes.COLORS) row.addView(View(this).apply {
                background = ui.rounded(c, 18, stroke = if (c == chosen) 0xFFFFFFFF.toInt() else 0xFF444A5A.toInt())
                setOnClickListener { sp.edit().putInt(DriveModes.COLOR, c).apply(); render() }
                contentDescription = tr("Colour")
            }, android.view.ViewGroup.LayoutParams(ui.dp(36), ui.dp(36)))
            bc.addView(row)
        }
        u.addRow(bc, u.row(null, tr("Your photo"), if (photo == null) tr("Choose a picture from the phone") else null,
            { pickPhoto.launch(arrayOf("image/*")) },
            u.pill(if (bg == "photo") "✓" else tr("Choose"), if (bg == "photo") PhoneUi.GREEN else PhoneUi.BLUE, filled = bg == "photo") { pickPhoto.launch(arrayOf("image/*")) }))
        col.addView(bc)
        col.addView(u.note(tr("Your photo stays on the phone: Layby only reads it to draw the car screen.")))
    }
}
