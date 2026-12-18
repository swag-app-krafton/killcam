package com.krafton.killcam.core.contract

import com.krafton.killcam.core.CoreConfig
import com.krafton.killcam.core.KillcamCore
import kotlinx.io.files.Path
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class PortFallbackTest {
    /** Another debuggable app (or a second Killcam) may own the port: Killcam takes the next free one, never crashes. */
    @Test
    fun aTakenPortFallsThroughToTheNextOne() {
        run {
            val first = ContractTarget()
            try {
                val dir = Path(first.dir, "second")
                val second = KillcamCore(ContractPlatform(), CoreConfig(dataDir = dir, port = first.port))
                val port = second.start()
                try {
                    assertNotEquals(first.port, port)
                    assertEquals(true, port > first.port)
                } finally {
                    second.stop()
                }
            } finally {
                first.stop()
            }
        }
    }
}
