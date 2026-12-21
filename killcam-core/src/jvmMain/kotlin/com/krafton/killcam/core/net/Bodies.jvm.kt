package com.krafton.killcam.core.net

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.IOException
import java.nio.charset.Charset
import java.util.zip.GZIPInputStream
import java.util.zip.InflaterInputStream

internal actual fun inflateBody(bytes: ByteArray, gzip: Boolean): ByteArray? {
    val out = ByteArrayOutputStream()
    try {
        val input = ByteArrayInputStream(bytes)
        (if (gzip) GZIPInputStream(input) else InflaterInputStream(input)).use { it.copyTo(out) }
    } catch (_: EOFException) {
        // Truncated capture: keep the prefix we managed to inflate.
    } catch (_: IOException) {
        return if (out.size() > 0) out.toByteArray() else null
    }
    return out.toByteArray()
}

internal actual fun decodeBodyText(bytes: ByteArray, charsetName: String?): String {
    val charset = charsetName?.let { runCatching { Charset.forName(it) }.getOrNull() } ?: Charsets.UTF_8
    return String(bytes, charset)
}
