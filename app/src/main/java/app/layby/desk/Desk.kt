package app.layby.desk

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import app.layby.Mirror
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.concurrent.thread

/**
 * Layby Desk (proof of concept): the phone serves a desktop page on the local network (its hotspot or the car's
 * Wi-Fi). The car's browser opens it, sees the phone's apps and the phone's screen in a window, and taps on it.
 * Nothing goes through a server: the page and the picture come straight from the phone.
 *
 * Safety and privacy: it runs only while the user keeps it on in Layby; every request needs the 6-digit code shown
 * on the phone (a new one each start, and wrong codes are slowed down); no picture is sent while the phone's GPS says
 * the car is moving (the app's rule, CarSafety thresholds). Apps that protect their screen (DRM, banking) show black.
 */
object Desk {
    const val PORT = 8790
    private const val MAX_CLIENTS = 2

    @Volatile var pin = ""; private set
    @Volatile var running = false; private set
    private var server: ServerSocket? = null
    private var ctx: Context? = null
    private val clients = CopyOnWriteArrayList<Client>()
    private var wrong = 0
    private var wrongUntil = 0L
    val listeners = CopyOnWriteArrayList<() -> Unit>()
    private fun changed() = listeners.forEach { it() }

    /** Starts the page and the picture. Needs screen sharing already allowed (Mirror running). */
    fun start(c: Context): Boolean {
        if (running) return true
        if (!Mirror.isRunning) return false
        ctx = c.applicationContext
        pin = (100000 + SecureRandom().nextInt(900000)).toString()
        val s = try { ServerSocket(PORT, 8) } catch (e: IOException) { return false }
        server = s; running = true; wrong = 0
        thread(name = "desk-accept", isDaemon = true) {
            while (running) {
                val sock = try { s.accept() } catch (e: IOException) { break }
                thread(name = "desk-conn", isDaemon = true) { try { handle(sock) } catch (_: Exception) { close(sock) } }
            }
        }
        DeskCapture.start(c); DeskDrive.start(c)
        changed(); return true
    }

    fun stop() {
        if (!running) return
        running = false
        try { server?.close() } catch (_: Exception) {}
        server = null
        clients.forEach { it.close() }; clients.clear()
        DeskCapture.stop(); DeskDrive.stop()
        changed()
    }

    /** The phone's addresses on the local networks, to type in the car's browser. */
    fun addresses(): List<String> = try {
        NetworkInterface.getNetworkInterfaces().toList().filter { it.isUp && !it.isLoopback }
            .flatMap { it.inetAddresses.toList() }.filterIsInstance<Inet4Address>().mapNotNull { it.hostAddress }
    } catch (_: Exception) { emptyList() }

    val clientCount get() = clients.size

    // ---- the picture ----

    /** Frames are wanted only while someone watches and the car is not moving. */
    fun wantsFrames() = running && clients.isNotEmpty() && !DeskDrive.moving

    fun frame(jpeg: ByteArray) { clients.forEach { it.offer(jpeg) } }

    fun driveChanged() {
        val m = JSONObject().put("t", "drive").put("moving", DeskDrive.moving).put("known", DeskDrive.known).toString()
        clients.forEach { it.sendText(m) }
    }

    // ---- HTTP and WebSocket, kept tiny on purpose ----

