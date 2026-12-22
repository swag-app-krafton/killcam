package com.krafton.killcam.ios

import com.krafton.killcam.core.platform.DirectoryAssets
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The view tree through the iOS agent's HTTP API. */
class ViewTreeTest {
    @AfterTest
    fun stop() = KillcamIos.stop()

    /** SPEC-SWAGPAYAPP-0166/AC-1: a running agent answers the view-tree call; with no app window it has no root, never an error. */
    @Test
    fun theAgentAnswersTheViewTreeCall() = runTest {
        withContext(Dispatchers.Default) {
            val dir = Path(SystemTemporaryDirectory, "killcam-ios-viewtree-${Random.nextLong().toULong()}")
            SystemFileSystem.createDirectories(dir)
            // A port of its own: the machine's other Killcam runs hold 8090.
            assertTrue(KillcamIos.startWith(DirectoryAssets(Path(TEST_ASSETS_DIR)), dir, Dispatchers.Default, port = 19_000 + Random.nextInt(0, 900)))
            val client = HttpClient(CIO)
            try {
                val response = client.get("${KillcamIos.localUrl!!}/api/viewtree")
                assertEquals(200, response.status.value)
                val body = Json.parseToJsonElement(response.bodyAsText()).jsonObject
                // Not the not-integrated answer: the iOS platform has a reader.
                assertTrue(body["panel"] == null, body.toString())
                assertEquals("false", body["secure"]?.jsonPrimitive?.content ?: "false")
            } finally {
                client.close()
            }
        }
    }
}
