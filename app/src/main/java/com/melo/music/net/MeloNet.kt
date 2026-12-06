package com.melo.music.net

import com.melo.music.byedpi.ByeDpiProxy
import okhttp3.Dns
import okhttp3.EventListener
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.dnsoverhttps.DnsOverHttps
import java.io.IOException
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Proxy
import java.net.ProxySelector
import java.net.URI
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Общий сетевой слой: маршрутизация через ByeDPI + честный DNS (DoH).
 *
 * Системный DNS в РФ подменяет IP заблокированных доменов → ByeDPI коннектится
 * на «мёртвый» адрес. DoH (Cloudflare по IP, без палевного SNI) отдаёт реальные IP,
 * а ByeDPI уже применяет десинк по SNI. Используется ВЕЗДЕ: обложки, резолв, плеер.
 */
object MeloNet {

    /** Прокси-селектор ByeDPI (отходит в сторону при активном VPN). */
    val byedpiSelector: ProxySelector = object : ProxySelector() {
        override fun select(uri: URI): List<Proxy> {
            return if (ByeDpiProxy.shouldRoute()) {
                listOf(
                    Proxy(Proxy.Type.SOCKS, InetSocketAddress(ByeDpiProxy.DEFAULT_HOST, ByeDpiProxy.DEFAULT_PORT)),
                )
            } else {
                listOf(Proxy.NO_PROXY)
            }
        }
        override fun connectFailed(uri: URI, sa: java.net.SocketAddress, ioe: java.io.IOException) {
            if (sa is InetSocketAddress && sa.port == ByeDpiProxy.DEFAULT_PORT) {
                ByeDpiProxy.ensureRunning()
            }
        }
    }

    // Бутстрап для DoH: прямой коннект без проксирования и без задержек.
    private val bootstrap: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .callTimeout(3, TimeUnit.SECONDS)
            .connectTimeout(2, TimeUnit.SECONDS)
            .build()
    }

    /** DNS-over-HTTPS (Cloudflare 1.1.1.1 по IP). Только IPv4 — на мобильных сетях без IPv6 AAAA вешают коннекты. */
    val doh: Dns by lazy {
        DnsOverHttps.Builder()
            .client(bootstrap)
            .url("https://1.1.1.1/dns-query".toHttpUrl())
            .includeIPv6(false)
            .bootstrapDnsHosts(
                InetAddress.getByName("1.1.1.1"),
                InetAddress.getByName("1.0.0.1"),
                InetAddress.getByName("8.8.8.8")
            )
            .build()
    }

    private const val BAD_IP_TTL_MS = 5 * 60_000L
    private val badIps = ConcurrentHashMap<String, Long>()
    private val rrCounter = java.util.concurrent.atomic.AtomicInteger(0)

    fun markBadIp(ip: String?) {
        if (ip.isNullOrBlank()) return
        badIps[ip] = System.currentTimeMillis() + BAD_IP_TTL_MS
    }

    private fun orderHealthyFirst(list: List<InetAddress>): List<InetAddress> {
        if (list.size <= 1) return list
        val now = System.currentTimeMillis()
        val (good, bad) = if (badIps.isEmpty()) {
            list to emptyList()
        } else {
            list.partition { addr ->
                val ip = addr.hostAddress ?: return@partition true
                val exp = badIps[ip] ?: return@partition true
                if (exp <= now) {
                    badIps.remove(ip, exp)
                    true
                } else {
                    false
                }
            }
        }
        val base = if (good.isNotEmpty()) good else list
        val shift = (rrCounter.getAndIncrement() and 0x7fffffff) % base.size
        val rotated = if (shift == 0) base else base.drop(shift) + base.take(shift)
        return if (good.isNotEmpty() && bad.isNotEmpty()) rotated + bad else rotated
    }

    /** Трекер неудачных TCP-подключений: помечает недоступный IP, чтобы OkHttp сразу шёл на следующий. */
    val connectFailureTracker: EventListener = object : EventListener() {
        override fun connectFailed(
            call: okhttp3.Call,
            inetSocketAddress: InetSocketAddress,
            proxy: Proxy,
            protocol: okhttp3.Protocol?,
            ioe: IOException,
        ) {
            if (proxy == Proxy.NO_PROXY) {
                markBadIp(inetSocketAddress.address?.hostAddress)
            }
        }
    }

    /**
     * Безопасный резолвер: для заблокированных сервисов (SoundCloud, YouTube, Bandcamp)
     * сразу опрашивает DoH (Cloudflare 1.1.1.1), чтобы избежать подмены IP системным DNS провайдера в РФ.
     * Для остальных хостов сначала пробует быстрый системный DNS.
     */
    val dns: Dns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val isBlocked = hostname.contains("sndcdn") ||
                hostname.contains("soundcloud") ||
                hostname.contains("youtube") ||
                hostname.contains("googlevideo") ||
                hostname.contains("ytimg") ||
                hostname.contains("ggpht") ||
                hostname.contains("bcbits") ||
                hostname.contains("bandcamp") ||
                hostname.contains("discord")

            val raw = if (isBlocked) {
                try {
                    doh.lookup(hostname)
                } catch (_: Exception) {
                    Dns.SYSTEM.lookup(hostname)
                }
            } else {
                try {
                    Dns.SYSTEM.lookup(hostname)
                } catch (_: Exception) {
                    doh.lookup(hostname)
                }
            }
            val ipv4 = raw.filterIsInstance<Inet4Address>()
            return orderHealthyFirst(if (ipv4.isNotEmpty()) ipv4 else raw)
        }
    }
}