    private fun handle(sock: Socket) {
        sock.soTimeout = 20000
        val inp = BufferedInputStream(sock.getInputStream())
        val line = readLine(inp) ?: return close(sock)
        val headers = HashMap<String, String>()
        while (true) {
            val h = readLine(inp) ?: return close(sock)
            if (h.isEmpty()) break
            val i = h.indexOf(':'); if (i > 0) headers[h.substring(0, i).trim().lowercase()] = h.substring(i + 1).trim()
        }
        val target = line.split(' ').getOrNull(1) ?: "/"
        val path = target.substringBefore('?')
        val q = target.substringAfter('?', "").split('&').filter { it.contains('=') }
            .associate { java.net.URLDecoder.decode(it.substringBefore('='), "UTF-8") to java.net.URLDecoder.decode(it.substringAfter('='), "UTF-8") }
        val out = sock.getOutputStream()
        when (path) {
            "/", "/index.html" -> respond(out, 200, "text/html; charset=utf-8", page())
            "/apps", "/icon", "/ws" -> {
                if (!pinOk(q["pin"])) { respond(out, 403, "text/plain", "wrong code".toByteArray()); return close(sock) }
                when (path) {
                    "/apps" -> respond(out, 200, "application/json", apps().toByteArray())
                    "/icon" -> respond(out, 200, "image/png", icon(q["p"].orEmpty()) ?: ByteArray(0))
                    else -> return upgrade(sock, inp, out, headers)
                }
            }
            else -> respond(out, 404, "text/plain", "not found".toByteArray())
        }
        close(sock)
    }

    @Synchronized private fun pinOk(p: String?): Boolean {
        val now = System.currentTimeMillis()
        if (now < wrongUntil) return false
        if (p != null && MessageDigest.isEqual(p.toByteArray(), pin.toByteArray())) { wrong = 0; return true }
        if (++wrong >= 5) { wrongUntil = now + 60_000; wrong = 0 }
        return false
    }

    private fun page(): ByteArray = ctx?.assets?.open("desk/index.html")?.use { it.readBytes() } ?: ByteArray(0)

    private fun apps(): String {
        val c = ctx ?: return "[]"
        val pm = c.packageManager
        val main = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val arr = JSONArray()
        @Suppress("DEPRECATION")
        pm.queryIntentActivities(main, 0).map { it.activityInfo.packageName to it.loadLabel(pm).toString() }
            .filter { it.first != c.packageName }.distinctBy { it.first }.sortedBy { it.second.lowercase() }
            .forEach { arr.put(JSONObject().put("p", it.first).put("n", it.second)) }
        return arr.toString()
    }

    private fun icon(pkg: String): ByteArray? = try {
        val d = ctx!!.packageManager.getApplicationIcon(pkg)
        val b = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
        d.setBounds(0, 0, 96, 96); d.draw(Canvas(b))
        ByteArrayOutputStream().also { b.compress(Bitmap.CompressFormat.PNG, 100, it) }.toByteArray()
    } catch (_: Exception) { null }

    private fun respond(out: OutputStream, code: Int, type: String, body: ByteArray) {
        val status = when (code) { 200 -> "OK"; 403 -> "Forbidden"; 404 -> "Not Found"; else -> "Error" }
        out.write(("HTTP/1.1 $code $status\r\nContent-Type: $type\r\nContent-Length: ${body.size}\r\n" +
            "Cache-Control: no-store\r\nConnection: close\r\n\r\n").toByteArray())
        out.write(body); out.flush()
    }

    private fun upgrade(sock: Socket, inp: InputStream, out: OutputStream, h: Map<String, String>) {
        val key = h["sec-websocket-key"]
        if (key == null || clients.size >= MAX_CLIENTS) { respond(out, 403, "text/plain", "busy".toByteArray()); return close(sock) }
        val accept = android.util.Base64.encodeToString(
            MessageDigest.getInstance("SHA-1").digest((key + "258EAFA5-E914-47DA-95CA-C5AB0DC85B11").toByteArray()), android.util.Base64.NO_WRAP)
        out.write("HTTP/1.1 101 Switching Protocols\r\nUpgrade: websocket\r\nConnection: Upgrade\r\nSec-WebSocket-Accept: $accept\r\n\r\n".toByteArray())
        out.flush()
        sock.soTimeout = 0
        val cl = Client(sock, out); clients += cl; changed()
        val (w, hh) = DeskCapture.size()
        cl.sendText(JSONObject().put("t", "hello").put("w", w).put("h", hh).put("taps", DeskInput.enabled)
            .put("moving", DeskDrive.moving).put("known", DeskDrive.known).toString())
        try { readFrames(inp, cl) } catch (_: Exception) {}
        cl.close(); clients -= cl; changed()
    }

