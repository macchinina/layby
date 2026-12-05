package app.layby

import android.util.Base64
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.Executors

/**
 * A small HTTP proxy on 127.0.0.1 that only Layby uses. Every connection is passed on to the VPN provider's server
 * (SOCKS5 or HTTP), with the login added. Web views can't log in to a SOCKS5 server themselves, which is why this
 * middle step exists. Host names are passed on as names, so the provider looks them up (no DNS leaks).
 */
class LocalProxy(private val cfg: Vpn.Config) {
    private var server: ServerSocket? = null
    private val pool = Executors.newCachedThreadPool { r -> Thread(r, "layby-vpn").apply { isDaemon = true } }
    val port: Int get() = server?.localPort ?: 0
    /** The last upstream problem in plain words, for the settings screen. */
    @Volatile var lastError: String? = null

    fun start() {
        val s = ServerSocket(0, 64, InetAddress.getByName("127.0.0.1"))
        server = s
        pool.execute {
            while (!s.isClosed) {
                val client = try { s.accept() } catch (e: IOException) { break }
                pool.execute { handle(client) }
            }
        }
    }

    fun stop() {
        try { server?.close() } catch (_: Exception) {}
        pool.shutdownNow()
    }

    private fun handle(client: Socket) {
        var upstream: Socket? = null
        try {
            client.soTimeout = 30000
            val cin = client.getInputStream(); val cout = client.getOutputStream()
            val head = readHead(cin) ?: return client.close()
            val lines = head.split("\r\n")
            val (method, target) = lines[0].split(" ").let { (it.getOrNull(0) ?: "") to (it.getOrNull(1) ?: "") }
            if (method.equals("CONNECT", true)) {
                val (host, port) = hostPort(target, 443)
                upstream = connect(host, port)
                cout.write("HTTP/1.1 200 Connection established\r\n\r\n".toByteArray()); cout.flush()
            } else {
                // Plain http://: open a tunnel to the site and send the request in its normal form, one request per connection.
                val url = java.net.URL(target)
                val port = if (url.port > 0) url.port else 80
                upstream = connect(url.host, port)
                val path = (url.file.ifEmpty { "/" })
                val sb = StringBuilder("$method $path ${lines[0].substringAfterLast(' ')}\r\n")
                for (l in lines.drop(1)) {
                    if (l.isEmpty()) continue
                    val name = l.substringBefore(':').trim().lowercase()
                    if (name == "proxy-connection" || name == "proxy-authorization" || name == "connection" || name == "keep-alive") continue
                    sb.append(l).append("\r\n")
                }
                sb.append("Connection: close\r\n\r\n")
                upstream.getOutputStream().write(sb.toString().toByteArray())
            }
            client.soTimeout = 0; upstream.soTimeout = 0
            val up = upstream
            pool.execute { pipe(cin, up.getOutputStream(), up, client) }
            pipe(up.getInputStream(), cout, client, up)
        } catch (e: Exception) {
            lastError = e.message
            try { client.getOutputStream().write("HTTP/1.1 502 VPN for Layby: ${e.message?.take(80) ?: "error"}\r\nContent-Length: 0\r\n\r\n".toByteArray()) } catch (_: Exception) {}
            try { client.close() } catch (_: Exception) {}
            try { upstream?.close() } catch (_: Exception) {}
        }
    }

    /** Reads the request up to the blank line (headers only; a body, if any, follows in the pipe). */
    private fun readHead(inp: InputStream): String? {
        val out = ByteArrayOutputStream()
        var m = 0
        while (out.size() < 65536) {
            val b = inp.read(); if (b < 0) return null
            out.write(b)
            m = when { b == '\r'.code && (m == 0 || m == 2) -> m + 1; b == '\n'.code && (m == 1 || m == 3) -> m + 1; else -> 0 }
            if (m == 4) return out.toString("ISO-8859-1").trimEnd()
        }
        return null
    }

    private fun hostPort(s: String, def: Int): Pair<String, Int> {
        if (s.startsWith("[")) { val h = s.substringAfter('[').substringBefore(']'); return h to (s.substringAfter("]:", "").toIntOrNull() ?: def) }
        val i = s.lastIndexOf(':')
        return if (i > 0) s.substring(0, i) to (s.substring(i + 1).toIntOrNull() ?: def) else s to def
    }

