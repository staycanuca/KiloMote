package com.kilomote.desktop.net

import java.net.Inet4Address
import java.net.InetAddress
import org.junit.Assert.*
import org.junit.Test

class Ipv4SubnetTest {
    private fun ip(value: String) = InetAddress.getByName(value) as Inet4Address

    @Test fun usesInterfacePrefixForBroadcastAndDiscovery() {
        val subnet = Ipv4Subnet(ip("192.168.11.4"), 23)
        assertTrue(subnet.contains(ip("192.168.10.5")))
        assertFalse(subnet.contains(ip("192.168.12.5")))
        assertEquals(ip("192.168.11.255"), subnet.broadcast)
        assertEquals(ip("192.168.10.1"), Ipv4Subnet.addressOf(subnet.hosts.first))
        val small = Ipv4Subnet(ip("10.0.0.34"), 28)
        assertEquals(ip("10.0.0.47"), small.broadcast)
        assertEquals(ip("10.0.0.46"), Ipv4Subnet.addressOf(small.hosts.last))
        assertNull(Ipv4Subnet(ip("10.0.0.34"), 31).broadcast)
        assertEquals(1, Ipv4Subnet(ip("10.0.0.34"), 32).hosts.count())
    }
}
