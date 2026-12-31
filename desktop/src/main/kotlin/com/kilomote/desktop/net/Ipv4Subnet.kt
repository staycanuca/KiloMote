package com.kilomote.desktop.net

import java.net.Inet4Address
import java.net.InetAddress

internal class Ipv4Subnet(val address: Inet4Address, prefix: Int) {
    init { require(prefix in 0..32) }

    private val mask = 0xffffffffL ushr prefix
    private val local = number(address)
    private val first = local and mask.inv()
    private val last = first or mask
    val hosts = if (mask <= 1) first..last else (first + 1) until last
    val broadcast: Inet4Address? get() = if (mask > 1) addressOf(last) else null

    fun contains(ip: Inet4Address) = number(ip) in first..last

    companion object {
        private fun number(ip: Inet4Address) =
            ip.address.fold(0L) { n, b -> (n shl 8) or (b.toLong() and 255) }

        fun addressOf(n: Long): Inet4Address =
            InetAddress.getByAddress(ByteArray(4) { (n ushr (24 - 8 * it)).toByte() }) as Inet4Address
    }
}
