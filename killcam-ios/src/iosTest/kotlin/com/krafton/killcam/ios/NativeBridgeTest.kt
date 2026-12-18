package com.krafton.killcam.ios

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class NativeBridgeTest {
    private val seen = mutableListOf<String>()
    private val calls = NativeCalls(
        close = { seen += "close" },
        shareBundle = { seen += "bundle" },
        shareSession = { seen += "session:$it" },
        setWifiSharing = { seen += "wifi:$it" },
        copy = { seen += "copy:$it" },
        setChrome = { background, light -> seen += "chrome:$background:$light" },
    )

    @Test
    fun theWindowsCallsReachTheirFunctions() {
        // SPEC-SWAGPAYAPP-0160/AC-10
        assertTrue(calls.dispatch("close", emptyList<Any>()))
        assertTrue(calls.dispatch("shareBundle", emptyList<Any>()))
        assertTrue(calls.dispatch("shareSession", listOf("live")))
        assertTrue(calls.dispatch("setWifiSharing", listOf(true)))
        assertTrue(calls.dispatch("copy", listOf("192.168.1.2")))
        assertTrue(calls.dispatch("setChrome", listOf("#ffffff", true)))
        assertEquals(listOf("close", "bundle", "session:live", "wifi:true", "copy:192.168.1.2", "chrome:#ffffff:true"), seen)
    }

    @Test
    fun anUnknownCallOrBadArgumentsDoNothing() {
        assertFalse(calls.dispatch("openUrl", listOf("https://example.com")))
        assertFalse(calls.dispatch("shareSession", emptyList<Any>()))
        assertFalse(calls.dispatch("setWifiSharing", listOf("yes")))
        assertFalse(calls.dispatch(null, emptyList<Any>()))
        assertEquals(emptyList(), seen)
    }

    @Test
    fun theScriptOffersEveryBridgeMethodAndTheConnection() {
        val script = NativeBridgeScript.source("""{"port":8090,"pin":null}""")
        listOf("close", "shareBundle", "shareSession", "getConnection", "setWifiSharing", "copy", "setChrome")
            .forEach { assertTrue(script.contains("$it:"), it) }
        assertTrue(script.contains("""window.__killcamConnection = "{\"port\":8090,\"pin\":null}";"""), script)
        assertTrue(NativeBridgeScript.update("{}").contains("'connection'"))
    }

    @Test
    fun onlyTheLoopbackDashboardLoads() {
        // SPEC-SWAGPAYAPP-0160/AC-11: the window never leaves the device's own server.
        assertTrue(isDashboardUrl("http", "127.0.0.1", 8090, 8090))
        assertTrue(isDashboardUrl("about", null, null, 8090))
        assertFalse(isDashboardUrl("https", "127.0.0.1", 8090, 8090))
        assertFalse(isDashboardUrl("http", "example.com", 8090, 8090))
        // Another loopback service, such as Metro, is not the dashboard.
        assertFalse(isDashboardUrl("http", "127.0.0.1", 8081, 8090))
        assertFalse(isDashboardUrl("http", "127.0.0.1", null, 8090))
        assertFalse(isDashboardUrl("http", "192.168.1.5", 8090, 8090))
        assertFalse(isDashboardUrl(null, null, null, 8090))
    }
}
