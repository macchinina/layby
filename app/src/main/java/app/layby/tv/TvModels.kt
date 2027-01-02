package app.layby.tv

/** A playlist the user added. type = "m3u" or "xtream". For Xtream, url is the server address. */
data class SourceCfg(
    val id: String,
    val name: String,
    val type: String,
    val url: String,
    val user: String = "",
    val pass: String = "",
    val epgUrl: String = "",
    /** Backup server addresses for the same account ("http://host:port"), tried when the main one fails. */
    val mirrors: List<String> = emptyList(),
    /** What to keep from this playlist: "all", "countries" (filterKeys = country codes) or "channels" (channel keys). */
    val filterMode: String = "all",
    val filterKeys: List<String> = emptyList(),
)

/** Result of the last check of a source. expiresAt = 0 when unknown. */
data class SourceStatus(
    val ok: Boolean,
    val message: String,
    val checkedAt: Long,
    val expiresAt: Long = 0,
    val maxConn: Int = 0,
    val activeConn: Int = 0,
    val channels: Int = 0,
    val failures: Int = 0,
    val hasEpg: Boolean = false,
)

/** One entry as it appears in one playlist. */
data class RawChannel(
    val sourceId: String,
    val name: String,
    val logo: String,
    val tvgId: String,
    val group: String,
    val url: String,
    /** 5.2.0-beta2: the title as read before (after the last comma), only to keep keys saved with it. */
    val legacyName: String = name,
)

/** A channel merged across all sources: same name + country = same channel, with one stream per source. */
class Channel(val key: String, name: String, val country: String, val group: String) {
    /** As the playlist names it; [name] can be the user's own (6.2 channel editor). */
    val originalName: String = name
    var name: String = name
    /** The playlist's logo; [logo] can be the user's own. Set [logo] while loading: it becomes the original too. */
    var originalLogo: String = ""
    var logo: String = ""
        set(v) { field = v; if (originalLogo.isEmpty() && !editing) originalLogo = v }
    internal var editing = false
    var tvgId: String = ""
    val streams = LinkedHashMap<String, String>() // sourceId -> stream url
    /** Every version of this channel: same channel, same country, different quality or playlist. */
    val variants = ArrayList<Variant>()
    /** The qualities on offer, best first ("4K", "FHD", "HD", "SD", or "" when the playlist doesn't say). */
    fun qualities(): List<String> = variants.map { it.quality }.distinct().sortedBy { Countries.qualityRank(it) }
    /** Every playlist group this channel appears in (the same channel is often listed in several). */
    val groups = LinkedHashSet<String>().apply { add(group) }
}

/** One link to a channel: which playlist, which quality, and the address. */
data class Variant(val sourceId: String, val quality: String, val url: String)

data class Programme(
    val start: Long,
    val stop: Long,
    val title: String,
    val desc: String,
    val icon: String,
    val category: String,
) {
    fun progress(now: Long = System.currentTimeMillis()): Float =
        if (stop <= start) 0f else ((now - start).toFloat() / (stop - start)).coerceIn(0f, 1f)

    val isFilmOrSeries: Boolean
        get() = Regex("(?i)film|movie|cinema|serie|series|telefilm|fiction|drama|show").containsMatchIn(category)
}

/** Country detection and channel-name cleanup for messy IPTV playlists. */
object Countries {
    /** Shown first, in this order; the rest follow by number of channels. */
    /** The phone's own country is listed first; the rest by number of channels. */
    val PREFERRED: List<String>
        get() = java.util.Locale.getDefault().country.uppercase().let { listOf(if (it == "GB") "UK" else it) }

    private val NAMES = mapOf(
        "IT" to "Italy", "FR" to "France", "MC" to "Monaco", "UK" to "United Kingdom", "DE" to "Germany",
        "ES" to "Spain", "PT" to "Portugal", "CH" to "Switzerland", "AT" to "Austria", "NL" to "Netherlands",
        "BE" to "Belgium", "US" to "United States", "PL" to "Poland", "RO" to "Romania", "AL" to "Albania",
        "TR" to "Turkey", "GR" to "Greece", "IE" to "Ireland", "SE" to "Sweden", "NO" to "Norway",
        "DK" to "Denmark", "FI" to "Finland", "BR" to "Brazil", "AR" to "Argentina", "MX" to "Mexico",
        "CA" to "Canada", "RU" to "Russia", "UA" to "Ukraine", "HR" to "Croatia", "RS" to "Serbia",
        "MA" to "Morocco", "AE" to "Arab", "IN" to "India", "OTHER" to "Other",
    )

    private val ALIASES = mapOf(
        "ITA" to "IT", "ITALY" to "IT", "ITALIA" to "IT", "FRA" to "FR", "FRANCE" to "FR", "MONACO" to "MC",
        "GB" to "UK", "GBR" to "UK", "ENGLAND" to "UK", "UNITED KINGDOM" to "UK", "DEU" to "DE", "GER" to "DE",
        "GERMANY" to "DE", "DEUTSCHLAND" to "DE", "ESP" to "ES", "SPAIN" to "ES", "ESPANA" to "ES",
        "PORTUGAL" to "PT", "POR" to "PT", "SUI" to "CH", "SWISS" to "CH", "SWITZERLAND" to "CH",
        "USA" to "US", "NETHERLANDS" to "NL", "NED" to "NL", "BELGIUM" to "BE", "AUSTRIA" to "AT",
        "POLAND" to "PL", "TURKEY" to "TR", "GREECE" to "GR", "ARABIC" to "AE", "ARAB" to "AE",
        "CANADA" to "CA", "BRAZIL" to "BR", "MEXICO" to "MX", "INDIA" to "IN",
    )

