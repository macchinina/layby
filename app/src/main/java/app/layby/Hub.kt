package app.layby

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import org.json.JSONArray
import org.json.JSONObject

/** Your friends for online games: a friend code and the name they had when you added them. Kept on this phone only. */
object Friends {
    data class Friend(val code: String, val name: String)

    /** Your own friend code: 8 characters taken from your random online id, shown as ABCD-1234. */
    fun myCode(c: Context) = codeOf(Games.onlineId(c))
    fun codeOf(onlineId: String) = onlineId.removePrefix("p").takeLast(8).uppercase()
    fun pretty(code: String) = if (code.length == 8) code.substring(0, 4) + "-" + code.substring(4) else code
    /** "abcd 1234", "ABCD-1234" → "ABCD1234"; null if it isn't a valid code. */
    fun clean(input: String): String? = input.uppercase().filter { it.isLetterOrDigit() }.takeIf { it.length == 8 && it.all { ch -> ch in "0123456789ABCDEF" } }

    fun all(c: Context): List<Friend> = try {
        val a = JSONArray(Prefs.sp(c).getString("friends", "[]"))
        (0 until a.length()).map { a.getJSONObject(it).let { o -> Friend(o.getString("c"), o.optString("n")) } }
    } catch (_: Exception) { emptyList() }

    private fun save(c: Context, l: List<Friend>) =
        Prefs.sp(c).edit().putString("friends", JSONArray(l.map { JSONObject().put("c", it.code).put("n", it.name) }).toString()).apply()

    fun add(c: Context, code: String, name: String): Boolean {
        if (code == myCode(c)) return false
        val l = all(c).filter { it.code != code } + Friend(code, name.ifBlank { pretty(code) })
        save(c, l.takeLast(100)); return true
    }
    fun remove(c: Context, code: String) = save(c, all(c).filter { it.code != code })
    fun isFriend(c: Context, code: String) = all(c).any { it.code == code }

    /** Updates the stored name when a friend shows up online with a new one. */
    fun refreshNames(c: Context, peers: Collection<Peer>) {
        val l = all(c); var changed = false
        val out = l.map { f -> peers.firstOrNull { it.code == f.code && it.name != f.name }?.let { changed = true; f.copy(name = it.name) } ?: f }
        if (changed) save(c, out)
    }
}

/**
 * The connection that shows which friends are running Layby and carries pings ("come and play").
 * It runs only while Layby is open on the phone or on the car screen ([acquire]/[release]).
 */
object Hub {
    const val URL = "wss://lbxoiugztewxuozsrwda.supabase.co/realtime/v1/websocket?apikey=sb_publishable_zKf-Ah1pA7b2AJJQQk-iZw_IglNZfkS&vsn=1.0.0"
    private const val CH = "game_invites"
    private const val NOTIF = 32

    private var app: Context? = null
    private var core: HubCore? = null
    private val holders = HashSet<String>()
    private val stopLater = Runnable { if (holders.isEmpty()) { core?.stop(); core = null; peers = emptyMap() } }

    /** Who is running Layby now (not you), by online id. Main thread. */
    var peers: Map<String, Peer> = emptyMap(); private set
    val listeners = mutableSetOf<() -> Unit>()
    var busy = false; private set

    /** An invitation waiting for an answer (also when it arrived while the controller wasn't open). */
    data class Invite(val fromId: String, val fromName: String, val game: String, val at: Long)
    var invite: Invite? = null; private set
    var onInvite: ((Invite) -> Unit)? = null
    var onReply: ((String, Boolean) -> Unit)? = null
    private val lastPingFrom = HashMap<String, Long>()

    fun acquire(c: Context, who: String) {
        app = c.applicationContext
        Net.main.removeCallbacks(stopLater)
        holders += who
        if (core == null) {
            val ctx = app!!
            core = HubCore(URL, Games.onlineId(ctx),
                meta = { JSONObject().put("n", Games.onlineName(ctx)).put("c", Friends.myCode(ctx)).put("s", if (busy) "busy" else "free") },
                onPeers = { p -> Net.main.post { peers = p; Friends.refreshNames(ctx, p.values); listeners.toList().forEach { it() } } },
                onPing = { peer, from, name, game -> Net.main.post { received(ctx, from, peer?.name ?: name, game) } },
                onReply = { from, ok -> Net.main.post { onReply?.invoke(from, ok) } },
            ).also { it.start() }
        }
    }

    /** Lets go; the connection closes a minute after the last holder, so switching screens doesn't drop it. */
    fun release(who: String) {
        holders -= who
        if (holders.isEmpty()) { Net.main.removeCallbacks(stopLater); Net.main.postDelayed(stopLater, 60_000) }
    }

    val connected get() = core?.isConnected == true

    fun setBusy(b: Boolean) { if (busy != b) { busy = b; core?.track() } }
    fun nameChanged() { core?.track() }

    fun peerByCode(code: String) = peers.values.firstOrNull { it.code == code }

    fun ping(c: Context, to: Peer, game: String) = core?.ping(to.id, Games.onlineName(c), game)

    fun answer(c: Context, accept: Boolean) {
        val inv = invite ?: return
        invite = null
        core?.reply(inv.fromId, accept)
        try { c.getSystemService(NotificationManager::class.java).cancel(NOTIF) } catch (_: Exception) {}
    }

    private fun received(c: Context, fromId: String, name: String, gameId: String) {
        val g = Games.byId(gameId) ?: return
        if (g.id !in Games.PINGABLE) return
        // Only from someone in your friends list, and with the name you saved for them (nobody can pretend to be "Mum").
        val code = peers[fromId]?.code ?: return
        val friend = Friends.all(c).firstOrNull { it.code == code } ?: return
        val now = System.currentTimeMillis()
        if (now - (lastPingFrom[fromId] ?: 0) < 20_000) return // no ping storms
        lastPingFrom[fromId] = now
        val inv = Invite(fromId, friend.name.ifBlank { name }, gameId, now)
        invite = inv
        val shown = onInvite
        if (shown != null) { shown(inv); return }
        notify(c, inv, g)
    }

    private fun notify(c: Context, inv: Invite, g: Game) {
        val nm = c.getSystemService(NotificationManager::class.java)
        nm.createNotificationChannel(NotificationChannel(CH, tr("Game invitations"), NotificationManager.IMPORTANCE_HIGH))
        val pi = PendingIntent.getActivity(c, 4, Intent(c, ControllerActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
        val n = NotificationCompat.Builder(c, CH)
            .setSmallIcon(R.drawable.ms_games)
            .setContentTitle(tr("%1\$s wants to play", inv.fromName))
            .setContentText(tr("%1\$s · tap to answer", g.title))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setTimeoutAfter(120_000)
            .setContentIntent(pi).setAutoCancel(true)
            .build()
        try { nm.notify(NOTIF, n) } catch (_: SecurityException) {}
    }

    /** An invite is only worth answering for two minutes. */
    fun freshInvite(): Invite? = invite?.takeIf { System.currentTimeMillis() - it.at < 120_000 }
}
