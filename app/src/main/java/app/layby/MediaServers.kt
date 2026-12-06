package app.layby

import android.content.Context
import android.net.Uri
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/**
 * "My media": your own Jellyfin or Emby server (they share the same API). You sign in once on the phone;
 * Layby keeps the server address, your user id and an access token (never the password) on the phone.
 */
object MediaServers {
    const val JELLYFIN = "jellyfin"; const val EMBY = "emby"; const val PLEX = "plex"
    private const val KEY = "media_servers"

    data class Server(val id: String, val kind: String, val name: String, val url: String, val userId: String, val token: String, val user: String) {
        fun json(): JSONObject = JSONObject().put("id", id).put("kind", kind).put("name", name).put("url", url).put("userId", userId).put("token", token).put("user", user)
        val kindName get() = when (kind) { EMBY -> "Emby"; PLEX -> "Plex"; else -> "Jellyfin" }
    }

    fun all(c: Context): List<Server> = try {
        val a = JSONArray(Prefs.sp(c).getString(KEY, "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }.map { Server(it.getString("id"), it.optString("kind", JELLYFIN), it.optString("name"), it.getString("url"), it.getString("userId"), it.getString("token"), it.optString("user")) }
    } catch (e: Exception) { emptyList() }

    internal fun saveAll(c: Context, list: List<Server>) = save(c, list)
    internal fun clientId(c: Context) = deviceId(c)
    private fun save(c: Context, list: List<Server>) { Prefs.sp(c).edit().putString(KEY, JSONArray().apply { list.forEach { put(it.json()) } }.toString()).apply() }
    fun remove(c: Context, id: String) = save(c, all(c).filter { it.id != id })
    fun byId(c: Context, id: String?) = all(c).firstOrNull { it.id == id }

    private fun deviceId(c: Context): String = Prefs.sp(c).getString("media_device_id", null)
        ?: java.util.UUID.randomUUID().toString().also { Prefs.sp(c).edit().putString("media_device_id", it).apply() }

    private fun authHeader(c: Context, token: String? = null) =
        "MediaBrowser Client=\"Layby\", Device=\"${Build.MODEL.replace("\"", "")}\", DeviceId=\"${deviceId(c)}\", Version=\"${Updates.current(c)}\"" + (token?.let { ", Token=\"$it\"" } ?: "")

    /** "nas.local:8096" → "http://nas.local:8096"; no trailing slash. */
    fun normalise(address: String): String {
        var u = address.trim().trimEnd('/')
        if (!u.startsWith("http://") && !u.startsWith("https://")) u = "http://$u"
        return u
    }

