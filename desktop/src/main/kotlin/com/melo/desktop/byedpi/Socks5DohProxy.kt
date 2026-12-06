package com.melo.desktop.byedpi

import com.melo.desktop.net.DesktopMeloNet
import java.io.InputStream
import java.io.OutputStream
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors
import kotlin.concurrent.thread

/**
 * Локальный SOCKS5 DoH-посредник на порту 1082:
 * Перехватывает запросы с доменными именами (ATYP=3),
 * резолвит их через Cloudflare DNS-over-HTTPS (1.1.1.1),
 * и перенаправляет в ciadpi (ByeDPI на 1081) уже с готовым IPv4 адресом (ATYP=1).
 *
 * Это устраняет падение ciadpi из-за блокировки системного DNS провайдерами в РФ
 * на любых ОС (Windows, Linux, macOS).
 */
object Socks5DohProxy {

    const val PROXY_PORT = 1082
    private var serverSocket: ServerSocket? = null
    @Volatile
    private var running = false
    private val executor = Executors.newCachedThreadPool { r ->
        Thread(r, "Socks5DohWorker").apply { isDaemon = true }
    }
    private data class DnsEntry(val address: ByteArray, val expiresAtMs: Long)
    private const val DNS_TTL_MS = 5 * 60_000L
    private val dnsCache = ConcurrentHashMap<String, DnsEntry>()

    @Synchronized
    fun start() {
        if (running && serverSocket?.isBound == true) return
        try {
            val srv = ServerSocket()
            srv.reuseAddress = true
            srv.bind(InetSocketAddress("127.0.0.1", PROXY_PORT))
            serverSocket = srv
            running = true
            println("[Socks5DohProxy] Listening on 127.0.0.1:$PROXY_PORT -> upstream ByeDPI :${ByeDpiManager.UPSTREAM_CIADPI_PORT}")

            thread(name = "Socks5DohAcceptor", isDaemon = true) {
                while (running) {
                    try {
                        val client = srv.accept()
                        executor.submit { handleClient(client) }
                    } catch (_: Exception) {
                        break
                    }
                }
            }
        } catch (e: Exception) {
            System.err.println("[Socks5DohProxy] Failed to bind on port $PROXY_PORT: ${e.message}")
        }
    }

    @Synchronized
    fun stop() {
        running = false
        try {
            serverSocket?.close()
        } catch (_: Exception) {}
        serverSocket = null
    }

