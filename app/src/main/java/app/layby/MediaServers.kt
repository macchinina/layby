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
    const val JELLYFIN = "jellyfin"; const val EMBY = "emby"
    private const val KEY = "media_servers"

    data class Server(val id: String, val kind: String, val name: String, val url: String, val userId: String, val token: String, val user: String) {
        fun json(): JSONObject = JSONObject().put("id", id).put("kind", kind).put("name", name).put("url", url).put("userId", userId).put("token", token).put("user", user)
        val kindName get() = if (kind == EMBY) "Emby" else "Jellyfin"
    }

    fun all(c: Context): List<Server> = try {
        val a = JSONArray(Prefs.sp(c).getString(KEY, "[]"))
        (0 until a.length()).map { a.getJSONObject(it) }.map { Server(it.getString("id"), it.optString("kind", JELLYFIN), it.optString("name"), it.getString("url"), it.getString("userId"), it.getString("token"), it.optString("user")) }
    } catch (e: Exception) { emptyList() }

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
    data class Item(val id: String, val name: String, val type: String, val sub: String, val runTicks: Long, val posTicks: Long, val isFolder: Boolean, val mediaType: String, val imageTag: String?, val seriesName: String?)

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

    fun resume(c: Context, s: Server) = items(c, s, "/Users/${s.userId}/Items/Resume?Limit=16&MediaTypes=Video&$FIELDS")
    fun nextUp(c: Context, s: Server) = try { items(c, s, "/Shows/NextUp?UserId=${s.userId}&Limit=16&$FIELDS") } catch (e: Exception) { emptyList() }
    fun libraries(c: Context, s: Server) = items(c, s, "/Users/${s.userId}/Views").filter { it.type == "CollectionFolder" || it.isFolder }
    fun children(c: Context, s: Server, parentId: String): List<Item> =
        items(c, s, "/Users/${s.userId}/Items?ParentId=$parentId&SortBy=ParentIndexNumber,IndexNumber,SortName&SortOrder=Ascending&Limit=300&$FIELDS")
    fun latest(c: Context, s: Server) = try {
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
        if (it.imageTag == null) null else "${s.url}/Items/${it.id}/Images/Primary?maxHeight=$height&quality=85&tag=${it.imageTag}&api_key=${s.token}"

    /** A direct stream the phone's player can open (the server sends the file as it is; no transcoding). */
    fun streamUrl(s: Server, it: Item): String =
        if (it.mediaType == "Audio" || it.type == "Audio") "${s.url}/Audio/${it.id}/stream?static=true&api_key=${s.token}"
        else "${s.url}/Videos/${it.id}/stream?static=true&api_key=${s.token}"

    // ---- telling the server what's playing, so "continue watching" stays in step on your TV too ----
    fun reportStart(c: Context, s: Server, id: String, posMs: Long) = report(c, s, "/Sessions/Playing", id, posMs, false)
    fun reportProgress(c: Context, s: Server, id: String, posMs: Long, paused: Boolean) = report(c, s, "/Sessions/Playing/Progress", id, posMs, paused)
    fun reportStopped(c: Context, s: Server, id: String, posMs: Long) = report(c, s, "/Sessions/Playing/Stopped", id, posMs, false)
    private fun report(c: Context, s: Server, path: String, id: String, posMs: Long, paused: Boolean) {
        val body = JSONObject().put("ItemId", id).put("PositionTicks", posMs * 10_000).put("IsPaused", paused).put("CanSeek", true).put("PlayMethod", "DirectStream")
        Net.io.execute { try { call(c, "POST", s.url + path, s.token, body) } catch (e: Exception) {} }
    }
}
