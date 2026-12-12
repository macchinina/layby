package app.layby.tv

import app.layby.tr
import android.content.Context
import android.net.Uri
import app.layby.Prefs
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** The user's playlists (in backup order) and their health. */
object TvSources {
    private const val KEY = "tv_sources_v1"
    private const val STATUS = "tv_status_v1"

    fun all(c: Context): List<SourceCfg> {
        val raw = Prefs.sp(c).getString(KEY, null) ?: return emptyList()
        return try {
            val a = JSONArray(raw)
            (0 until a.length()).map { i ->
                val o = a.getJSONObject(i)
                val m = o.optJSONArray("mirrors")
                SourceCfg(o.getString("id"), o.getString("name"), o.getString("type"), o.getString("url"),
                    o.optString("user"), o.optString("pass"), o.optString("epg"),
                    if (m == null) emptyList() else (0 until m.length()).map { m.getString(it) },
                    o.optString("fmode", "all"),
                    o.optJSONArray("fkeys")?.let { k -> (0 until k.length()).map { k.getString(it) } } ?: emptyList())
            }
        } catch (e: Exception) { emptyList() }
    }

    fun save(c: Context, list: List<SourceCfg>) {
        val a = JSONArray()
        list.forEach {
            a.put(JSONObject().put("id", it.id).put("name", it.name).put("type", it.type).put("url", it.url)
                .put("user", it.user).put("pass", it.pass).put("epg", it.epgUrl).put("mirrors", JSONArray(it.mirrors))
                .put("fmode", it.filterMode).put("fkeys", JSONArray(it.filterKeys)))
        }
        Prefs.sp(c).edit().putString(KEY, a.toString()).apply()
    }

    fun add(c: Context, name: String, type: String, url: String, user: String, pass: String, epg: String): SourceCfg {
        val n = SourceCfg(UUID.randomUUID().toString().take(8), name, type, url.trim(), user.trim(), pass.trim(), epg.trim())
        save(c, all(c) + n)
        return n
    }

    /** Which channels these playlists keep: "all", "countries" or "channels". */
    fun setFilter(c: Context, ids: Collection<String>, mode: String, keys: List<String>) =
        save(c, all(c).map { if (it.id in ids) it.copy(filterMode = mode, filterKeys = if (mode == "all") emptyList() else keys) else it })

    fun filterLabel(s: SourceCfg): String = when (s.filterMode) {
        "countries" -> tr("Loads only: ") + s.filterKeys.joinToString(", ") { "${Countries.flag(it)} ${Countries.name(it)}" }
        "channels" -> tr("Loads only %1\$s chosen channel%2\$s", s.filterKeys.size, if (s.filterKeys.size == 1) "" else "s")
        else -> tr("Loads all channels")
    }

    fun move(c: Context, id: String, delta: Int) {
        val l = all(c).toMutableList()
        val i = l.indexOfFirst { it.id == id }
        val j = i + delta
        if (i < 0 || j !in l.indices) return
        val t = l[i]; l[i] = l[j]; l[j] = t
        save(c, l)
    }

    fun remove(c: Context, id: String) = save(c, all(c).filter { it.id != id })

    fun setMirrors(c: Context, id: String, mirrors: List<String>) =
        save(c, all(c).map { if (it.id == id) it.copy(mirrors = mirrors) else it })

    // ---------- backup servers ----------

    /** "scheme://host:port" of an address; accepts bare domains, full links and pasted playlist links. */
    fun baseOf(line: String): String? {
        var t = line.trim().split(Regex("\\s+")).firstOrNull()?.trim(',', ';') ?: return null
        if (t.isEmpty() || t.startsWith("#")) return null
        if (!t.contains("://")) t = "http://$t"
        val u = Uri.parse(t)
        val host = u.host?.takeIf { it.contains('.') || it == "localhost" } ?: return null
        val port = if (u.port > 0) ":${u.port}" else ""
        return "${u.scheme ?: "http"}://$host$port".lowercase()
    }

    /** The same link on another server: keeps the path and login, swaps "scheme://host:port". */
    fun swapBase(url: String, base: String): String = "$base/${url.substringAfter("://").substringAfter('/', "")}"

    /** The main server of a playlist. */
    fun mainBase(s: SourceCfg): String? = xtreamOf(s)?.base ?: baseOf(s.url)

    /** A stream link plus the same link on each backup server of its playlist. */
    fun alternatives(s: SourceCfg?, url: String): List<String> {
        if (s == null || s.mirrors.isEmpty()) return listOf(url)
        val bases = listOfNotNull(mainBase(s)) + s.mirrors
        return (listOf(url) + bases.map { swapBase(url, it) }).distinct()
    }

