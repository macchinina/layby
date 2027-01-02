package app.layby

import android.content.Context
import android.os.Bundle
import android.view.View
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import app.layby.core.ClockGrid
import app.layby.core.DriveModes

/**
 * 5.1: build your own clock screen on the phone. A copy of the car screen (8 × 4 cells, sample data) shows where each
 * widget goes; tap one to pick it, tap a free cell to move it there, add or remove widgets from the list below. "Create
 * clock screen" saves it, and the car's Clock screen shows it from then on.
 * Written for Layby (MIT).
 */
class ClockLayoutActivity : AppCompatActivity() {
    private lateinit var ui: PhoneUi
    private lateinit var col: LinearLayout
    private lateinit var grid: ClockGridView
    private lateinit var hint: View
    private var cur: List<ClockGrid.Place> = emptyList()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        title = tr("Your clock screen")
        supportActionBar?.setDisplayHomeAsUpEnabled(true)
        ui = PhoneUi(this)
        col = ui.page()
        cur = ClockGrid.decode(Prefs.sp(this).getString(ClockGrid.GRID_PREF, null)).ifEmpty { ClockGrid.DEFAULT }
        grid = ClockGridView(this, demo = true).apply {
            editing = true
            setPadding(ui.dp(8), ui.dp(8), ui.dp(8), ui.dp(8))
            onCell = { c, r -> tapped(c, r) }
            onCheck = { id, c, r -> ClockGrid.drop(cur, id, c, r).list != null }
            onDrop = { id, c, r -> dropped(id, c, r) }
        }
        render()
    }

    override fun onSupportNavigateUp(): Boolean { finish(); return true }

    /** The car screen's shape: about 8 : 3, like most wide car screens. */
    private class Wide(ctx: Context) : FrameLayout(ctx) {
        override fun onMeasure(w: Int, h: Int) {
            val width = MeasureSpec.getSize(w)
            super.onMeasure(w, MeasureSpec.makeMeasureSpec((width * 0.375f).toInt(), MeasureSpec.EXACTLY))
        }
    }

    private fun name(id: String) = ClockGridView.nameOf(id)

    private fun about(k: ClockGrid.Kind): String {
        val size = tr("%1\$s × %2\$s cells", k.w.toString(), k.h.toString())
        val what = when (k.id) {
            "stops" -> tr("The next fuel station and motorway service area in your direction, with the price, in Italy and France. Sends Layby's server your position rounded to about 1 km and your direction; nothing is kept.")
            "weather", "temp" -> tr("A small picture and the temperature where you are (Open-Meteo, uses your location)")
            "turns", "eta" -> tr("From Google Maps or Waze on the phone (needs notification access)")
            "speed", "energy" -> tr("When the car shares it")
            "score" -> tr("The score of your teams' games while they're on, else the next game (ESPN)")
            "match" -> tr("When your teams play next, with a reminder as it starts (Settings › Sport)")
            "compass" -> tr("Which way you're heading (uses your location)")
            "trip" -> tr("How long and how far since the phone connected to the car")
            "music" -> tr("Song and artist, with previous, play/pause and next")
            "player" -> tr("Tall, like a phone held upright: the cover, the song and all the music app's buttons (Spotify: like, shuffle, repeat)")
            else -> ""
        }
        return if (what.isEmpty()) size else "$size · $what"
    }

    /** A widget dragged and let go: moved, swapped with the one it was dropped on, or back with the reason. */
    private fun dropped(id: String, c: Int, r: Int) {
        val d = ClockGrid.drop(cur, id, c, r)
        val l = d.list
        if (l != null) {
            cur = l; grid.selected = null
            if (d.swapped != null) toast(tr("%1\$s and %2\$s swapped places", name(id), name(d.swapped)))
        } else if (d.blockers.isNotEmpty()) {
            toast(tr("No room there: %1\$s is in the way. Move or remove it first.", d.blockers.joinToString(", ") { name(it) }))
        }
        render()
    }

    private fun tapped(c: Int, r: Int) {
        val at = ClockGrid.at(cur, c, r)
        val sel = grid.selected
        when {
            at != null -> grid.selected = if (sel == at.id) null else at.id
            sel != null -> {
                val moved = ClockGrid.moveTo(cur, sel, c, r)
                if (moved == null) {
                    val k = ClockGrid.kind(sel)!!
                    val p = ClockGrid.Place(sel, c.coerceIn(0, ClockGrid.COLS - k.w), r.coerceIn(0, ClockGrid.ROWS - k.h))
                    val who = cur.filter { it.id != sel && it.overlaps(p) }.joinToString(", ") { name(it.id) }
                    toast(tr("No room there: %1\$s is in the way. Move or remove it first.", who))
                } else { cur = moved; grid.setLayout(cur) }
            }
            else -> toast(tr("Hold a widget and drag it where it should go"))
        }
        render()
    }

    private fun render() {
        col.removeAllViews()
        val u = ui
        col.addView(u.note(tr("This is the car's Clock screen. Hold a widget and drag it: green means it fits, red means another widget is in the way. Drop it on a widget of the same size to swap them. Tap a widget to remove it. Empty cells are free space.")))
        val frame = Wide(this).apply {
            val sp = Prefs.sp(this@ClockLayoutActivity)
            background = if (DriveModes.bg(sp.getString(DriveModes.BG, null), sp.getString(DriveModes.PHOTO, null) != null) == "color")
                u.rounded(sp.getInt(DriveModes.COLOR, DriveModes.COLORS[0]), 14)
            else android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR, intArrayOf(0xFF14233F.toInt(), 0xFF0B1220.toInt())).apply { cornerRadius = u.dp(14).toFloat() }
            clipToOutline = true
        }
        (grid.parent as? android.view.ViewGroup)?.removeView(grid)
        frame.addView(grid, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
        col.addView(frame, u.lp(8))
        grid.setLayout(cur)

        val sel = grid.selected
        if (sel != null) {
            val bar = u.card()
            u.addRow(bar, u.row(null, name(sel), tr("Picked: drag it, or tap a free cell to move it there"), null,
                u.pill(tr("Remove"), PhoneUi.RED) { cur = ClockGrid.remove(cur, sel); grid.selected = null; grid.setLayout(cur); render() },
                u.pill(tr("Done"), PhoneUi.BLUE) { grid.selected = null; render() }))
            col.addView(bar, u.lp(10))
        }

        col.addView(u.bigButton(tr("Create clock screen")) {
            if (cur.isEmpty()) { toast(tr("Add at least one widget")); return@bigButton }
            Prefs.sp(this).edit().putString(ClockGrid.GRID_PREF, ClockGrid.encode(cur)).putString(ClockGrid.KIND_PREF, "grid").apply()
            toast(tr("Saved: the car's Clock screen now shows this layout"))
            finish()
        }, u.lp(14))

        col.addView(u.section(tr("On the screen")))
        val on = u.card()
        for (p in cur.sortedWith(compareBy({ it.row }, { it.col }))) {
            val k = ClockGrid.kind(p.id) ?: continue
            u.addRow(on, u.row(null, name(p.id), about(k), { grid.selected = p.id; render() },
                u.pill(tr("Remove"), PhoneUi.RED) { cur = ClockGrid.remove(cur, p.id); if (grid.selected == p.id) grid.selected = null; render() }))
        }
        if (cur.isEmpty()) col.addView(u.note(tr("Nothing yet: add widgets from the list below.")))
        else col.addView(on)

        val rest = ClockGrid.KINDS.filter { k -> cur.none { it.id == k.id } }
        if (rest.isNotEmpty()) {
            col.addView(u.section(tr("Add a widget")))
            val add = u.card()
            for (k in rest) u.addRow(add, u.row(null, name(k.id), about(k), null,
                u.pill(tr("Add"), PhoneUi.BLUE) {
                    val l = ClockGrid.add(cur, k.id)
                    if (l == null) toast(tr("No free space for it: remove or move something first")) else { cur = l; grid.selected = k.id; render() }
                }))
            col.addView(add)
        }

        col.addView(u.section(tr("Start again")))
        val again = u.card()
        u.addRow(again, u.row(null, tr("The ready layout"), tr("Clock, next turns, weather, date and music, with room to add more"), null,
            u.pill(tr("Use"), PhoneUi.BLUE) { cur = ClockGrid.DEFAULT; grid.selected = null; render() }))
        u.addRow(again, u.row(null, tr("An empty screen"), null, null,
            u.pill(tr("Clear"), PhoneUi.BLUE) { cur = emptyList(); grid.selected = null; render() }))
        col.addView(again)
        col.addView(u.note(tr("The preview shows sample data. On the car each widget shows the real thing, or stays empty when there's nothing (no route, no game on).")))
    }

    private fun toast(t: String) = Toast.makeText(this, t, Toast.LENGTH_SHORT).show()
}
