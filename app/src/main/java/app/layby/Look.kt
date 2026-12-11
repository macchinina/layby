package app.layby

import android.content.Context

/**
 * Layby's two looks for the home screens (phone launchpad and car home): light and friendly by day, a soft dark one
 * at night. Day or night follows the sun where the car is (Help › Night mode on the car), like the cockpit.
 */
object Look {
    class Palette(
        val dark: Boolean,
        val bg: Int, val sidebar: Int, val card: Int, val card2: Int, val line: Int,
        val text: Int, val muted: Int,
        val accent: Int,        // coral: progress, selection, small marks
        val accentStrong: Int,  // coral that white text can sit on
        val parkedBg: Int, val parkedFg: Int,
        val drivingBg: Int, val drivingFg: Int,
        val lockedBg: Int, val lockedFg: Int,
        val noteBg: Int, val noteFg: Int,
    )

    val LIGHT = Palette(
        dark = false,
        bg = 0xFFF8F5F2.toInt(), sidebar = 0xFF242638.toInt(), card = 0xFFFFFFFF.toInt(), card2 = 0xFFF0EDF4.toInt(), line = 0xFFE6E3EA.toInt(),
        text = 0xFF202235.toInt(), muted = 0xFF56596C.toInt(),
        accent = 0xFFE94560.toInt(), accentStrong = 0xFFB92345.toInt(),
        parkedBg = 0xFFDCFCE7.toInt(), parkedFg = 0xFF166534.toInt(),
        drivingBg = 0xFFFEF3C7.toInt(), drivingFg = 0xFF854D0E.toInt(),
        lockedBg = 0xFFE8E7EC.toInt(), lockedFg = 0xFF55586A.toInt(),
        noteBg = 0xFFFFF4E0.toInt(), noteFg = 0xFF6B4A0E.toInt(),
    )

    val DARK = Palette(
        dark = true,
        bg = 0xFF0E0E16.toInt(), sidebar = 0xFF0A0A10.toInt(), card = 0xFF1C1C26.toInt(), card2 = 0xFF262635.toInt(), line = 0xFF2C2C3A.toInt(),
        text = 0xFFF2F2F5.toInt(), muted = 0xFFA0A0B2.toInt(),
        accent = 0xFFE94560.toInt(), accentStrong = 0xFFB92345.toInt(),
        parkedBg = 0xFF4ADE80.toInt(), parkedFg = 0xFF0E0E16.toInt(),
        drivingBg = 0xFFF5A524.toInt(), drivingFg = 0xFF0E0E16.toInt(),
        lockedBg = 0xFF16161F.toInt(), lockedFg = 0xFF8A8A9C.toInt(),
        noteBg = 0xFF2A2214.toInt(), noteFg = 0xFFF5D9A8.toInt(),
    )

    fun of(c: Context): Palette = if (Night.isNight(c)) DARK else LIGHT

    /** A category's soft circle behind its icon, and the icon's colour (dark on pastel by day, light on deep at night). */
    class Hue(val bgDay: Int, val fgDay: Int, val bgNight: Int, val fgNight: Int) {
        fun bg(p: Palette) = if (p.dark) bgNight else bgDay
        fun fg(p: Palette) = if (p.dark) fgNight else fgDay
    }

    val TV = Hue(0xFFFDE2E7.toInt(), 0xFFB92345.toInt(), 0xFF3A1C25.toInt(), 0xFFFF8FA3.toInt())
    val STREAM = Hue(0xFFEDE9FE.toInt(), 0xFF5B3CC4.toInt(), 0xFF2A2346.toInt(), 0xFFB9A7FF.toInt())
    val MUSIC = Hue(0xFFFCE7F3.toInt(), 0xFFA3236B.toInt(), 0xFF3A1C30.toInt(), 0xFFF59ACB.toInt())
    val COCKPIT = Hue(0xFFFEF3C7.toInt(), 0xFF7A5000.toInt(), 0xFF3A2E12.toInt(), 0xFFF5C451.toInt())
    val GAMES = Hue(0xFFDCFCE7.toInt(), 0xFF166534.toInt(), 0xFF163323.toInt(), 0xFF7BE0A0.toInt())
    val MEDIA = Hue(0xFFE0F2FE.toInt(), 0xFF0B5C8A.toInt(), 0xFF12293A.toInt(), 0xFF8CCBF5.toInt())
    val BOOKS = Hue(0xFFFFEDD5.toInt(), 0xFF9A4A0B.toInt(), 0xFF3A2614.toInt(), 0xFFF7B277.toInt())
    val SAVER = Hue(0xFFE6FFFA.toInt(), 0xFF0F766E.toInt(), 0xFF123331.toInt(), 0xFF7FDCCF.toInt())
    val RETRO = Hue(0xFFEDE4FF.toInt(), 0xFF4B2A8A.toInt(), 0xFF261A3D.toInt(), 0xFFB9A2F2.toInt())
    val PHONE = Hue(0xFFEEF0F4.toInt(), 0xFF3F4556.toInt(), 0xFF24262F.toInt(), 0xFFC5C9D6.toInt())

    /** What a home tile looks like and whether it may open while driving (cockpit only; music has its own player). */
    class TileLook(val label: String, val icon: Int, val hue: Hue, val drivingOk: Boolean = false)

    fun tile(key: String, label: String): TileLook = when {
        key == "b:tv" -> TileLook(tr("Live TV"), R.drawable.ic_tv, TV)
        key.startsWith("s:") -> TileLook(label, R.drawable.ms_video, STREAM)
        key == "b:spotify" -> TileLook(tr("Music · lyrics"), R.drawable.ms_lyrics, MUSIC)
        key == "b:spaceship" -> TileLook(tr("Cockpit"), R.drawable.ms_rocket, COCKPIT, drivingOk = true)
        key == "b:games" -> TileLook(tr("Games"), R.drawable.ms_games, GAMES)
        key == "b:retro" -> TileLook(tr("Retro console"), R.drawable.ms_retro, RETRO)
        key == "b:media" -> TileLook(tr("My media"), R.drawable.ms_folder, MEDIA)
        key == "b:books" -> TileLook(tr("Books"), R.drawable.ms_book, BOOKS)
        key == "b:saver" -> TileLook(tr("Screensaver"), R.drawable.ms_landscape, SAVER)
        key == "b:videos" -> TileLook(tr("Phone videos"), R.drawable.ms_video, MEDIA)
        key == "b:remoteplay" -> TileLook(tr("Phone screen"), R.drawable.ms_screen, PHONE)
        key.startsWith("a:") -> TileLook(label, R.drawable.ms_apps, PHONE)
        else -> TileLook(label, R.drawable.ms_apps, PHONE)
    }
}
