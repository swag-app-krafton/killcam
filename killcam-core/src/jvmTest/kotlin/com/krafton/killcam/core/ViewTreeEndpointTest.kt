package com.krafton.killcam.core

import com.krafton.killcam.core.demo.FakePlatform
import com.krafton.killcam.core.demo.demoCore
import com.krafton.killcam.core.model.RawViewNode
import com.krafton.killcam.core.model.RawViewSnapshot
import com.krafton.killcam.core.model.ViewBounds
import com.krafton.killcam.core.model.ViewTree
import com.krafton.killcam.core.platform.ViewTreeProvider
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
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class ViewTreeEndpointTest {
    private lateinit var dir: File
    private lateinit var core: KillcamCore
    private var port = 0
    private val http = HttpClient.newHttpClient()

    @Before
    fun setUp() {
        dir = Files.createTempDirectory("killcam-viewtree").toFile()
        core = demoCore(dir, 19_000 + kotlin.random.Random.nextInt(0, 900))
        port = core.start()
    }

    @After
    fun tearDown() {
        core.stop()
        dir.deleteRecursively()
    }

    private fun call(method: String, path: String): HttpResponse<String> {
        val builder = HttpRequest.newBuilder(URI("http://127.0.0.1:$port$path"))
            .method(method, HttpRequest.BodyPublishers.noBody())
            .header("X-Killcam", "1")
        return http.send(builder.build(), HttpResponse.BodyHandlers.ofString())
    }

    private fun provide(snapshot: RawViewSnapshot) {
        (core.platform as FakePlatform).viewTreeProvider = object : ViewTreeProvider {
            override suspend fun read() = snapshot
        }
    }

    /** SPEC-SWAGPAYAPP-0166/AC-1 */
    @Test
    fun servesTheTreeTheProviderReports() {
        provide(
            RawViewSnapshot(
                1080, 2400,
                root = RawViewNode(
                    "com.facebook.react.views.view.ReactViewGroup", text = "Pay", id = "pay-button", clickable = true,
                    bounds = ViewBounds(10, 20, 300, 120),
                ),
            ),
        )
        val response = call("GET", "/api/viewtree")
        assertEquals(200, response.statusCode())
        val tree = KillcamJson.decodeFromString(ViewTree.serializer(), response.body())
        val root = assertNotNull(tree.root)
        assertEquals("react-native", root.runtime)
        assertEquals("Pay", root.text)
        assertEquals("pay-button", root.id)
        assertTrue(root.clickable)
        assertEquals(ViewBounds(10, 20, 300, 120), root.bounds)
    }

    /** SPEC-SWAGPAYAPP-0166/AC-1 */
    @Test
    fun withoutAProviderItAnswersNotIntegrated() {
        val response = call("GET", "/api/viewtree")
        assertEquals(200, response.statusCode())
        assertTrue(response.body().contains("\"panel\":\"viewtree\""), response.body())
    }

    /** SPEC-SWAGPAYAPP-0166/AC-4 */
    @Test
    fun onlyGetIsServed() {
        provide(RawViewSnapshot(1080, 2400))
        for (method in listOf("POST", "PUT", "PATCH", "DELETE")) {
            val status = call(method, "/api/viewtree").statusCode()
            assertTrue(status in 400..499, "$method answered $status")
        }
        assertEquals(200, call("GET", "/api/viewtree").statusCode())
    }
}
