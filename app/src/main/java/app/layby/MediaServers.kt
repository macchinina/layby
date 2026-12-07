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
class AuthError(msg: String) : IllegalStateException(msg)

object MediaServers {
    const val JELLYFIN = "jellyfin"; const val EMBY = "emby"; const val PLEX = "plex"; const val KODI = "kodi"
    private const val KEY = "media_servers"

    data class Server(val id: String, val kind: String, val name: String, val url: String, val userId: String, val token: String, val user: String) {
        fun json(): JSONObject = JSONObject().put("id", id).put("kind", kind).put("name", name).put("url", url).put("userId", userId).put("token", token).put("user", user)
        val kindName get() = when (kind) { EMBY -> "Emby"; PLEX -> "Plex"; KODI -> "Kodi"; else -> "Jellyfin" }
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
            if (code == 401 || code == 403) throw AuthError(tr("Wrong username or password"))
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
            } catch (e: AuthError) { throw e } catch (e: Exception) { last = e }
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

    fun resume(c: Context, s: Server) = if (s.kind == KODI) Kodi.inProgress(c, s) else if (s.kind == PLEX) Plex.list(c, s, "/library/onDeck") else items(c, s, "/Users/${s.userId}/Items/Resume?Limit=16&MediaTypes=Video&$FIELDS")
    fun nextUp(c: Context, s: Server) = if (s.kind == PLEX || s.kind == KODI) emptyList() else try { items(c, s, "/Shows/NextUp?UserId=${s.userId}&Limit=16&$FIELDS") } catch (e: Exception) { emptyList() }
    fun libraries(c: Context, s: Server) = if (s.kind == KODI) Kodi.sections() else if (s.kind == PLEX) Plex.sections(c, s) else items(c, s, "/Users/${s.userId}/Views").filter { it.type == "CollectionFolder" || it.isFolder }
    fun children(c: Context, s: Server, parentId: String): List<Item> = if (s.kind == KODI) Kodi.children(c, s, parentId) else if (s.kind == PLEX) Plex.children(c, s, parentId) else
        items(c, s, "/Users/${s.userId}/Items?ParentId=$parentId&SortBy=ParentIndexNumber,IndexNumber,SortName&SortOrder=Ascending&Limit=300&$FIELDS")
    fun latest(c: Context, s: Server) = if (s.kind == KODI) (try { Kodi.recent(c, s) } catch (e: Exception) { emptyList() }) else if (s.kind == PLEX) (try { Plex.list(c, s, "/library/recentlyAdded?X-Plex-Container-Start=0&X-Plex-Container-Size=16") } catch (e: Exception) { emptyList() }) else try {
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
        if (s.kind == KODI) it.imageTag?.let { "${s.url}/image/${Uri.encode(it)}" } else if (s.kind == PLEX) it.imageTag?.let { "${s.url}/photo/:/transcode?width=${height * 2 / 3}&height=$height&minSize=1&url=${Uri.encode(it)}&X-Plex-Token=${s.token}" } else if (it.imageTag == null) null else "${s.url}/Items/${it.id}/Images/Primary?maxHeight=$height&quality=85&tag=${it.imageTag}&api_key=${s.token}"

    /** A direct stream the phone's player can open (the server sends the file as it is; no transcoding). */
    fun streamUrl(s: Server, it: Item): String =
        if (s.kind == KODI) "${s.url}/vfs/${Uri.encode(it.part ?: "")}" else if (s.kind == PLEX) (it.part?.takeIf { p -> p.isNotBlank() }?.let { p -> "${s.url}$p?X-Plex-Token=${s.token}" } ?: "") else if (it.mediaType == "Audio" || it.type == "Audio") "${s.url}/Audio/${it.id}/stream?static=true&api_key=${s.token}"
        else "${s.url}/Videos/${it.id}/stream?static=true&api_key=${s.token}"

    // ---- telling the server what's playing, so "continue watching" stays in step on your TV too ----
    fun reportStart(c: Context, s: Server, id: String, posMs: Long) = report(c, s, "/Sessions/Playing", id, posMs, false)
    fun reportProgress(c: Context, s: Server, id: String, posMs: Long, paused: Boolean) = report(c, s, "/Sessions/Playing/Progress", id, posMs, paused)
    fun reportStopped(c: Context, s: Server, id: String, posMs: Long) = report(c, s, "/Sessions/Playing/Stopped", id, posMs, false)
    private fun report(c: Context, s: Server, path: String, id: String, posMs: Long, paused: Boolean) {
        if (s.kind == KODI) { if (path.endsWith("Stopped")) Kodi.saveResume(c, s, id, posMs); return }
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
        return (0 until md.length()).map { md.getJSONObject(it) }.filter { m ->
            m.optString("type") in listOf("show", "season", "artist", "album", "collection") || m.optJSONArray("Media") != null
        }.map { m ->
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

/**
 * Kodi: its library (films, series, music) through Kodi's web control (Settings › Services › Control › "Allow remote control via HTTP").
 * Files stream straight from the Kodi box to the phone. Kodi has no sign-in tokens, so its web-control password stays on this phone.
 */
object Kodi {
    @Volatile private var installed = false
    /** Answers Kodi's password prompts (for the library, the posters and the video stream alike). */
    fun ensureAuth(ctx: Context) {
        if (installed) return; installed = true
        val c = ctx.applicationContext // kept for the app's lifetime: never hold on to a screen
        java.net.Authenticator.setDefault(object : java.net.Authenticator() {
            override fun getPasswordAuthentication(): java.net.PasswordAuthentication? {
                val host = requestingHost ?: return null; val port = requestingPort
                val s = MediaServers.all(c).firstOrNull { it.kind == MediaServers.KODI && Uri.parse(it.url).host == host && (Uri.parse(it.url).port.let { p -> p == -1 || p == port }) } ?: return null
                return java.net.PasswordAuthentication(s.user, s.token.toCharArray())
            }
        })
    }

    private fun rpc(c: Context, s: MediaServers.Server, method: String, params: JSONObject = JSONObject()): JSONObject {
        ensureAuth(c)
        val conn = (URL(s.url + "/jsonrpc").openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"; connectTimeout = 8_000; readTimeout = 20_000; doOutput = true
            setRequestProperty("Content-Type", "application/json")
            val basic = android.util.Base64.encodeToString("${s.user}:${s.token}".toByteArray(), android.util.Base64.NO_WRAP)
            setRequestProperty("Authorization", "Basic $basic")
        }
        try {
            conn.outputStream.use { it.write(JSONObject().put("jsonrpc", "2.0").put("id", 1).put("method", method).put("params", params).toString().toByteArray()) }
            if (conn.responseCode == 401) throw IllegalStateException(tr("Wrong username or password"))
            if (conn.responseCode !in 200..299) throw IllegalStateException(tr("The server answered %1\$s", conn.responseCode))
            val o = JSONObject(conn.inputStream.bufferedReader().readText())
            o.optJSONObject("error")?.let { throw IllegalStateException(it.optString("message")) }
            return o.optJSONObject("result") ?: JSONObject()
        } finally { conn.disconnect() }
    }

    /** Checks the address and password, then saves Kodi. */
    fun add(c: Context, address: String, user: String, pass: String): MediaServers.Server {
        var base = MediaServers.normalise(address)
        if (Uri.parse(base).port == -1) base += ":8080"
        val tmp = MediaServers.Server("kodi:" + base, MediaServers.KODI, "Kodi", base, "", pass, user.ifBlank { "kodi" })
        try { rpc(c, tmp, "JSONRPC.Ping") } catch (e: IllegalStateException) { throw e } catch (e: Exception) {
            throw IllegalStateException(tr("Couldn't reach Kodi. In Kodi, turn on Settings › Services › Control › Allow remote control via HTTP, and check the address (usually port 8080)."))
        }
        val name = try { rpc(c, tmp, "XBMC.GetInfoLabels", JSONObject().put("labels", JSONArray().put("System.FriendlyName"))).optString("System.FriendlyName") } catch (e: Exception) { "" }
        val s = tmp.copy(name = name.ifBlank { "Kodi" })
        MediaServers.saveAll(c, MediaServers.all(c).filter { it.id != s.id } + s)
        return s
    }

    private val VIDEO_PROPS = JSONArray(listOf("title", "file", "thumbnail", "art", "year", "runtime", "resume", "showtitle", "season", "episode"))
    private fun lim(n: Int) = JSONObject().put("start", 0).put("end", n)

    private fun movie(m: JSONObject) = MediaServers.Item("movie:" + m.getInt("movieid"), m.optString("title"), "Movie", m.optInt("year", 0).takeIf { it > 0 }?.toString() ?: "",
        m.optLong("runtime", 0) * 10_000_000, (m.optJSONObject("resume")?.optDouble("position", 0.0) ?: 0.0).toLong() * 10_000_000, false, "Video",
        poster(m), null, m.optString("file"))
    private fun episode(e: JSONObject) = MediaServers.Item("episode:" + e.getInt("episodeid"), e.optString("title"), "Episode",
        listOfNotNull(e.optString("showtitle").ifBlank { null }, "S${e.optInt("season")} E${e.optInt("episode")}").joinToString(" · "),
        e.optLong("runtime", 0) * 10_000_000, (e.optJSONObject("resume")?.optDouble("position", 0.0) ?: 0.0).toLong() * 10_000_000, false, "Video",
        e.optJSONObject("art")?.optString("tvshow.poster")?.ifBlank { null } ?: poster(e), e.optString("showtitle").ifBlank { null }, e.optString("file"))
    private fun poster(o: JSONObject): String? = o.optJSONObject("art")?.let { a -> a.optString("poster").ifBlank { a.optString("thumb") } }?.ifBlank { null } ?: o.optString("thumbnail").ifBlank { null }

    fun sections() = listOf(
        MediaServers.Item("section:movies", tr("Films"), "CollectionFolder", "", 0, 0, true, "", null, null),
        MediaServers.Item("section:tvshows", tr("Series"), "CollectionFolder", "", 0, 0, true, "", null, null),
        MediaServers.Item("section:albums", tr("Music"), "CollectionFolder", "", 0, 0, true, "", null, null))

    fun inProgress(c: Context, s: MediaServers.Server): List<MediaServers.Item> {
        val f = JSONObject().put("field", "inprogress").put("operator", "true").put("value", "")
        val movies = rpc(c, s, "VideoLibrary.GetMovies", JSONObject().put("properties", VIDEO_PROPS.let { JSONArray(listOf("title", "file", "thumbnail", "art", "year", "runtime", "resume")) }).put("filter", f).put("limits", lim(12))).optJSONArray("movies")
        val eps = rpc(c, s, "VideoLibrary.GetEpisodes", JSONObject().put("properties", VIDEO_PROPS).put("filter", f).put("limits", lim(12))).optJSONArray("episodes")
        return (movies?.let { a -> (0 until a.length()).map { movie(a.getJSONObject(it)) } } ?: emptyList()) +
            (eps?.let { a -> (0 until a.length()).map { episode(a.getJSONObject(it)) } } ?: emptyList())
    }

    fun recent(c: Context, s: MediaServers.Server): List<MediaServers.Item> {
        val movies = rpc(c, s, "VideoLibrary.GetRecentlyAddedMovies", JSONObject().put("properties", JSONArray(listOf("title", "file", "thumbnail", "art", "year", "runtime", "resume"))).put("limits", lim(10))).optJSONArray("movies")
        val eps = rpc(c, s, "VideoLibrary.GetRecentlyAddedEpisodes", JSONObject().put("properties", VIDEO_PROPS).put("limits", lim(10))).optJSONArray("episodes")
        return (movies?.let { a -> (0 until a.length()).map { movie(a.getJSONObject(it)) } } ?: emptyList()) +
            (eps?.let { a -> (0 until a.length()).map { episode(a.getJSONObject(it)) } } ?: emptyList())
    }

    fun children(c: Context, s: MediaServers.Server, id: String): List<MediaServers.Item> {
        val sort = JSONObject().put("method", "title").put("ignorearticle", true)
        return when {
            id == "section:movies" -> rpc(c, s, "VideoLibrary.GetMovies", JSONObject().put("properties", JSONArray(listOf("title", "file", "thumbnail", "art", "year", "runtime", "resume"))).put("sort", sort)).optJSONArray("movies")
                .let { a -> if (a == null) emptyList() else (0 until a.length()).map { movie(a.getJSONObject(it)) } }
            id == "section:tvshows" -> rpc(c, s, "VideoLibrary.GetTVShows", JSONObject().put("properties", JSONArray(listOf("title", "year", "thumbnail", "art"))).put("sort", sort)).optJSONArray("tvshows")
                .let { a -> if (a == null) emptyList() else (0 until a.length()).map { val t = a.getJSONObject(it); MediaServers.Item("tvshow:" + t.getInt("tvshowid"), t.optString("title"), "Series", t.optInt("year", 0).takeIf { y -> y > 0 }?.toString() ?: "", 0, 0, true, "", poster(t), null) } }
            id.startsWith("tvshow:") -> rpc(c, s, "VideoLibrary.GetSeasons", JSONObject().put("tvshowid", id.removePrefix("tvshow:").toInt()).put("properties", JSONArray(listOf("season", "showtitle", "thumbnail", "art")))).optJSONArray("seasons")
                .let { a -> if (a == null) emptyList() else (0 until a.length()).map { val t = a.getJSONObject(it); MediaServers.Item("season:${id.removePrefix("tvshow:")}:${t.optInt("season")}", tr("Season %1\$s", t.optInt("season")), "Season", t.optString("showtitle"), 0, 0, true, "", poster(t), null) } }
            id.startsWith("season:") -> { val (show, season) = id.removePrefix("season:").split(":").map { it.toInt() }
                rpc(c, s, "VideoLibrary.GetEpisodes", JSONObject().put("tvshowid", show).put("season", season).put("properties", VIDEO_PROPS).put("sort", JSONObject().put("method", "episode"))).optJSONArray("episodes")
                    .let { a -> if (a == null) emptyList() else (0 until a.length()).map { episode(a.getJSONObject(it)) } } }
            id == "section:albums" -> rpc(c, s, "AudioLibrary.GetAlbums", JSONObject().put("properties", JSONArray(listOf("title", "artist", "year", "thumbnail"))).put("sort", sort)).optJSONArray("albums")
                .let { a -> if (a == null) emptyList() else (0 until a.length()).map { val t = a.getJSONObject(it); MediaServers.Item("album:" + t.getInt("albumid"), t.optString("title"), "MusicAlbum", t.optJSONArray("artist")?.optString(0) ?: "", 0, 0, true, "", t.optString("thumbnail").ifBlank { null }, null) } }
            id.startsWith("album:") -> rpc(c, s, "AudioLibrary.GetSongs", JSONObject().put("filter", JSONObject().put("albumid", id.removePrefix("album:").toInt())).put("properties", JSONArray(listOf("title", "artist", "duration", "file", "thumbnail", "track"))).put("sort", JSONObject().put("method", "track"))).optJSONArray("songs")
                .let { a -> if (a == null) emptyList() else (0 until a.length()).map { val t = a.getJSONObject(it); MediaServers.Item("song:" + t.getInt("songid"), t.optString("title"), "Audio", t.optJSONArray("artist")?.optString(0) ?: "", t.optLong("duration") * 10_000_000, 0, false, "Audio", t.optString("thumbnail").ifBlank { null }, null, t.optString("file")) } }
            else -> emptyList()
        }
    }

    /** Where you stopped a film or episode, so Kodi's own "resume" on the TV matches. */
    fun saveResume(c: Context, s: MediaServers.Server, id: String, posMs: Long) {
        val (kind, num) = id.split(":").let { it[0] to it.getOrNull(1)?.toIntOrNull() }
        if (num == null || (kind != "movie" && kind != "episode")) return
        Net.io.execute { try {
            rpc(c, s, if (kind == "movie") "VideoLibrary.SetMovieDetails" else "VideoLibrary.SetEpisodeDetails",
                JSONObject().put(if (kind == "movie") "movieid" else "episodeid", num).put("resume", JSONObject().put("position", posMs / 1000.0)))
        } catch (e: Exception) {} }
    }
}
