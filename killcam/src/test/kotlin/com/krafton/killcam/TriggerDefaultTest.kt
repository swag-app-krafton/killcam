package com.krafton.killcam

import com.krafton.killcam.core.model.Trigger
import com.krafton.killcam.internal.TriggerPolicy
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** SPEC-SWAGPAYAPP-0160/AC-10: shake is the default on Android, the bubble is opt-in, and one trigger is live at a time. */
class TriggerDefaultTest {
    @Test
    fun `shake is the default and the bubble is off`() {
        val config = KillcamConfig()
        assertFalse(config.showBubble)
        assertTrue(config.shakeToOpen)
        assertEquals(Trigger.Shake, TriggerPolicy.defaultFor(config))
    }

    @Test
    fun `an app that turns the bubble on keeps it as the default`() {
        assertEquals(Trigger.Bubble, TriggerPolicy.defaultFor(KillcamConfig(showBubble = true)))
    }

    @Test
    fun `only the chosen trigger is active`() {
        val config = KillcamConfig()
        assertTrue(TriggerPolicy.shakeActive(Trigger.Shake, config, foreground = true))
        assertFalse(TriggerPolicy.bubbleActive(Trigger.Shake))
        assertFalse(TriggerPolicy.shakeActive(Trigger.Bubble, config, foreground = true))
        assertTrue(TriggerPolicy.bubbleActive(Trigger.Bubble))
    }

    @Test
    fun `shake waits for the app to be in front and honours shakeToOpen`() {
        assertFalse(TriggerPolicy.shakeActive(Trigger.Shake, KillcamConfig(), foreground = false))
        assertFalse(TriggerPolicy.shakeActive(Trigger.Shake, KillcamConfig(shakeToOpen = false), foreground = true))
    }
}
