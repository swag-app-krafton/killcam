package com.krafton.killcam

import android.app.Activity
import android.os.SystemClock
import android.view.MotionEvent
import android.view.WindowManager.LayoutParams.FLAG_SECURE
import android.widget.Button
import android.widget.FrameLayout
import androidx.test.ext.junit.rules.ActivityScenarioRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.krafton.killcam.core.endpoints.EndpointRegistry
import com.krafton.killcam.core.flags.FlagRegistry
import com.krafton.killcam.core.model.TimelineEvent
import com.krafton.killcam.core.model.TimelineType
import com.krafton.killcam.core.platform.ActionRegistry
import com.krafton.killcam.internal.KillcamRuntime
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** What a touch leaves on the timeline, over a pad whose one key is a button that reads "5" (B-003). */
@RunWith(AndroidJUnit4::class)
class HiddenWindowTest {
    @get:Rule
    val scenario = ActivityScenarioRule(TestActivity::class.java)

    /** Taps the key once, with the window secure (or not) as the finger lands and as it lifts. Once per test: an activity is wrapped once. */
    private fun tap(secureOnDown: Boolean, secureOnUp: Boolean): TimelineEvent {
        lateinit var taps: List<TimelineEvent>
        scenario.scenario.onActivity { activity ->
            val runtime = KillcamRuntime(activity.application, KillcamConfig(), FlagRegistry(), ActionRegistry(), emptyMap(), EndpointRegistry())
            val key = Button(activity).apply { text = "5" }
            activity.setContentView(key, FrameLayout.LayoutParams(FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT))
            // Laid out by hand: the test does not wait for a frame.
            val decor = activity.window.decorView
            decor.measure(EXACT_WIDTH, EXACT_HEIGHT)
            decor.layout(0, 0, WIDTH, HEIGHT)

            runtime.touches.wrap(activity)
            val start = SystemClock.uptimeMillis()
            activity.secure(secureOnDown)
            activity.touch(MotionEvent.ACTION_DOWN, start, start)
            activity.secure(secureOnUp)
            activity.touch(MotionEvent.ACTION_UP, start, start + 40)
            activity.secure(false)
            taps = runtime.core.store.timeline().filter { it.type == TimelineType.Tap }
        }
        return taps.single()
    }

    private fun Activity.secure(on: Boolean) = window.setFlags(if (on) FLAG_SECURE else 0, FLAG_SECURE)

    private fun Activity.touch(action: Int, downAt: Long, at: Long) {
        val event = MotionEvent.obtain(downAt, at, action, WIDTH * 0.5f, HEIGHT * 0.5f, 0)
        window.callback.dispatchTouchEvent(event)
        event.recycle()
    }

    @Test
    fun aTapOnASecureWindowSaysNothingOfWhereOrWhat() {
        val event = tap(secureOnDown = true, secureOnUp = true)
        assertEquals("tap", event.label)
        assertEquals("""{"gesture":"tap","hidden":true}""", event.data.toString())
    }

    /** The last digit of a PIN takes its screen away before the finger's lift is recorded. */
    @Test
    fun aTapThatStartsOnASecureWindowIsHiddenToo() {
        assertEquals("""{"gesture":"tap","hidden":true}""", tap(secureOnDown = true, secureOnUp = false).data.toString())
    }

    @Test
    fun aTapThatEndsOnASecureWindowIsHiddenToo() {
        assertEquals("""{"gesture":"tap","hidden":true}""", tap(secureOnDown = false, secureOnUp = true).data.toString())
    }

    @Test
    fun aTapOnAnOrdinaryWindowIsRecordedAsBefore() {
        val event = tap(secureOnDown = false, secureOnUp = false)
        assertEquals("tap · \"5\"", event.label)
        assertTrue(event.data.keys.containsAll(listOf("x", "y", "gesture", "target", "durationMs")), event.data.toString())
        assertEquals("0.5", event.data["x"].toString())
    }

    private companion object {
        const val WIDTH = 400
        const val HEIGHT = 800
        val EXACT_WIDTH = android.view.View.MeasureSpec.makeMeasureSpec(WIDTH, android.view.View.MeasureSpec.EXACTLY)
        val EXACT_HEIGHT = android.view.View.MeasureSpec.makeMeasureSpec(HEIGHT, android.view.View.MeasureSpec.EXACTLY)
    }
}
