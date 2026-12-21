@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package com.krafton.killcam.ios

import com.krafton.killcam.core.model.Header
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSData
import platform.Foundation.create
import platform.posix.memcpy

/** The values that cross to Swift are strings, numbers, string maps and `NSData`, so another framework can use them. */
internal fun NSData.toByteArray(limit: Long = Long.MAX_VALUE): ByteArray {
    val size = minOf(length.toLong(), limit).toInt()
    if (size == 0) return ByteArray(0)
    val out = ByteArray(size)
    out.usePinned { memcpy(it.addressOf(0), bytes, size.toULong()) }
    return out
}

internal fun ByteArray.toNSData(): NSData {
    if (isEmpty()) return NSData()
    return usePinned { NSData.create(bytes = it.addressOf(0), length = size.toULong()) }
}

internal fun Map<String, String>.toHeaders(redacted: Set<String>): List<Header> =
    map { (name, value) -> Header(name, if (name.lowercase() in redacted) REDACTED else value) }

/** What a redacted header's value reads as; the same string Android shows. */
internal const val REDACTED: String = "██ redacted"
