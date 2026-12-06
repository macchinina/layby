package app.layby

import java.io.BufferedInputStream
import java.io.InputStream
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URI
import java.security.SecureRandom
import java.util.Base64
import javax.net.ssl.SSLSocketFactory

/**
 * A very small WebSocket client (text messages only), enough for Layby's online hub.
 * One background thread reads; [send] can be called from any thread. Callbacks run on the reader thread.
 */
class MiniWs(
    private val url: String,
    private val onOpen: () -> Unit,
    private val onText: (String) -> Unit,
    private val onClosed: () -> Unit,
) {
    @Volatile private var socket: Socket? = null
    @Volatile private var out: OutputStream? = null
    @Volatile var isOpen = false; private set
    @Volatile private var closing = false
    private val rnd = SecureRandom()

    fun connect() {
        Thread({ run() }, "layby-ws").apply { isDaemon = true }.start()
    }

    private fun run() {
        try {
            val u = URI(url)
            val tls = u.scheme == "wss"
            val port = if (u.port > 0) u.port else if (tls) 443 else 80
            val raw = Socket().apply { connect(InetSocketAddress(u.host, port), 12000); soTimeout = 70000 }
            val s = if (tls) (SSLSocketFactory.getDefault() as SSLSocketFactory).createSocket(raw, u.host, port, true) else raw
            socket = s
            val o = s.getOutputStream(); val i = BufferedInputStream(s.getInputStream())
            val key = Base64.getEncoder().encodeToString(ByteArray(16).also { rnd.nextBytes(it) })
            val path = (u.rawPath.ifEmpty { "/" }) + (u.rawQuery?.let { "?$it" } ?: "")
            o.write(("GET $path HTTP/1.1\r\nHost: ${u.host}\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n" +
                "Sec-WebSocket-Key: $key\r\nSec-WebSocket-Version: 13\r\nUser-Agent: Layby\r\n\r\n").toByteArray())
            o.flush()
            val status = readLine(i)
            if (!status.contains(" 101")) throw IllegalStateException("handshake: $status")
            while (readLine(i).isNotEmpty()) { /* skip headers */ }
            out = o; isOpen = true
            if (closing) { close(); return }
            onOpen()
            val msg = java.io.ByteArrayOutputStream()
            while (!closing) {
                val b0 = i.read(); if (b0 < 0) break
                val b1 = i.read(); if (b1 < 0) break
                var len = (b1 and 0x7F).toLong()
                if (len == 126L) len = ((i.read() shl 8) or i.read()).toLong()
                else if (len == 127L) { len = 0; repeat(8) { len = (len shl 8) or i.read().toLong() } }
                if (len > 1_000_000) break
                val mask = if (b1 and 0x80 != 0) ByteArray(4).also { readFully(i, it) } else null
                val data = ByteArray(len.toInt()).also { readFully(i, it) }
                if (mask != null) for (k in data.indices) data[k] = (data[k].toInt() xor mask[k % 4].toInt()).toByte()
                when (b0 and 0x0F) {
                    0x1, 0x0 -> { msg.write(data); if (b0 and 0x80 != 0) { val t = msg.toString("UTF-8"); msg.reset(); onText(t) } }
                    0x8 -> break
                    0x9 -> frame(0xA, data)
                }
            }
        } catch (_: Exception) {
        } finally {
            isOpen = false; out = null
            try { socket?.close() } catch (_: Exception) {}
            socket = null
            onClosed()
        }
    }

    fun send(text: String): Boolean = frame(0x1, text.toByteArray())

    @Synchronized private fun frame(op: Int, data: ByteArray): Boolean {
        val o = out ?: return false
        return try {
            val head = java.io.ByteArrayOutputStream()
            head.write(0x80 or op)
            when {
                data.size < 126 -> head.write(0x80 or data.size)
                data.size < 65536 -> { head.write(0x80 or 126); head.write(data.size shr 8); head.write(data.size and 0xFF) }
                else -> { head.write(0x80 or 127); for (k in 7 downTo 0) head.write(((data.size.toLong() shr (8 * k)) and 0xFF).toInt()) }
            }
            val mask = ByteArray(4).also { rnd.nextBytes(it) }
            head.write(mask)
            val body = ByteArray(data.size) { k -> (data[k].toInt() xor mask[k % 4].toInt()).toByte() }
            o.write(head.toByteArray()); o.write(body); o.flush(); true
        } catch (_: Exception) { false }
    }

    fun close() {
        closing = true
        try { frame(0x8, ByteArray(0)) } catch (_: Exception) {}
        try { socket?.close() } catch (_: Exception) {}
    }

    private fun readLine(i: InputStream): String {
        val sb = StringBuilder()
        while (true) {
            val c = i.read(); if (c < 0) throw java.io.EOFException()
            if (c == '\n'.code) return sb.toString().trimEnd('\r')
            sb.append(c.toChar()); if (sb.length > 8192) throw IllegalStateException("header too long")
        }
    }

    private fun readFully(i: InputStream, b: ByteArray) {
        var n = 0
        while (n < b.size) { val r = i.read(b, n, b.size - n); if (r < 0) throw java.io.EOFException(); n += r }
    }
}
