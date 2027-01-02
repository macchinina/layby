package app.layby

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import app.layby.core.FuelKinds
import app.layby.core.Permissions

/**
 * Fuel prices in Italy on the phone (5.0): the cheapest stations near you or near a town, for one fuel and one
 * service (self or served), straight from the Ministry's open data. Prices are what each station reported.
 */
class FuelActivity : AppCompatActivity() {
    private lateinit var u: PhoneUi
    private lateinit var col: LinearLayout
    private var town = ""
    private var where: String? = null
    private var result: Fuel.Result? = null
    private var busy = false
    private var error: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = tr("Fuel prices")
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        u = PhoneUi(this)
        col = u.page()
        render()
        nearMe(quiet = true)
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }

    private fun render() {
        col.removeAllViews()
        val kind = Fuel.kind(this)
        val names = Fuel.names()
        col.addView(u.section(tr("Fuel")))
        val kc = u.card()
        val pills = FlowRow(this, u.dp(8), u.dp(8)).apply { setPadding(u.dp(12), u.dp(12), u.dp(12), u.dp(12)) }
        FuelKinds.ALL.forEach { k ->
            pills.addView(u.pill(names[k] ?: k, PhoneUi.BLUE, filled = k == kind) { Prefs.sp(this).edit().putString(FuelKinds.PREF, k).apply(); again() },
                android.view.ViewGroup.LayoutParams(android.view.ViewGroup.LayoutParams.WRAP_CONTENT, android.view.ViewGroup.LayoutParams.WRAP_CONTENT))
        }
        kc.addView(pills)
        u.addRow(kc, u.row(null, tr("Service"), null, null,
            u.pill(tr("Self-service"), PhoneUi.BLUE, filled = Fuel.self(this)) { Prefs.sp(this).edit().putBoolean(FuelKinds.SELF, true).apply(); again() },
            u.pill(tr("Served"), PhoneUi.BLUE, filled = !Fuel.self(this)) { Prefs.sp(this).edit().putBoolean(FuelKinds.SELF, false).apply(); again() }))
        col.addView(kc)

        col.addView(EditText(this).apply {
            hint = tr("Town in Italy, France or Spain"); setSingleLine(); setTextColor(PhoneUi.TEXT); setHintTextColor(PhoneUi.MUTED); textSize = 16f
            background = u.rounded(PhoneUi.CARD, 14, PhoneUi.LINE); setPadding(u.dp(16), u.dp(12), u.dp(16), u.dp(12))
            imeOptions = EditorInfo.IME_ACTION_SEARCH; setText(town)
            setOnEditorActionListener { v, _, _ -> town = v.text.toString().trim(); if (town.isNotEmpty()) byTown(); true }
        }, u.lp(12))
        col.addView(LinearLayout(this).apply { addView(u.pill(tr("Near me"), PhoneUi.ACCENT, filled = true) { nearMe(quiet = false) }) }, u.lp(8))

        if (busy) col.addView(u.note(tr("Loading…")))
        error?.let { col.addView(u.note(it)) }
        result?.let { r ->
            col.addView(u.section(where?.let { tr("Cheapest near %1\$s", it) } ?: tr("Cheapest near you")))
            val rc = u.card()
            if (r.stations.isEmpty()) u.addRow(rc, u.row(null, tr("No prices within 10 km for this fuel."), tr("Prices are for Italy, France and Spain.")))
            r.stations.forEach { s ->
                val sub = listOf(listOf(s.address, s.comune).filter { it.isNotBlank() }.joinToString(", "), "%.1f km".format(s.km),
                    Fuel.day(s)?.let { tr("price of %1\$s", it) }).filterNotNull().filter { it.isNotBlank() }.joinToString(" · ")
                u.addRow(rc, u.row(null, Fuel.title(s), sub, { open(s) },
                    u.text(Fuel.price(s.price) + " " + Fuel.unit(kind), 15f, PhoneUi.GREEN, bold = true)))
            }
            col.addView(rc)
            val countries = r.stations.map { it.country }.toSet().ifEmpty { setOf("IT") }
            if ("IT" in countries) col.addView(u.note(tr("Source: Ministry of Enterprises and Made in Italy (MIMIT), open data under the IODL 2.0 licence, prices in force at 8 am the day before (%1\$s). Each price is what the station last reported and may have changed.", r.extracted ?: "—")))
            if ("FR" in countries) col.addView(u.note(tr("Source: French government, prix-carburants open data (Licence Ouverte 2.0), as each station last reported. Prices may have changed.")))
            if ("ES" in countries) col.addView(u.note(tr("Source: Spanish Ministry for the Ecological Transition, fuel prices open data, as each station last reported. Prices may have changed.")))
        }
        col.addView(u.space(24))
    }

    private fun again() { result = null; if (where != null && town.isNotEmpty()) byTown() else nearMe(quiet = true); render() }

    private fun nearMe(quiet: Boolean) {
        val loc = Fuel.here(this)
        if (loc == null) {
            if (!quiet) Permissions.all().firstOrNull { it.id == "location" }?.let { Permissions.ask(this, it) }
            error = tr("Allow location, or type a town."); render(); return
        }
        if (!FuelKinds.covered(loc.latitude, loc.longitude)) { error = tr("Prices are for Italy, France and Spain.") + " " + tr("Type a town in one of them."); result = null; render(); return }
        where = null; load(loc.latitude, loc.longitude)
    }

    private fun byTown() {
        busy = true; error = null; render()
        val t = town
        Net.io.execute {
            val p = Fuel.place(this, t)
            Net.main.post {
                if (p == null) { busy = false; error = tr("Town not found."); render() } else { where = t; load(p.first, p.second) }
            }
        }
    }

    private fun load(lat: Double, lon: Double) {
        busy = true; error = null; render()
        val kind = Fuel.kind(this); val self = Fuel.self(this)
        Net.io.execute {
            val r = try { Fuel.nearby(lat, lon, kind, self, c = applicationContext) } catch (_: Exception) { null }
            Net.main.post {
                busy = false
                if (r == null) error = tr("Fuel prices aren't reachable right now.") else result = r
                if (!isFinishing) render()
            }
        }
    }

    private fun open(s: Fuel.Station) {
        val uri = Uri.parse("geo:${s.lat},${s.lon}?q=" + Uri.encode("${s.lat},${s.lon}(${Fuel.title(s)})"))
        try { startActivity(Intent(Intent.ACTION_VIEW, uri)) } catch (_: Exception) { Toast.makeText(this, tr("No maps app on this phone."), Toast.LENGTH_SHORT).show() }
    }
}
