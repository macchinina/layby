package app.layby

import android.os.Bundle
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity

/** 6.0: Free TV on the phone: the free live channels for your country; a tap opens one on the car while parked. */
class FreeTvActivity : AppCompatActivity() {
    private lateinit var ui: PhoneUi
    private lateinit var col: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = tr("Free TV")
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        ui = PhoneUi(this)
        col = ui.page()
        render()
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }

    private fun render() {
        val u = ui
        col.removeAllViews()
        val cc = WhereToWatch.country(this)
        col.addView(u.note(tr("Broadcasters' own live pages that anyone can watch for free, opened in Layby's web player on the car when you're parked. Country: %1\$s (the same as Find a film or series).", WhereToWatch.countryName(cc))))
        FreeTv.note(cc)?.let { col.addView(u.note(it)) }
        val card = u.card()
        FreeTv.forCountry(this, cc).forEach { ch ->
            val sub = listOfNotNull(Site.shownHost(ch.url), if (ch.account) tr("Free account") else null).joinToString(" · ")
            u.addRow(card, u.row(u.icon(res = R.drawable.ms_web), ch.name, sub, {
                Toast.makeText(this, CarController.openFreeTvFromPhone(ch) ?: tr("Opened on the car screen"), Toast.LENGTH_SHORT).show()
            }, u.chevron()))
        }
        col.addView(card)
        col.addView(u.note(tr("Layby only keeps the links: what you can watch, and from which country, is up to each broadcaster.")))
    }
}
