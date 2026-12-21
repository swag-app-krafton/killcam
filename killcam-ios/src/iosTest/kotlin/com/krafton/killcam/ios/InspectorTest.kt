package com.krafton.killcam.ios

import com.krafton.killcam.core.platform.DirectoryAssets
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.put
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.contentType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class InspectorTest {
    @AfterTest
    fun stop() = KillcamIos.stop()

    private class Env(val client: HttpClient, val base: String) {
        suspend fun post(path: String, json: String) = client.post("$base$path") {
            header("X-Killcam", "1"); contentType(ContentType.Application.Json); setBody(json)
        }.bodyAsText()

        suspend fun put(path: String, json: String) = client.put("$base$path") {
            header("X-Killcam", "1"); contentType(ContentType.Application.Json); setBody(json)
        }.bodyAsText()

        suspend fun json(path: String) = Json.parseToJsonElement(client.get("$base$path").bodyAsText())
        suspend fun call(id: String): JsonObject = json("/api/network/$id").jsonObject
    }

    private suspend fun <T> withAgent(block: suspend (Env, KillcamInspector) -> T): T = withContext(Dispatchers.Default) {
        val dir = Path(SystemTemporaryDirectory, "killcam-ios-inspector-${Random.nextLong().toULong()}")
        SystemFileSystem.createDirectories(dir)
        assertTrue(KillcamIos.startWith(DirectoryAssets(Path(TEST_ASSETS_DIR)), dir))
        val client = HttpClient(CIO)
        try {
            block(Env(client, KillcamIos.localUrl!!), assertNotNull(KillcamIos.inspector))
        } finally {
            client.close()
            KillcamIos.stop()
        }
    }

    private fun request(method: String = "GET", url: String = "https://api.example.test/v1/pay", body: String? = null, headers: Map<String, String> = emptyMap()) =
        InspectorRequest(method, url, headers, body?.encodeToByteArray()?.toNSData())

    private fun JsonObject.str(key: String) = this[key]?.takeIf { it.toString() != "null" }?.jsonPrimitive?.content

    @Test
    fun aCallThatIsSentIsRecordedWithItsCredentialsRedacted() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-4
        withAgent { env, inspector ->
            val decision = inspector.decide(request(headers = mapOf("Authorization" to "Bearer secret", "X-Trace" to "1")))
            assertEquals("proceed", decision.kind)
            val id = assertNotNull(decision.callId)
            inspector.record(
                InspectorExchange(
                    callId = id, status = 200, message = "OK", protocol = "h2",
                    headers = mapOf("Content-Type" to "application/json", "Set-Cookie" to "session=abc"),
                    body = """{"ok":true}""".encodeToByteArray().toNSData(), durationMs = 12, failure = null,
                ),
            )
            val call = env.call(id)
            assertEquals("200", call.str("status"))
            assertTrue(call["responseBody"]!!.jsonObject.str("text")!!.contains("\"ok\":true"))
            val sent = call["requestHeaders"]!!.jsonArray.associate { it.jsonObject.str("name")!! to it.jsonObject.str("value")!! }
            assertEquals("██ redacted", sent["Authorization"])
            assertEquals("1", sent["X-Trace"])
            val received = call["responseHeaders"]!!.jsonArray.associate { it.jsonObject.str("name")!! to it.jsonObject.str("value")!! }
            assertEquals("██ redacted", received["Set-Cookie"])
        }
    }

    @Test
    fun aMockRuleAnswersWithoutSending() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-7
        withAgent { env, inspector ->
            env.post("/api/mocks", """{"name":"Pay refused","urlPattern":"/v1/pay","action":"respond","status":402,"body":"{\"error\":\"no funds\"}"}""")
            val decision = inspector.decide(request())
            assertEquals("respond", decision.kind)
            assertEquals(402, decision.status)
            assertEquals("Pay refused", decision.headers["X-Killcam-Mock"])
            assertEquals("""{"error":"no funds"}""", decision.body!!.toByteArray().decodeToString())
            val call = env.call(assertNotNull(decision.callId))
            assertEquals("402", call.str("status"))
            assertNotNull(call.str("mockRuleId"))
        }
    }

    @Test
    fun aFailRuleAndOfflineConditionsFailTheCall() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-7
        withAgent { env, inspector ->
            env.post("/api/mocks", """{"name":"slow","urlPattern":"/v1/slow","action":"fail","failure":"timeout"}""")
            val timeout = inspector.decide(request(url = "https://api.example.test/v1/slow"))
            assertEquals("fail", timeout.kind)
            assertEquals("timeout", timeout.failure)
            assertEquals("failed", env.call(timeout.callId!!).str("state"))

            env.put("/api/network-conditions", """{"offline":true}""")
            val offline = inspector.decide(request(url = "https://api.example.test/v1/other"))
            assertEquals("fail", offline.kind)
            assertEquals("dns_failure", offline.failure)
        }
    }

    @Test
    fun aBreakpointHoldsTheCallUntilATesterResumesIt() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-7
        withAgent { env, inspector ->
            env.post("/api/mocks", """{"name":"hold","urlPattern":"/v1/pay","action":"breakpoint","breakOn":"request"}""")
            val held = async { inspector.decide(request(method = "POST", body = "{}", headers = mapOf("Content-Type" to "application/json"))) }
            var paused: JsonArray = JsonArray(emptyList())
            repeat(100) {
                if (paused.isEmpty()) {
                    delay(50)
                    paused = env.json("/api/breakpoints").jsonArray
                }
            }
            assertEquals(1, paused.size)
            assertEquals("POST", paused[0].jsonObject.str("method"))
            env.post("/api/breakpoints/${paused[0].jsonObject.str("id")}", """{"action":"continue","method":"PUT","body":"{\"edited\":true}"}""")
            val decision = held.await()
            assertEquals("proceed", decision.kind)
            assertEquals("PUT", decision.editedMethod)
            assertEquals("""{"edited":true}""", decision.editedBody!!.toByteArray().decodeToString())
        }
    }
}
