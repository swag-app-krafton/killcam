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
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CrashTest {
    @AfterTest
    fun stop() = KillcamIos.stop()

    private suspend fun getJson(path: String) = withContext(Dispatchers.Default) {
        val client = HttpClient(CIO)
        try {
            Json.parseToJsonElement(client.get("${KillcamIos.localUrl}$path").bodyAsText())
        } finally {
            client.close()
        }
    }

    @Test
    fun aFatalCrashIsListedAfterTheNextStartWithItsSession() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-8
        val dir = Path(SystemTemporaryDirectory, "killcam-ios-crash-${Random.nextLong().toULong()}")
        SystemFileSystem.createDirectories(dir)
        withContext(Dispatchers.Default) {
            assertTrue(KillcamIos.startWith(DirectoryAssets(Path(TEST_ASSETS_DIR)), dir))
            KillcamIos.screen("Checkout", emptyMap())
            KillcamIos.fatal("NSInvalidArgumentException", "boom", "0   App   0x0001 main\n1   UIKit   0x0002 run")
            KillcamIos.stop()
            // The next launch of the app.
            assertTrue(KillcamIos.startWith(DirectoryAssets(Path(TEST_ASSETS_DIR)), dir))
        }
        val crashes = getJson("/api/crashes").jsonArray
        val crash = crashes.single().jsonObject
        assertEquals("NSInvalidArgumentException", crash["exception"]!!.jsonPrimitive.content)
        assertTrue(crash["fatal"]!!.jsonPrimitive.content.toBoolean())
        // The link into the replay: the session the crash ended is listed with the reason crash.
        val sessionId = crash["sessionId"]!!.jsonPrimitive.content
        val sessions = getJson("/api/sessions").jsonArray.map { it.jsonObject }
        val owner = sessions.single { it["id"]!!.jsonPrimitive.content == sessionId }
        assertEquals("crash", owner["reason"]!!.jsonPrimitive.content)
    }

    @Test
    fun crashesSessionsAndInfoCarryTheLinkKeys() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-15: screen name, error identity and app version, as on Android.
        val dir = Path(SystemTemporaryDirectory, "killcam-ios-links-${Random.nextLong().toULong()}")
        SystemFileSystem.createDirectories(dir)
        withContext(Dispatchers.Default) {
            assertTrue(KillcamIos.startWith(DirectoryAssets(Path(TEST_ASSETS_DIR)), dir))
            KillcamIos.screen("Checkout", emptyMap())
            KillcamIos.fatal("NSInvalidArgumentException", "boom", "0   App   0x0001 main")
            KillcamIos.stop()
            assertTrue(KillcamIos.startWith(DirectoryAssets(Path(TEST_ASSETS_DIR)), dir))
        }
        val crash = getJson("/api/crashes").jsonArray.single().jsonObject
        assertEquals("Checkout", crash["screen"]!!.jsonPrimitive.content)
        assertEquals("NSInvalidArgumentException", crash["exception"]!!.jsonPrimitive.content)
        val info = getJson("/api/info").jsonObject
        val version = info["versionName"]!!.jsonPrimitive.content
        assertTrue(version.isNotEmpty())
        val sessions = getJson("/api/sessions").jsonArray.map { it.jsonObject }
        val owner = sessions.single { it["id"]!!.jsonPrimitive.content == crash["sessionId"]!!.jsonPrimitive.content }
        assertEquals(version, owner["appVersion"]!!.jsonPrimitive.content)
    }
}
