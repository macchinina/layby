package app.layby.core

/**
 * 5.1: the clock screen as a grid of 8 × 4 cells. Every widget has a fixed size (the clock 4 × 2, what's playing
 * 4 × 1…) and the user places them on the phone; the car shows the same grid. A widget with nothing to show at the
 * moment (no route, no game on) keeps its place empty, so the others never move while driving.
 * Pure logic, written for Layby (MIT).
 */
object ClockGrid {
    const val COLS = 8
    const val ROWS = 4

    /** A widget and its size in cells. [needs]: "location", "nav" (notification access), "car" (the car's data). */
    data class Kind(val id: String, val w: Int, val h: Int, val needs: String = "")

    val KINDS = listOf(
        Kind("clock", 4, 2),
        Kind("music", 4, 1),
        Kind("turns", 2, 2, "nav"),
        Kind("stops", 2, 2, "location"),
        Kind("weather", 2, 2, "location"),
        Kind("date", 2, 1),
        Kind("eta", 2, 1, "nav"),
        Kind("speed", 2, 1, "car"),
        Kind("energy", 2, 1, "car"),
        Kind("trip", 2, 1),
        Kind("score", 2, 1),
        Kind("match", 2, 1),
        Kind("temp", 1, 1, "location"),
        Kind("compass", 1, 1, "location"),
    )
    private val BY_ID = KINDS.associateBy { it.id }
    fun kind(id: String): Kind? = BY_ID[id]

    /** A widget placed with its top-left cell at [col], [row]. */
    data class Place(val id: String, val col: Int, val row: Int) {
        val w get() = kind(id)?.w ?: 1
        val h get() = kind(id)?.h ?: 1
        fun covers(c: Int, r: Int) = c in col until col + w && r in row until row + h
        fun overlaps(o: Place) = col < o.col + o.w && o.col < col + w && row < o.row + o.h && o.row < row + h
    }

    /** A ready layout, so the screen makes sense before anyone touches it: the 32 cells all used. */
    val DEFAULT = listOf(
        Place("clock", 0, 0), Place("turns", 4, 0), Place("weather", 6, 0),
        Place("date", 0, 2), Place("speed", 2, 2), Place("eta", 4, 2), Place("score", 6, 2),
        Place("music", 0, 3), Place("energy", 4, 3), Place("match", 6, 3),
    )

    fun inside(p: Place) = kind(p.id) != null && p.col >= 0 && p.row >= 0 && p.col + p.w <= COLS && p.row + p.h <= ROWS

    /** Can [p] go there among [list]? The widget itself (same id) is ignored, so it can move over its old place. */
    fun fits(list: List<Place>, p: Place) = inside(p) && list.none { it.id != p.id && it.overlaps(p) }

    /** The first free spot for a new widget, reading left to right, top to bottom; null when there's no room. */
    fun firstFree(list: List<Place>, id: String): Place? {
        for (r in 0 until ROWS) for (c in 0 until COLS) { val p = Place(id, c, r); if (fits(list, p)) return p }
        return null
    }

    /**
     * Moves [id] so that it covers the tapped cell: the widget's top-left is shifted back as needed to stay inside
     * the grid. Null when it doesn't fit there.
     */
    fun moveTo(list: List<Place>, id: String, col: Int, row: Int): List<Place>? {
        val k = kind(id) ?: return null
        val p = Place(id, col.coerceIn(0, COLS - k.w), row.coerceIn(0, ROWS - k.h))
        if (!fits(list, p)) return null
        return list.filter { it.id != id } + p
    }

    fun add(list: List<Place>, id: String): List<Place>? = if (list.any { it.id == id }) list else firstFree(list, id)?.let { list + it }
    fun remove(list: List<Place>, id: String) = list.filter { it.id != id }

    /** The widget at a cell, if any. */
    fun at(list: List<Place>, col: Int, row: Int) = list.firstOrNull { it.covers(col, row) }

    /** Saved as "clock,0,0;music,0,3". Unknown widgets, ones outside the grid and overlaps are dropped. */
    fun encode(list: List<Place>) = list.joinToString(";") { "${it.id},${it.col},${it.row}" }

    fun decode(s: String?): List<Place> {
        if (s.isNullOrBlank()) return emptyList()
        val out = ArrayList<Place>()
        for (part in s.split(';')) {
            val f = part.split(',')
            if (f.size != 3) continue
            val p = Place(f[0].trim(), f[1].trim().toIntOrNull() ?: continue, f[2].trim().toIntOrNull() ?: continue)
            if (out.none { it.id == p.id } && fits(out, p)) out += p
        }
        return out
    }

    // ---- prefs ----
    /** "classic" (the 5.0 clock with its pieces) or "grid" (the user's own layout). */
    const val KIND_PREF = "clock_layout_kind"
    const val GRID_PREF = "clock_grid"
    fun usesGrid(kind: String?, grid: String?) = kind == "grid" && decode(grid).isNotEmpty()
}
