package com.krafton.killcam.core

import com.krafton.killcam.core.util.StoreZipWriter
import kotlinx.io.Buffer
import kotlinx.io.readByteArray
import java.io.ByteArrayInputStream
import java.util.zip.ZipInputStream
import kotlin.test.Test
import kotlin.test.assertEquals

class StoreZipWriterJvmTest {
    @Test fun javaReadsBackEveryEntryWithItsContent() {
        // SPEC-SWAGPAYAPP-0160/AC-9: a bundle written on iOS opens with the platform's own unzip.
        val big = ByteArray(200_000) { (it * 31).toByte() }
        val out = Buffer()
        StoreZipWriter(out).use {
            it.entry("session.json", """{"id":"é"}""".encodeToByteArray())
            it.entry("screenshots/a.jpg", big)
            it.entry("empty", ByteArray(0))
        }
        val read = linkedMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(out.readByteArray())).use { zip ->
            while (true) {
                val entry = zip.nextEntry ?: break
                read[entry.name] = zip.readBytes()
            }
        }
        assertEquals(listOf("session.json", "screenshots/a.jpg", "empty"), read.keys.toList())
        assertEquals("""{"id":"é"}""", read.getValue("session.json").decodeToString())
        assertEquals(big.toList(), read.getValue("screenshots/a.jpg").toList())
        assertEquals(0, read.getValue("empty").size)
    }
}
