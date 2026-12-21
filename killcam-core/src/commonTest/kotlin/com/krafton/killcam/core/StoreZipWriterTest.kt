package com.krafton.killcam.core

import com.krafton.killcam.core.util.Crc32
import com.krafton.killcam.core.util.StoreZipWriter
import kotlinx.io.Buffer
import kotlinx.io.readByteArray
import kotlin.test.Test
import kotlin.test.assertEquals

class StoreZipWriterTest {
    @Test fun crc32OfTheStandardCheckString() {
        // SPEC-SWAGPAYAPP-0160/AC-9: the bundle's zip must carry correct checksums for every tool that opens it.
        assertEquals(0xCBF43926L, Crc32.of("123456789".encodeToByteArray()))
        assertEquals(0L, Crc32.of(ByteArray(0)))
    }

    @Test fun anArchiveHasLocalHeaderCentralDirectoryAndEndRecord() {
        // SPEC-SWAGPAYAPP-0160/AC-9
        val out = Buffer()
        StoreZipWriter(out).use {
            it.entry("a.txt", "hello".encodeToByteArray())
            it.entry("dir/b.txt", ByteArray(0))
        }
        val bytes = out.readByteArray()
        // Local file header signature first, end-of-central-directory signature in the last 22 bytes.
        assertEquals(listOf(0x50, 0x4b, 0x03, 0x04), bytes.take(4).map { it.toInt() and 0xff })
        assertEquals(listOf(0x50, 0x4b, 0x05, 0x06), bytes.takeLast(22).take(4).map { it.toInt() and 0xff })
        // Two entries recorded in the end record.
        assertEquals(2, (bytes[bytes.size - 12].toInt() and 0xff) or ((bytes[bytes.size - 11].toInt() and 0xff) shl 8))
    }
}
