package com.krafton.killcam.ios

import com.krafton.killcam.core.platform.DirectoryAssets
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.get
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.convert
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.reinterpret
import kotlinx.cinterop.sizeOf
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import platform.posix.AF_INET
import platform.posix.SOCK_STREAM
import platform.posix.bind
import platform.posix.close
import platform.posix.listen
import platform.posix.sockaddr_in
import platform.posix.socket
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/**
 * A taken port must move the agent to the next one and never end the app: the failed bind used to surface as an
 * uncaught exception of the server engine's coroutine, which terminates a Kotlin/Native process. If that comes back,
 * this test's process aborts.
 */
@OptIn(ExperimentalForeignApi::class)
class PortTakenTest {
    @AfterTest
    fun stop() = KillcamIos.stop()

    @Test
    fun aTakenPortMovesTheAgentOnAndTheProcessSurvives() = runTest {
        withContext(Dispatchers.Default) {
            val taken = 19_000 + Random.nextInt(0, 900)
            val holder = hold(taken)
            try {
                val dir = Path(SystemTemporaryDirectory, "killcam-ios-port-${Random.nextLong().toULong()}")
                SystemFileSystem.createDirectories(dir)
                assertTrue(KillcamIos.startWith(DirectoryAssets(Path(TEST_ASSETS_DIR)), dir, Dispatchers.Default, port = taken))
                // The engine reports its failed bind a moment after start() returns.
                delay(1_500)
                val url = KillcamIos.localUrl!!
                assertNotEquals("http://127.0.0.1:$taken", url)
                val client = HttpClient(CIO)
                try {
                    assertEquals(200, client.get("$url/api/status").status.value)
                } finally {
                    client.close()
                }
            } finally {
                close(holder)
            }
        }
    }

    /** A loopback socket listening on [port], to be closed by the caller. */
    private fun hold(port: Int): Int = memScoped {
        val fd = socket(AF_INET, SOCK_STREAM, 0)
        val address = alloc<sockaddr_in>()
        address.sin_family = AF_INET.convert()
        // Network byte order on a little-endian CPU (every Apple device and simulator host): 127.0.0.1 is 0x0100007F.
        address.sin_port = (((port and 0xFF) shl 8) or (port shr 8)).convert()
        address.sin_addr.s_addr = 0x0100007Fu
        check(bind(fd, address.ptr.reinterpret(), sizeOf<sockaddr_in>().convert()) == 0) { "could not hold $port" }
        check(listen(fd, 1) == 0)
        fd
    }
}
