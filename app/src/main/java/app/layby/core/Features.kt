package app.layby.core

/**
 * The 5.0 families every feature sits in, on the phone and the car: Watch, Listen, Play, Relax (Home holds pins,
 * Continue and Break). The keys are 4.x's own section and tile keys, unchanged, so hiding, order and data carry over.
 */
enum class Family { WATCH, LISTEN, PLAY, RELAX, HOME }

object Features {
    data class Feature(val key: String, val family: Family, val parkedOnly: Boolean)

    /** Every built-in feature, in each family's default order. */
    val ALL: List<Feature> = listOf(
        Feature("x:continue", Family.WATCH, true),
        Feature("b:tv", Family.WATCH, true),
        Feature("b:vod", Family.WATCH, true),
        Feature("x:streaming", Family.WATCH, true),
        Feature("x:freetv", Family.WATCH, true),
        Feature("b:media", Family.WATCH, true),
        Feature("b:videos", Family.WATCH, true),
        Feature("b:radio", Family.LISTEN, false),
        Feature("b:podcasts", Family.LISTEN, false),
        Feature("b:music", Family.LISTEN, false),
        Feature("b:books", Family.LISTEN, false),
        Feature("b:spotify", Family.LISTEN, false),
        Feature("b:games", Family.PLAY, true),
        Feature("b:retro", Family.PLAY, true),
        Feature("b:spaceship", Family.RELAX, false),
        Feature("b:saver", Family.RELAX, true),
        Feature("b:pause", Family.RELAX, true),
        Feature("x:phone", Family.HOME, true),
        Feature("x:sport", Family.HOME, false),
    )

    private val BY_KEY = ALL.associateBy { it.key }

    /** The family of any tile or section key: services are Watch, phone apps Home, unknown keys Home. */
    fun familyOf(key: String): Family = when {
        key.startsWith("s:") -> Family.WATCH
        key.startsWith("a:") || key == "b:remoteplay" -> Family.HOME
        else -> BY_KEY[key]?.family ?: Family.HOME
    }

    /** Features of one family, in default order, without the sections the user turned off. */
    fun inFamily(f: Family, sectionsOff: Set<String>): List<Feature> = ALL.filter { it.family == f && it.key !in sectionsOff }
}
