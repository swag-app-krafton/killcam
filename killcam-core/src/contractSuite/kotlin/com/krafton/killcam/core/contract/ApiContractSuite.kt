package com.krafton.killcam.core.contract

import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.header
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.contentType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * The Killcam HTTP API as the dashboard sees it (docs/API.md). It runs against the real server on a loopback
 * port, on every platform the core builds for, so the Android and iOS agents answer the same way
 * (SPEC-SWAGPAYAPP-0160/AC-3 and /AC-11).
 */
abstract class ApiContractSuite {
    /** Starts one agent for one test. Each call gets its own data directory, so a stored setting never leaks across tests. */
    protected abstract fun startHost(platform: String): ContractHost

    /** The platforms this agent can report; the core answers for both, the iOS agent only for itself. */
    protected open val platforms: List<String> = listOf("ios", "android")

    /** Panels whose source this agent lacks: route to panel id. Each must answer not integrated. */
    protected open val panelsWithoutSource: Map<String, String> = mapOf(
        "/api/prefs" to "prefs",
        "/api/db" to "db",
        "/api/files/roots" to "files",
        "/api/mmkv" to "mmkv",
        "/api/remote-config" to "remote-config",
    )

    private suspend fun <T> withServer(platform: String = platforms.first(), block: suspend (Api) -> T): T =
        // A real socket: leave runTest's virtual time behind.
        withContext(Dispatchers.Default) {
            val target = startHost(platform)
            val client = HttpClient(CIO)
            try {
                block(Api(target, client))
            } finally {
                client.close()
                target.stop()
            }
        }

    private class Api(val target: ContractHost, val client: HttpClient) {
        suspend fun call(
            method: String,
            path: String,
            body: String? = null,
            killcam: Boolean = method != "GET",
            host: String? = null,
        ): HttpResponse = client.request(target.base + path) {
            this.method = HttpMethod.parse(method)
            if (killcam) header("X-Killcam", "1")
            if (host != null) header("Host", host)
            if (body != null) {
                contentType(ContentType.Application.Json)
                setBody(body)
            }
        }

        suspend fun get(path: String) = call("GET", path)
        suspend fun json(path: String): JsonElement = Json.parseToJsonElement(get(path).bodyAsText())
        suspend fun obj(path: String): JsonObject = json(path).jsonObject
    }

    private fun JsonObject.str(key: String): String? = (this[key] as? JsonPrimitive)?.takeIf { it.isString }?.content

    // ------------------------------------------------------------ session --

