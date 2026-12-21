@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.krafton.killcam.ios

import kotlinx.cinterop.ByteVar
import kotlinx.cinterop.CPointerVar
import kotlinx.cinterop.alloc
import kotlinx.cinterop.allocArray
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.pointed
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.toKString
import kotlinx.cinterop.value
import platform.darwin.freeifaddrs
import platform.darwin.getifaddrs
import platform.darwin.ifaddrs
import platform.darwin.inet_ntop
import platform.posix.AF_INET
import platform.posix.INET_ADDRSTRLEN
import platform.posix.sockaddr_in

/** Where the phone is on the local network, for the Wi-Fi share's address. */
internal object IosNetworkAddress {
    /**
     * The IPv4 address of the Wi-Fi interface: `en0` wins, any other `en*` (a wired adapter) is the fallback. Cellular
     * (`pdp_ip*`), the loopback and tunnels are never offered, since a laptop could not reach the phone through them.
     */
    fun wifiIpv4(): String? = memScoped {
        val head = alloc<CPointerVar<ifaddrs>>()
        if (getifaddrs(head.ptr) != 0) return@memScoped null
        try {
            var wifi: String? = null
            var other: String? = null
            var entry = head.value
            while (entry != null) {
                val item = entry.pointed
                val address = item.ifa_addr
                val name = item.ifa_name?.toKString()
                if (address != null && name != null && address.pointed.sa_family.toInt() == AF_INET && name.startsWith("en")) {
                    val text = allocArray<ByteVar>(INET_ADDRSTRLEN)
                    val inet = address.reinterpret<sockaddr_in>().pointed.sin_addr.ptr
                    if (inet_ntop(AF_INET, inet, text, INET_ADDRSTRLEN.toUInt()) != null) {
                        val ip = text.toKString()
                        if (name == "en0") wifi = ip else if (other == null) other = ip
                    }
                }
                entry = item.ifa_next
            }
            wifi ?: other
        } finally {
            freeifaddrs(head.value)
        }
    }

    /** True for a dotted IPv4 address (what the dashboard shows after `http://`). */
    fun isIpv4(text: String): Boolean =
        text.split('.').let { parts -> parts.size == 4 && parts.all { part -> part.toIntOrNull()?.let { it in 0..255 } == true } }
}
