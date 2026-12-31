package app.layby

import android.os.Bundle
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import app.layby.core.db.Episode
import app.layby.core.db.Feed

/**
 * Podcasts on the phone (5.0): search Apple's free directory or paste an RSS address, follow, and play an episode
 * (on the car when it's connected). Following is only on this phone; Layby has no accounts.
 */
class PodcastsActivity : AppCompatActivity() {
    private lateinit var u: PhoneUi
    private lateinit var col: LinearLayout
    private var query = ""
    private var found: List<Podcasts.Found>? = null
    private var subs: List<Feed> = emptyList()
    private var open: Feed? = null
    private var episodes: List<Episode> = emptyList()
    private var busy = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = tr("Podcasts")
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        u = PhoneUi(this)
        col = u.page()
        loadSubs(refresh = true)
    }

    override fun onSupportNavigateUp(): Boolean { if (open != null) { open = null; render() } else finish(); return true }
    @Deprecated("Back closes the open podcast first")
    override fun onBackPressed() { if (open != null) { open = null; render() } else @Suppress("DEPRECATION") super.onBackPressed() }

    private fun io(work: () -> Unit) = Net.io.execute { try { work() } catch (_: Exception) {} }
    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()

    private fun loadSubs(refresh: Boolean = false) {
        io {
            if (refresh) Podcasts.refreshAll(this)
            val s = Podcasts.subscriptions(this)
            Net.main.post { subs = s; if (!isFinishing) render() }
        }
        render()
    }

    private fun render() {
        col.removeAllViews()
        open?.let { renderFeed(it); return }
        col.addView(EditText(this).apply {
            hint = tr("Search podcasts"); setSingleLine(); setTextColor(PhoneUi.TEXT); setHintTextColor(PhoneUi.MUTED); textSize = 16f
            background = u.rounded(PhoneUi.CARD, 14, PhoneUi.LINE)
            setPadding(u.dp(16), u.dp(12), u.dp(16), u.dp(12))
            imeOptions = EditorInfo.IME_ACTION_SEARCH
            setText(query); setSelection(query.length)
            setOnEditorActionListener { v, _, _ -> query = v.text.toString().trim(); search(); true }
        }, u.lp(12))

        found?.let { list ->
            col.addView(u.section(tr("Results for “%1\$s”", query)))
            val rc = u.card()
            if (list.isEmpty()) u.addRow(rc, u.row(null, tr("Nothing found. Try another name.")))
            list.forEach { f ->
                val following = subs.any { it.id == Podcasts.idFor(f.feedUrl) }
                u.addRow(rc, u.row(u.icon(url = f.art.ifBlank { null }, res = R.drawable.ms_mic), f.title, f.author.ifBlank { null }, null,
                    if (following) u.text(tr("Following"), 13f, PhoneUi.GREEN, bold = true) else u.pill(tr("Follow"), PhoneUi.BLUE, filled = true) { follow(f.feedUrl) }))
            }
            col.addView(rc)
        }
        if (busy) col.addView(u.note(tr("Loading…")))

        col.addView(u.section(tr("Following")))
        val sc = u.card()
        if (subs.isEmpty()) u.addRow(sc, u.row(null, tr("No podcasts yet"), tr("Search above, or add one by its RSS address.")))
        subs.forEach { f -> u.addRow(sc, u.row(u.icon(url = f.art.ifBlank { null }, res = R.drawable.ms_mic), f.title, f.author.ifBlank { null }, { openFeed(f) }, u.chevron())) }
        u.addRow(sc, u.row(u.icon(res = R.drawable.ms_link), tr("Add by RSS address"), tr("A podcast's feed address, from its website"), { addRss() }, u.chevron()))
        col.addView(sc)
        col.addView(u.note(tr("Search uses Apple's free podcast directory and Podcast Index (through Layby's server); the episodes come straight from each podcast. What you follow stays on this phone.")))
        col.addView(u.space(24))
    }

    private fun renderFeed(f: Feed) {
        col.addView(u.row(u.icon(url = f.art.ifBlank { null }, res = R.drawable.ms_mic, sizeDp = 64), f.title, f.author.ifBlank { null }))
        col.addView(LinearLayout(this).apply {
            addView(u.pill(tr("Unfollow"), PhoneUi.RED) {
                io { Podcasts.unsubscribe(this@PodcastsActivity, f.id); Net.main.post { open = null; loadSubs() } }
            })
        }, u.lp(8))
        col.addView(u.section(tr("Episodes")))
        val ec = u.card()
        if (episodes.isEmpty()) u.addRow(ec, u.row(null, tr("Loading…")))
        val items = episodes.map { Podcasts.asItem(it, f) }
        episodes.forEachIndexed { i, e ->
            val d = e.durationMs?.let { (it / 60_000).toString() + " min" }
            val state = if (e.played) tr("Played") else if (e.positionMs > 0) tr("Started") else null
            val (yt, _) = Podcasts.youtubeFor(e, f.title)
            u.addRow(ec, u.row(null, e.title, listOfNotNull(if (Podcasts.isVideo(e)) tr("Video") else null, d, state).joinToString(" · ").ifBlank { null }, null,
                // 6.1: the episode's video on YouTube (its own link, or a search for it), on the car when parked.
                u.pill(tr("YouTube"), PhoneUi.RED) {
                    toast(CarController.ui?.openPodcastVideoFromPhone(yt) ?: if (CarController.ui == null) tr("Open Layby on the car screen first") else tr("Opened on the car screen"))
                },
                u.pill(tr("Play media"), PhoneUi.ACCENT, filled = true) { if (CarController.ui == null) toast(tr("Open Layby on the car screen first")) else { Listen.play(this, items, i); CarController.ui?.let { u -> u.post { u.listenStarted() } }; toast(tr("Playing on the car")) } }))
        }
        col.addView(ec)
        col.addView(u.space(24))
    }

    private fun openFeed(f: Feed) {
        open = f; episodes = emptyList(); render()
        io {
            val e = Podcasts.episodes(this, f.id)
            Net.main.post { if (open?.id == f.id) { episodes = e; render() } }
        }
    }

    private fun search() {
        if (query.isBlank()) { found = null; render(); return }
        busy = true; render()
        val q = query
        io {
            val r = try { Podcasts.search(q) } catch (_: Exception) { null }
            Net.main.post { busy = false; found = r ?: emptyList(); if (r == null) toast(tr("The podcast directory isn't reachable right now.")); render() }
        }
    }

    private fun follow(url: String) {
        busy = true; render()
        io {
            val ok = try { Podcasts.subscribe(this, url); true } catch (_: Exception) { false }
            Net.main.post { busy = false; if (!ok) toast(tr("This podcast's feed couldn't be read.")); loadSubs() }
        }
    }

    private fun addRss() {
        val input = EditText(this).apply { hint = "https://…/feed.xml"; setSingleLine() }
        AlertDialog.Builder(this).setTitle(tr("Add by RSS address")).setView(input)
            .setPositiveButton(tr("Follow")) { _, _ ->
                val url = input.text.toString().trim()
                if (url.startsWith("https://") || url.startsWith("http://")) follow(url) else toast(tr("That isn't a web address."))
            }.setNegativeButton(tr("Cancel"), null).show()
    }
}
