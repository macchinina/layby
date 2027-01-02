package app.layby.tv

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * The user's own changes to Live TV channels (6.2): another name, another logo, hidden, and a place in its country's
 * list. Kept in a small file by channel key, so they survive every playlist refresh; only edited channels are in it,
 * never the whole list. Channels that are no longer in any playlist keep their edits, in case they come back.
 */
object ChannelEdits {
    class Edit(var name: String = "", var logo: String = "", var hidden: Boolean = false)

    @Volatile private var edits: MutableMap<String, Edit>? = null
    /** Per country: the keys the user moved, in the order they chose. */
    @Volatile private var orders: MutableMap<String, MutableList<String>>? = null

    /** In its own folder so the backup file carries it (restored files are read the next time Layby starts). */
    private fun file(c: Context) = File(File(c.filesDir, "tv-edits").apply { mkdirs() }, "edits.json")

    @Synchronized private fun load(c: Context) {
        if (edits != null) return
        val e = HashMap<String, Edit>(); val o = HashMap<String, MutableList<String>>()
        try {
            val f = file(c)
            if (f.exists()) {
                val j = JSONObject(f.readText())
                j.optJSONObject("edits")?.let { m ->
                    for (k in m.keys()) m.optJSONObject(k)?.let { x ->
                        e[k] = Edit(x.optString("n"), x.optString("l"), x.optBoolean("h"))
                    }
                }
                j.optJSONObject("order")?.let { m ->
                    for (k in m.keys()) m.optJSONArray(k)?.let { a -> o[k] = MutableList(a.length()) { a.optString(it) } }
                }
            }
        } catch (_: Exception) { /* a broken file means no edits, never a crash */ }
        edits = e; orders = o
    }

    @Synchronized private fun save(c: Context) {
        val j = JSONObject()
        val m = JSONObject()
        edits.orEmpty().forEach { (k, v) ->
            if (v.name.isBlank() && v.logo.isBlank() && !v.hidden) return@forEach
            m.put(k, JSONObject().apply { if (v.name.isNotBlank()) put("n", v.name); if (v.logo.isNotBlank()) put("l", v.logo); if (v.hidden) put("h", true) })
        }
        j.put("edits", m)
        val o = JSONObject(); orders.orEmpty().forEach { (k, v) -> if (v.isNotEmpty()) o.put(k, JSONArray(v)) }
        j.put("order", o)
        val f = file(c); val tmp = File(f.parentFile, "edits.tmp")
        try { tmp.writeText(j.toString()); tmp.renameTo(f) } catch (_: Exception) { tmp.delete() }
    }

    fun get(c: Context, key: String): Edit? { load(c); return edits!![key] }
    fun isEdited(c: Context, key: String): Boolean { load(c); return edits!![key] != null || orders!!.values.any { key in it } }

    /** Names and logos as the user set them; the playlist's own are kept in [Channel.originalName] / [Channel.originalLogo]. */
    @Synchronized fun applyLooks(c: Context, list: List<Channel>) {
        load(c)
        val e = edits!!
        for (ch in list) {
            val x = e[ch.key]
            ch.name = x?.name?.takeIf { it.isNotBlank() } ?: ch.originalName
            ch.editing = true
            ch.logo = x?.logo?.takeIf { it.isNotBlank() } ?: ch.originalLogo
            ch.editing = false
        }
    }

    /** The channels to show: hidden ones left out, moved ones first in their country, in the chosen order. */
    @Synchronized fun visible(c: Context, list: List<Channel>): List<Channel> {
        load(c)
        val e = edits!!
        return arrange(list, { it.key }, { e[it]?.hidden == true }, orders!!)
    }

    /** Leaves out hidden items and puts moved ones first, in the chosen order; the rest keep the playlist's order. */
    internal fun <T> arrange(list: List<T>, key: (T) -> String, hidden: (String) -> Boolean, orders: Map<String, List<String>>): List<T> {
        val shown = list.filter { !hidden(key(it)) }
        if (orders.isEmpty()) return shown
        val rank = HashMap<String, Int>()
        orders.values.forEach { keys -> keys.forEachIndexed { i, k -> rank[k] = i } }
        return shown.withIndex().sortedWith(compareBy({ rank[key(it.value)] ?: Int.MAX_VALUE }, { it.index })).map { it.value }
    }

    fun rename(c: Context, key: String, name: String) = change(c, key) { it.name = name.trim() }
    fun setLogo(c: Context, key: String, url: String) = change(c, key) { it.logo = url.trim() }
    fun setHidden(c: Context, key: String, hidden: Boolean) = change(c, key) { it.hidden = hidden }

    /** Moves a channel one place up (-1) or down (+1) among the visible channels of its country. */
    fun move(c: Context, ch: Channel, countryList: List<Channel>, by: Int) {
        load(c)
        val keys = countryList.map { it.key }.toMutableList()
        val i = keys.indexOf(ch.key); val j = i + by
        if (i < 0 || j !in keys.indices) return
        keys[i] = keys[j].also { keys[j] = keys[i] }
        // Keep the order only up to the last moved channel, so new channels from the playlist still appear after.
        // Never shorter than what was saved, or an earlier move further down would be undone.
        synchronized(this) { orders!![ch.country] = keys.take(maxOf(maxOf(i, j) + 1, orders!![ch.country]?.size ?: 0)).toMutableList() }
        save(c); TvRepo.editsChanged(c)
    }

    fun reset(c: Context, key: String, country: String) {
        load(c)
        synchronized(this) { edits!!.remove(key); orders!![country]?.remove(key) }
        save(c); TvRepo.editsChanged(c)
    }

    private fun change(c: Context, key: String, f: (Edit) -> Unit) {
        load(c)
        synchronized(this) { f(edits!!.getOrPut(key) { Edit() }) }
        save(c); TvRepo.editsChanged(c)
    }
 
    /** After a restore: read the file again. */
    @Synchronized fun forget() { edits = null; orders = null }
}
