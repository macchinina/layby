package app.layby.tv

import app.layby.tr
import android.util.Xml
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * TV guide (XMLTV). Keeps only what's useful in the car: from 3 hours ago to 30 hours ahead,
 * and only for channels that are in the playlists.
 */
object Epg {
    /** guide channel id (lowercase) -> programmes sorted by start */
    @Volatile var byId: Map<String, List<Programme>> = emptyMap()
    /** normalised display name -> guide channel id, to match channels that have no tvg-id */
    @Volatile var nameToId: Map<String, String> = emptyMap()

    private val FMT = ThreadLocal.withInitial { SimpleDateFormat("yyyyMMddHHmmss Z", Locale.US) }
    private val FMT_NOZONE = ThreadLocal.withInitial { SimpleDateFormat("yyyyMMddHHmmss", Locale.US) }

    fun norm(s: String) = s.lowercase().replace(Regex("[^a-z0-9]"), "")

    private fun time(s: String): Long = try {
        if (s.trim().length > 14) FMT.get()!!.parse(s.trim())!!.time else FMT_NOZONE.get()!!.parse(s.trim().take(14))!!.time
    } catch (e: Exception) { 0L }

    /** Downloads and parses one guide; merges into [into]. wanted = ids and names of our channels (null = keep all). */
    fun parse(url: String, wantedIds: Set<String>, wantedNames: Set<String>,
              into: HashMap<String, MutableList<Programme>>, names: HashMap<String, String>) {
        val from = System.currentTimeMillis() - 3 * 3600_000L
        val to = System.currentTimeMillis() + 30 * 3600_000L
        val nameIds = HashSet(names.values)
        TvNet.open(url, 180_000) { input ->
            val p = Xml.newPullParser()
            p.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
            p.setInput(input, null)
            var chanId: String? = null
            var progChan = ""; var start = 0L; var stop = 0L
            var title = ""; var desc = ""; var icon = ""; var cat = ""
            var inProg = false
            var ev = p.eventType
            while (ev != XmlPullParser.END_DOCUMENT) {
                if (ev == XmlPullParser.START_TAG) {
                    when (p.name) {
                        "channel" -> chanId = p.getAttributeValue(null, "id")?.lowercase()
                        "display-name" -> if (chanId != null && !inProg) {
                            val n = norm(p.nextText())
                            if (n.isNotEmpty() && n in wantedNames && !names.containsKey(n)) { names[n] = chanId!!; nameIds += chanId!! }
                        }
                        "programme" -> {
                            inProg = true
                            progChan = p.getAttributeValue(null, "channel")?.lowercase().orEmpty()
                            start = time(p.getAttributeValue(null, "start").orEmpty())
                            stop = time(p.getAttributeValue(null, "stop").orEmpty())
                            title = ""; desc = ""; icon = ""; cat = ""
                        }
                        "title" -> if (inProg && title.isEmpty()) title = p.nextText().trim()
                        "desc" -> if (inProg && desc.isEmpty()) desc = p.nextText().trim()
                        "category" -> if (inProg && cat.isEmpty()) cat = p.nextText().trim()
                        "icon" -> if (inProg && icon.isEmpty()) icon = p.getAttributeValue(null, "src").orEmpty()
                    }
                } else if (ev == XmlPullParser.END_TAG) {
                    when (p.name) {
                        "channel" -> chanId = null
                        "programme" -> {
                            inProg = false
                            val keep = stop > from && start < to && progChan.isNotEmpty() &&
                                (progChan in wantedIds || progChan in nameIds)
                            if (keep) into.getOrPut(progChan) { ArrayList() }
                                .add(Programme(start, stop, title, desc.take(400), icon, cat))
                        }
                    }
                }
                ev = p.next()
            }
        }
    }

    fun finish(into: HashMap<String, MutableList<Programme>>, names: HashMap<String, String>) {
        byId = into.mapValues { (_, v) -> v.sortedBy { it.start }.distinctBy { it.start } }
        nameToId = HashMap(names)
    }

    fun idFor(ch: Channel): String? {
        val id = ch.tvgId.lowercase()
        if (id.isNotEmpty() && byId.containsKey(id)) return id
        return nameToId[norm(ch.originalName)] // the playlist's name, even after a rename
    }

    fun now(ch: Channel, t: Long = System.currentTimeMillis()): Programme? =
        idFor(ch)?.let { id -> byId[id]?.firstOrNull { it.start <= t && it.stop > t } }

    fun upcoming(ch: Channel, n: Int, t: Long = System.currentTimeMillis()): List<Programme> =
        idFor(ch)?.let { id -> byId[id]?.filter { it.start > t }?.take(n) } ?: emptyList()

    // ---------- cache ----------

    /** Saved piece by piece (the guide for thousands of channels is large). */
    fun write(f: java.io.File) {
        val tmp = java.io.File(f.path + ".tmp")
        android.util.JsonWriter(tmp.bufferedWriter()).use { w ->
            w.beginObject()
            w.name("p").beginObject()
            byId.forEach { (id, list) ->
                w.name(id).beginArray()
                list.forEach { p -> w.beginArray(); w.value(p.start); w.value(p.stop); w.value(p.title); w.value(p.desc); w.value(p.icon); w.value(p.category); w.endArray() }
                w.endArray()
            }
            w.endObject()
            w.name("n").beginObject(); nameToId.forEach { (k, v) -> w.name(k).value(v) }; w.endObject()
            w.endObject()
        }
        tmp.renameTo(f)
    }

    fun read(f: java.io.File) {
        val m = HashMap<String, List<Programme>>()
        val names = HashMap<String, String>()
        android.util.JsonReader(f.bufferedReader()).use { r ->
            r.beginObject()
            while (r.hasNext()) when (r.nextName()) {
                "p" -> {
                    r.beginObject()
                    while (r.hasNext()) {
                        val id = r.nextName(); val l = ArrayList<Programme>()
                        r.beginArray()
                        while (r.hasNext()) {
                            r.beginArray()
                            val p = Programme(r.nextLong(), r.nextLong(), r.nextString(), r.nextString(), r.nextString(), r.nextString())
                            while (r.hasNext()) r.skipValue()
                            r.endArray(); l += p
                        }
                        r.endArray(); m[id] = l
                    }
                    r.endObject()
                }
                "n" -> { r.beginObject(); while (r.hasNext()) names[r.nextName()] = r.nextString(); r.endObject() }
                else -> r.skipValue()
            }
            r.endObject()
        }
        byId = m; nameToId = names
    }
}
