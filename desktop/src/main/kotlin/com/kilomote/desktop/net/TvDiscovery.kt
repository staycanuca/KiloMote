package com.kilomote.desktop.net

import java.net.DatagramPacket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.NetworkInterface
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URL
import java.util.Collections
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong

/**
 * Finds LG webOS TVs on the local network. This is the desktop counterpart of the
 * Android TvDiscovery: no WifiManager, multicast lock or ConnectivityManager is needed.
 */
object TvDiscovery {

    private const val SSDP_ADDR = "239.255.255.250"
    private const val SSDP_PORT = 1900
    private const val WEBOS_PORT = 3001
    private const val SSDP_SCAN_MS = 2500L
    private const val PORT_SCAN_MS = 2500L

    data class Found(val ip: String, val udn: String? = null)

    private val locations = ConcurrentHashMap<String, String>()

    fun discover(): List<Found> {
        locations.clear()
        val results = ConcurrentHashMap<String, Found>()
        val localAddresses = localAddresses()
        val subnets = localSubnets()
        val latch = CountDownLatch(1 + subnets.size)

        Thread({ ssdpScan(results, latch) }, "ssdp-scan").apply { isDaemon = true }.start()
        for (subnet in subnets) {
            Thread({
                try {
                    portScan(subnet, localAddresses, results)
                } finally {
                    latch.countDown()
                }
            }, "lan-scan").apply { isDaemon = true }.start()
        }
        latch.await(SSDP_SCAN_MS + 1000, TimeUnit.MILLISECONDS)
        return results.values.sortedBy { it.ip }
    }

    private fun localInterfaces(): List<NetworkInterface> = runCatching {
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .filter { it.isUp && !it.isLoopback && !it.isPointToPoint }
    }.getOrDefault(emptyList())

    private fun localAddresses(): Set<String> = runCatching {
        localInterfaces().flatMap { ni ->
            ni.interfaceAddresses.mapNotNull { it.address?.hostAddress }
        }.toSet()
    }.getOrDefault(emptySet())

    private fun localSubnets(): List<Ipv4Subnet> = localInterfaces().flatMap { ni ->
        ni.interfaceAddresses.mapNotNull { link ->
            val address = link.address as? Inet4Address ?: return@mapNotNull null
            if (!address.isSiteLocalAddress) return@mapNotNull null
            Ipv4Subnet(address, link.networkPrefixLength.toInt())
        }
    }.distinctBy { "${it.broadcast?.hostAddress}/${it.hosts}" }

    private fun ssdpScan(results: MutableMap<String, Found>, latch: CountDownLatch) {
        try {
            val interfaces = localInterfaces()
            if (interfaces.isEmpty()) return
            val threads = interfaces.map { ni ->
                Thread({ ssdpOnInterface(ni, results) }, "ssdp-${ni.name}").apply {
                    isDaemon = true
                    start()
                }
            }
            threads.forEach { it.join(SSDP_SCAN_MS + 500) }
        } finally {
            latch.countDown()
        }
    }

    private fun ssdpOnInterface(ni: NetworkInterface, results: MutableMap<String, Found>) {
        val group = runCatching { InetAddress.getByName(SSDP_ADDR) }.getOrNull() ?: return
        val socket = runCatching {
            MulticastSocket(null).apply {
                reuseAddress = true
                bind(InetSocketAddress(0))
                networkInterface = ni
                timeToLive = 2
                soTimeout = 300
            }
        }.getOrNull() ?: return
        try {
            runCatching { socket.joinGroup(InetSocketAddress(group, SSDP_PORT), ni) }
            val search = "M-SEARCH * HTTP/1.1\r\nHOST: $SSDP_ADDR:$SSDP_PORT\r\nMAN: \"ssdp:discover\"\r\nMX: 2\r\nST: urn:lge-com:service:webos-second-screen:1\r\n\r\n"
                .toByteArray(Charsets.ISO_8859_1)
            repeat(2) {
                socket.send(DatagramPacket(search, search.size, group, SSDP_PORT))
                Thread.sleep(120)
            }
            val deadline = System.currentTimeMillis() + SSDP_SCAN_MS
            val buf = ByteArray(4096)
            while (System.currentTimeMillis() < deadline) {
                try {
                    val packet = DatagramPacket(buf, buf.size)
                    socket.receive(packet)
                    val ip = packet.address?.hostAddress ?: continue
                    val text = String(packet.data, 0, packet.length, Charsets.ISO_8859_1)
                    locationOf(text)?.let { locations[ip] = it }
                    if (results.containsKey(ip)) continue
                    if (isWebOsTv(ip)) {
                        results[ip] = Found(ip, locations[ip]?.let { fetchUdn(it) })
                    }
                } catch (_: SocketTimeoutException) {
                    // keep waiting until the scan deadline
                } catch (_: Exception) {
                    // ignore a malformed packet and continue
                }
            }
        } catch (_: Exception) {
            // this adapter does not support multicast; the TCP scan still runs
        } finally {
            runCatching { socket.close() }
        }
    }

    private fun locationOf(response: String): String? =
        response.lines().firstOrNull { it.startsWith("LOCATION", ignoreCase = true) }
            ?.substringAfter(":")?.trim()?.takeIf { it.isNotEmpty() }

    private fun fetchUdn(location: String): String? = runCatching {
        val conn = URL(location).openConnection().apply {
            connectTimeout = 800
            readTimeout = 800
        }
        val xml = conn.getInputStream().bufferedReader().use { it.readText() }
        Regex("<UDN>\\s*(?:uuid:)?([^<]+?)\\s*</UDN>", RegexOption.IGNORE_CASE)
            .find(xml)?.groupValues?.get(1)?.trim()
    }.getOrNull()

    private fun portScan(subnet: Ipv4Subnet, localAddresses: Set<String>, results: MutableMap<String, Found>) {
        val hosts = subnet.hosts
        val count = (hosts.last - hosts.first + 1).coerceAtLeast(1)
        val workers = minOf(48L, count).toInt()
        val pool = Executors.newFixedThreadPool(workers) { r ->
            Thread(r, "lan-port-scan").apply { isDaemon = true }
        }
        val next = AtomicLong(hosts.first)
        val deadline = System.nanoTime() + TimeUnit.MILLISECONDS.toNanos(PORT_SCAN_MS)
        repeat(workers) {
            pool.execute {
                while (System.nanoTime() < deadline) {
                    val n = next.getAndIncrement()
                    if (n > hosts.last) break
                    val ip = Ipv4Subnet.addressOf(n).hostAddress ?: continue
                    if (ip in localAddresses || results.containsKey(ip)) continue
                    if (isWebOsTv(ip, timeoutMs = 220)) {
                        results.putIfAbsent(ip, Found(ip, null))
                    }
                }
            }
        }
        pool.shutdown()
        runCatching { pool.awaitTermination(PORT_SCAN_MS + 350, TimeUnit.MILLISECONDS) }
    }

    private fun isWebOsTv(ip: String, timeoutMs: Int = 450): Boolean = try {
        Socket().use { socket ->
            socket.connect(InetSocketAddress(ip, WEBOS_PORT), timeoutMs)
            true
        }
    } catch (_: Exception) {
        false
    }
}