    fun letter(c: Context, id: String): String {
        val i = all(c).indexOfFirst { it.id == id }
        return if (i < 0) "?" else ('A' + i).toString()
    }

    // ---------- status ----------

    fun status(c: Context): Map<String, SourceStatus> {
        val raw = Prefs.sp(c).getString(STATUS, null) ?: return emptyMap()
        return try {
            val o = JSONObject(raw)
            o.keys().asSequence().associateWith { k ->
                val s = o.getJSONObject(k)
                SourceStatus(s.optBoolean("ok"), s.optString("msg"), s.optLong("at"), s.optLong("exp"), s.optInt("max"),
                    s.optInt("act"), s.optInt("ch"), s.optInt("fail"), s.optBoolean("epg"))
            }
        } catch (e: Exception) { emptyMap() }
    }

    @Synchronized
    fun setStatus(c: Context, id: String, s: SourceStatus) {
        val o = try { JSONObject(Prefs.sp(c).getString(STATUS, "{}")!!) } catch (e: Exception) { JSONObject() }
        o.put(id, JSONObject().put("ok", s.ok).put("msg", s.message).put("at", s.checkedAt).put("exp", s.expiresAt)
            .put("max", s.maxConn).put("act", s.activeConn).put("ch", s.channels).put("fail", s.failures).put("epg", s.hasEpg))
        Prefs.sp(c).edit().putString(STATUS, o.toString()).apply()
    }

    /** Called by the player when a stream from this source failed. */
    fun reportFailure(c: Context, id: String) {
        val old = status(c)[id] ?: SourceStatus(false, "", 0)
        setStatus(c, id, old.copy(ok = false, message = tr("Stream failed"), checkedAt = System.currentTimeMillis(), failures = old.failures + 1))
    }

    // ---------- Xtream details (also for M3U links that are really Xtream "get.php" links) ----------

    data class Xtream(val base: String, val user: String, val pass: String)

    fun xtreamOf(s: SourceCfg): Xtream? {
        if (s.type == "xtream") return Xtream(s.url.trimEnd('/'), s.user, s.pass)
        val u = Uri.parse(s.url)
        // A link without "//" after its scheme (e.g. "host:8080/get.php?…") is "opaque" to Android, and reading
        // its query then throws instead of returning null (crash in 3.1.4).
        if (!u.isHierarchical) return null
        val user = u.getQueryParameter("username") ?: return null
        val pass = u.getQueryParameter("password") ?: return null
        if (!(u.path ?: "").contains("get.php")) return null
        val port = if (u.port > 0) ":${u.port}" else ""
        return Xtream("${u.scheme}://${u.host}$port", user, pass)
    }

    /** Account check: active?, expiry date, connections. Returns null if this isn't an Xtream source. */
    fun checkXtream(s: SourceCfg): SourceStatus? {
        val x = xtreamOf(s) ?: return null
        var first: Exception? = null
        for ((i, base) in (listOf(x.base) + s.mirrors).distinct().withIndex()) {
            try {
                val st = checkAt(base, x)
                return if (i == 0 || !st.ok) st else st.copy(message = tr("Working via backup %1\$s", Uri.parse(base).host))
            } catch (e: Exception) { if (first == null) first = e }
        }
        throw first ?: java.io.IOException(tr("not reachable"))
    }

    /** Log in on one server address with this account. Throws if the server can't be reached. */
    fun checkAt(base: String, x: Xtream): SourceStatus {
        val info = JSONObject(TvNet.text("$base/player_api.php?username=${enc(x.user)}&password=${enc(x.pass)}", 20_000))
        val ui = info.optJSONObject("user_info") ?: return SourceStatus(false, tr("Login refused"), System.currentTimeMillis())
        val active = ui.optString("status").equals("Active", true) && ui.optInt("auth", 1) == 1
        val exp = ui.optString("exp_date").toLongOrNull()?.times(1000) ?: 0L
        return SourceStatus(
            ok = active,
            message = if (active) "Working" else "Account ${ui.optString("status").ifBlank { "inactive" }}",
            checkedAt = System.currentTimeMillis(),
            expiresAt = exp,
            maxConn = ui.optString("max_connections").toIntOrNull() ?: 0,
            activeConn = ui.optString("active_cons").toIntOrNull() ?: 0,
        )
    }

    fun enc(s: String): String = java.net.URLEncoder.encode(s, "UTF-8")
}