    private fun pipe(inp: InputStream, out: OutputStream, a: Socket, b: Socket) {
        val buf = ByteArray(32 * 1024)
        try {
            while (true) { val n = inp.read(buf); if (n < 0) break; out.write(buf, 0, n); out.flush() }
        } catch (_: Exception) {
        } finally {
            try { a.close() } catch (_: Exception) {}
            try { b.close() } catch (_: Exception) {}
        }
    }

    /** Opens a connection to host:port through the provider's server. */
    private fun connect(host: String, port: Int): Socket {
        val s = Socket()
        try {
            s.connect(InetSocketAddress(cfg.server, cfg.port), 12000)
            s.soTimeout = 15000
            when (cfg.kind) { Vpn.Kind.SOCKS5 -> socks5(s, host, port); Vpn.Kind.HTTP -> httpConnect(s, host, port) }
            return s
        } catch (e: java.net.UnknownHostException) {
            s.close(); throw IOException("Can't find the server ${cfg.server}: check its name")
        } catch (e: java.net.SocketTimeoutException) {
            s.close(); throw IOException("The VPN server didn't answer")
        } catch (e: java.net.ConnectException) {
            s.close(); throw IOException("The VPN server refused the connection (check the server and port)")
        } catch (e: IOException) {
            s.close(); throw e
        }
    }

    private fun socks5(s: Socket, host: String, port: Int) {
        val o = s.getOutputStream(); val i = s.getInputStream()
        val auth = cfg.user.isNotEmpty()
        o.write(if (auth) byteArrayOf(5, 2, 0, 2) else byteArrayOf(5, 1, 0)); o.flush()
        val ver = i.read(); val method = i.read()
        if (ver != 5) throw IOException("That server isn't a SOCKS5 proxy")
        when (method) {
            0 -> {}
            2 -> {
                val u = cfg.user.toByteArray(); val p = cfg.pass.toByteArray()
                o.write(byteArrayOf(1, u.size.toByte()) + u + byteArrayOf(p.size.toByte()) + p); o.flush()
                i.read(); if (i.read() != 0) throw IOException("Wrong username or password for the VPN server")
            }
            0xFF -> throw IOException(if (auth) "The VPN server didn't accept the login method" else "The VPN server needs a username and password")
            else -> throw IOException("Unsupported SOCKS5 login method ($method)")
        }
        val h = host.toByteArray()
        o.write(byteArrayOf(5, 1, 0, 3, h.size.toByte()) + h + byteArrayOf((port shr 8).toByte(), port.toByte())); o.flush()
        if (i.read() != 5) throw IOException("Bad reply from the VPN server")
        val rep = i.read(); i.read()
        val skip = when (i.read()) { 1 -> 4; 4 -> 16; 3 -> i.read(); else -> 0 } + 2
        repeat(skip) { i.read() }
        if (rep != 0) throw IOException(when (rep) {
            2 -> "The VPN server doesn't allow this connection"
            3, 4 -> "The VPN server can't reach $host"
            5 -> "$host refused the connection"
            else -> "The VPN server couldn't connect to $host (code $rep)"
        })
    }

    private fun httpConnect(s: Socket, host: String, port: Int) {
        val o = s.getOutputStream()
        val sb = StringBuilder("CONNECT $host:$port HTTP/1.1\r\nHost: $host:$port\r\n")
        if (cfg.user.isNotEmpty()) sb.append("Proxy-Authorization: Basic ")
            .append(Base64.encodeToString("${cfg.user}:${cfg.pass}".toByteArray(), Base64.NO_WRAP)).append("\r\n")
        sb.append("\r\n"); o.write(sb.toString().toByteArray()); o.flush()
        val head = readHead(s.getInputStream()) ?: throw IOException("No answer from the proxy")
        val code = head.substringAfter(' ').take(3).toIntOrNull() ?: 0
        if (code == 407) throw IOException("Wrong username or password for the proxy")
        if (code !in 200..299) throw IOException("The proxy refused: ${head.lineSequence().first()}")
    }
}