    private fun readFrames(inp: InputStream, cl: Client) {
        while (running && !cl.closed) {
            val b0 = inp.read(); val b1 = inp.read(); if (b0 < 0 || b1 < 0) return
            val op = b0 and 0x0F
            var len = (b1 and 0x7F).toLong()
            if (len == 126L) len = ((inp.read() shl 8) or inp.read()).toLong()
            else if (len == 127L) { len = 0; repeat(8) { len = (len shl 8) or inp.read().toLong() } }
            if (len > 65536) return // only small control messages come from the page
            val mask = if (b1 and 0x80 != 0) ByteArray(4) { inp.read().toByte() } else null
            val data = ByteArray(len.toInt()); var r = 0
            while (r < data.size) { val n = inp.read(data, r, data.size - r); if (n < 0) return; r += n }
            if (mask != null) for (i in data.indices) data[i] = (data[i].toInt() xor mask[i % 4].toInt()).toByte()
            when (op) {
                0x1 -> command(String(data))
                0x8 -> return
                0x9 -> cl.send(0xA, data)
            }
        }
    }

    /** What the page asks: taps and swipes on the picture, Back/Home/Recents, opening an app. Not while moving. */
    private fun command(s: String) {
        if (DeskDrive.moving) return
        val o = try { JSONObject(s) } catch (_: Exception) { return }
        fun f(k: String) = o.optDouble(k, -1.0).toFloat().takeIf { it in 0f..1f }
        when (o.optString("t")) {
            "tap" -> { val x = f("x") ?: return; val y = f("y") ?: return; DeskInput.swipe(x, y, x, y, 60) }
            "swipe" -> DeskInput.swipe(f("x1") ?: return, f("y1") ?: return, f("x2") ?: return, f("y2") ?: return, o.optLong("ms", 250))
            "key" -> DeskInput.key(o.optString("k"))
            "open" -> ctx?.let { DeskInput.open(it, o.optString("p")) }
        }
    }

    private fun readLine(inp: InputStream): String? {
        val sb = StringBuilder()
        while (true) {
            val c = inp.read(); if (c < 0) return null
            if (c == '\n'.code) return sb.toString().trimEnd('\r')
            if (sb.length > 8192) return null
            sb.append(c.toChar())
        }
    }

    private fun close(s: Socket) { try { s.close() } catch (_: Exception) {} }

    /** One car browser. Keeps only the newest frame, so a slow connection skips frames instead of lagging. */
    private class Client(val sock: Socket, val out: OutputStream) {
        @Volatile var closed = false
        private val lock = Object()
        private var pending: ByteArray? = null
        init {
            thread(name = "desk-send", isDaemon = true) {
                while (!closed) {
                    val f = synchronized(lock) { while (pending == null && !closed) lock.wait(1000); pending.also { pending = null } } ?: continue
                    send(0x2, f)
                }
            }
        }
        fun offer(jpeg: ByteArray) = synchronized(lock) { pending = jpeg; lock.notifyAll() }
        fun sendText(s: String) = send(0x1, s.toByteArray())
        fun send(op: Int, data: ByteArray) {
            if (closed) return
            try {
                synchronized(out) {
                    val n = data.size
                    out.write(0x80 or op)
                    when {
                        n < 126 -> out.write(n)
                        n < 65536 -> { out.write(126); out.write(n shr 8); out.write(n and 0xFF) }
                        else -> { out.write(127); for (i in 7 downTo 0) out.write(((n.toLong() shr (8 * i)) and 0xFF).toInt()) }
                    }
                    out.write(data); out.flush()
                }
            } catch (_: Exception) { close() }
        }
        fun close() { closed = true; synchronized(lock) { lock.notifyAll() }; try { sock.close() } catch (_: Exception) {} }
    }
}
