package app.layby

import android.os.Bundle
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity

/** Put the car's home-screen tiles in the order you like, and hide the built-in ones you don't use. */
class TilesActivity : AppCompatActivity() {
    private lateinit var ui: PhoneUi
    private lateinit var col: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = tr("Car screen tiles")
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        ui = PhoneUi(this)
        col = ui.page()
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }

    override fun onResume() { super.onResume(); render() } // back from choosing the 3 free services

    private fun render() {
        col.removeAllViews()
        val u = ui
        val all = Tiles.all(this).filter { Tiles.on(this, it.key) } // a section turned off in Sections takes its tiles with it
        val hidden = Tiles.hidden(this)
        col.addView(u.note(tr("Top of the list = first tile on the car. Streaming services and phone apps are removed from their own screens; ") +
            tr("built-in tiles can be hidden here. Changes show the next time the car's home screen opens.")))
        if (Premium.STREAMING_LIMIT_ON && !Premium.unlocked(this) && Tiles.visible(this).count { it.key.startsWith("s:") } > Premium.FREE_STREAMING) {
            col.addView(u.note(tr("Without Premium, from 1 January 3 of your streaming services stay free on the car; Premium opens all of them.")))
            val pc = u.card()
            u.addRow(pc, u.row(u.icon(res = app.layby.R.drawable.ms_play), tr("Your 3 free streaming services"),
                Premium.freeSites(this).joinToString(", ") { it.name }, { startActivity(android.content.Intent(this, StreamingPickActivity::class.java)) }, u.chevron()))
            col.addView(pc)
        }
        col.addView(u.section(tr("Order")))
        val c = u.card()
        val free = Premium.freeSites(this).map { "s:" + it.url }.toSet()
        val limited = Premium.STREAMING_LIMIT_ON && !Premium.unlocked(this)
        val full = Tiles.all(this).map { it.key }
        // the arrows swap with the next tile shown here (tiles of sections turned off are skipped)
        fun moveTo(t: Tiles.Tile, n: Tiles.Tile?) { if (n != null) Tiles.move(this, t.key, full.indexOf(n.key) - full.indexOf(t.key)); render() }
        all.forEachIndexed { i, t ->
            val off = t.key in hidden
            val pills = mutableListOf(
                u.pill("↑", PhoneUi.BLUE) { moveTo(t, all.getOrNull(i - 1)) }.apply { alpha = if (i > 0) 1f else 0.3f },
                u.pill("↓", PhoneUi.BLUE) { moveTo(t, all.getOrNull(i + 1)) }.apply { alpha = if (i < all.size - 1) 1f else 0.3f },
            )
            if (t.builtIn) pills += u.pill(if (off) tr("Hidden") else tr("Shown"), if (off) PhoneUi.MUTED else PhoneUi.GREEN, filled = !off) {
                Tiles.setHidden(this, t.key, !off); render()
            }
            val sub = if (limited && t.key.startsWith("s:") && !off) (if (t.key in free) tr("Streaming service · free") else tr("Streaming service · Premium")) else kind(t)
            u.addRow(c, u.row(u.icon(res = emoji(t)), t.label, sub, null, *pills.toTypedArray()).apply { alpha = if (off) 0.55f else 1f })
        }
        col.addView(c)
        col.addView(u.space(12))
        col.addView(u.bigButton(tr("Reset to the standard order"), PhoneUi.BLUE, filled = false) { Tiles.reset(this); render() })
        col.addView(u.space(24))
    }

    private fun kind(t: Tiles.Tile) = when {
        t.builtIn -> "Built-in"
        t.key.startsWith("s:") -> tr("Streaming service")
        else -> tr("Phone app")
    }

    private fun emoji(t: Tiles.Tile) = when (t.key) {
        "b:tv" -> app.layby.R.drawable.ic_tv; "b:vod" -> app.layby.R.drawable.ms_movie; "b:radio" -> app.layby.R.drawable.ms_radio; "b:spotify" -> app.layby.R.drawable.ms_lyrics; "b:books" -> app.layby.R.drawable.ms_book; "b:remoteplay" -> app.layby.R.drawable.ms_screen; "b:saver" -> app.layby.R.drawable.ms_landscape
        else -> if (t.key.startsWith("s:")) app.layby.R.drawable.ms_play else app.layby.R.drawable.ms_screen
    }
}
