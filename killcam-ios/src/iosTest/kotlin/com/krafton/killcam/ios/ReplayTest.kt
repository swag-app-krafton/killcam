package com.krafton.killcam.ios

import com.krafton.killcam.core.platform.DirectoryAssets
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.header
import io.ktor.client.request.post
import io.ktor.client.request.get
import io.ktor.client.request.setBody
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.readRawBytes
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.contentType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.io.files.Path
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ReplayTest {
    @AfterTest
    fun stop() = KillcamIos.stop()

    @Test
    fun aMarkLandsOnTheTimelineAndAScreenshotWithoutAWindowIsNoContent() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-9: headless there is no window, so no frame; the mark is recorded all the same.
        withContext(Dispatchers.Default) {
            assertTrue(KillcamIos.startWith(DirectoryAssets(Path(TEST_ASSETS_DIR))))
            val client = HttpClient(CIO)
            try {
                val shot = client.post("${KillcamIos.localUrl}/api/screenshot") { header("X-Killcam", "1") }
                assertEquals(HttpStatusCode.NoContent, shot.status)
                val mark = client.post("${KillcamIos.localUrl}/api/timeline/mark") {
                    header("X-Killcam", "1")
                    contentType(ContentType.Application.Json)
                    setBody("""{"label":"seen it"}""")
                }
                assertEquals(HttpStatusCode.OK, mark.status)
                assertTrue(client.get("${KillcamIos.localUrl}/api/timeline").bodyAsText().contains("seen it"))
            } finally {
                client.close()
            }
        }
    }

    @Test
    fun theLiveSessionExportsAsAZipAndItsBundleCarriesTheMark() = runTest {
        // SPEC-SWAGPAYAPP-0160/AC-9
        withContext(Dispatchers.Default) {
            assertTrue(KillcamIos.startWith(DirectoryAssets(Path(TEST_ASSETS_DIR))))
            KillcamIos.mark("seen it")
            val client = HttpClient(CIO)
            try {
                val id = Regex(""""id":"([^"]+)"""").find(client.get("${KillcamIos.localUrl}/api/sessions").bodyAsText())!!.groupValues[1]
                val bundle = client.get("${KillcamIos.localUrl}/api/sessions/$id").bodyAsText()
                assertTrue(bundle.contains("seen it"))
                val zip = client.get("${KillcamIos.localUrl}/api/sessions/$id/export")
                assertEquals(HttpStatusCode.OK, zip.status)
                assertTrue(zip.headers["Content-Disposition"]!!.contains("killcam-$id.zip"))
                // A zip starts with "PK".
                val head = zip.readRawBytes().take(2)
                assertEquals(listOf(0x50.toByte(), 0x4B.toByte()), head)
            } finally {
                client.close()
            }
        }
    }
}
