package com.kilomote.tv.net

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import java.net.Inet4Address
import java.net.NetworkInterface

internal object LanNetwork {

    @Suppress("DEPRECATION")
    fun get(context: Context): Network? = try {
        val cm = context.applicationContext
            .getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        cm.allNetworks.firstOrNull { n ->
            cm.getNetworkCapabilities(n)?.let {
                it.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                    it.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
            } == true
        }
    } catch (_: Exception) {
        null
    }

    fun subnets(context: Context, network: Network?): List<Ipv4Subnet> {
        val cm = context.getSystemService(ConnectivityManager::class.java)
        return network?.let { cm.getLinkProperties(it) }?.linkAddresses.orEmpty().mapNotNull {
            val address = it.address as? Inet4Address ?: return@mapNotNull null
            Ipv4Subnet(address, it.prefixLength)
        }
    }

    @Suppress("DEPRECATION")
    fun tetheredSubnets(context: Context): List<Ipv4Subnet> = try {
        val cm = context.applicationContext
            .getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val owned = cm.allNetworks
            .flatMap { n -> cm.getLinkProperties(n)?.linkAddresses?.map { it.address } ?: emptyList() }
            .toSet()
        NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
            .filter { it.isUp && !it.isLoopback && !it.isPointToPoint }
            .flatMap { it.interfaceAddresses }
            .mapNotNull { link ->
                val address = link.address as? Inet4Address ?: return@mapNotNull null
                if (address.isSiteLocalAddress && address !in owned) Ipv4Subnet(address, link.networkPrefixLength.toInt()) else null
            }
    } catch (_: Exception) {
        emptyList()
    }

    fun isTethered(context: Context, ip: String): Boolean {
        if (!android.util.Patterns.IP_ADDRESS.matcher(ip).matches()) return false
        val address = runCatching { java.net.InetAddress.getByName(ip) as? Inet4Address }.getOrNull()
        return address != null && tetheredSubnets(context).any { it.contains(address) }
    }
}
