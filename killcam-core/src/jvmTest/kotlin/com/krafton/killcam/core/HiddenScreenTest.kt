package com.krafton.killcam.core

import com.krafton.killcam.core.demo.demoCore
import com.krafton.killcam.core.store.REDACTED_VALUE
import org.junit.After
import org.junit.Before
import org.junit.Test
import java.io.File
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** What the dashboard is served about a screen hidden from capture, and about a key the app named as secret (B-003, F-025). */
class HiddenScreenTest {
    private lateinit var dir: File
    private lateinit var core: KillcamCore
    private var port = 0
    private val http = HttpClient.newHttpClient()

    @Before
    fun setUp() {
        dir = Files.createTempDirectory("killcam-hidden").toFile()
        File(dir, "app-files/mmkv").mkdirs()
        File(dir, "app-files/mmkv/demo.store").writeBytes(byteArrayOf(1, 8) + "USER_PIN".toByteArray() + byteArrayOf(6) + DIGITS.toByteArray())
        File(dir, "app-files/theme.txt").writeText("dark")
        core = demoCore(dir, 19_000 + kotlin.random.Random.nextInt(0, 900))
        core.secrets.name(listOf("USER_PIN"))
        port = core.start()
    }

    @After
    fun tearDown() {
        core.stop()
        dir.deleteRecursively()
    }

    private fun send(method: String, path: String, body: String? = null): HttpResponse<ByteArray> =
        http.send(
            HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path"))
                .method(method, body?.let { HttpRequest.BodyPublishers.ofString(it) } ?: HttpRequest.BodyPublishers.noBody())
                .header("X-Killcam", "1").build(),
            HttpResponse.BodyHandlers.ofByteArray(),
        )

    private fun text(path: String) = send("GET", path).body().decodeToString()

    @Test
    fun aTouchOnAHiddenScreenSaysNothingOfWhereOrWhat() {
        core.recordGesture("tap", 0.31, 0.72, target = "\"5\"", durationMs = 81, hidden = true)
        core.recordGesture("swipe", 0.31, 0.72, x2 = 0.33, y2 = 0.74, durationMs = 95, hidden = true)

        for (source in listOf("/api/timeline", "/api/sessions/live")) {
            val body = text(source)
            for (given in listOf("0.31", "0.72", "0.33", "0.74", "\\\"5\\\"", "durationMs")) assertFalse(given in body, "$given is in $source")
        }
        val zip = send("GET", "/api/sessions/live/export").body().decodeToString()
        assertFalse("0.31" in zip || "0.72" in zip, "a position is in the bug bundle")
        assertEquals(listOf("tap", "swipe"), core.store.timeline().filter { it.data["hidden"].toString() == "true" }.map { it.label }, "that it was touched stays")
    }

    @Test
    fun aTouchOnAnOrdinaryScreenIsRecordedAsBefore() {
        val event = core.recordGesture("tap", 0.31, 0.72, target = "\"Pay\"", durationMs = 81, hidden = false)!!
        assertEquals("tap · \"Pay\"", event.label)
        assertEquals("""{"x":0.31,"y":0.72,"gesture":"tap","target":"\"Pay\"","durationMs":81}""", event.data.toString())
    }

    @Test
    fun mmkvAndPreferencesHideTheValueAndRefuseToWriteIt() {
        val entry = """{"key":"USER_PIN","type":"string","value":"$DIGITS"}"""
        core.platform.mmkv!!.put("mmkv.default", KillcamJson.decodeFromString(entry))
        core.platform.prefs!!.put("swag-pay-user", KillcamJson.decodeFromString(entry))
        core.platform.prefs!!.put("swag-pay-user", KillcamJson.decodeFromString("""{"key":"blob","type":"string","value":"{\"USER_PIN\":\"$DIGITS\"}"}"""))

        for (path in listOf("/api/mmkv/mmkv.default", "/api/prefs/swag-pay-user")) {
            val body = text(path)
            assertFalse(DIGITS in body, "$path shows the value")
            assertTrue("USER_PIN" in body && REDACTED_VALUE in body, body)
            assertEquals(403, send("PUT", path, entry).statusCode(), "a write to $path")
        }
    }

    @Test
    fun aFileHoldingASecretKeyIsNotServed() {
        val refused = send("GET", "/api/files/content?root=files&path=mmkv/demo.store&download=1")
        assertEquals(403, refused.statusCode())
        assertFalse(DIGITS in refused.body().decodeToString())
        assertEquals("dark", text("/api/files/content?root=files&path=theme.txt"), "any other file is")
    }

    private companion object {
        /** A made-up value. */
        const val DIGITS = "907351"
    }
}