    private fun call(c: Context, method: String, url: String, token: String?, body: JSONObject? = null): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method; connectTimeout = 10_000; readTimeout = 20_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("X-Emby-Authorization", authHeader(c, token))
            setRequestProperty("Authorization", authHeader(c, token))
            token?.let { setRequestProperty("X-Emby-Token", it) }
            if (body != null) { doOutput = true; setRequestProperty("Content-Type", "application/json") }
        }
        try {
            body?.let { b -> conn.outputStream.use { it.write(b.toString().toByteArray()) } }
            val code = conn.responseCode
            if (code == 401 || code == 403) throw IllegalStateException(tr("Wrong username or password"))
            if (code !in 200..299) throw IllegalStateException(tr("The server answered %1\$s", code))
            return (conn.inputStream ?: return "").bufferedReader().readText()
        } finally { conn.disconnect() }
    }

    /** Signs in and saves the server. Runs on a background thread; returns the saved server or throws with a readable message. */
    fun signIn(c: Context, kind: String, address: String, user: String, pass: String): Server {
        val base = normalise(address)
        val body = JSONObject().put("Username", user).put("Pw", pass)
        // Emby servers sometimes expect /emby in front of every address; try both.
        val tries = if (kind == EMBY) listOf("$base/emby", base) else listOf(base, "$base/jellyfin")
        var last: Exception? = null
        for (b in tries) {
            try {
                val o = JSONObject(call(c, "POST", "$b/Users/AuthenticateByName", null, body))
                val token = o.getString("AccessToken"); val uid = o.getJSONObject("User").getString("Id")
                val name = try { JSONObject(call(c, "GET", "$b/System/Info/Public", null)).optString("ServerName") } catch (e: Exception) { "" }
                val s = Server(java.util.UUID.randomUUID().toString(), kind, name.ifBlank { Uri.parse(base).host ?: base }, b, uid, token, user)
                save(c, all(c).filter { !(it.url == b && it.userId == uid) } + s)
                return s
            } catch (e: IllegalStateException) { throw e } catch (e: Exception) { last = e }
        }
        throw IllegalStateException(tr("Couldn't reach the server. Check the address and that the phone can reach it (same Wi-Fi, or a public address).") + (last?.message?.let { "\n($it)" } ?: ""))
    }

    // ---- browsing ----
    data class Item(val id: String, val name: String, val type: String, val sub: String, val runTicks: Long, val posTicks: Long, val isFolder: Boolean, val mediaType: String, val imageTag: String?, val seriesName: String?, val part: String? = null)

    private const val FIELDS = "Fields=PrimaryImageAspectRatio,ProductionYear,SeriesName,UserData,RunTimeTicks&EnableImageTypes=Primary&ImageTypeLimit=1"

    private fun items(c: Context, s: Server, path: String): List<Item> {
        val o = JSONObject(call(c, "GET", s.url + path, s.token))
        val arr = o.optJSONArray("Items") ?: JSONArray()
        return (0 until arr.length()).map { i ->
            val it = arr.getJSONObject(i)
            val ud = it.optJSONObject("UserData")
            val type = it.optString("Type")
            val year = it.optInt("ProductionYear", 0)
            val sub = when (type) {
                "Episode" -> listOfNotNull(it.optString("SeriesName").takeIf { s -> s.isNotBlank() },
                    if (it.has("ParentIndexNumber") && it.has("IndexNumber")) "S${it.optInt("ParentIndexNumber")} E${it.optInt("IndexNumber")}" else null).joinToString(" · ")
                "Audio" -> it.optString("AlbumArtist").ifBlank { (it.optJSONArray("Artists")?.optString(0)) ?: "" }
                else -> if (year > 0) year.toString() else ""
            }
            Item(it.getString("Id"), it.optString("Name"), type, sub, it.optLong("RunTimeTicks", 0), ud?.optLong("PlaybackPositionTicks", 0) ?: 0,
                it.optBoolean("IsFolder", false), it.optString("MediaType"), it.optJSONObject("ImageTags")?.optString("Primary")?.takeIf { t -> t.isNotBlank() }, it.optString("SeriesName").ifBlank { null })
        }
    }

    fun resume(c: Context, s: Server) = if (s.kind == PLEX) Plex.list(c, s, "/library/onDeck") else items(c, s, "/Users/${s.userId}/Items/Resume?Limit=16&MediaTypes=Video&$FIELDS")
    fun nextUp(c: Context, s: Server) = if (s.kind == PLEX) emptyList() else try { items(c, s, "/Shows/NextUp?UserId=${s.userId}&Limit=16&$FIELDS") } catch (e: Exception) { emptyList() }
    fun libraries(c: Context, s: Server) = if (s.kind == PLEX) Plex.sections(c, s) else items(c, s, "/Users/${s.userId}/Views").filter { it.type == "CollectionFolder" || it.isFolder }
    fun children(c: Context, s: Server, parentId: String): List<Item> = if (s.kind == PLEX) Plex.children(c, s, parentId) else
        items(c, s, "/Users/${s.userId}/Items?ParentId=$parentId&SortBy=ParentIndexNumber,IndexNumber,SortName&SortOrder=Ascending&Limit=300&$FIELDS")
    fun latest(c: Context, s: Server) = if (s.kind == PLEX) (try { Plex.list(c, s, "/library/recentlyAdded?X-Plex-Container-Start=0&X-Plex-Container-Size=16") } catch (e: Exception) { emptyList() }) else try {
        val arr = JSONArray(call(c, "GET", s.url + "/Users/${s.userId}/Items/Latest?Limit=16&$FIELDS", s.token))
        itemsFromJson(JSONObject().put("Items", arr))
    } catch (e: Exception) { emptyList() }
    private fun itemsFromJson(o: JSONObject): List<Item> {
        val arr = o.optJSONArray("Items") ?: JSONArray()
        return (0 until arr.length()).map { i -> val it = arr.getJSONObject(i)
            Item(it.getString("Id"), it.optString("Name"), it.optString("Type"), it.optInt("ProductionYear", 0).takeIf { y -> y > 0 }?.toString() ?: it.optString("SeriesName"),
                it.optLong("RunTimeTicks", 0), it.optJSONObject("UserData")?.optLong("PlaybackPositionTicks", 0) ?: 0, it.optBoolean("IsFolder", false), it.optString("MediaType"),
                it.optJSONObject("ImageTags")?.optString("Primary")?.takeIf { t -> t.isNotBlank() }, it.optString("SeriesName").ifBlank { null }) }
    }

    fun imageUrl(s: Server, it: Item, height: Int = 360): String? =
        if (s.kind == PLEX) it.imageTag?.let { "${s.url}/photo/:/transcode?width=${height * 2 / 3}&height=$height&minSize=1&url=${Uri.encode(it)}&X-Plex-Token=${s.token}" } else if (it.imageTag == null) null else "${s.url}/Items/${it.id}/Images/Primary?maxHeight=$height&quality=85&tag=${it.imageTag}&api_key=${s.token}"

    /** A direct stream the phone's player can open (the server sends the file as it is; no transcoding). */
    fun streamUrl(s: Server, it: Item): String =
        if (s.kind == PLEX) "${s.url}${it.part}?X-Plex-Token=${s.token}" else if (it.mediaType == "Audio" || it.type == "Audio") "${s.url}/Audio/${it.id}/stream?static=true&api_key=${s.token}"
        else "${s.url}/Videos/${it.id}/stream?static=true&api_key=${s.token}"

    // ---- telling the server what's playing, so "continue watching" stays in step on your TV too ----
    fun reportStart(c: Context, s: Server, id: String, posMs: Long) = report(c, s, "/Sessions/Playing", id, posMs, false)
    fun reportProgress(c: Context, s: Server, id: String, posMs: Long, paused: Boolean) = report(c, s, "/Sessions/Playing/Progress", id, posMs, paused)
    fun reportStopped(c: Context, s: Server, id: String, posMs: Long) = report(c, s, "/Sessions/Playing/Stopped", id, posMs, false)
    private fun report(c: Context, s: Server, path: String, id: String, posMs: Long, paused: Boolean) {
        if (s.kind == PLEX) { Plex.timeline(c, s, id, posMs, if (path.endsWith("Stopped")) "stopped" else if (paused) "paused" else "playing"); return }
        val body = JSONObject().put("ItemId", id).put("PositionTicks", posMs * 10_000).put("IsPaused", paused).put("CanSeek", true).put("PlayMethod", "DirectStream")
        Net.io.execute { try { call(c, "POST", s.url + path, s.token, body) } catch (e: Exception) {} }
    }
}

