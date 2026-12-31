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
        col.addView(u.note(tr("Broadcasters' own live pages that anyone can watch for free, opened in Layby's web player on the car when you're parked.")))
        val top = u.card()
        u.addRow(top, u.row(u.icon(res = R.drawable.ms_web), tr("Where you are: %1\$s", WhereToWatch.countryName(cc)),
            tr("Change country"), { pickCountry() }, u.chevron()))
        // 6.1: off by default; when on, the channels also appear as rows on the car's home.
        val onHome = FreeTv.onHome(this)
        u.addRow(top, u.row(u.icon(res = R.drawable.ic_tv), tr("Show on the car's home"),
            if (onHome) tr("The channels below are on the car's home") else tr("Off: open the channels from here"),
            { FreeTv.setOnHome(this, !onHome); render() },
            u.pill(if (onHome) tr("On") else tr("Off"), PhoneUi.GREEN, filled = onHome) { FreeTv.setOnHome(this, !onHome); render() }))
        col.addView(top)
        for (g in FreeTv.groups(this, cc)) {
            col.addView(u.section(when (g.country) {
                null -> tr("For everyone")
                cc -> tr("%1\$s · where you are", WhereToWatch.countryName(cc))
                else -> WhereToWatch.countryName(g.country)
            }))
            g.country?.let { k -> FreeTv.note(k)?.let { col.addView(u.note(it)) } }
            val card = u.card()
            g.channels.forEach { ch ->
                val sub = listOfNotNull(Site.shownHost(ch.url), if (ch.account) tr("Free account") else null).joinToString(" · ")
                u.addRow(card, u.row(u.icon(res = R.drawable.ms_web), ch.name, sub, {
                    Toast.makeText(this, CarController.openFreeTvFromPhone(ch) ?: tr("Opened on the car screen"), Toast.LENGTH_SHORT).show()
                }, u.chevron()))
            }
            col.addView(card)
        }
        col.addView(u.note(tr("Layby only keeps the links: what you can watch, and from which country, is up to each broadcaster. Many channels only play inside their own country.")))
        col.addView(u.space(24))
    }

    /** The same country as Find a film or series: automatic (the phone's network) or picked by hand. */
    private fun pickCountry() {
        val codes = listOf("") + WhereToWatch.COUNTRIES
        val names = codes.map { if (it.isEmpty()) tr("Automatic (%1\$s)", WhereToWatch.countryName(WhereToWatch.autoCountry(this))) else WhereToWatch.countryName(it) }
        androidx.appcompat.app.AlertDialog.Builder(this).setTitle(tr("Change country"))
            .setItems(names.toTypedArray()) { _, i -> WhereToWatch.setCountry(this, codes[i]); render() }
            .setNegativeButton(tr("Cancel"), null).show()
    }
}
