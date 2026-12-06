package app.layby

import org.json.JSONObject

/** Someone running Layby right now. [code] is their friend code (8 characters). */
data class Peer(val id: String, val name: String, val code: String, val busy: Boolean)

/**
 * Layby's online hub (Supabase Realtime, Phoenix protocol): who is running Layby right now, and pings
 * between friends ("come and play"). Nothing is stored; presence disappears when the app closes.
 * Plain Kotlin so it can be tested off the phone. Callbacks run on the socket thread.
 */
class HubCore(
    private val url: String,
    val myId: String,
    private val meta: () -> JSONObject,
    private val onPeers: (Map<String, Peer>) -> Unit,
    private val onPing: (from: Peer?, fromId: String, fromName: String, game: String) -> Unit,
    private val onReply: (fromId: String, ok: Boolean) -> Unit,
) {
    private val topic = "realtime:layby-hub"
    @Volatile private var ws: MiniWs? = null
    @Volatile private var running = false
    @Volatile private var joined = false
    private var ref = 0
    private var joinRef = ""
    private val peers = LinkedHashMap<String, Peer>()
    /** Presence keys → their connections (phx_ref). Someone is online while at least one connection is. */
    private val refs = HashMap<String, MutableSet<String>>()
    private var heartbeat: Thread? = null

    fun start() {
        if (running) return
        running = true
        open()
        heartbeat = Thread({
            while (running) {
                try { Thread.sleep(25000) } catch (_: InterruptedException) { break }
                send(JSONObject().put("topic", "phoenix").put("event", "heartbeat").put("payload", JSONObject()))
            }
        }, "layby-hub-hb").apply { isDaemon = true; start() }
    }

    fun stop() {
        running = false; joined = false
        heartbeat?.interrupt(); heartbeat = null
        ws?.close(); ws = null
        synchronized(peers) { peers.clear() }
        onPeers(emptyMap())
    }

    private fun open() {
        val w = MiniWs(url, onOpen = { join() }, onText = { handle(it) }, onClosed = {
            joined = false
            synchronized(peers) { peers.clear() }
            onPeers(emptyMap())
            if (running) Thread({ try { Thread.sleep(4000) } catch (_: InterruptedException) {}; if (running) open() }, "layby-hub-retry").apply { isDaemon = true; start() }
        })
        ws = w; w.connect()
    }

    /** All socket writes happen here, never on the caller's thread (Android forbids network on the main thread). */
    private val io = java.util.concurrent.Executors.newSingleThreadExecutor { r -> Thread(r, "layby-hub-send").apply { isDaemon = true } }

    @Synchronized private fun send(m: JSONObject): String {
        ref++; val r = ref.toString(); m.put("ref", r)
        val w = ws; val text = m.toString()
        io.execute { w?.send(text) }
        return r
    }

    private fun join() {
        val cfg = JSONObject().put("config", JSONObject()
            .put("broadcast", JSONObject().put("self", false).put("ack", false))
            .put("presence", JSONObject().put("key", myId)).put("private", false))
        joinRef = send(JSONObject().put("topic", topic).put("event", "phx_join").put("payload", cfg))
    }

    /** Tells everyone our name, code and whether we're in a game. Call again when any of them changes. */
    fun track() {
        if (!joined) return
        send(JSONObject().put("topic", topic).put("event", "presence").put("join_ref", joinRef)
            .put("payload", JSONObject().put("type", "presence").put("event", "track").put("payload", meta())))
    }

    private fun broadcast(event: String, payload: JSONObject) {
        if (!joined) return
        send(JSONObject().put("topic", topic).put("event", "broadcast").put("join_ref", joinRef)
            .put("payload", JSONObject().put("type", "broadcast").put("event", event).put("payload", payload)))
    }

    fun ping(toId: String, myName: String, game: String) = broadcast("ping", JSONObject().put("to", toId).put("from", myId).put("name", myName).put("game", game))
    fun reply(toId: String, ok: Boolean) = broadcast("pingReply", JSONObject().put("to", toId).put("from", myId).put("ok", ok))

    val isConnected get() = joined

    private fun peerOf(id: String, m: JSONObject?): Peer? {
        if (m == null || id == myId) return null
        val name = m.optString("n").take(16); val code = m.optString("c").take(8)
        if (name.isBlank() || code.isBlank()) return null
        return Peer(id, name, code, m.optString("s") == "busy")
    }

    private fun addRefs(k: String, v: JSONObject) {
        val ms = v.optJSONArray("metas") ?: return
        val set = refs.getOrPut(k) { HashSet() }
        for (i in 0 until ms.length()) ms.optJSONObject(i)?.optString("phx_ref")?.takeIf { it.isNotEmpty() }?.let { set.add(it) }
        if (set.isEmpty()) set.add("?")
    }

    private fun lastMeta(v: Any?): JSONObject? = (v as? JSONObject)?.optJSONArray("metas")?.let { if (it.length() > 0) it.optJSONObject(it.length() - 1) else null }

    private fun handle(text: String) {
        val m = try { JSONObject(text) } catch (_: Exception) { return }
        if (m.optString("topic") != topic) return
        val p = m.optJSONObject("payload") ?: JSONObject()
        when (m.optString("event")) {
            "phx_reply" -> if (m.optString("ref") == joinRef && p.optString("status") == "ok") { joined = true; track() }
            "presence_state" -> {
                synchronized(peers) {
                    peers.clear(); refs.clear()
                    for (k in p.keys()) { val v = p.opt(k) as? JSONObject ?: continue; addRefs(k, v); peerOf(k, lastMeta(v))?.let { peers[k] = it } }
                }
                emit()
            }
            "presence_diff" -> {
                val joins = p.optJSONObject("joins") ?: JSONObject(); val leaves = p.optJSONObject("leaves") ?: JSONObject()
                synchronized(peers) {
                    for (k in leaves.keys()) {
                        val gone = (leaves.opt(k) as? JSONObject)?.optJSONArray("metas")
                        val set = refs[k]
                        if (set != null && gone != null) for (i in 0 until gone.length()) set.remove(gone.optJSONObject(i)?.optString("phx_ref") ?: "")
                        if (set == null || set.isEmpty()) { refs.remove(k); peers.remove(k) }
                    }
                    for (k in joins.keys()) { val v = joins.opt(k) as? JSONObject ?: continue; addRefs(k, v); peerOf(k, lastMeta(v))?.let { peers[k] = it } }
                }
                emit()
            }
            "broadcast" -> {
                val ev = p.optString("event"); val b = p.optJSONObject("payload") ?: return
                if (b.optString("to") != myId) return
                val from = b.optString("from").take(40); if (from.isBlank()) return
                when (ev) {
                    "ping" -> onPing(synchronized(peers) { peers[from] }, from, b.optString("name").take(16), b.optString("game"))
                    "pingReply" -> onReply(from, b.optBoolean("ok"))
                }
            }
        }
    }

    private fun emit() = onPeers(synchronized(peers) { LinkedHashMap(peers) })
}