    fun name(code: String) = NAMES[code] ?: code

    /** Every country with a name. */
    fun known(): List<String> = NAMES.keys.toList()

    /** Flag emoji for a country code ("UK" uses the GB flag). */
    fun flag(code: String): String {
        val cc = if (code == "UK") "GB" else code
        if (cc.length != 2 || !cc.all { it in 'A'..'Z' }) return "\uD83C\uDF10"
        return String(Character.toChars(0x1F1E6 + (cc[0] - 'A'))) + String(Character.toChars(0x1F1E6 + (cc[1] - 'A')))
    }

    fun detect(group: String, name: String, tvgId: String): String {
        // 1. tvg-id like "Rai1.it" or "TF1.fr@HD"
        Regex("\\.([a-zA-Z]{2})(@.*)?$").find(tvgId.trim())?.let { return norm(it.groupValues[1]) ?: "OTHER" }
        // 2. prefixes like "IT | Sport", "|IT| Rai 1", "IT: Rai 1", "[FR] TF1", "FR - TF1"
        for (s in listOf(group, name)) {
            Regex("^\\W*([A-Za-z]{2,3})\\W*[|:\\-\\]]").find(s)?.let { m -> norm(m.groupValues[1])?.let { return it } }
        }
        // 3. a country name somewhere in the group ("ITALIA SPORT", "Chaînes France")
        val g = " " + group.uppercase() + " "
        for ((alias, code) in ALIASES) if (alias.length > 3 && g.contains(alias)) return code
        return "OTHER"
    }

    private fun norm(raw: String): String? {
        val u = raw.uppercase()
        ALIASES[u]?.let { return it }
        return if (NAMES.containsKey(u) && u != "OTHER") u else null
    }

    private val QUALITY = Regex("(?i)\\b(FHD|UHD|HD|SD|HEVC|H\\.?265|H\\.?264|4K|8K|1080[pi]?|720p|50 ?fps|60 ?fps|HDR|RAW|VIP|backup|bkp|multi ?audio)\\b")

    /** "IT: Rai 1 FHD [backup]" -> "Rai 1" */
    /** Reads the quality from a channel name: "NEWS 24 FHD" → "FHD", "RAI 1 4K HEVC" → "4K HEVC". */
    fun quality(n: String): String {
        val u = n.uppercase()
        val base = when {
            Regex("\\b(8K)\\b").containsMatchIn(u) -> "8K"
            Regex("\\b(4K|UHD|2160P?)\\b").containsMatchIn(u) -> "4K"
            Regex("\\b(FHD|1080[PI]?)\\b").containsMatchIn(u) -> "FHD"
            Regex("\\b(HD|720P?)\\b").containsMatchIn(u) -> "HD"
            Regex("\\b(SD|480P?|576P?)\\b").containsMatchIn(u) -> "SD"
            else -> ""
        }
        val extra = buildList {
            if (Regex("\\b(HEVC|H\\.?265)\\b").containsMatchIn(u)) add("HEVC")
            if (Regex("\\b(50|60) ?FPS\\b").containsMatchIn(u)) add("50/60fps")
            if (Regex("\\bRAW\\b").containsMatchIn(u)) add("RAW")
            if (Regex("\\b(BACKUP|BKP)\\b").containsMatchIn(u)) add("backup")
        }
        return (listOf(base) + extra).filter { it.isNotEmpty() }.joinToString(" ")
    }

    fun qualityRank(q: String): Int = when {
        q.startsWith("8K") -> 0; q.startsWith("4K") -> 1; q.startsWith("FHD") -> 2; q.startsWith("HD") -> 3
        q.isEmpty() -> 4; q.startsWith("SD") -> 6; else -> 5
    } * 10 + (if (q.contains("backup")) 5 else 0)

    fun cleanName(n: String): String {
        var s = n
        s = s.replace(Regex("^\\s*[|\\[(]?\\s*[A-Za-z]{2,3}\\s*[|\\])]\\s*"), "")
        s = s.replace(Regex("^\\s*[A-Za-z]{2,3}\\s*[:|\\-]\\s+"), "")
        s = s.replace(Regex("[\\[(][^\\])]*[\\])]"), " ")
        s = s.replace(QUALITY, " ")
        s = s.replace(Regex("[|•★◉●▶︎]+"), " ").replace(Regex("\\s{2,}"), " ")
        s = s.trim(' ', '-', ':', '.', '_')
        return s.ifBlank { n.trim() }
    }

    fun cleanGroup(g: String): String {
        var s = g.replace(Regex("^\\s*[|\\[(]?\\s*[A-Za-z]{2,3}\\s*[|\\])]\\s*"), "")
        s = s.replace(Regex("^\\s*[A-Za-z]{2,3}\\s*[:|\\-]\\s+"), "").trim(' ', '-', ':', '|')
        return s.ifBlank { "Channels" }
    }

    fun keyOf(clean: String, country: String) = country + ":" + clean.lowercase().replace(Regex("[^a-z0-9]"), "")
}
