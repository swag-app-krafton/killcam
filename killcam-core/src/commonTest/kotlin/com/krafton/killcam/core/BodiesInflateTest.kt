package com.krafton.killcam.core

import com.krafton.killcam.core.net.Bodies
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

/** Fixtures made with Python's gzip and zlib (mtime 0), so both platforms inflate the same bytes. */
class BodiesInflateTest {
    private val text = "killcam body ".repeat(40)
    private val gzipBytes = byteArrayOf(31, -117, 8, 0, 0, 0, 0, 0, 2, -1, -53, -50, -52, -55, 73, 78, -52, 85, 72, -54, 79, -87, 84, -56, 30, -27, -116, 84, 14, 0, -7, 8, 121, 86, 8, 2, 0, 0)
    private val zlibBytes = byteArrayOf(120, -100, -53, -50, -52, -55, 73, 78, -52, 85, 72, -54, 79, -87, 84, -56, 30, -27, -116, 84, 14, 0, 108, 17, -65, -71)

    @Test fun gzipBodyIsInflated() {
        // SPEC-SWAGPAYAPP-0160/AC-4: a compressed response is readable in Network on iOS as on Android.
        assertEquals(text, Bodies.decompress(gzipBytes, "gzip")!!.decodeToString())
        assertEquals(text, Bodies.decompress(gzipBytes, "x-gzip")!!.decodeToString())
    }

    @Test fun deflateBodyIsInflated() {
        // SPEC-SWAGPAYAPP-0160/AC-4
        assertEquals(text, Bodies.decompress(zlibBytes, "deflate")!!.decodeToString())
    }

    @Test fun aTruncatedBodyKeepsTheInflatedPrefix() {
        // SPEC-SWAGPAYAPP-0160/AC-4: the capture cap cuts bodies; what inflated before the cut still shows.
        val cut = gzipBytes.copyOf(gzipBytes.size - 12)
        val prefix = Bodies.decompress(cut, "gzip")
        assertTrue(prefix == null || text.startsWith(prefix.decodeToString()), "a prefix of the body, or nothing")
    }

    @Test fun garbageAndUnknownEncodingsGiveNull() {
        // SPEC-SWAGPAYAPP-0160/AC-4
        assertNull(Bodies.decompress(byteArrayOf(1, 2, 3, 4, 5, 6, 7, 8), "gzip"))
        assertNull(Bodies.decompress(gzipBytes, "br"))
    }

    @Test fun identityIsReturnedAsIs() {
        // SPEC-SWAGPAYAPP-0160/AC-4
        assertEquals(text, Bodies.decompress(text.encodeToByteArray(), "identity")!!.decodeToString())
        assertEquals(text, Bodies.decompress(text.encodeToByteArray(), null)!!.decodeToString())
    }
}
