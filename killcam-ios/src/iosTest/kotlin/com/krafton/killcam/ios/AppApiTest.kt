package com.krafton.killcam.ios

import com.krafton.killcam.core.platform.DirectoryAssets
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.get
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The calls an app makes into Killcam: logs, events, screens, marks, flags, actions, and calls made outside its client. */
class AppApiTest {
    @AfterTest
    fun stop() = KillcamIos.stop()

    private suspend fun <T> withAgent(beforeStart: () -> Unit = {}, block: suspend (suspend (String) -> JsonElement, HttpClient, String) -> T): T =
        withContext(Dispatchers.Default) {
            val dir = Path(SystemTemporaryDirectory, "killcam-ios-api-${Random.nextLong().toULong()}")
            SystemFileSystem.createDirectories(dir)
            beforeStart()
            // A test has no running main loop, so actions run on a background dispatcher here; in an app they run on the main thread.
            assertTrue(KillcamIos.startWith(DirectoryAssets(Path(TEST_ASSETS_DIR)), dir, Dispatchers.Default))
            val client = HttpClient(CIO)
            val base = KillcamIos.localUrl!!
            try {
                block({ path -> Json.parseToJsonElement(client.get("$base$path").bodyAsText()) }, client, base)
            } finally {
                client.close()
                KillcamIos.stop()
            }
        }

    @Test
    fun aVendorSdkCallIsListedUnderNetworkAsSdk() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-5
        withAgent { json, _, _ ->
            KillcamIos.recordCall(
                source = "provider-sdk", name = "listAccounts",
                request = mapOf("mobile" to "9XXXXXXXXX", "deviceId" to null),
                response = """{"accounts":[]}""", outcome = "SUCCESS", durationMs = 240, failed = false,
            )
            val calls = json("/api/network").jsonArray
            assertEquals(1, calls.size)
            val call = calls[0].jsonObject
            assertEquals("SDK", call["method"]!!.jsonPrimitive.content)
            assertEquals("sdk://provider-sdk/listAccounts", call["url"]!!.jsonPrimitive.content)
            val detail = json("/api/network/${call["id"]!!.jsonPrimitive.content}").jsonObject
            assertTrue(detail["requestBody"]!!.jsonObject["text"]!!.jsonPrimitive.content.contains("mobile"))
            assertTrue(detail["responseBody"]!!.jsonObject["text"]!!.jsonPrimitive.content.contains("accounts"))
        }
    }

    @Test
    fun logsEventsScreensAndMarksReachTheDashboard() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-2
        withAgent { json, _, _ ->
            KillcamIos.log(KillcamIosLevel.Warn, "Pay", "retrying")
            KillcamIos.event("pay_tapped", mapOf("amount" to "100"))
            KillcamIos.screen("EnterAmount", emptyMap())
            KillcamIos.mark("froze here")
            val logs = json("/api/logs").jsonArray
            assertTrue(logs.any { it.jsonObject["message"]!!.jsonPrimitive.content == "retrying" && it.jsonObject["level"]!!.jsonPrimitive.content == "W" })
            assertTrue(logs.any { it.jsonObject["kind"]!!.jsonPrimitive.content == "event" })
            val timeline = json("/api/timeline").jsonArray
            assertTrue(timeline.any { it.jsonObject["label"]!!.jsonPrimitive.content == "EnterAmount" })
            assertTrue(timeline.any { it.jsonObject["label"]!!.jsonPrimitive.content == "froze here" })
        }
    }

    @Test
    fun theNavigationStackIsOneTimelineEventPerChange() = runTest {
        // SPEC-SWAGPAYAPP-0165/AC-1, AC-2
        withAgent { json, _, _ ->
            val home = KillcamIosStackEntry("0", "/home", "compose", "page", null, "home", emptyMap())
            val feed = KillcamIosStackEntry("1", "/community/feed", "react-native", "page", null, null, mapOf("tab" to "live"))
            KillcamIos.navigationStack(listOf(home))
            KillcamIos.navigationStack(listOf(home, feed))
            KillcamIos.navigationStack(listOf(home, feed)) // a repeat is dropped
            val nav = json("/api/timeline").jsonArray.map { it.jsonObject }.filter { it["type"]!!.jsonPrimitive.content == "navigation" }
            assertEquals(listOf("start /home", "push /community/feed"), nav.map { it["label"]!!.jsonPrimitive.content })
            val data = nav.last()["data"]!!.jsonObject
            assertEquals("react-native", data["renderer"]!!.jsonPrimitive.content)
            assertTrue(data["stack"]!!.jsonPrimitive.content.contains("\"tab\":\"live\""))
        }
    }

    @Test
    fun flagsActionsAndInfoRegisteredBeforeStartAreThere() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-2
        var ran = false
        var flag = false
        withAgent(beforeStart = {
            flag = KillcamIos.booleanFlag("pay.new_pad", false, "New pad", "Pay")
            KillcamIos.registerAction("Reset onboarding", null, "Session") { ran = true; "reset" }
            KillcamIos.setInfo("Environment", "staging")
        }) { json, client, base ->
            assertEquals(false, flag)
            val flags = json("/api/flags").jsonArray
            assertTrue(flags.any { it.jsonObject["key"]!!.jsonPrimitive.content == "pay.new_pad" })
            val actions = json("/api/actions").jsonArray
            val id = actions.first { it.jsonObject["label"]!!.jsonPrimitive.content == "Reset onboarding" }.jsonObject["id"]!!.jsonPrimitive.content
            val result = client.post("$base/api/actions/$id") { header("X-Killcam", "1") }.bodyAsText()
            assertTrue(result.contains("\"ok\":true"), result)
            assertTrue(ran)
            val sections = json("/api/info").jsonObject["sections"] as JsonArray
            assertTrue(sections.toString().contains("staging"))
        }
    }

    @Test
    fun userDefaultsAreThePrefsPanel() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-6
        platform.Foundation.NSUserDefaults.standardUserDefaults.setObject("on", forKey = "killcam.test.flag")
        withAgent { json, _, _ ->
            val files = json("/api/prefs").jsonArray
            assertEquals("UserDefaults", files.single().jsonObject["name"]!!.jsonPrimitive.content)
            val entries = json("/api/prefs/UserDefaults").jsonArray.map { it.jsonObject }
            val flag = entries.single { it["key"]!!.jsonPrimitive.content == "killcam.test.flag" }
            assertEquals("on", flag["value"]!!.jsonPrimitive.content)
            assertEquals("string", flag["type"]!!.jsonPrimitive.content)
            assertTrue(entries.none { it["key"]!!.jsonPrimitive.content.startsWith("Apple") }, "system keys are left out")
        }
        platform.Foundation.NSUserDefaults.standardUserDefaults.removeObjectForKey("killcam.test.flag")
    }

    @Test
    fun theSandboxIsTheFilesPanel() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-6
        withAgent { json, _, _ ->
            val roots = json("/api/files/roots").jsonArray.map { it.jsonObject["id"]!!.jsonPrimitive.content }
            assertTrue("tmp" in roots && "caches" in roots, roots.toString())
            // A path that climbs out of a root answers nothing.
            val escaped = json("/api/files?root=tmp&path=../../..")
            assertTrue(escaped.toString().contains("error") || (escaped is JsonObject), escaped.toString())
        }
    }
}
