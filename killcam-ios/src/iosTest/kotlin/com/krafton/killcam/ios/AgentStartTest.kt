package com.krafton.killcam.ios

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import com.krafton.killcam.core.platform.DirectoryAssets
import kotlinx.coroutines.Dispatchers
import kotlinx.io.files.Path
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class AgentStartTest {
    @AfterTest
    fun stop() = KillcamIos.stop()

    private suspend fun <T> withAgent(block: suspend (HttpClient, String) -> T): T = withContext(Dispatchers.Default) {
        assertTrue(KillcamIos.startWith(DirectoryAssets(Path(TEST_ASSETS_DIR))), "the agent starts")
        val client = HttpClient(CIO)
        try {
            block(client, KillcamIos.localUrl!!)
        } finally {
            client.close()
        }
    }

    @Test
    fun startingTwiceKeepsOneAgent() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-2
        withAgent { _, base ->
            val port = KillcamIos.port
            assertTrue(KillcamIos.start())
            assertEquals(port, KillcamIos.port)
            assertEquals("http://127.0.0.1:$port", base)
        }
    }

    @Test
    fun infoAndStatusAnswerAsIos() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-2
        withAgent { client, base ->
            val info = Json.parseToJsonElement(client.get("$base/api/info").bodyAsText()).jsonObject
            assertEquals("ios", info["platform"]!!.jsonPrimitive.content)
            assertTrue(info["packageName"]!!.jsonPrimitive.content.isNotEmpty())
            assertTrue(info["deviceName"]!!.jsonPrimitive.content.contains("iOS"))
            val status = Json.parseToJsonElement(client.get("$base/api/status").bodyAsText()).jsonObject
            assertEquals("ios", status["platform"]!!.jsonPrimitive.content)
        }
    }

    @Test
    fun theAppNamesItsBuild() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-2: the Xcode configuration reaches the dashboard through start(buildType:).
        withContext(Dispatchers.Default) {
            assertTrue(KillcamIos.startWith(DirectoryAssets(Path(TEST_ASSETS_DIR)), buildType = "ReleaseQA-Uat"))
            val client = HttpClient(CIO)
            try {
                val info = Json.parseToJsonElement(client.get("${KillcamIos.localUrl}/api/info").bodyAsText()).jsonObject
                assertEquals("ReleaseQA-Uat", info["buildType"]!!.jsonPrimitive.content)
            } finally {
                client.close()
            }
        }
    }

    @Test
    fun theDashboardIsServedFromTheAssets() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-2
        withAgent { client, base ->
            val page = client.get("$base/")
            assertEquals(200, page.status.value)
            assertTrue(page.bodyAsText().contains("<div id=\"root\""), "GET / answers the dashboard's index page")
        }
    }
}
