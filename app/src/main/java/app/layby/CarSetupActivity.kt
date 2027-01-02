package app.layby

import android.content.Intent
import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/**
 * 6.2: Explore › Your car. Everything about how Layby looks and works on the car, in one place: the car you drive,
 * what shows while driving, the car screen (sections, tiles, size, margins, buttons, the screen behind the wheel)
 * and the look and sound (night mode, background, game music, radio covers). Moved here from Settings as is.
 */
class CarSetupActivity : AppCompatActivity() {
    private lateinit var ui: PhoneUi
    private lateinit var list: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = tr("Your car")
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        ui = PhoneUi(this)
        list = ui.page()
    }

    // Back from the sections, tiles or driving screens: show what changed.
    override fun onResume() { super.onResume(); render() }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }

    private fun render() {
        list.removeAllViews()
        val u = ui
        // ---- Your car (5.0): first, because it changes which screens Layby has ----
        list.addView(u.section(tr("Your car")))
        val yc = u.card()
        val kind = app.layby.core.CarKind.from(Prefs.sp(this).getString(app.layby.core.CarKind.PREF, null))
        u.addRow(yc, u.row(u.icon(res = if (kind.charging) R.drawable.ms_bolt else R.drawable.ms_local_gas, bg = PhoneUi.ACCENT), tr("What do you drive?"),
            when (kind) {
                app.layby.core.CarKind.ELECTRIC -> tr("Electric · charging on the break screen, no fuel prices")
                app.layby.core.CarKind.PLUG_IN -> tr("Plug-in hybrid · charging and fuel prices")
                app.layby.core.CarKind.FUEL -> tr("Petrol, diesel, LPG or CNG · fuel prices, no charging")
                else -> tr("Not set · choose it: Layby shows different screens for electric and fuel cars")
            }, null))
        val kinds = listOf(app.layby.core.CarKind.ELECTRIC to tr("Electric"), app.layby.core.CarKind.PLUG_IN to tr("Plug-in"), app.layby.core.CarKind.FUEL to tr("Fuel"))
        u.addRow(yc, LinearLayout(this).apply {
            setPadding(u.dp(12), u.dp(2), u.dp(12), u.dp(12))
            kinds.forEachIndexed { i, (k, name) ->
                addView(u.pill(name, PhoneUi.BLUE, filled = k == kind) {
                    Prefs.sp(this@CarSetupActivity).edit().putString(app.layby.core.CarKind.PREF, k.id).apply(); render()
                }.apply { textSize = 15f; gravity = Gravity.CENTER; setPadding(u.dp(8), u.dp(12), u.dp(8), u.dp(12)); u.fit(this) },
                    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f).apply { if (i < kinds.size - 1) rightMargin = u.dp(8) })
            }
        })
        // 5.0: what the car screen shows while driving (music bar, cockpit, clock) and the clock's pieces.
        val dm = app.layby.core.DriveModes.valid(Prefs.sp(this).getString(app.layby.core.DriveModes.PREF, null), Tiles.on(this, "b:spaceship"))
        u.addRow(yc, u.row(u.icon(res = R.drawable.ms_timer, bg = 0xFF263A5E.toInt()), tr("While driving"),
            tr("Shows: %1\$s · music bar, cockpit or clock, with stops ahead, weather and music controls", when (dm) { "home" -> tr("Home"); "cockpit" -> tr("Cockpit"); "clock" -> tr("Clock"); else -> tr("Music") }),
            { startActivity(Intent(this, ClockScreenActivity::class.java)) }, u.chevron()))
        // 6.0 (experimental): an OBD-II adapter for the engine's own readings in the cockpits.
        u.addRow(yc, u.row(u.icon(res = R.drawable.ms_bolt, bg = 0xFF263A5E.toInt()), tr("OBD adapter"),
            Prefs.sp(this).getString(Obd.PREF_NAME, null)?.let { tr("In use: %1\$s", it) } ?: tr("Experimental · engine revs, coolant and battery in the cockpits"),
            { startActivity(Intent(this, ObdActivity::class.java)) }, u.chevron()))
        if (kind.charging) u.addRow(yc, u.row(u.icon(res = R.drawable.ms_bolt), tr("Charging details"),
            tr("Battery size, charging target and price, for the estimates"), { startActivity(Intent(this, PauseActivity::class.java)) }, u.chevron()))
        list.addView(yc)

        list.addView(u.section(tr("Car screen")))
        val scr = u.card()
        val off = Tiles.SECTIONS.count { !Tiles.on(this, it.key) }
        u.addRow(scr, u.row(u.icon(res = R.drawable.ms_order, bg = PhoneUi.ACCENT), tr("Sections"),
            if (off == 0) tr("Choose what Layby shows: Live TV, games, sport and more") else tr("%1\$s turned off · tap to change", off),
            { startActivity(Intent(this, SectionsActivity::class.java)) }, u.chevron()))
        u.addRow(scr, u.row(u.icon(res = R.drawable.ms_order), tr("Car screen tiles"), tr("Put the tiles in your order, hide the ones you don't use"),
            { startActivity(Intent(this, TilesActivity::class.java)) }, u.chevron()))
        val pct = (Prefs.carScale(this) * 100).toInt()
        u.addRow(scr, u.row(u.icon(res = R.drawable.ms_zoom), tr("Size: %1\$s%%", pct), tr("Applies the next time you connect to the car"), null,
            u.pill("−", PhoneUi.BLUE) { changeScale(-0.1f) }, u.pill("+", PhoneUi.BLUE) { changeScale(0.1f) }))
        val mg = Prefs.carMargins(this)
        u.addRow(scr, u.row(u.icon(res = R.drawable.ms_screen), tr("Car screen margins"),
            if (mg.all { it == 0 }) tr("If Android Auto covers part of Layby, move it inward") else tr("Left %1\$s · top %2\$s · right %3\$s · bottom %4\$s", mg[0], mg[1], mg[2], mg[3]),
            { pickMargins() }, u.chevron()))
        u.addRow(scr, u.row(u.icon(res = R.drawable.ic_touchpad), tr("Touchpad"),
            tr("Move a pointer on the car screen with this phone, when parked. Handy on cars with a knob."),
            { startActivity(android.content.Intent(this, TouchpadActivity::class.java)) }, u.chevron()))
        val vf = Prefs.sp(this).getBoolean("video_fill", true)
        u.addRow(scr, u.row(u.icon(res = R.drawable.ic_fill), tr("Videos fill the screen"),
            tr("When a programme starts, it takes the whole car screen. ✕ or Back brings the buttons back."), null,
            u.pill(if (vf) tr("On") else tr("Off"), if (vf) PhoneUi.GREEN else PhoneUi.MUTED, filled = vf) { Prefs.sp(this).edit().putBoolean("video_fill", !vf).apply(); render() }))
        val next = Prefs.sp(this).getString("skip_mode", "seek") == "next"
        u.addRow(scr, u.row(u.icon(res = R.drawable.ms_rocket, bg = 0xFF5E35B1.toInt()), tr("Next/previous buttons in videos"),
            tr("The steering wheel's skip buttons on YouTube: jump 30 seconds, or go to the next video. Other sites always jump."), null,
            u.pill(if (next) tr("Next video") else tr("Jump 30 s"), PhoneUi.BLUE, filled = true) {
                Prefs.sp(this).edit().putString("skip_mode", if (next) "seek" else "next").apply(); render()
            }))
        u.addRow(scr, u.row(u.icon(res = SideButton.icon(this)), tr("Second side button"), SideButton.label(this), {
            val ch = SideButton.choices(this); val cur = SideButton.get(this)
            android.app.AlertDialog.Builder(this).setTitle(tr("Second side button"))
                .setSingleChoiceItems(ch.map { it.second }.toTypedArray(), ch.indexOfFirst { it.first == cur }) { d, i -> SideButton.set(this, ch[i].first); d.dismiss(); render() }
                .setNegativeButton(tr("Cancel"), null).show()
        }, u.chevron()))
        val tb = Prefs.sp(this).getBoolean("turn_banner", true)
        u.addRow(scr, u.row(u.icon(emoji = "↱"), tr("Next turn on the car screen"),
            tr("While you drive, the next turn of Google Maps or Waze at the top of Layby's screen. Needs notification access."),
            { Prefs.sp(this).edit().putBoolean("turn_banner", !tb).apply(); render() },
            u.pill(if (tb) tr("On") else tr("Off"), if (tb) PhoneUi.GREEN else PhoneUi.MUTED, filled = tb) {
                Prefs.sp(this).edit().putBoolean("turn_banner", !tb).apply(); render()
            }))
        val claim = Prefs.sp(this).getBoolean("cluster_claim", false)
        val cl = Cluster.wanted(this)
        u.addRow(scr, u.row(u.icon(res = R.drawable.ms_rocket, bg = if (Cluster.active) PhoneUi.GREEN else 0xFF37474F.toInt()), tr("Screen behind the steering wheel"),
            if (!cl) tr("Off: Google Maps keeps the screen behind the wheel and its turn messages while Layby is open.") +
                (if (Cluster.pending) " " + tr("Changes the next time you connect.") else "")
            else (if (Cluster.active) tr("Shown on the car now.") + " " else "") +
                tr("Layby shows what plays there, on cars that offer it. While Layby is open, Google Maps leaves that screen.") +
                (if (Cluster.pending) " " + tr("Changes the next time you connect.") else ""),
            { Cluster.setWanted(this, !cl); render() },
            u.pill(if (cl) tr("On") else tr("Off"), if (cl) PhoneUi.GREEN else PhoneUi.MUTED, filled = cl) { Cluster.setWanted(this, !cl); render() }))
        if (cl) u.addRow(scr, u.row(u.icon(res = R.drawable.ms_rocket, bg = 0xFF37474F.toInt()), tr("Ask the car"),
            tr("If nothing appears behind the wheel: the car then treats Layby as the navigation app, which stops a Google Maps route.") + " " +
                tr("On some phones it makes web pages black on the car: if that happens, turn it off."),
            null,
            u.pill(if (claim) tr("Ask the car: on") else tr("Ask the car: off"), if (claim) PhoneUi.GREEN else PhoneUi.MUTED, filled = claim) {
                Prefs.sp(this).edit().putBoolean("cluster_claim", !claim).apply(); render()
            }))
        list.addView(scr)

        // ---- Look and sound ----
        list.addView(u.section(tr("Look and sound")))
        val look = u.card()
        val nm = Night.mode(this)
        u.addRow(look, u.row(u.icon(res = R.drawable.ms_rocket, bg = 0xFF1A237E.toInt()), tr("Night mode on the car"),
            when (nm) { Night.NIGHT -> tr("Always night colours"); Night.DAY -> tr("Always day colours")
                else -> tr("Automatic · follows the car (its lights), else sunset where you are") },
            { Night.setMode(this, (nm + 1) % 3); render() },
            u.pill(when (nm) { Night.NIGHT -> tr("Night"); Night.DAY -> tr("Day"); else -> tr("Auto") }, PhoneUi.BLUE, filled = true) { Night.setMode(this, (nm + 1) % 3); render() }))
        val br = Night.brightness(this)
        val brName = when (br) { 0 -> tr("Dimmer"); 1 -> tr("Normal"); 2 -> tr("Brighter"); else -> tr("Not dimmed") }
        u.addRow(look, u.row(u.icon(emoji = "🔆"), tr("Brightness at night"),
            tr("How much Layby's own screens dim when the car is in night mode (garages and carports too)"), { Night.setBrightness(this, (br + 1) % 4); render() },
            u.pill(brName, PhoneUi.BLUE, filled = true) { Night.setBrightness(this, (br + 1) % 4); render() }))
        val moving = AmbientView.isOn(this)
        u.addRow(look, u.row(u.icon(res = R.drawable.ms_landscape, bg = 0xFF2A2F6B.toInt()), tr("Moving background"),
            tr("Soft waves of light behind the car's home screen"), null,
            u.pill(if (moving) tr("On") else tr("Off"), if (moving) PhoneUi.GREEN else PhoneUi.MUTED, filled = moving) { AmbientView.setOn(this, !moving); render() }))
        val mus = Games.musicOn(this)
        u.addRow(look, u.row(u.icon(emoji = "🎵"), tr("Music in games"),
            tr("Music and race commentary while you play"), null,
            u.pill(if (mus) tr("On") else tr("Off"), if (mus) PhoneUi.GREEN else PhoneUi.MUTED, filled = mus) { Games.setMusic(this, !mus); render() }))
        val cov = Radio.coversOn(this)
        u.addRow(look, u.row(u.icon(res = R.drawable.ms_radio), tr("Radio covers"),
            tr("The album cover of the song on the radio, found by its title on Apple's iTunes"), null,
            u.pill(if (cov) tr("On") else tr("Off"), if (cov) PhoneUi.GREEN else PhoneUi.MUTED, filled = cov) { Radio.setCovers(this, !cov); render() }))
        list.addView(look)
    }

    /** Four sliders, applied live on the car while you move them. */
    private fun pickMargins() {
        val d = resources.displayMetrics.density
        val box = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding((20 * d).toInt(), (8 * d).toInt(), (20 * d).toInt(), 0) }
        val names = listOf(tr("Left"), tr("Top"), tr("Right"), tr("Bottom"))
        val now = Prefs.carMargins(this)
        names.forEachIndexed { i, n ->
            val label = android.widget.TextView(this).apply { textSize = 15f; text = "$n: ${now[i]}" }
            box.addView(label)
            box.addView(android.widget.SeekBar(this).apply {
                max = 160; progress = now[i]
                setOnSeekBarChangeListener(object : android.widget.SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(sb: android.widget.SeekBar, p: Int, user: Boolean) {
                        if (!user) return
                        label.text = "$n: $p"; Prefs.setCarMargin(this@CarSetupActivity, i, p); CarController.refreshMargins()
                    }
                    override fun onStartTrackingTouch(sb: android.widget.SeekBar) {}
                    override fun onStopTrackingTouch(sb: android.widget.SeekBar) {}
                })
            })
        }
        android.app.AlertDialog.Builder(this).setTitle(tr("Car screen margins"))
            .setMessage(tr("Use this only if Android Auto's own buttons cover part of Layby. You can watch the car screen while you move the sliders."))
            .setView(box)
            .setPositiveButton(tr("Done")) { _, _ -> render() }
            .setNeutralButton(tr("Reset")) { _, _ -> (0..3).forEach { Prefs.setCarMargin(this, it, 0) }; CarController.refreshMargins(); render() }
            .show()
    }

    private fun changeScale(delta: Float) {
        Prefs.setCarScale(this, Prefs.carScale(this) + delta)
        render()
    }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()
}
