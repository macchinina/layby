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
        render()
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }

    private fun render() {
        col.removeAllViews()
        val u = ui
        val all = Tiles.all(this)
        val hidden = Tiles.hidden(this)
        col.addView(u.note(tr("Top of the list = first tile on the car. Streaming services and phone apps are removed from their own screens; ") +
            tr("built-in tiles can be hidden here. Changes show the next time the car's home screen opens.")))
        col.addView(u.section(tr("Order")))
        val c = u.card()
        all.forEachIndexed { i, t ->
            val off = t.key in hidden
            val pills = mutableListOf(
                u.pill("↑", PhoneUi.BLUE) { Tiles.move(this, t.key, -1); render() }.apply { alpha = if (i > 0) 1f else 0.3f },
                u.pill("↓", PhoneUi.BLUE) { Tiles.move(this, t.key, 1); render() }.apply { alpha = if (i < all.size - 1) 1f else 0.3f },
            )
            if (t.builtIn) pills += u.pill(if (off) tr("Hidden") else tr("Shown"), if (off) PhoneUi.MUTED else PhoneUi.GREEN, filled = !off) {
                Tiles.setHidden(this, t.key, !off); render()
            }
            u.addRow(c, u.row(u.icon(res = emoji(t)), t.label, kind(t), null, *pills.toTypedArray()).apply { alpha = if (off) 0.55f else 1f })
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
        "b:tv" -> app.layby.R.drawable.ic_tv; "b:spotify" -> app.layby.R.drawable.ms_lyrics; "b:books" -> app.layby.R.drawable.ms_book; "b:remoteplay" -> app.layby.R.drawable.ms_screen; "b:saver" -> app.layby.R.drawable.ms_landscape
        else -> if (t.key.startsWith("s:")) app.layby.R.drawable.ms_play else app.layby.R.drawable.ms_screen
    }
}
