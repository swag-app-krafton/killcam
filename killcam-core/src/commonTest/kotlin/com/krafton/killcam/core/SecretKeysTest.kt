package com.krafton.killcam.core

import com.krafton.killcam.core.model.HttpBody
import com.krafton.killcam.core.model.LogKind
import com.krafton.killcam.core.model.LogLevel
import com.krafton.killcam.core.model.TimelineType
import com.krafton.killcam.core.store.KillcamStore
import com.krafton.killcam.core.store.REDACTED_VALUE
import com.krafton.killcam.core.store.SecretKeys
import com.krafton.killcam.core.store.StoreLimits
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.jsonPrimitive
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** The keys an app names as secret: their values reach no text, no session and no file download. */
class SecretKeysTest {
    private val secrets = SecretKeys().apply { name(listOf("USER_PIN")) }

    @Test
    fun theValueAfterASecretKeyIsHiddenHoweverItIsWritten() {
        for (text in listOf("""{"USER_PIN":"$DIGITS"}""", "{ \"USER_PIN\" : $DIGITS }", "USER_PIN=$DIGITS", "USER_PIN: $DIGITS, next", """{"kv":"{\"USER_PIN\":\"$DIGITS\"}"}""")) {
            val hidden = secrets.hide(text)
            assertFalse(DIGITS in hidden, "still in: $hidden")
            assertTrue(REDACTED_VALUE in hidden, hidden)
        }
        assertEquals("""{"USER_PIN":"$REDACTED_VALUE","theme":"dark"}""", secrets.hide("""{"USER_PIN":"$DIGITS","theme":"dark"}"""), "the rest stays")
    }

    @Test
    fun otherKeysAndPlainMentionsAreLeftAlone() {
        for (text in listOf("""{"USER_PIN_FAILURES":2}""", "op=SET key=USER_PIN surface=KOTLIN us=12", "nothing here", """{"MY_USER_PIN":"x"}""")) assertEquals(text, secrets.hide(text))
        assertEquals("USER_PIN=$DIGITS", SecretKeys().hide("USER_PIN=$DIGITS"), "with no key named, nothing is hidden")
    }

    @Test
    fun nothingRecordedHoldsTheValue() {
        val store = KillcamStore("s", StoreLimits(), secrets = secrets)
        val json = """{"USER_PIN":"$DIGITS"}"""
        store.log(LogLevel.Info, "storage", "saved USER_PIN=$DIGITS", throwable = "at USER_PIN=$DIGITS", kind = LogKind.Log, attributes = mapOf("USER_PIN" to DIGITS, "other" to json))
        store.crash("IllegalState", "bad USER_PIN=$DIGITS", "IllegalState: USER_PIN=$DIGITS", "main", fatal = false)
        store.timeline(TimelineType.Custom, "USER_PIN=$DIGITS", JsonObject(mapOf("USER_PIN" to JsonPrimitive(DIGITS), "body" to JsonPrimitive(json))))
        val id = store.beginCall("POST", "https://a.b/c?USER_PIN=$DIGITS", emptyList(), body(json), 1, "test")!!
        store.completeBody(id, body(json))
        store.recordCall("SDK", "sdk://a/b", "test", body(json), 200, "ok", emptyList(), body(json), null, 1)

        assertFalse(DIGITS in store.logs().toString(), store.logs().toString())
        assertFalse(DIGITS in store.crashes().toString(), store.crashes().toString())
        assertFalse(DIGITS in store.timeline().toString(), store.timeline().toString())
        assertFalse(DIGITS in store.networkCalls().toString(), store.networkCalls().toString())
        assertEquals(REDACTED_VALUE, store.timeline().single().data["USER_PIN"]!!.jsonPrimitive.content)
    }

    @Test
    fun aFileThatNamesASecretKeyIsKnown() {
        assertTrue(secrets.isIn(byteArrayOf(0, 9) + "USER_PIN".encodeToByteArray() + byteArrayOf(5, 4) + DIGITS.encodeToByteArray()))
        assertFalse(secrets.isIn("THEME dark".encodeToByteArray()))
        assertFalse(secrets.isIn(ByteArray(0)))
    }

    private fun body(text: String) = HttpBody(text = text, base64 = null, size = text.length.toLong(), truncated = false, contentType = "application/json")

    private companion object {
        /** A made-up value. */
        const val DIGITS = "907351"
    }
}
