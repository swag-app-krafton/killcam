package com.krafton.killcam.ios

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NetworkAddressTest {
    @Test
    fun theWifiAddressIsAnIpv4OrNothing() {
        // SPEC-SWAGPAYAPP-0160/AC-11: off Wi-Fi there is nothing to share; on it, a laptop-reachable IPv4 address, never the loopback.
        val address = IosNetworkAddress.wifiIpv4()
        if (address != null) {
            assertTrue(IosNetworkAddress.isIpv4(address), address)
            assertFalse(address.startsWith("127."), address)
        }
    }

    @Test
    fun ipv4Validation() {
        assertTrue(IosNetworkAddress.isIpv4("192.168.1.20"))
        assertFalse(IosNetworkAddress.isIpv4("fe80::1"))
        assertFalse(IosNetworkAddress.isIpv4("300.1.1.1"))
        assertFalse(IosNetworkAddress.isIpv4("1.2.3"))
    }
}