/**
 * Plex: sign in with a code at plex.tv/link (no password typed into Layby), then every server on your account
 * (yours and shared with you) can be browsed and played directly from the server.
 */
object Plex {
    private const val TV = "https://plex.tv/api/v2"

    private fun req(c: Context, method: String, url: String, token: String?): String {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = method; connectTimeout = 8_000; readTimeout = 15_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("X-Plex-Client-Identifier", MediaServers.clientId(c))
            setRequestProperty("X-Plex-Product", "Layby"); setRequestProperty("X-Plex-Version", Updates.current(c))
            setRequestProperty("X-Plex-Device", Build.MODEL); setRequestProperty("X-Plex-Platform", "Android")
            token?.let { setRequestProperty("X-Plex-Token", it) }
        }
        try {
            val code = conn.responseCode
            if (code == 401) throw IllegalStateException(tr("Plex refused the sign-in. Try again."))
            if (code !in 200..299) throw IllegalStateException(tr("Plex answered %1\$s", code))
            return conn.inputStream.bufferedReader().readText()
        } finally { conn.disconnect() }
    }

    class Pin(val id: Long, val code: String)
    /** A short code to enter at plex.tv/link. */
    fun newPin(c: Context): Pin { val o = JSONObject(req(c, "POST", "$TV/pins", null)); return Pin(o.getLong("id"), o.getString("code")) }
    /** The account token once the code has been entered, otherwise null. */
    fun checkPin(c: Context, pin: Pin): String? = JSONObject(req(c, "GET", "$TV/pins/${pin.id}", null)).optString("authToken").takeIf { it.isNotBlank() && it != "null" }

    /** Saves every server on the account; for each, picks an address the phone can reach now (local, then remote, then relay). */
    fun addServers(c: Context, accountToken: String): List<MediaServers.Server> {
        val user = try { JSONObject(req(c, "GET", "$TV/user", accountToken)).optString("username") } catch (e: Exception) { "" }
        val arr = JSONArray(req(c, "GET", "$TV/resources?includeHttps=1&includeRelay=1", accountToken))
        val added = ArrayList<MediaServers.Server>()
        for (i in 0 until arr.length()) {
            val r = arr.getJSONObject(i)
            if (!r.optString("provides").split(',').contains("server")) continue
            val token = r.optString("accessToken").ifBlank { accountToken }
            val conns = r.optJSONArray("connections") ?: continue
            val list = (0 until conns.length()).map { conns.getJSONObject(it) }
                .sortedBy { (if (it.optBoolean("relay")) 2 else if (it.optBoolean("local")) 0 else 1) }
            val uri = list.firstOrNull { reachable(c, it.optString("uri"), token) }?.optString("uri") ?: list.firstOrNull()?.optString("uri") ?: continue
            added += MediaServers.Server("plex:" + r.optString("clientIdentifier"), MediaServers.PLEX, r.optString("name"), uri.trimEnd('/'), r.optString("clientIdentifier"), token, user)
        }
        val keep = MediaServers.all(c).filter { old -> added.none { it.id == old.id } }
        MediaServers.saveAll(c, keep + added)
        return added
    }

    private fun reachable(c: Context, uri: String, token: String) = try {
        val conn = (URL("$uri/identity").openConnection() as HttpURLConnection).apply { connectTimeout = 2500; readTimeout = 2500; setRequestProperty("X-Plex-Token", token) }
        val ok = conn.responseCode in 200..299; conn.disconnect(); ok
    } catch (e: Exception) { false }

    private fun container(c: Context, s: MediaServers.Server, path: String): JSONObject =
        JSONObject(req(c, "GET", s.url + path, s.token)).getJSONObject("MediaContainer")

    fun sections(c: Context, s: MediaServers.Server): List<MediaServers.Item> {
        val d = container(c, s, "/library/sections").optJSONArray("Directory") ?: JSONArray()
        return (0 until d.length()).map { d.getJSONObject(it) }.filter { it.optString("type") in listOf("movie", "show", "artist") }
            .map { MediaServers.Item("section:" + it.getString("key"), it.optString("title"), "CollectionFolder", "", 0, 0, true, "", null, null) }
    }

    fun children(c: Context, s: MediaServers.Server, id: String): List<MediaServers.Item> =
        if (id.startsWith("section:")) list(c, s, "/library/sections/${id.removePrefix("section:")}/all") else list(c, s, "/library/metadata/$id/children")

    fun list(c: Context, s: MediaServers.Server, path: String): List<MediaServers.Item> {
        val mc = container(c, s, path)
        val md = mc.optJSONArray("Metadata") ?: return emptyList()
        return (0 until md.length()).map { md.getJSONObject(it) }.map { m ->
            val type = m.optString("type")
            val part = m.optJSONArray("Media")?.optJSONObject(0)?.optJSONArray("Part")?.optJSONObject(0)?.optString("key")
            val folder = type in listOf("show", "season", "artist", "album", "collection")
            val sub = when (type) {
                "episode" -> listOfNotNull(m.optString("grandparentTitle").ifBlank { null }, if (m.has("parentIndex") && m.has("index")) "S${m.optInt("parentIndex")} E${m.optInt("index")}" else null).joinToString(" · ")
                "track" -> m.optString("grandparentTitle")
                "season" -> m.optString("parentTitle")
                else -> m.optInt("year", 0).takeIf { it > 0 }?.toString() ?: ""
            }
            MediaServers.Item(m.getString("ratingKey"), m.optString("title"),
                when (type) { "episode" -> "Episode"; "track" -> "Audio"; "show" -> "Series"; "season" -> "Season"; "album" -> "MusicAlbum"; "movie" -> "Movie"; else -> type },
                sub, m.optLong("duration", 0) * 10_000, m.optLong("viewOffset", 0) * 10_000, folder, if (type == "track") "Audio" else if (folder) "" else "Video",
                (if (type == "episode") m.optString("grandparentThumb").ifBlank { m.optString("thumb") } else m.optString("thumb")).ifBlank { null },
                if (type == "episode") m.optString("grandparentTitle").ifBlank { null } else null, part)
        }
    }

    /** Tells the server where you are, so Continue watching matches on your other screens. */
    fun timeline(c: Context, s: MediaServers.Server, id: String, posMs: Long, state: String) {
        Net.io.execute { try { req(c, "GET", "${s.url}/:/timeline?ratingKey=$id&key=%2Flibrary%2Fmetadata%2F$id&state=$state&time=$posMs&X-Plex-Token=${s.token}", s.token) } catch (e: Exception) {} }
    }
}
