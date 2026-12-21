package com.krafton.killcam.core

import kotlinx.io.readByteArray
import com.krafton.killcam.core.session.ReplayPage
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.junit.Test
import java.io.ByteArrayOutputStream
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ReplayPageTest {
    private val open = """<script id="killcam-session" type="application/json">"""
    private val tag = "$open</script>"
    private val template = "<html><body><div id=\"root\"></div>\n$tag\n<script>boot()</script></body></html>"

    @Test
    fun renderKeepsHostileTextInsideTheDataTag() {
        // An HTML error page captured as a response body, a comment opener, a line separator, and `$` and `\` for the replace.
        val body = "</script><script>alert(1)</script><!--     \$1 \\ end"
        val json = KillcamJson.encodeToString(JsonObject.serializer(), buildJsonObject { put("body", body) })

        val page = ReplayPage.render(template, json)
        assertNotNull(page)

        val start = page.indexOf(open) + open.length
        val end = page.indexOf("</script>", start)
        val data = page.substring(start, end)
        assertFalse('<' in data, "no markup characters inside the data tag")
        assertFalse(' ' in data || ' ' in data, "no raw line separators inside the data tag")
        assertEquals(body, KillcamJson.parseToJsonElement(data).jsonObject.getValue("body").jsonPrimitive.content)
        assertTrue(page.endsWith("</script>\n<script>boot()</script></body></html>"), "the rest of the template is untouched")
    }

    @Test
    fun renderReturnsNullWithoutExactlyOneTag() {
        assertNull(ReplayPage.render("<html></html>", "{}"))
        assertNull(ReplayPage.render("$tag$tag", "{}"))
    }

    @Test
    fun writeToStreamsTheSameBytesAsRender() {
        val body = "</script><!-- \u2028 \u2029 \$1 \\ end \uD83D\uDE00"
        val json = KillcamJson.encodeToString(JsonObject.serializer(), buildJsonObject { put("body", body) })

        val out = kotlinx.io.Buffer()
        assertTrue(ReplayPage.writeTo(template, json, out))

        assertEquals(ReplayPage.render(template, json), out.readByteArray().decodeToString())
        assertFalse(ReplayPage.writeTo("<html></html>", "{}", kotlinx.io.Buffer()), "no tag, nothing written")
    }
}
