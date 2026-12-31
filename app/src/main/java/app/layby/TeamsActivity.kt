package app.layby

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.widget.EditText
import android.widget.LinearLayout
import androidx.appcompat.app.AppCompatActivity

/** Choose the teams and competitions whose next game shows on the car's home screen. */
class TeamsActivity : AppCompatActivity() {
    private lateinit var ui: PhoneUi
    private lateinit var col: LinearLayout
    private var league: League? = null
    private var teams: List<Follow>? = null
    private var query = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = tr("My teams")
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        ui = PhoneUi(this)
        col = ui.page()
        render()
    }

    override fun onSupportNavigateUp(): Boolean { if (league != null) { league = null; teams = null; query = ""; render() } else finish(); return true }

    @Deprecated("Deprecated in Java")
    override fun onBackPressed() { if (league != null) { league = null; teams = null; query = ""; render() } else @Suppress("DEPRECATION") super.onBackPressed() }

    private fun render() {
        col.removeAllViews()
        val l = league
        if (l == null) renderMine() else renderPick(l)
    }

    private fun renderMine() {
        val u = ui
        val mine = Follows.all(this)
        col.addView(u.section(tr("On the car's home screen")))
        val c = u.card()
        mine.forEachIndexed { i, f ->
            u.addRow(c, u.row(if (f.logo.isNotBlank()) u.icon(url = f.logo) else u.icon(res = if (f.isF1) app.layby.R.drawable.ms_f1 else app.layby.R.drawable.ms_stadium, bg = f.color),
                f.name, if (f.teamId == null && !f.isF1) tr("%1\$s · every game", f.leagueName) else f.leagueName, null,
                u.pill("↑", PhoneUi.BLUE) { Follows.move(this, f.key, -1); render() }.apply { alpha = if (i > 0) 1f else 0.3f },
                u.pill("✕", PhoneUi.RED) { Follows.remove(this, f.key); render() }))
        }
        if (mine.isEmpty()) u.addRow(c, u.row(u.icon(res = app.layby.R.drawable.ms_add), tr("Nothing followed"), tr("Pick a sport below")))
        col.addView(c)
        col.addView(u.note(tr("Each one shows its next game (or the next Formula 1 session) on the car's home screen, with the start time.")))

        Follows.LEAGUES.groupBy { it.group }.forEach { (group, leagues) ->
            col.addView(u.section(tr("Add · %1\$s", group)))
            val gc = u.card()
            leagues.forEach { lg -> u.addRow(gc, u.row(u.icon(res = emoji(lg)), lg.name, null, { league = lg; teams = null; query = ""; render(); load(lg) }, u.chevron())) }
            col.addView(gc)
        }
        col.addView(u.space(24))
    }

    private fun renderPick(l: League) {
        val u = ui
        col.addView(u.title(l.name, tr("Pick a team, or follow every game")))
        val mine = Follows.all(this).map { it.key }.toSet()
        fun addRow(card: LinearLayout, f: Follow, sub: String?) {
            val on = f.key in mine
            u.addRow(card, u.row(if (f.logo.isNotBlank()) u.icon(url = f.logo) else u.icon(res = emoji(l), bg = f.color), f.name, sub, null,
                if (on) u.pill(tr("Added"), PhoneUi.GREEN) {} else u.pill(tr("Add"), PhoneUi.ACCENT, filled = true) { Follows.add(this, f); league = null; render() }))
        }

        val whole = u.card()
        addRow(whole, Follow(l.sport, l.slug, l.name, null, l.name, if (l.sport == "f1") 0xFF5A0A12.toInt() else 0xFF262935.toInt()),
            if (l.sport == "f1") tr("Every session of every weekend") else tr("Every game of the competition"))
        col.addView(whole)

        if (l.sport == "f1") {
            col.addView(u.section(tr("Or your team (same timetable, its name and colour)")))
            val tc = u.card()
            Follows.F1_TEAMS.forEach { (n, color) -> addRow(tc, Follow("f1", "f1", tr("Formula 1"), null, n, Follows.darken(color)), null) }
            col.addView(tc)
            return
        }

        col.addView(EditText(this).apply {
            hint = tr("Search teams"); setSingleLine(); setTextColor(PhoneUi.TEXT); setHintTextColor(PhoneUi.MUTED); textSize = 16f
            background = u.rounded(PhoneUi.CARD, 14, PhoneUi.LINE)
            setPadding(u.dp(16), u.dp(12), u.dp(16), u.dp(12))
            setText(query); setSelection(query.length)
            addTextChangedListener(object : TextWatcher {
                override fun beforeTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun onTextChanged(s: CharSequence?, a: Int, b: Int, c: Int) {}
                override fun afterTextChanged(e: Editable?) { query = e?.toString()?.trim()?.lowercase().orEmpty(); renderTeams() }
            })
        }, u.lp(12))
        teamBox = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        col.addView(teamBox, u.lp(0))
        renderTeams()
    }

    private var teamBox: LinearLayout? = null

    private fun renderTeams() {
        val box = teamBox ?: return
        val l = league ?: return
        val u = ui
        box.removeAllViews()
        val t = teams
        val card = u.card()
        val mine = Follows.all(this).map { it.key }.toSet()
        when {
            t == null -> u.addRow(card, u.row(null, tr("Loading teams…")))
            t.isEmpty() -> u.addRow(card, u.row(null, tr("Couldn't load the teams"), tr("Check the connection and try again")))
            else -> t.filter { query.isEmpty() || it.name.lowercase().contains(query) }.forEach { f ->
                val on = f.key in mine
                u.addRow(card, u.row(if (f.logo.isNotBlank()) u.icon(url = f.logo) else u.icon(res = emoji(l), bg = f.color), f.name, null, null,
                    if (on) u.pill(tr("Added"), PhoneUi.GREEN) {} else u.pill(tr("Add"), PhoneUi.ACCENT, filled = true) { Follows.add(this, f); league = null; render() }))
            }
        }
        box.addView(u.section(tr("Teams")))
        box.addView(card)
        box.addView(u.space(24))
    }

    private fun load(l: League) {
        if (l.sport == "f1") return
        Net.io.execute {
            val t = Follows.teams(l)
            runOnUiThread { if (league === l) { teams = t; renderTeams() } }
        }
    }

    private fun emoji(l: League) = when (l.sport) {
        "soccer" -> app.layby.R.drawable.ms_soccer; "f1" -> app.layby.R.drawable.ms_f1; "basketball" -> app.layby.R.drawable.ms_basketball; "football" -> app.layby.R.drawable.ms_football; "hockey" -> app.layby.R.drawable.ms_hockey; "rugby" -> app.layby.R.drawable.ms_football; "baseball" -> app.layby.R.drawable.ms_baseball; else -> app.layby.R.drawable.ms_stadium
    }
}
