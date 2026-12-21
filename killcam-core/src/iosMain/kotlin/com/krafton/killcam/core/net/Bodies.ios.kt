package com.krafton.killcam.core.net

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.cinterop.usePinned
import platform.zlib.Z_BUF_ERROR
import platform.zlib.Z_NO_FLUSH
import platform.zlib.Z_OK
import platform.zlib.Z_STREAM_END
import platform.zlib.ZLIB_VERSION
import platform.zlib.inflate
import platform.zlib.inflateEnd
import platform.zlib.inflateInit2_
import platform.zlib.z_stream

private const val CHUNK = 16 * 1024

// zlib's window bits: 15 is the zlib wrapper `deflate` means in HTTP; adding 16 reads the gzip wrapper instead.
private const val ZLIB_WINDOW = 15
private const val GZIP_WINDOW = 15 + 16

@OptIn(ExperimentalForeignApi::class)
internal actual fun inflateBody(bytes: ByteArray, gzip: Boolean): ByteArray? = memScoped {
    if (bytes.isEmpty()) return@memScoped ByteArray(0)
    val stream = alloc<z_stream>()
    platform.posix.memset(stream.ptr, 0, sizeOf<z_stream>().convert())
    if (inflateInit2_(stream.ptr, if (gzip) GZIP_WINDOW else ZLIB_WINDOW, ZLIB_VERSION, sizeOf<z_stream>().toInt()) != Z_OK) {
        return@memScoped null
    }
    val out = ArrayList<ByteArray>()
    var total = 0
    try {
        bytes.usePinned { input ->
            stream.next_in = input.addressOf(0).reinterpret()
            stream.avail_in = bytes.size.convert()
            val chunk = ByteArray(CHUNK)
            while (true) {
                val produced = chunk.usePinned { output ->
                    stream.next_out = output.addressOf(0).reinterpret()
                    stream.avail_out = CHUNK.convert()
                    val status = inflate(stream.ptr, Z_NO_FLUSH)
                    val n = CHUNK - stream.avail_out.toInt()
                    if (n > 0) {
                        out.add(chunk.copyOf(n))
                        total += n
                    }
                    status
                }
                // Z_STREAM_END is a whole body; Z_BUF_ERROR is input that ran out first (a truncated capture); anything
                // else that is not Z_OK is damage. Each keeps the prefix already inflated.
                if (produced == Z_STREAM_END || produced == Z_BUF_ERROR) break
                if (produced != Z_OK) return@memScoped if (total > 0) join(out, total) else null
                if (stream.avail_in.toInt() == 0 && stream.avail_out.toInt() != 0) break
            }
        }
    } finally {
        inflateEnd(stream.ptr)
    }
    join(out, total)
}

private fun join(parts: List<ByteArray>, total: Int): ByteArray {
    val result = ByteArray(total)
    var at = 0
    for (part in parts) {
        part.copyInto(result, at)
        at += part.size
    }
    return result
}

internal actual fun decodeBodyText(bytes: ByteArray, charsetName: String?): String =
    when (charsetName?.lowercase()) {
        "iso-8859-1", "latin1", "latin-1", "us-ascii", "ascii" ->
            CharArray(bytes.size) { (bytes[it].toInt() and 0xff).toChar() }.concatToString()
        else -> bytes.decodeToString()
    }
