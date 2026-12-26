package com.krafton.killcam.ios

import com.krafton.killcam.core.platform.DirectoryAssets
import io.ktor.client.HttpClient
import io.ktor.client.engine.cio.CIO
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlinx.io.writeString
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUserDefaults
import platform.UIKit.UITextField
import platform.UIKit.UIView
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/**
 * A window the app hides from capture, and a key it names as secret, on iOS. A test binary has no window, so a plain view stands in for
 * it: what is looked at is the text field around its layer.
 */
class HiddenWindowTest {
    @AfterTest
    fun stop() = KillcamIos.stop()

    @Test
    fun aWindowInsideASecureTextFieldIsHidden() {
        val window = UIView()
        val field = UITextField()
        assertFalse(window.isHiddenFromCapture(), "with nothing around it")

        // As an app does it: the window's layer goes inside the field's own, at some depth.
        val canvas = UIView()
        field.layer.addSublayer(canvas.layer)
        canvas.layer.addSublayer(window.layer)
        assertFalse(window.isHiddenFromCapture(), "the field is not set for secure entry")

        field.setSecureTextEntry(true)
        assertTrue(window.isHiddenFromCapture())

        field.setSecureTextEntry(false)
        assertFalse(window.isHiddenFromCapture(), "it shows again")
    }

    @Test
    fun aSecretKeyIsHiddenInPreferencesAndItsFileIsNotServed() = runTest {
        withContext(Dispatchers.Default) {
            val dir = Path(SystemTemporaryDirectory, "killcam-ios-secret-${Random.nextLong().toULong()}")
            SystemFileSystem.createDirectories(dir)
            val name = "killcam-secret-${Random.nextLong().toULong()}"
            val file = Path(NSTemporaryDirectory(), name)
            SystemFileSystem.sink(file).buffered().use { it.writeString("\u0008$KEY\u0006$DIGITS") }
            NSUserDefaults.standardUserDefaults.setObject(DIGITS, forKey = KEY)
            KillcamIos.redactKeys(listOf(KEY))
            assertTrue(KillcamIos.startWith(DirectoryAssets(Path(TEST_ASSETS_DIR)), dir, Dispatchers.Default, port = 19_000 + Random.nextInt(0, 900)))
            val client = HttpClient(CIO)
            try {
                val prefs = client.get("${KillcamIos.localUrl!!}/api/prefs/UserDefaults").bodyAsText()
                assertTrue(KEY in prefs, prefs)
                assertFalse(DIGITS in prefs, "the panel shows the value")
                assertEquals(403, client.get("${KillcamIos.localUrl!!}/api/files/content?root=tmp&path=$name").status.value)
            } finally {
                client.close()
                NSUserDefaults.standardUserDefaults.removeObjectForKey(KEY)
                SystemFileSystem.delete(file, mustExist = false)
            }
        }
    }

    private companion object {
        const val KEY = "KILLCAM_TEST_PIN"

        /** A made-up value. */
        const val DIGITS = "907351"
    }
}
