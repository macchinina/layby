package app.layby

import android.content.Context
import org.json.JSONObject
import java.util.Locale

/**
 * Layby's languages. The English text in the code is the key; translations live in assets/i18n/<lang>.json
 * ("English text": "translation", with %1$s for the parts filled in). Missing translations show the English.
 * The choice is in Help & settings › Language; "system" follows the phone's language when Layby has it.
 */
object L10n {
    /** Code to name, in the language itself. */
    val LANGUAGES = linkedMapOf("system" to "", "en" to "English", "it" to "Italiano", "fr" to "Français", "es" to "Español", "de" to "Deutsch", "pl" to "Polski", "tr" to "Türkçe", "ar" to "العربية", "zh" to "简体中文", "pt" to "Português (Brasil)")
    private const val PREF = "language"

    @Volatile private var map: Map<String, String> = emptyMap()
    @Volatile var lang = "en"
        private set

    fun chosen(c: Context): String = Prefs.sp(c).getString(PREF, "system") ?: "system"

    /** True when a language was picked in Help & settings, rather than following the phone. */
    @Volatile var picked = false
        private set

    /** The language actually used for a choice ("system" resolved). */
    fun resolve(choice: String): String {
        if (choice != "system") return choice
        val loc = Locale.getDefault()
        // Layby has Simplified Chinese only: phones set to Traditional (Taiwan, Hong Kong, Macau) stay in English.
        if (loc.language == "zh") {
            val traditional = loc.script == "Hant" || (loc.script.isEmpty() && loc.country in setOf("TW", "HK", "MO"))
            return if (traditional) "en" else "zh"
        }
        return loc.language.takeIf { it in LANGUAGES && it != "system" } ?: "en"
    }

    /** Loads the language once, before any screen is drawn (Application start). */
    fun init(c: Context) {
        picked = chosen(c) != "system"
        val l = resolve(chosen(c))
        if (l == lang && (l == "en" || map.isNotEmpty())) return
        lang = l
        map = if (l == "en") emptyMap() else try {
            val j = JSONObject(c.assets.open("i18n/$l.json").bufferedReader().readText())
            buildMap { j.keys().forEach { k -> put(k, j.getString(k)) } }
        } catch (e: Exception) { emptyMap() }
    }

    fun set(c: Context, choice: String) { Prefs.sp(c).edit().putString(PREF, choice).commit() }

    /** English text for keys that only exist to tell two meanings apart (a game's "Play" and a video's "Play"). */
    private val EN = mapOf("Play media" to "Play")

    fun t(s: String): String = map[s] ?: EN[s] ?: s
}

/** Translated text. With [args], the text has %1$s, %2$s… placeholders. */
fun tr(s: String, vararg args: Any?): String {
    val t = L10n.t(s)
    return if (args.isEmpty()) t else try { String.format(t, *args) } catch (e: Exception) { String.format(s, *args) }
}