    @Test
    fun infoNamesTheApp() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-3
        withServer { api ->
            val response = api.get("/api/info")
            assertEquals(200, response.status.value)
            val info = Json.parseToJsonElement(response.bodyAsText()).jsonObject
            assertTrue(info.str("appName")!!.isNotEmpty())
            assertTrue(info.str("packageName")!!.isNotEmpty())
            assertTrue(info.str("versionName")!!.isNotEmpty())
            assertTrue(info["sections"] is JsonArray)
            assertTrue(info.str("sessionId")!!.isNotEmpty())
        }
    }

    @Test
    fun infoAndStatusReportThePlatform() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-2, AC-15
        for (platform in platforms) {
            withServer(platform) { api ->
                assertEquals(platform, api.obj("/api/info").str("platform"))
                assertEquals(platform, api.obj("/api/status").str("platform"))
            }
        }
    }

    @Test
    fun statusSaysSharingIsOffAndCaptureIsOn() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-3
        withServer { api ->
            val status = api.obj("/api/status")
            assertEquals("false", status["wifiEnabled"].toString())
            assertEquals("false", status["capturePaused"].toString())
            assertEquals(api.target.port.toString(), status["port"].toString())
        }
    }

    @Test
    fun capturePauseRoundTrips() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-3
        withServer { api ->
            val paused = Json.parseToJsonElement(api.call("POST", "/api/capture", """{"paused":true}""").bodyAsText()).jsonObject
            assertEquals("true", paused["capturePaused"].toString())
            assertEquals("true", api.obj("/api/status")["capturePaused"].toString())
        }
    }

    // ------------------------------------------------------- access rules --

    @Test
    fun aWriteWithoutTheKillcamHeaderIsRefused() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-11
        withServer { api ->
            val response = api.call("POST", "/api/capture", """{"paused":true}""", killcam = false)
            assertEquals(403, response.status.value)
            assertTrue(response.bodyAsText().contains("missing_x_killcam_header"))
            assertEquals("false", api.obj("/api/status")["capturePaused"].toString())
        }
    }

    @Test
    fun aHostThatIsNotALoopbackOrIpLiteralIsRefused() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-11
        withServer { api ->
            val response = api.call("GET", "/api/info", host = "evil.example")
            assertEquals(403, response.status.value)
            assertTrue(response.bodyAsText().contains("host_not_allowed"))
        }
    }

    // ------------------------------------------------------------ streams --

    @Test
    fun emptyStreamsAreEmptyArrays() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-3
        withServer { api ->
            for (path in listOf("/api/network", "/api/logs", "/api/crashes", "/api/endpoints", "/api/mocks", "/api/breakpoints")) {
                val response = api.get(path)
                assertEquals(200, response.status.value, path)
                assertTrue(Json.parseToJsonElement(response.bodyAsText()) is JsonArray, path)
            }
        }
    }

    @Test
    fun markingAMomentLandsOnTheTimeline() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-3
        withServer { api ->
            val mark = api.call("POST", "/api/timeline/mark", """{"label":"checkout froze"}""")
            assertEquals(200, mark.status.value)
            val timeline = api.json("/api/timeline") as JsonArray
            assertTrue(timeline.any { it.jsonObject.str("label") == "checkout froze" })
        }
    }

    @Test
    fun anUnknownCallIs404WithAJsonError() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-3
        withServer { api ->
            val response = api.get("/api/network/does-not-exist")
            assertEquals(404, response.status.value)
            assertTrue(response.bodyAsText().contains("error"))
        }
    }

    @Test
    fun theLiveSessionIsSavedAndListed() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-3
        withServer { api ->
            val saved = api.call("POST", "/api/sessions", """{"label":"contract"}""")
            assertEquals(200, saved.status.value)
            val sessions = api.json("/api/sessions") as JsonArray
            assertTrue(sessions.size >= 2) // live first, then the saved snapshot
            assertEquals(200, api.get("/api/sessions/live").status.value)
            val zip = api.get("/api/sessions/live/export")
            assertEquals(200, zip.status.value)
            assertEquals("application/zip", zip.headers["Content-Type"])
        }
    }

    @Test
    fun harIsAHarDocument() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-3
        withServer { api ->
            val har = api.obj("/api/network.har")
            assertEquals("1.2", har["log"]!!.jsonObject.str("version"))
        }
    }

    // -------------------------------------------------------------- flags --

    @Test
    fun flagsStartEmpty() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-3
        withServer { api ->
            assertEquals(0, (api.json("/api/flags") as JsonArray).size)
        }
    }

    // -------------------------------------------------- not-integrated panels --

    @Test
    fun aPanelWithoutAProviderSaysItIsNotIntegrated() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-6
        withServer { api ->
            for ((path, panel) in panelsWithoutSource) {
                val response = api.get(path)
                assertEquals(200, response.status.value, path)
                val body = Json.parseToJsonElement(response.bodyAsText()).jsonObject
                assertEquals("not_integrated", body.str("status"), path)
                assertEquals(panel, body.str("panel"), path)
                assertTrue(!body.str("todo").isNullOrBlank(), "$path names what is missing")
            }
        }
    }

    // ----------------------------------------------------- trigger setting --

    @Test
    fun theTriggerChoiceIsStoredAndRead() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-10
        withServer { api ->
            assertEquals("shake", api.obj("/api/settings/trigger").str("trigger"))
            val put = api.call("PUT", "/api/settings/trigger", """{"trigger":"bubble"}""")
            assertEquals(200, put.status.value)
            assertEquals("bubble", api.obj("/api/settings/trigger").str("trigger"))
            assertEquals(400, api.call("PUT", "/api/settings/trigger", """{"trigger":"volume"}""").status.value)
        }
    }

    // ------------------------------------------------------ framing policy --

    @Test
    fun everyResponseAllowsFramingByLoopbackOnly() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-14
        withServer { api ->
            val expected = "frame-ancestors 'self' http://127.0.0.1:* http://localhost:*"
            for (path in listOf("/api/info", "/api/network/missing", "/")) {
                assertEquals(expected, api.get(path).headers["Content-Security-Policy"], path)
            }
        }
    }
}
