package app.layby.tv

import android.app.AlertDialog
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.View
import android.view.ViewGroup
import android.widget.BaseAdapter
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import app.layby.Net
import app.layby.PhoneUi
import app.layby.tr

/**
 * Phone: the Live TV channel editor (6.2). Search a channel, then rename it, give it another logo, hide it, or move it
 * up or down in its country's list. Changes show on the car and the phone at once and survive every playlist refresh.
 * Only the visible rows are built, so playlists with tens of thousands of channels stay quick; search runs off the
 * main thread.
 */
class ChannelEditActivity : AppCompatActivity() {
    private lateinit var u: PhoneUi
    private lateinit var adapter: Rows
    private var shown: List<Channel> = emptyList()
    private var query = ""
    private var gen = 0
    private val onChange: () -> Unit = { filter() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = tr("Edit channels")
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        u = PhoneUi(this)
        window.decorView.setBackgroundColor(PhoneUi.BG)
        val col = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(u.dp(12), u.dp(8), u.dp(12), 0) }
        col.addView(u.note(tr("Tap a channel to rename it, change its logo, hide it or move it. Your changes stay when the playlists update.")))
        val search = EditText(this).apply {
            hint = tr("Search channels"); setSingleLine(); setTextColor(PhoneUi.TEXT); setHintTextColor(PhoneUi.MUTED); textSize = 16f
            background = u.rounded(PhoneUi.CARD, 14, PhoneUi.LINE); setPadding(u.dp(16), u.dp(12), u.dp(16), u.dp(12))
            addTextChangedListener(object : TextWatcher {
                override fun afterTextChanged(s: Editable?) { query = s.toString().trim().lowercase(); filter() }
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            })
        }
        col.addView(search, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = u.dp(10); bottomMargin = u.dp(8) })
        adapter = Rows()
        col.addView(ListView(this).apply { this.adapter = this@ChannelEditActivity.adapter; divider = null; setOnItemClickListener { _, _, pos, _ -> shown.getOrNull(pos)?.let { menu(it) } } },
            LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f))
        setContentView(col)
        TvRepo.loadCacheNow(this)
        filter()
    }

    override fun onStart() { super.onStart(); TvRepo.addListener(onChange) }
    override fun onStop() { TvRepo.removeListener(onChange); super.onStop() }
    override fun onSupportNavigateUp(): Boolean { finish(); return true }

    /** Every channel, hidden ones included, matching the search; in the order the car shows them, hidden ones last. */
    private fun filter() {
        val q = query; val my = ++gen; val c = applicationContext
        Net.io.execute {
            val all = TvRepo.everything
            val visible = TvRepo.channels
            val order = HashMap<String, Int>(visible.size); visible.forEachIndexed { i, ch -> order[ch.key] = i }
            val list = all.filter { q.isEmpty() || it.name.lowercase().contains(q) || it.originalName.lowercase().contains(q) || it.groups.any { g -> g.lowercase().contains(q) } }
                .sortedBy { order[it.key] ?: Int.MAX_VALUE }
            Net.main.post { if (my == gen && !isFinishing) { shown = list; adapter.notifyDataSetChanged() } }
        }
    }

    private fun menu(ch: Channel) {
        val hidden = ChannelEdits.get(this, ch.key)?.hidden == true
        val items = mutableListOf<Pair<String, () -> Unit>>(
            tr("Rename") to { ask(tr("Rename"), ch.name, tr("Name"), InputType.TYPE_CLASS_TEXT) { ChannelEdits.rename(this, ch.key, it) } },
            tr("Change logo") to { ask(tr("Change logo"), ChannelEdits.get(this, ch.key)?.logo ?: "", tr("Address of a picture (https://…)"), InputType.TYPE_TEXT_VARIATION_URI) { ChannelEdits.setLogo(this, ch.key, it) } },
            (if (hidden) tr("Show again") else tr("Hide")) to { ChannelEdits.setHidden(this, ch.key, !hidden) },
        )
        if (!hidden) {
            items += tr("Move up") to { ChannelEdits.move(this, ch, countryList(ch), -1) }
            items += tr("Move down") to { ChannelEdits.move(this, ch, countryList(ch), +1) }
        }
        if (ChannelEdits.isEdited(this, ch.key)) items += tr("Undo my changes") to { ChannelEdits.reset(this, ch.key, ch.country) }
        AlertDialog.Builder(this).setTitle(ch.name).setItems(items.map { it.first }.toTypedArray()) { _, i -> items[i].second() }.show()
    }

    private fun countryList(ch: Channel) = TvRepo.channels.filter { it.country == ch.country }

    private fun ask(title: String, value: String, hint: String, type: Int, done: (String) -> Unit) {
        val e = EditText(this).apply { setText(value); this.hint = hint; inputType = InputType.TYPE_CLASS_TEXT or type; setSingleLine(); setSelection(text.length) }
        val box = LinearLayout(this).apply { setPadding(u.dp(20), u.dp(8), u.dp(20), 0); addView(e, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT)) }
        AlertDialog.Builder(this).setTitle(title).setView(box)
            .setPositiveButton(tr("Save")) { _, _ ->
                val v = e.text.toString().trim()
                if (type == InputType.TYPE_TEXT_VARIATION_URI && v.isNotEmpty() && !v.startsWith("https://") && !v.startsWith("http://")) {
                    Toast.makeText(this, tr("That doesn't look like a web address (it should start with http:// or https://)."), Toast.LENGTH_LONG).show()
                } else done(v)
            }
            .setNegativeButton(tr("Cancel"), null).show()
    }

    private inner class Rows : BaseAdapter() {
        override fun getCount() = shown.size
        override fun getItem(p: Int) = shown[p]
        override fun getItemId(p: Int) = p.toLong()
        override fun getView(p: Int, convert: View?, parent: ViewGroup): View {
            val row = (convert as? LinearLayout) ?: LinearLayout(this@ChannelEditActivity).apply {
                orientation = LinearLayout.VERTICAL; setPadding(u.dp(14), u.dp(12), u.dp(14), u.dp(12))
                addView(u.text("", 16f, bold = true)); addView(u.text("", 13f, PhoneUi.MUTED))
            }
            val ch = shown[p]
            val e = ChannelEdits.get(this@ChannelEditActivity, ch.key)
            (row.getChildAt(0) as TextView).text = ch.name
            (row.getChildAt(1) as TextView).text = listOfNotNull(
                Countries.name(ch.country),
                ch.originalName.takeIf { it != ch.name }?.let { tr("was %1\$s", it) },
                tr("Hidden").takeIf { e?.hidden == true },
            ).joinToString(" · ")
            row.alpha = if (e?.hidden == true) 0.55f else 1f
            return row
        }
    }
}
