package app.layby

import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity

/** The retro console's games: add game files you own from the phone, or remove them. */
class RetroLibraryActivity : AppCompatActivity() {
    private lateinit var ui: PhoneUi
    private lateinit var col: LinearLayout

    private val pick = registerForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNullOrEmpty()) return@registerForActivityResult
        Toast.makeText(this, tr("Adding…"), Toast.LENGTH_SHORT).show()
        Net.io.execute {
            val problems = ArrayList<String>(); var added = 0
            uris.take(50).forEach { u -> val (ok, why) = Retro.import(this, u); if (ok != null) added++ else why?.let { problems += it } }
            runOnUiThread {
                render()
                val msg = (if (added > 0) tr("%1\$s added", added) + "\n" else "") + problems.take(3).joinToString("\n")
                if (msg.isNotBlank()) Toast.makeText(this, msg.trim(), Toast.LENGTH_LONG).show()
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = tr("My retro games")
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        ui = PhoneUi(this)
        val page = ui.page()
        page.addView(ui.note(tr("Add game files you own: NES (.nes), Game Boy (.gb), Game Boy Color (.gbc) and Game Boy Advance (.gba), or a .zip with one of them inside. ") +
            tr("Layby includes no games. Your games and saves stay on this phone.")))
        if (!Premium.unlocked(this)) page.addView(ui.bigButton(tr("The retro console is part of Layby Premium"), PhoneUi.BLUE, filled = false) {
            startActivity(Intent(this, PremiumActivity::class.java).putExtra("thanks", true))
        }, ui.lp(12))
        page.addView(ui.bigButton(tr("Add games")) { pick.launch(arrayOf("*/*")) }, ui.lp(12))
        // Starts the console on the car screen and turns this phone into its controller.
        page.addView(ui.bigButton("▶  " + tr("Play") + " · " + tr("On the car"), PhoneUi.BLUE, filled = false) {
            startActivity(android.content.Intent(this, ControllerActivity::class.java).putExtra("start", "retro"))
        }, ui.lp(8))
        col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        page.addView(col, ui.lp(8))
        render()
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }

    private fun system(s: String) = when (s) { "nes" -> "NES"; "gb" -> "Game Boy"; "gbc" -> "Game Boy Color"; else -> "Game Boy Advance" }

    private fun render() {
        col.removeAllViews()
        val roms = Retro.all(this)
        col.addView(ui.section(tr("Your games") + " · " + roms.size))
        val card = ui.card()
        if (roms.isEmpty()) ui.addRow(card, ui.row(ui.icon(emoji = "👾"), tr("No games yet"), tr("Tap Add games and pick files from your phone")))
        roms.forEach { r ->
            ui.addRow(card, ui.row(ui.icon(emoji = if (r.system == "nes") "🕹️" else "👾"), r.name, system(r.system), null,
                ui.pill(tr("Remove"), PhoneUi.RED) { Retro.delete(this, r.file); render() }))
        }
        col.addView(card)
        col.addView(ui.note(tr("To play: start Layby on the car, open Games › Retro console, choose a game with the D-pad and press A.")))
        col.addView(ui.space(24))
    }
}
