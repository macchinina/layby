package app.layby

import android.content.Intent
import android.os.Bundle
import android.view.KeyEvent
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity

/**
 * Phone: find a film or series across streaming services. Each result says which of your services has it, or
 * which other service does; tapping opens it on the car (or here, when the car isn't connected).
 */
class FindActivity : AppCompatActivity() {
    private lateinit var ui: PhoneUi
    private lateinit var col: LinearLayout
    private lateinit var box: EditText
    private var asked = ""
    private lateinit var countryLine: android.widget.TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = tr("Find a film or series")
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        ui = PhoneUi(this)
        val page = ui.page()
        box = EditText(this).apply {
            hint = tr("Title, e.g. Ted Lasso")
            setSingleLine(); imeOptions = EditorInfo.IME_ACTION_SEARCH
            setTextColor(PhoneUi.TEXT); setHintTextColor(PhoneUi.MUTED); textSize = 17f
            background = ui.rounded(PhoneUi.CARD, 14, PhoneUi.LINE)
            setPadding(ui.dp(16), ui.dp(12), ui.dp(16), ui.dp(12))
            setOnEditorActionListener { _, id, ev ->
                if (id == EditorInfo.IME_ACTION_SEARCH || ev?.keyCode == KeyEvent.KEYCODE_ENTER) { go(); true } else false
            }
        }
        page.addView(box, ui.lp(8))
        page.addView(ui.bigButton("🔎  " + tr("Search")) { go() }, ui.lp(10))
        col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        page.addView(col, ui.lp(8))
        countryLine = (ui.note("") as android.widget.TextView).apply { setOnClickListener { pickCountry() }; setTextColor(PhoneUi.ACCENT) }
        page.addView(countryLine, ui.lp(12))
        showCountry()
        page.addView(ui.note(tr("Where it streams in your country. Streaming data: TMDB and JustWatch.")), ui.lp(6))
        intent.getStringExtra("q")?.let { box.setText(it); go() } ?: box.requestFocus()
    }

    private fun showCountry() {
        val chosen = WhereToWatch.chosenCountry(this)
        val name = if (chosen.isEmpty()) tr("Automatic (%1\$s)", WhereToWatch.countryName(WhereToWatch.autoCountry(this)))
                   else WhereToWatch.countryName(chosen)
        countryLine.text = "🌍 " + tr("Country for search: %1\$s", name) + "  ▾"
    }

    private fun pickCountry() {
        val auto = WhereToWatch.autoCountry(this)
        val codes = listOf("") + WhereToWatch.COUNTRIES.sortedBy { WhereToWatch.countryName(it) }
        val names = codes.map { if (it.isEmpty()) tr("Automatic (%1\$s)", WhereToWatch.countryName(auto)) else WhereToWatch.countryName(it) }
        val cur = codes.indexOf(WhereToWatch.chosenCountry(this)).coerceAtLeast(0)
        AlertDialog.Builder(this).setTitle(tr("Country for search"))
            .setSingleChoiceItems(names.toTypedArray(), cur) { d, i ->
                WhereToWatch.setCountry(this, codes[i]); d.dismiss(); showCountry()
                if (asked.isNotEmpty()) go()
            }.show()
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }

    private fun go() {
        val q = box.text.toString().trim()
        if (q.length < 2) return
        asked = q
        getSystemService(InputMethodManager::class.java)?.hideSoftInputFromWindow(box.windowToken, 0)
        col.removeAllViews()
        col.addView(ui.note(tr("Looking on all streaming services…")))
        Stats.track(this, "feature_open", mapOf("feature" to "where_to_watch"))
        val app = applicationContext
        Net.io.execute {
            val r = try { WhereToWatch.search(app, q) } catch (e: Exception) { null }
            runOnUiThread { if (!isFinishing && asked == q) show(r) }
        }
    }

    private fun show(list: List<WhereToWatch.Title>?) {
        col.removeAllViews()
        when {
            list == null -> { col.addView(ui.note(tr("The search isn't reachable right now. Try again in a moment."))); return }
            list.isEmpty() -> { col.addView(ui.note(tr("Nothing found. Try another title."))); return }
        }
        val card = ui.card()
        list!!.forEach { t ->
            val mine = t.mine
            val sub = when {
                mine.isNotEmpty() -> "✓ " + tr("On your %1\$s", mine.joinToString(", ") { it.mine!!.name })
                t.elsewhere.isNotEmpty() -> tr("Not on your services · on %1\$s", t.elsewhere.take(3).joinToString(", ") { it.name })
                t.more -> tr("Only to rent or buy")
                else -> tr("Not streaming here")
            }
            ui.addRow(card, ui.row(ui.icon(48, url = t.poster), t.title + if (t.year.isNotEmpty()) " (${t.year})" else "", sub, { pick(t) }, ui.chevron()))
        }
        col.addView(card, ui.lp(4))
    }

    /** Your services: watch on the car or here. Other services: add one to your tiles. */
    private fun pick(t: WhereToWatch.Title) {
        val labels = ArrayList<String>(); val actions = ArrayList<() -> Unit>()
        t.mine.forEach { p ->
            val site = p.mine!!
            labels += "▶  " + tr("Watch on %1\$s", site.name); actions += { open(t, site) }
        }
        t.elsewhere.forEach { p ->
            labels += "＋  " + tr("Add %1\$s to your services", p.name)
            actions += { startActivity(Intent(this, ServicesActivity::class.java).putExtra("q", p.name)) }
        }
        if (labels.isEmpty()) { Toast.makeText(this, tr("Not streaming here"), Toast.LENGTH_SHORT).show(); return }
        AlertDialog.Builder(this).setTitle(t.title).setItems(labels.toTypedArray()) { _, i -> actions[i]() }.show()
    }

    private fun open(t: WhereToWatch.Title, site: Site) {
        val app = applicationContext
        Net.io.execute {
            val link = try { WhereToWatch.linkFor(app, t, site) } catch (_: Exception) { site.url }
            runOnUiThread {
                val why = CarController.openFromPhone(link, site.desktop)
                if (why == null) {
                    Toast.makeText(this, tr("Opened on the car screen"), Toast.LENGTH_SHORT).show()
                } else if (CarController.ui != null) {
                    Toast.makeText(this, why, Toast.LENGTH_SHORT).show() // the car is moving: nothing opens
                } else {
                    startActivity(Intent(this, PhoneWebActivity::class.java).putExtra("url", link).putExtra("name", site.name).putExtra("desktop", site.desktop))
                }
            }
        }
    }
}
