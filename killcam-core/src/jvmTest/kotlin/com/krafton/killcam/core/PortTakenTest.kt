package com.krafton.killcam.core

import com.krafton.killcam.core.demo.demoCore
import org.junit.Test
import java.net.InetAddress
import java.net.ServerSocket
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * A taken port is expected on a shared machine (another app's Killcam, or a simulator on the host's network). The agent
 * must move to the next free port and must not let the failed bind escape as an uncaught exception: on Kotlin/Native
 * that terminates the app.
 */
class PortTakenTest {
    @Test
    fun aTakenPortMovesTheAgentToTheNextOneWithoutAnUncaughtException() {
        val base = 20_000 + kotlin.random.Random.nextInt(0, 900)
        val uncaught = CopyOnWriteArrayList<Throwable>()
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { _, e -> uncaught += e }
        val taken = ServerSocket(base, 1, InetAddress.getByName("127.0.0.1"))
        val dir = Files.createTempDirectory("killcam-port").toFile()
        val core = demoCore(dir, base)
        try {
            val port = core.start()
            assertNotEquals(base, port, "moved off the taken port")
            val status = HttpClient.newHttpClient().send(
                HttpRequest.newBuilder(URI("http://127.0.0.1:$port/api/status")).build(),
                HttpResponse.BodyHandlers.ofString(),
            )
            assertEquals(200, status.statusCode())
            Thread.sleep(1_000) // the failed bind is reported on the engine's own thread, a moment later
            assertTrue(uncaught.isEmpty(), "uncaught exceptions: $uncaught")
        } finally {
            core.stop()
            taken.close()
            dir.deleteRecursively()
            Thread.setDefaultUncaughtExceptionHandler(previous)
        }
    }
}
