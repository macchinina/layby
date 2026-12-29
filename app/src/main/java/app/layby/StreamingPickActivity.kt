package app.layby

import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity

/**
 * 6.0: without Premium, 3 streaming services stay free on the car from 1 January. This page asks which 3.
 * It opens once by itself after the update (if there are more than 3), and again from Car screen tiles.
 * Closing it without saving keeps the first 3 in the tiles' order. Nothing is removed: the others stay saved
 * and open again with Premium.
 */
class StreamingPickActivity : AppCompatActivity() {
    private lateinit var ui: PhoneUi
    private lateinit var col: LinearLayout
    private val chosen = LinkedHashSet<String>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = tr("Your 3 free streaming services")
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        Premium.markFreeAsked(this) // asked once, saved or not
        ui = PhoneUi(this)
        col = ui.page()
        val saved = savedInstanceState?.getStringArrayList("chosen")
        chosen += saved ?: Premium.freeSites(this).map { it.url }
        render()
    }

    override fun onSaveInstanceState(out: Bundle) { super.onSaveInstanceState(out); out.putStringArrayList("chosen", ArrayList(chosen)) }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }

    override fun onResume() {
        super.onResume()
        if (Premium.unlocked(this)) finish() // Premium bought from here: every service is open
    }

    private fun shown(): List<Site> {
        val sites = Sites.load(this)
        return Tiles.visible(this).filter { it.key.startsWith("s:") }.mapNotNull { t -> sites.firstOrNull { "s:" + it.url == t.key } }
    }

    private fun render() {
        col.removeAllViews()
        val u = ui
        val sites = shown()
        chosen.retainAll(sites.map { it.url }.toSet())
        val need = minOf(Premium.FREE_STREAMING, sites.size)
        col.addView(u.text(tr("Which 3 do you want to keep?"), 22f, bold = true))
        col.addView(u.note(tr("New in Layby 6.0: from 1 January, without Premium, 3 of your streaming services stay free on the car. ") +
            tr("The others stay saved and open again with Premium. You can change your 3 at any time in Car screen tiles.")))
        col.addView(u.section(tr("%1\$s of %2\$s chosen", chosen.size, need)))
        val c = u.card()
        sites.forEach { s ->
            val on = s.url in chosen
            val full = !on && chosen.size >= need
            u.addRow(c, u.row(u.icon(res = R.drawable.ms_play, bg = s.color), s.name, if (on) tr("Free") else tr("With Premium"), { toggle(s, need) },
                u.pill(if (on) "✓" else tr("Choose"), if (on) PhoneUi.GREEN else PhoneUi.BLUE, filled = on) { toggle(s, need) }).apply { alpha = if (full) 0.55f else 1f })
        }
        col.addView(c)
        col.addView(u.space(16))
        col.addView(u.bigButton(tr("Save"), PhoneUi.GREEN, filled = chosen.size == need) {
            if (chosen.size != need) { android.widget.Toast.makeText(this, tr("Choose %1\$s", need), android.widget.Toast.LENGTH_SHORT).show(); return@bigButton }
            Premium.pickFree(this, chosen.toList()); finish()
        })
        col.addView(u.space(8))
        col.addView(u.bigButton(tr("Keep all of them with Premium"), PhoneUi.BLUE, filled = false) {
            startActivity(Intent(this, PremiumActivity::class.java))
        })
        col.addView(u.space(24))
    }

    private fun toggle(s: Site, need: Int) {
        if (s.url in chosen) chosen -= s.url else if (chosen.size < need) chosen += s.url
        else android.widget.Toast.makeText(this, tr("Untick one first"), android.widget.Toast.LENGTH_SHORT).show()
        render()
    }
}
