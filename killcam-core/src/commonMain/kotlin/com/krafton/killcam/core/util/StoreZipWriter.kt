package com.krafton.killcam.core.util

import kotlinx.io.Sink
import kotlinx.io.writeIntLe
import kotlinx.io.writeShortLe

/** CRC-32 (the zip and gzip checksum), table driven. */
internal object Crc32 {
    private val table = LongArray(256) { n ->
        var c = n.toLong()
        repeat(8) { c = if (c and 1L != 0L) 0xEDB88320L xor (c ushr 1) else c ushr 1 }
        c
    }

    fun of(bytes: ByteArray): Long {
        var c = 0xFFFFFFFFL
        for (b in bytes) c = table[((c xor b.toLong()) and 0xff).toInt()] xor (c ushr 8)
        return c xor 0xFFFFFFFFL
    }
}

/**
 * Writes a zip archive whose entries are stored, not compressed: a bug bundle holds JPEGs and JSON that the receiver
 * opens at once, and storing keeps the writer to a few dozen lines that run the same on the JVM and on iOS. Each entry
 * is written whole, so its size and checksum are known before its bytes go out. Names are UTF-8. [close] writes the
 * central directory; the archive is not valid before it.
 */
internal class StoreZipWriter(private val out: Sink) : AutoCloseable {
    private class Written(val name: ByteArray, val crc: Long, val size: Int, val offset: Long)

    private val written = ArrayList<Written>()
    private var offset = 0L
    private var closed = false

    fun entry(name: String, bytes: ByteArray) {
        check(!closed) { "the archive is closed" }
        val nameBytes = name.encodeToByteArray()
        val crc = Crc32.of(bytes)
        written += Written(nameBytes, crc, bytes.size, offset)
        out.writeIntLe(0x04034b50)
        out.writeShortLe(20) // version needed
        out.writeShortLe(UTF8_FLAG)
        out.writeShortLe(0) // stored
        out.writeShortLe(DOS_TIME)
        out.writeShortLe(DOS_DATE)
        out.writeIntLe(crc.toInt())
        out.writeIntLe(bytes.size)
        out.writeIntLe(bytes.size)
        out.writeShortLe(nameBytes.size.toShort())
        out.writeShortLe(0) // extra length
        out.write(nameBytes)
        out.write(bytes)
        offset += LOCAL_HEADER + nameBytes.size + bytes.size
    }

    override fun close() {
        if (closed) return
        closed = true
        val directoryStart = offset
        var directorySize = 0L
        for (e in written) {
            out.writeIntLe(0x02014b50)
            out.writeShortLe(20) // made by
            out.writeShortLe(20) // version needed
            out.writeShortLe(UTF8_FLAG)
            out.writeShortLe(0)
            out.writeShortLe(DOS_TIME)
            out.writeShortLe(DOS_DATE)
            out.writeIntLe(e.crc.toInt())
            out.writeIntLe(e.size)
            out.writeIntLe(e.size)
            out.writeShortLe(e.name.size.toShort())
            out.writeShortLe(0) // extra
            out.writeShortLe(0) // comment
            out.writeShortLe(0) // disk
            out.writeShortLe(0) // internal attributes
            out.writeIntLe(0) // external attributes
            out.writeIntLe(e.offset.toInt())
            out.write(e.name)
            directorySize += CENTRAL_HEADER + e.name.size
        }
        out.writeIntLe(0x06054b50)
        out.writeShortLe(0)
        out.writeShortLe(0)
        out.writeShortLe(written.size.toShort())
        out.writeShortLe(written.size.toShort())
        out.writeIntLe(directorySize.toInt())
        out.writeIntLe(directoryStart.toInt())
        out.writeShortLe(0)
        out.flush()
    }

    private companion object {
        const val UTF8_FLAG: Short = 0x0800
        // 1980-01-01 00:00: entries carry no clock, so a bundle is byte-for-byte the same for the same content.
        const val DOS_TIME: Short = 0
        const val DOS_DATE: Short = 0x0021
        const val LOCAL_HEADER = 30
        const val CENTRAL_HEADER = 46
    }
}
