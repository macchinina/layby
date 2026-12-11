package app.layby

import android.content.Context

/**
 * The cockpit looks, read from the cockpit's own files (so the list is always the one the car shows), and the one
 * chosen on the phone. The car's cockpit reads the choice on its next update.
 */
object CockpitLooks {
    class Look(val id: String, val cat: String, val name: String)

    private val FILES = listOf("cockpits_futuristic.js", "cockpits_cars.js", "cockpits_cartoon.js", "cockpits_f1.js")
    @Volatile private var cache: List<Look>? = null

    fun all(c: Context): List<Look> = cache ?: load(c).also { cache = it }

    private fun load(c: Context): List<Look> {
        val out = ArrayList<Look>()
        val reg = Regex("id: '([a-z0-9_]+)', cat: '([a-z0-9_]+)',\\s*\\n\\s*name: '([^']+)'")
        val f1 = Regex("\\['(f1_[a-z0-9_]+)', '([^']+)'")
        FILES.forEach { f ->
            val js = try { c.assets.open("cockpit/$f").bufferedReader().use { it.readText() } } catch (_: Exception) { "" }
            reg.findAll(js).forEach { m -> out += Look(m.groupValues[1], m.groupValues[2], m.groupValues[3]) }
            if (f == "cockpits_f1.js") f1.findAll(js).forEach { m -> out += Look(m.groupValues[1], "f1", m.groupValues[2]) }
        }
        return out
    }

    fun chosen(c: Context): String = Prefs.sp(c).getString("cockpit_theme", "ship") ?: "ship"
    fun choose(c: Context, id: String) { Prefs.sp(c).edit().putString("cockpit_theme", id).apply() }
    fun chosenName(c: Context): String = all(c).firstOrNull { it.id == chosen(c) }?.name ?: chosen(c)

    fun catName(cat: String) = when (cat) {
        "futuristic" -> tr("Futuristic"); "cars" -> tr("Classic cars"); "cartoon" -> tr("Cartoon"); "f1" -> tr("Formula One"); else -> cat
    }
}
