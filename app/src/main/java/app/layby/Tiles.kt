package app.layby

import android.content.Context

/**
 * The order of the tiles on the car's home screen (Live TV, Spotify, Books, PS Remote Play, Screensaver,
 * your streaming services and your phone apps), and which built-in ones are hidden.
 * New tiles go at the end until you move them.
 */
object Tiles {
    private const val ORDER = "tile_order"
    private const val HIDDEN = "tile_hidden"

    class Tile(val key: String, val label: String, val builtIn: Boolean)

    private val BUILT_IN = listOf(
        "b:tv" to "Live TV", "b:spotify" to "Spotify · Lyrics", "b:books" to "Books",
        "b:remoteplay" to "Phone screen", "b:saver" to "Screensaver", "b:videos" to "Phone videos", "b:spaceship" to "Spaceship mode", "b:games" to "Games", "b:retro" to "Retro console", "b:media" to "My media",
    )

    /** Every tile that could be on the car, in your order. */
    fun all(c: Context): List<Tile> {
        val tiles = BUILT_IN.map { Tile(it.first, it.second, true) } +
            Sites.load(c).map { Tile("s:" + it.url, it.name, false) } +
            PhoneApps.chosenApps(c).map { Tile("a:" + it.pkg, it.label, false) }
        val order = Prefs.sp(c).getString(ORDER, "")!!.split('\n').filter { it.isNotBlank() }
        return tiles.sortedBy { t -> order.indexOf(t.key).let { if (it < 0) 1000 + tiles.indexOf(t) else it } }
    }

    fun hidden(c: Context): Set<String> = Prefs.sp(c).getStringSet(HIDDEN, emptySet())!!.toSet()

    fun setHidden(c: Context, key: String, hide: Boolean) {
        val s = hidden(c).toMutableSet(); if (hide) s += key else s -= key
        Prefs.sp(c).edit().putStringSet(HIDDEN, s).apply()
    }

    /** The tiles to show on the car, in order. */
    fun visible(c: Context): List<Tile> { val h = hidden(c); return all(c).filter { it.key !in h } }

    fun move(c: Context, key: String, delta: Int) {
        val l = all(c).map { it.key }.toMutableList()
        val i = l.indexOf(key); val j = i + delta
        if (i < 0 || j !in l.indices) return
        val t = l[i]; l[i] = l[j]; l[j] = t
        Prefs.sp(c).edit().putString(ORDER, l.joinToString("\n")).apply()
    }

    fun reset(c: Context) = Prefs.sp(c).edit().remove(ORDER).remove(HIDDEN).apply()
}
