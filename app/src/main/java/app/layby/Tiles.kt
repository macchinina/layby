package app.layby

import android.content.Context

/**
 * The order of the tiles on the car's home screen (Live TV, Radio, Spotify, Books, PS Remote Play, Screensaver,
 * your streaming services and your phone apps), and which built-in ones are hidden.
 * New tiles go at the end until you move them.
 */
object Tiles {
    private const val ORDER = "tile_order"
    private const val HIDDEN = "tile_hidden"
    private const val SECTIONS_OFF = "section_off"

    class Tile(val key: String, val label: String, val builtIn: Boolean)

    private val BUILT_IN = listOf(
        "b:tv" to "Live TV", "b:vod" to "Films & series", "b:radio" to "Radio", "b:podcasts" to "Podcasts", "b:music" to "My music", "b:spotify" to "Spotify · Lyrics", "b:books" to "Books",
        "b:remoteplay" to "Phone screen", "b:saver" to "Screensaver", "b:pause" to "Break", "b:videos" to "Phone videos", "b:spaceship" to "Spaceship mode", "b:games" to "Games", "b:retro" to "Retro console", "b:media" to "My media",
    )

    /** Every tile that could be on the car, in your order. */
    fun all(c: Context): List<Tile> {
        val tiles = BUILT_IN.map { Tile(it.first, it.second, true) } +
            Sites.load(c).map { Tile("s:" + it.url, it.name, false) } +
            PhoneApps.chosenApps(c).map { Tile("a:" + it.pkg, it.label, false) }
        val order = Prefs.sp(c).getString(ORDER, "")!!.split('\n').filter { it.isNotBlank() }.toMutableList()
        // 5.1: Films & series joins a saved order right after Live TV, not at the end
        if ("b:vod" !in order) order.indexOf("b:tv").let { if (it >= 0) order.add(it + 1, "b:vod") }
        return tiles.sortedBy { t -> order.indexOf(t.key).let { if (it < 0) 1000 + tiles.indexOf(t) else it } }
    }

    fun hidden(c: Context): Set<String> = Prefs.sp(c).getStringSet(HIDDEN, emptySet())!!.toSet()

    fun setHidden(c: Context, key: String, hide: Boolean) {
        val s = hidden(c).toMutableSet(); if (hide) s += key else s -= key
        Prefs.sp(c).edit().putStringSet(HIDDEN, s).apply()
    }

    /** The tiles to show on the car, in order: hidden ones and those of a section turned off are left out. */
    fun visible(c: Context): List<Tile> { val h = hidden(c); val off = sectionsOff(c); return all(c).filter { it.key !in h && on(off, it.key) } }

    // ---------- sections (4.0): whole parts of Layby, each with its own switch ----------
    // A built-in section has its tile's key ("b:tv"); the others have an "x:" key. They're kept apart from the
    // hidden tiles: hiding a tile only takes it off the home, turning a section off closes every way in.
    // Turning one off keeps its data.

    class Section(val key: String, val label: String, val note: String)

    val SECTIONS = listOf(
        Section("b:tv", "Live TV", "IPTV: your playlists, the guide and recordings"),
        Section("b:radio", "Radio", "Internet radio stations from around the world"),
        Section("b:podcasts", "Podcasts", "The podcasts you follow, with your place kept"),
        Section("b:music", "My music", "Songs from folders you pick on this phone"),
        Section("x:streaming", "Streaming services", "Your services' websites and Find a film or series"),
        Section("x:freetv", "Free TV", "Broadcasters' free live channels for your country, on the car's home"),
        Section("x:continue", "Continue watching", "The row of what you were watching"),
        Section("b:media", "My media", "Plex, Jellyfin, Emby and Kodi"),
        Section("b:spotify", "Music · lyrics", "The song playing, with its words and video"),
        Section("b:videos", "Phone videos", "The videos saved on this phone"),
        Section("b:books", "Books", "Free audiobooks, with the book's text"),
        Section("b:games", "Games", "Kart, card games and the other games"),
        Section("b:retro", "Retro console", "Your own NES, Game Boy and GBA games"),
        Section("b:spaceship", "Cockpit", "Spaceship mode and the drive view"),
        Section("b:saver", "Screensaver", "Aerial videos while you wait"),
        Section("b:pause", "Break", "A break timer, ambience and your photos; charging in EV mode"),
        Section("x:phone", "Phone apps and screen", "Your phone's apps and the whole phone screen on the car"),
        Section("x:sport", "Sport", "Your teams' next games on the car's home"),
    )

    /** The section a tile or section key belongs to. */
    internal fun sectionOf(key: String) = when {
        key.startsWith("s:") -> "x:streaming"
        key.startsWith("a:") || key == "b:remoteplay" -> "x:phone"
        key == "b:vod" -> "b:tv" // part of Live TV (IPTV)
        else -> key
    }

    /** With these sections turned off, is this key's section on? */
    internal fun on(off: Set<String>, key: String) = sectionOf(key) !in off

    fun sectionsOff(c: Context): Set<String> = Prefs.sp(c).getStringSet(SECTIONS_OFF, emptySet())!!.toSet()

    /** Is the section of this tile ("b:tv", "s:…", "a:…") or this section ("x:sport") turned on? */
    fun on(c: Context, key: String) = on(sectionsOff(c), key)

    fun setSection(c: Context, key: String, on: Boolean) {
        val s = sectionsOff(c).toMutableSet(); if (on) s -= key else s += key
        Prefs.sp(c).edit().putStringSet(SECTIONS_OFF, s).apply()
    }

    fun move(c: Context, key: String, delta: Int) {
        val l = all(c).map { it.key }.toMutableList()
        val i = l.indexOf(key); val j = i + delta
        if (i < 0 || j !in l.indices) return
        val t = l[i]; l[i] = l[j]; l[j] = t
        Prefs.sp(c).edit().putString(ORDER, l.joinToString("\n")).apply()
    }

    fun reset(c: Context) = Prefs.sp(c).edit().remove(ORDER).remove(HIDDEN).apply()
}
