package app.layby.tv

import app.layby.tr
import android.os.Bundle
import android.text.Editable
import android.text.InputType
import android.text.TextWatcher
import android.view.Gravity
import android.view.ViewGroup
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import java.text.DateFormat
import java.util.Date

/** Phone screen for the TV section: sources (backup order, health, expiry) and folders. */
class PhoneTvActivity : AppCompatActivity() {
    private lateinit var list: LinearLayout
    private lateinit var ui: app.layby.PhoneUi
    private val refreshListener: () -> Unit = { render() }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = tr("IPTV playlists")
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        ui = app.layby.PhoneUi(this)
        list = ui.page()
        TvHealthWorker.schedule(this)
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }
    override fun onResume() { super.onResume(); TvRepo.addListener(refreshListener); TvRepo.ensureLoaded(this); render() }
    override fun onPause() { TvRepo.removeListener(refreshListener); super.onPause() }

    private fun render() {
        list.removeAllViews()
        val u = ui
        val P = app.layby.PhoneUi
        val sources = TvSources.all(this)
        val st = TvSources.status(this)

        list.addView(u.section(tr("Playlists · used in this order")))
        list.addView(u.text(tr("If a channel fails on one playlist, the same channel on the next one takes over."), 13f, P.MUTED).apply { setPadding(dp(6), 0, dp(6), dp(10)) })

        sources.forEachIndexed { i, s ->
            val status = st[s.id]
            val card = u.card().apply { setPadding(dp(14), dp(14), dp(14), dp(12)) }
            val letterColor = intArrayOf(P.ACCENT, P.BLUE, 0xFF8E5BF5.toInt(), P.GREEN)[i % 4]
            card.addView(LinearLayout(this).apply {
                gravity = Gravity.CENTER_VERTICAL
                addView(u.text("${'A' + i}", 18f, android.graphics.Color.WHITE, bold = true).apply {
                    gravity = Gravity.CENTER; background = u.rounded(letterColor, 999)
                }, LinearLayout.LayoutParams(dp(40), dp(40)).apply { rightMargin = dp(14) })
                addView(LinearLayout(this@PhoneTvActivity).apply {
                    orientation = LinearLayout.VERTICAL
                    addView(u.text(s.name, 17f, bold = true))
                    addView(u.text(if (s.type == "xtream") tr("Xtream login") else tr("M3U playlist"), 12f, P.MUTED))
                }, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
            })
            val (msg, color) = when {
                status == null -> tr("Not checked yet") to P.MUTED
                status.ok && status.message.startsWith(tr("Account working · channel list didn't refresh (%1\$s), using the saved one", "").substringBefore(" · ")) -> status.message to P.AMBER
                status.ok && status.message.isNotBlank() && status.message != "Working" -> status.message to P.GREEN // e.g. working via a backup
                status.ok -> tr("Working") to P.GREEN
                // Saved in English by older versions and by the checks: shown in the phone's language.
                status.message == "Not reachable" -> tr("Not reachable") to P.RED
                status.message.startsWith("Account ") -> tr("Account %1\$s", status.message.removePrefix("Account ")) to P.RED
                else -> status.message to P.RED
            }
            card.addView(u.status(msg, color).apply { setPadding(0, dp(12), 0, 0) })
            val details = mutableListOf<String>()
            if (status != null && status.expiresAt > 0) {
                val days = (status.expiresAt - System.currentTimeMillis()) / 86_400_000L
                details += tr("Expires %1\$s (%2\$s days)", DateFormat.getDateInstance().format(Date(status.expiresAt)), days)
            }
            if (status != null) {
                details += tr("%1\$s channels · guide %2\$s", status.channels, if (status.hasEpg) "yes" else "no") +
                    (if (status.maxConn > 0) tr(" · connections %1\$s/%2\$s", status.activeConn, status.maxConn) else "")
            }
            if (s.mirrors.isNotEmpty()) details += tr("%1\$s backup server%2\$s", s.mirrors.size, if (s.mirrors.size == 1) "" else "s")
            if (details.isNotEmpty()) card.addView(u.text(details.joinToString("\n"), 13f, P.MUTED).apply { setPadding(dp(16), dp(4), 0, 0) })
            card.addView(LinearLayout(this).apply {
                setPadding(0, dp(12), 0, 0)
                addView(u.pill("↑ Up", P.BLUE) { TvSources.move(this@PhoneTvActivity, s.id, -1); render() }.apply { isEnabled = i > 0; alpha = if (i > 0) 1f else 0.35f })
                addView(u.space(0), LinearLayout.LayoutParams(dp(8), 1))
                addView(u.pill(tr("↓ Down"), P.BLUE) { TvSources.move(this@PhoneTvActivity, s.id, 1); render() }.apply { isEnabled = i < sources.size - 1; alpha = if (i < sources.size - 1) 1f else 0.35f })
                addView(android.view.View(this@PhoneTvActivity), LinearLayout.LayoutParams(0, 1, 1f))
                addView(u.pill(tr("Remove"), P.RED) {
                    AlertDialog.Builder(this@PhoneTvActivity).setTitle(tr("Remove %1\$s?", s.name))
                        .setPositiveButton(tr("Remove")) { _, _ -> TvSources.remove(this@PhoneTvActivity, s.id); render() }
                        .setNegativeButton(tr("Cancel"), null).show()
                })
            })
            // What this playlist loads, spelled out: the channels and the films & series, each with its own Change.
            card.addView(u.text(tr("What this playlist loads"), 14f, P.TEXT).apply { setPadding(dp(16), dp(14), 0, dp(2)); setTypeface(typeface, android.graphics.Typeface.BOLD) })
            card.addView(loadsRow(tr("Channels"), TvSources.filterLabel(s)) { chooseFilter(s, isNew = false) })
            card.addView(loadsRow(tr("Films & series"), vodSummary(s)) { pickVod(s) })
            card.addView(LinearLayout(this).apply {
                setPadding(0, dp(8), 0, 0)
                addView(u.pill(tr("Backup servers"), P.BLUE) { backupsDialog(s) })
            })
            list.addView(card, u.lp(if (i == 0) 0 else 10))
        }
        list.addView(u.space(14))
        list.addView(u.bigButton(tr("+  Add a playlist")) { addSourceDialog() })
        list.addView(u.space(10))
        list.addView(u.bigButton(if (TvRepo.loading) tr("Updating…") else tr("↻  Check playlists & reload channels"), P.BLUE, filled = false) {
            TvRepo.refresh(this); toast(tr("Updating channels, logos and guide…"))
        })
        if (TvRepo.channels.isNotEmpty()) list.addView(u.note(tr("%1\$s channels after merging all playlists.", TvRepo.channels.size)))
        if (TvRepo.everything.isNotEmpty()) {
            list.addView(u.space(10))
            val ed = u.card()
            u.addRow(ed, u.row(u.icon(res = app.layby.R.drawable.ms_edit), tr("Edit channels"),
                tr("Rename, change the logo, hide or move channels"), { startActivity(android.content.Intent(this, ChannelEditActivity::class.java)) }, u.chevron()))
            list.addView(ed)
        }

        list.addView(u.section(tr("Folders")))
        val folders = u.card()
        val favs = TvRepo.favourites(this)
        u.addRow(folders, u.row(u.icon(res = app.layby.R.drawable.ms_favorite, bg = 0xFF3A1A22.toInt()), tr("Favourites"), "${favs.size} channels", null,
            u.pill(tr("Edit"), P.BLUE) { pickChannels("Favourites", TvRepo.favourites(this)) { keys ->
                val cur = TvRepo.favourites(this)
                (cur - keys.toSet()).forEach { TvRepo.toggleFavourite(this, it) }
                (keys - cur.toSet()).forEach { TvRepo.toggleFavourite(this, it) }
                render()
            } }))
        TvRepo.folders(this).forEach { (name, keys) ->
            u.addRow(folders, u.row(u.icon(res = app.layby.R.drawable.ms_folder), name, "${keys.size} channels", null,
                u.pill(tr("Edit"), P.BLUE) { pickChannels(name, keys) { picked -> saveFolder(name, picked) } },
                u.pill(tr("Delete"), P.RED) { val f = TvRepo.folders(this@PhoneTvActivity); f.remove(name); TvRepo.saveFolders(this@PhoneTvActivity, f); render() }))
        }
        u.addRow(folders, u.row(u.icon(res = app.layby.R.drawable.ms_add), tr("New folder"), tr("e.g. Football, Kids, News"), {
            val input = EditText(this).apply { hint = tr("Folder name (e.g. Football)") }
            AlertDialog.Builder(this).setTitle(tr("New folder")).setView(input)
                .setPositiveButton(tr("Next")) { _, _ ->
                    val n = input.text.toString().trim()
                    if (n.isNotEmpty()) pickChannels(n, emptyList()) { picked -> saveFolder(n, picked) }
                }.setNegativeButton(tr("Cancel"), null).show()
        }, u.chevron()))
        list.addView(folders)
        list.addView(u.note(tr("Folders appear as rows on the Live TV home, in the car and on the phone.")))
    }

    private fun saveFolder(name: String, keys: List<String>) {
        val f = TvRepo.folders(this); f[name] = keys; TvRepo.saveFolders(this, f); render()
    }

    /** Searchable channel picker with checkboxes. */
    private fun pickChannels(title: String, initial: List<String>, onCancel: () -> Unit = {}, onDone: (List<String>) -> Unit) {
        val all = TvRepo.channels
        if (all.isEmpty()) { toast(tr("No channels yet: add a source and wait for the update")); return }
        val picked = LinkedHashSet(initial)
        var shown = all
        val lv = ListView(this).apply { choiceMode = ListView.CHOICE_MODE_MULTIPLE }
        // "Select all" works on what the search shows, so "music" + Select all picks every music channel at once.
        val all_ = Button(this).apply { isAllCaps = false }
        val count = text("", 13f)
        fun updateBar() {
            val every = shown.isNotEmpty() && shown.all { it.key in picked }
            all_.text = if (every) tr("Deselect these %1\$s", shown.size) else tr("Select all %1\$s", shown.size)
            all_.isEnabled = shown.isNotEmpty()
            count.text = tr("%1\$s chosen", picked.size)
        }
        fun refresh() {
            lv.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_multiple_choice, shown.map { "${it.name}  ·  ${it.country}" })
            shown.forEachIndexed { i, ch -> lv.setItemChecked(i, ch.key in picked) }
            updateBar()
        }
        lv.setOnItemClickListener { _, _, pos, _ ->
            val k = shown[pos].key
            if (lv.isItemChecked(pos)) picked += k else picked -= k
            updateBar()
        }
        all_.setOnClickListener {
            if (shown.all { it.key in picked }) shown.forEach { picked -= it.key } else shown.forEach { picked += it.key }
            refresh()
        }
        val search = EditText(this).apply { hint = tr("Search channels") }
        search.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(s: Editable?) {
                val q = s.toString().trim().lowercase()
                // name or playlist group ("Music", "Musica"…)
                shown = if (q.isEmpty()) all else all.filter { ch -> ch.name.lowercase().contains(q) || ch.groups.any { it.lowercase().contains(q) } }
                refresh()
            }
            override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        refresh()
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(8), dp(16), 0)
            addView(search)
            addView(LinearLayout(this@PhoneTvActivity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                addView(all_); addView(count.apply { setPadding(dp(12), 0, 0, 0) })
            })
            addView(lv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(380)))
        }
        AlertDialog.Builder(this).setTitle(title).setView(box)
            .setPositiveButton(tr("Save")) { _, _ -> onDone(picked.toList()) }
            .setNegativeButton(tr("Cancel")) { _, _ -> onCancel() }
            .setOnCancelListener { onCancel() }
            .show()
    }

    // ---------- 5.1: which films and series a playlist loads ----------

    /**
     * The playlist's film and series categories, grouped by country (from the "IT | …" prefix most providers use),
     * with a search and "Select all". Only the ticked ones load: a playlist with 50,000 films stays light.
     */
    /** One line of "What this playlist loads": what, how much, and a Change button. */
    private fun loadsRow(what: String, summary: String, onChange: () -> Unit) = LinearLayout(this).apply {
        val u = ui; val P = app.layby.PhoneUi
        gravity = android.view.Gravity.CENTER_VERTICAL
        setPadding(dp(16), dp(6), 0, dp(2))
        addView(LinearLayout(this@PhoneTvActivity).apply {
            orientation = LinearLayout.VERTICAL
            addView(u.text(what, 14f, P.TEXT))
            addView(u.text(summary, 13f, P.MUTED))
        }, LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f))
        addView(u.pill(tr("Change"), P.BLUE) { onChange() })
    }

    /** "12 categories · about 3,400 titles", or what loads when nothing was picked yet. */
    private fun vodSummary(s: SourceCfg): String {
        if (!app.layby.Premium.unlocked(this)) return tr("Premium · choose the countries, languages and genres to load")
        val cats = VodRepo.knownCats(this, s.id)
        val picked = VodRepo.picked(this, s.id)
        if (cats.isEmpty()) return if (picked == null) tr("Not chosen yet · tap Change to see what it offers") else tr("%1\$s categories chosen", picked.size)
        val keys = VodRepo.loadedKeys(this, s.id, cats)
        if (keys.isEmpty()) return tr("Nothing · no films or series load")
        val titles = cats.filter { it.key in keys }.sumOf { maxOf(it.count, 0) }
        val head = if (picked == null) tr("Your country's categories (not chosen yet)") else tr("%1\$s of %2\$s categories", keys.size, cats.size)
        return if (titles > 0) head + " · " + tr("about %1\$s titles", java.text.NumberFormat.getIntegerInstance().format(titles)) else head
    }

    private fun pickVod(s: SourceCfg) {
        if (!app.layby.Premium.unlocked(this)) { startActivity(android.content.Intent(this, app.layby.PremiumActivity::class.java)); return }
        val wait = AlertDialog.Builder(this).setTitle(tr("Films & series · %1\$s", s.name)).setMessage(tr("Reading the playlist's categories…")).setCancelable(true).show()
        Thread {
            val cats = try { VodRepo.fetchCats(this, s) } catch (_: Exception) { emptyList() }
            runOnUiThread {
                if (isFinishing) return@runOnUiThread
                wait.dismiss()
                if (cats.isEmpty()) { toast(tr("This playlist has no films or series")); return@runOnUiThread }
                showVodPicker(s, cats)
            }
        }.start()
    }

    /** A new Xtream playlist (they usually have films and series): choose what to load straight away (Premium). */
    private fun offerVod(s: SourceCfg) {
        if (!app.layby.Premium.unlocked(this) || TvSources.xtreamOf(s) == null) return
        AlertDialog.Builder(this).setTitle(tr("Films & series"))
            .setMessage(tr("This playlist may have films and series too. Choose the countries, languages and genres to load?"))
            .setPositiveButton(tr("Choose")) { _, _ -> pickVod(s) }
            .setNegativeButton(tr("Later"), null).show()
    }

    private fun showVodPicker(s: SourceCfg, cats: List<VodRepo.Cat>) {
        val home = Countries.PREFERRED.firstOrNull()
        val sizeOf = cats.groupBy { it.country }.mapValues { (_, l) -> l.sumOf { maxOf(it.count, 0) } }
        val all = cats.sortedWith(compareBy<VodRepo.Cat>({ it.country != home }, { it.country == "OTHER" }, { -(sizeOf[it.country] ?: 0) },
            { it.country }, { it.kind != VodItem.MOVIE }, { it.label.lowercase() }))
        val picked = LinkedHashSet(VodRepo.loadedKeys(this, s.id, cats))
        var shown = all
        val lv = ListView(this).apply { choiceMode = ListView.CHOICE_MODE_MULTIPLE }
        val all_ = Button(this).apply { isAllCaps = false }
        val count = text("", 13f)
        fun label(k: VodRepo.Cat) = "${Countries.flag(k.country)}  " + (if (k.kind == VodItem.MOVIE) "🎬 " else "📺 ") + k.label +
            (if (k.count >= 0) "  ·  ${k.count}" else "")
        fun updateBar() {
            val every = shown.isNotEmpty() && shown.all { it.key in picked }
            all_.text = if (every) tr("Deselect these %1\$s", shown.size) else tr("Select all %1\$s", shown.size)
            all_.isEnabled = shown.isNotEmpty()
            val titles = cats.filter { it.key in picked }.sumOf { maxOf(it.count, 0) }
            count.text = tr("%1\$s chosen", picked.size) + (if (titles > 0) " · " + tr("%1\$s titles", titles) else "") +
                (if (titles > 5000) "\n" + tr("That's a lot: the first load takes a while and uses more memory.") else "")
        }
        fun refresh() {
            lv.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_multiple_choice, shown.map { label(it) })
            shown.forEachIndexed { i, k -> lv.setItemChecked(i, k.key in picked) }
            updateBar()
        }
        lv.setOnItemClickListener { _, _, pos, _ ->
            val k = shown[pos].key
            if (lv.isItemChecked(pos)) picked += k else picked -= k
            updateBar()
        }
        all_.setOnClickListener {
            if (shown.all { it.key in picked }) shown.forEach { picked -= it.key } else shown.forEach { picked += it.key }
            refresh()
        }
        val search = EditText(this).apply { hint = tr("Search: country, language, genre, film or series") }
        search.addTextChangedListener(object : TextWatcher {
            override fun afterTextChanged(e: Editable?) {
                val q = e.toString().trim().lowercase()
                val films = q in setOf("film", "films", "movie", "movies", "cinema"); val shows = q in setOf("serie", "series", "tv", "show", "shows")
                shown = if (q.isEmpty()) all else all.filter { k ->
                    k.name.lowercase().contains(q) || Countries.name(k.country).lowercase().contains(q) || tr(Countries.name(k.country)).lowercase().contains(q) ||
                        k.country.lowercase() == q || (films && k.kind == VodItem.MOVIE) || (shows && k.kind == VodItem.SERIES)
                }
                refresh()
            }
            override fun beforeTextChanged(e: CharSequence?, a: Int, b: Int, c: Int) {}
            override fun onTextChanged(e: CharSequence?, a: Int, b: Int, c: Int) {}
        })
        refresh()
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(16), dp(8), dp(16), 0)
            addView(text(tr("Tick what you want in Films & series. Only these load, so big playlists stay quick. You can change it any time."), 13f))
            addView(search)
            addView(LinearLayout(this@PhoneTvActivity).apply {
                orientation = LinearLayout.HORIZONTAL; gravity = Gravity.CENTER_VERTICAL
                addView(all_); addView(count.apply { setPadding(dp(12), 0, 0, 0) })
            })
            addView(lv, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, dp(380)))
        }
        AlertDialog.Builder(this).setTitle(tr("Films & series · %1\$s", s.name)).setView(box)
            .setPositiveButton(tr("Save")) { _, _ ->
                VodRepo.setPicked(this, s.id, picked)
                VodRepo.refresh(this)
                toast(tr("Saved. Loading films and series…"))
            }
            .setNegativeButton(tr("Cancel"), null)
            .show()
    }

    /**
     * Paste backup server addresses (one per line). Each is tried with this playlist's login; the ones that
     * work are kept as backups and used straight away when the main server fails.
     */
    private fun backupsDialog(s: SourceCfg) {
        val box = EditText(this).apply {
            hint = tr("One per line, for example:") + "\nhttp://backup1.example.com:8080\nbackup2.example.net"
            setText(s.mirrors.joinToString("\n"))
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE or InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
            minLines = 6; maxLines = 14; gravity = Gravity.TOP
            isSingleLine = false; setHorizontallyScrolling(false)
        }
        val wrap = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), 0)
            addView(text(tr("Paste the other addresses your provider gave you. Each is tried with the username and password of %1\$s.", s.name), 13f))
            addView(box)
        }
        AlertDialog.Builder(this).setTitle(tr("Backup servers · %1\$s", s.name)).setView(wrap)
            .setPositiveButton(tr("Test and save")) { _, _ -> testBackups(s, box.text.toString()) }
            .setNegativeButton(tr("Cancel"), null).show()
    }

    private fun testBackups(s: SourceCfg, pasted: String) {
        val main = TvSources.mainBase(s)
        val bases = pasted.split('\n', '\r', ',', ';').mapNotNull { TvSources.baseOf(it) }.distinct().filter { it != main }
        if (bases.isEmpty()) { TvSources.setMirrors(this, s.id, emptyList()); toast(tr("No backup servers")); render(); return }
        val x = TvSources.xtreamOf(s)
        if (x == null) { // plain M3U link: nothing to log in to, keep them as they are
            TvSources.setMirrors(this, s.id, bases); toast(tr("%1\$s backup servers saved", bases.size)); render(); return
        }
        val progress = AlertDialog.Builder(this).setTitle(tr("Testing backup servers")).setMessage(tr("Starting…")).setCancelable(false).show()
        app.layby.Net.io.execute {
            val results = bases.mapIndexed { i, b ->
                runOnUiThread { progress.setMessage(tr("Trying %1\$s of %2\$s\n%3\$s", i + 1, bases.size, android.net.Uri.parse(b).host)) }
                val r = try {
                    val st = TvSources.checkAt(b, x)
                    if (st.ok) null else st.message
                } catch (e: Exception) { tr("couldn't connect") }
                b to r
            }
            runOnUiThread {
                if (isFinishing || isDestroyed) return@runOnUiThread
                progress.dismiss()
                val ok = results.filter { it.second == null }.map { it.first }
                val report = results.joinToString("\n") { (b, r) -> (if (r == null) "✓ " else "✗ ") + android.net.Uri.parse(b).host + (r?.let { " · $it" } ?: "") }
                val d = AlertDialog.Builder(this).setTitle(tr("%1\$s of %2\$s work", ok.size, bases.size)).setMessage(report)
                    .setNegativeButton(tr("Cancel"), null)
                if (ok.isNotEmpty()) d.setPositiveButton(tr("Save the %1\$s working", ok.size)) { _, _ ->
                    TvSources.setMirrors(this, s.id, ok); toast(tr("Saved. Used straight away when %1\$s fails.", s.name)); render()
                }
                if (ok.size < bases.size) d.setNeutralButton(tr("Save all %1\$s", bases.size)) { _, _ ->
                    TvSources.setMirrors(this, s.id, bases); toast(tr("Saved all %1\$s", bases.size)); render()
                }
                d.show()
            }
        }
    }

    // ---------- which channels a playlist loads ----------

    /** Step 1: all channels, some countries, or specific channels. A new playlist loads when this is done. */
    private fun chooseFilter(s: SourceCfg, isNew: Boolean) {
        val labels = arrayOf(tr("All channels"), tr("Only some countries…"), tr("Only specific channels…"))
        val modes = arrayOf("all", "countries", "channels")
        var done = false
        val finishNew = { if (isNew && !done) { done = true; TvRepo.refresh(this); toast(tr("Added. Loading channels…")); offerVod(s) } }
        val d = AlertDialog.Builder(this).setTitle(tr("What should %1\$s load?", s.name))
            .setSingleChoiceItems(labels, modes.indexOf(s.filterMode).coerceAtLeast(0)) { dlg, which ->
                dlg.dismiss()
                when (modes[which]) {
                    "all" -> applyFilter(s, "all", emptyList(), isNew) { done = true }
                    "countries" -> pickCountries(s.name, if (s.filterMode == "countries") s.filterKeys else emptyList(),
                        onDone = { keys -> if (keys.isEmpty()) finishNew() else applyFilter(s, "countries", keys, isNew) { done = true } },
                        onCancel = { finishNew() })
                    "channels" -> {
                        if (TvRepo.channels.isEmpty()) {
                            toast(tr("No channels known yet: load a playlist first, then choose channels"))
                            finishNew()
                        } else pickChannels(tr("Channels for %1\$s", s.name), if (s.filterMode == "channels") s.filterKeys else emptyList(), onCancel = { finishNew() }) { keys ->
                            if (keys.isEmpty()) finishNew() else applyFilter(s, "channels", keys, isNew) { done = true }
                        }
                    }
                }
            }
            .setNegativeButton(tr("Cancel")) { _, _ -> finishNew() }
            .setOnCancelListener { finishNew() }
            .create()
        d.show()
    }

    /** Countries with a tick box, the ones with most channels first. */
    private fun pickCountries(name: String, initial: List<String>, onDone: (List<String>) -> Unit, onCancel: () -> Unit) {
        val counts = TvRepo.channels.groupingBy { it.country }.eachCount()
        val codes = (counts.entries.sortedByDescending { it.value }.map { it.key } + Countries.known())
            .distinct().filter { it != "OTHER" }
        val labels = codes.map { c -> "${Countries.flag(c)}  ${Countries.name(c)}" + (counts[c]?.let { "  ·  $it" } ?: "") }.toTypedArray()
        val checked = BooleanArray(codes.size) { codes[it] in initial }
        AlertDialog.Builder(this).setTitle(tr("Countries for %1\$s", name))
            .setMultiChoiceItems(labels, checked) { _, i, on -> checked[i] = on }
            .setPositiveButton(tr("Next")) { _, _ -> onDone(codes.filterIndexed { i, _ -> checked[i] }) }
            .setNegativeButton(tr("Cancel")) { _, _ -> onCancel() }
            .setOnCancelListener { onCancel() }
            .show()
    }

    /** Step 2: use the same choice for this playlist only, or for others too. Then reload. */
    private fun applyFilter(s: SourceCfg, mode: String, keys: List<String>, isNew: Boolean, onApplied: () -> Unit) {
        val others = TvSources.all(this).filter { it.id != s.id }
        fun apply(ids: List<String>) {
            onApplied()
            TvSources.setFilter(this, ids, mode, keys)
            TvRepo.refresh(this)
            toast(if (isNew) tr("Added. Loading channels…") else tr("Saved. Reloading channels…"))
            render()
            if (isNew) offerVod(s)
        }
        if (others.isEmpty()) { apply(listOf(s.id)); return }
        val checked = BooleanArray(others.size) { true }
        AlertDialog.Builder(this).setTitle(tr("Use the same choice for other playlists?"))
            .setMultiChoiceItems(others.map { "${TvSources.letter(this, it.id)} · ${it.name}" }.toTypedArray(), checked) { _, i, on -> checked[i] = on }
            .setPositiveButton(tr("Apply to ticked")) { _, _ -> apply(listOf(s.id) + others.filterIndexed { i, _ -> checked[i] }.map { it.id }) }
            .setNeutralButton(tr("Only %1\$s", s.name)) { _, _ -> apply(listOf(s.id)) }
            .setNegativeButton(tr("Cancel")) { _, _ -> if (isNew) apply(listOf(s.id)) }
            .show()
    }

    private fun addSourceDialog() {
        val name = EditText(this).apply { hint = tr("Name (e.g. Main)") }
        val types = RadioGroup(this).apply { orientation = RadioGroup.HORIZONTAL }
        val m3u = RadioButton(this).apply { text = tr("M3U link"); id = android.view.View.generateViewId(); isChecked = true }
        val xt = RadioButton(this).apply { text = tr("Xtream login"); id = android.view.View.generateViewId() }
        types.addView(m3u); types.addView(xt)
        val url = EditText(this).apply { hint = tr("Playlist link (http…)"); inputType = InputType.TYPE_TEXT_VARIATION_URI }
        val user = EditText(this).apply { hint = tr("Username"); visibility = android.view.View.GONE }
        val pass = EditText(this).apply { hint = tr("Password"); inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD; visibility = android.view.View.GONE }
        val epg = EditText(this).apply { hint = tr("TV guide link (optional)") }
        types.setOnCheckedChangeListener { _, id ->
            val x = id == xt.id
            url.hint = if (x) tr("Server address (http://…:port)") else tr("Playlist link (http…)")
            user.visibility = if (x) android.view.View.VISIBLE else android.view.View.GONE
            pass.visibility = user.visibility
        }
        val box = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(8), dp(20), 0)
            addView(name); addView(types); addView(url); addView(user); addView(pass); addView(epg)
        }
        AlertDialog.Builder(this).setTitle(tr("Add a source")).setView(box)
            .setPositiveButton(tr("Add")) { _, _ ->
                val u = url.text.toString().trim()
                if (u.isEmpty()) { toast(tr("The link is missing")); return@setPositiveButton }
                val n = TvSources.add(this, name.text.toString().trim().ifEmpty { "Source ${'A' + TvSources.all(this).size}" },
                    if (xt.isChecked) "xtream" else "m3u", u, user.text.toString(), pass.text.toString(), epg.text.toString())
                render()
                chooseFilter(n, isNew = true)
            }
            .setNegativeButton(tr("Cancel"), null).show()
    }

    private fun text(t: String, size: Float) = TextView(this).apply { text = t; textSize = size; setPadding(0, dp(4), 0, dp(4)) }
    private fun btn(label: String, onClick: () -> Unit) = Button(this).apply { text = label; isAllCaps = false; setOnClickListener { onClick() } }
    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()
    private fun dp(v: Int) = (v * resources.displayMetrics.density).toInt()
}