    private fun handleClient(client: Socket) {
        var upstream: Socket? = null
        try {
            client.soTimeout = 15000
            val cin = client.getInputStream()
            val cout = client.getOutputStream()

            // 1. SOCKS5 Auth Handshake
            val ver = cin.read()
            if (ver != 5) {
                client.close()
                return
            }
            val nMethods = cin.read()
            val methods = ByteArray(nMethods)
            cin.readFully(methods)
            cout.write(byteArrayOf(0x05, 0x00)) // NO AUTH
            cout.flush()

            // 2. SOCKS5 Connect Request
            val reqVer = cin.read()
            val cmd = cin.read()
            cin.read() // RSV
            val atyp = cin.read()

            if (reqVer != 5 || cmd != 1) { // Only CMD=1 (CONNECT) supported
                cout.write(byteArrayOf(0x05, 0x07, 0x00, 0x01, 0, 0, 0, 0, 0, 0))
                cout.flush()
                client.close()
                return
            }

            // Connect upstream to ciadpi (ByeDPI)
            upstream = Socket()
            upstream.connect(InetSocketAddress("127.0.0.1", ByeDpiManager.UPSTREAM_CIADPI_PORT), 5000)
            upstream.soTimeout = 30000
            val uin = upstream.getInputStream()
            val uout = upstream.getOutputStream()

            // Upstream SOCKS5 Auth
            uout.write(byteArrayOf(0x05, 0x01, 0x00))
            uout.flush()
            val uAuthResp = ByteArray(2)
            uin.readFully(uAuthResp)

            when (atyp) {
                1 -> { // IPv4
                    val ip = ByteArray(4)
                    cin.readFully(ip)
                    val port = ByteArray(2)
                    cin.readFully(port)

                    // Forward directly as IPv4 to upstream
                    val fwd = ByteArray(10)
                    fwd[0] = 0x05
                    fwd[1] = 0x01
                    fwd[2] = 0x00
                    fwd[3] = 0x01
                    System.arraycopy(ip, 0, fwd, 4, 4)
                    System.arraycopy(port, 0, fwd, 8, 2)
                    uout.write(fwd)
                    uout.flush()
                }
                3 -> { // Domain name -> RESOLVE WITH DOH TO IPv4!
                    val dlen = cin.read()
                    val domainBytes = ByteArray(dlen)
                    cin.readFully(domainBytes)
                    val domain = String(domainBytes, Charsets.UTF_8)
                    val port = ByteArray(2)
                    cin.readFully(port)

                    val resolvedIp = resolveDomain(domain)
                    if (resolvedIp == null) {
                        cout.write(byteArrayOf(0x05, 0x04, 0x00, 0x01, 0, 0, 0, 0, 0, 0)) // Host unreachable
                        cout.flush()
                        client.close()
                        upstream.close()
                        return
                    }

                    // Send resolved IPv4 or IPv6 to upstream ciadpi
                    val fwd = if (resolvedIp.size == 4) {
                        ByteArray(10).apply {
                            this[0] = 0x05; this[1] = 0x01; this[2] = 0x00; this[3] = 0x01
                            System.arraycopy(resolvedIp, 0, this, 4, 4)
                            System.arraycopy(port, 0, this, 8, 2)
                        }
                    } else if (resolvedIp.size == 16) {
                        ByteArray(22).apply {
                            this[0] = 0x05; this[1] = 0x01; this[2] = 0x00; this[3] = 0x04
                            System.arraycopy(resolvedIp, 0, this, 4, 16)
                            System.arraycopy(port, 0, this, 20, 2)
                        }
                    } else {
                        cout.write(byteArrayOf(0x05, 0x04, 0x00, 0x01, 0, 0, 0, 0, 0, 0))
                        cout.flush()
                        client.close()
                        upstream.close()
                        return
                    }
                    uout.write(fwd)
                    uout.flush()
                }
                4 -> { // IPv6
                    val ip6 = ByteArray(16)
                    cin.readFully(ip6)
                    val port = ByteArray(2)
                    cin.readFully(port)

                    val fwd = ByteArray(22)
                    fwd[0] = 0x05
                    fwd[1] = 0x01
                    fwd[2] = 0x00
                    fwd[3] = 0x04
                    System.arraycopy(ip6, 0, fwd, 4, 16)
                    System.arraycopy(port, 0, fwd, 20, 2)
                    uout.write(fwd)
                    uout.flush()
                }
                else -> {
                    client.close()
                    upstream.close()
                    return
                }
            }

            // Read upstream connection response
            val uRespHeader = ByteArray(4)
            uin.readFully(uRespHeader)
            val uRespAtyp = uRespHeader[3].toInt()
            if (uRespAtyp == 3) {
                val l = uin.read().coerceAtLeast(0)
                val d = ByteArray(l)
                uin.readFully(d)
                val uPort = ByteArray(2)
                uin.readFully(uPort)
                cout.write(uRespHeader)
                cout.write(l)
                cout.write(d)
                cout.write(uPort)
            } else {
                val addrLen = when (uRespAtyp) {
                    1 -> 4
                    4 -> 16
                    else -> 4
                }
                val addrPort = ByteArray(addrLen + 2)
                uin.readFully(addrPort)
                cout.write(uRespHeader)
                cout.write(addrPort)
            }
            cout.flush()

            if (uRespHeader[1].toInt() != 0) {
                client.close()
                upstream.close()
                return
            }

            // 3. Bidirectional pipe
            client.soTimeout = 0
            upstream.soTimeout = 0
            pipe(client, upstream)
        } catch (_: Exception) {
            try { client.close() } catch (_: Exception) {}
            try { upstream?.close() } catch (_: Exception) {}
        }
    }

    private fun resolveDomain(domain: String): ByteArray? {
        val now = System.currentTimeMillis()
        dnsCache[domain]?.let { entry ->
            if (now < entry.expiresAtMs) return entry.address
            dnsCache.remove(domain)
        }
        val ip = try {
            val list = DesktopMeloNet.doh.lookup(domain)
            val v4 = list.firstOrNull { it.address.size == 4 } ?: list.firstOrNull()
            v4?.address
        } catch (_: Exception) {
            try {
                InetAddress.getByName(domain).address
            } catch (_: Exception) {
                null
            }
        }
        if (ip != null && (ip.size == 4 || ip.size == 16)) {
            dnsCache[domain] = DnsEntry(ip, now + DNS_TTL_MS)
        }
        return ip
    }

    private fun pipe(s1: Socket, s2: Socket) {
        val in1 = s1.getInputStream()
        val out1 = s1.getOutputStream()
        val in2 = s2.getInputStream()
        val out2 = s2.getOutputStream()

        executor.submit {
            try {
                val buf = ByteArray(16384)
                var len: Int
                while (in1.read(buf).also { len = it } != -1) {
                    out2.write(buf, 0, len)
                    out2.flush()
                }
            } catch (_: Exception) {}
            try { s2.shutdownOutput() } catch (_: Exception) {}
            try { s1.close() } catch (_: Exception) {}
        }

        try {
            val buf = ByteArray(16384)
            var len: Int
            while (in2.read(buf).also { len = it } != -1) {
                out1.write(buf, 0, len)
                out1.flush()
            }
        } catch (_: Exception) {}
        try { s1.shutdownOutput() } catch (_: Exception) {}
        try { s2.close() } catch (_: Exception) {}
    }

    private fun InputStream.readFully(b: ByteArray) {
        var offset = 0
        while (offset < b.size) {
            val read = read(b, offset, b.size - offset)
            if (read == -1) throw java.io.EOFException("Unexpected EOF")
            offset += read
        }
    }
}
