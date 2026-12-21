package com.krafton.killcam.internal

import com.krafton.killcam.KillcamConfig
import com.krafton.killcam.core.model.Trigger

/**
 * Which way a tester opens Killcam: one at a time, shake or the floating bubble. The app's [KillcamConfig] gives the
 * default; a choice made in the Killcam menu is stored on the device and wins over it.
 */
internal object TriggerPolicy {
    /** An app that turned the bubble on keeps it; otherwise shake. */
    fun defaultFor(config: KillcamConfig): Trigger = if (config.showBubble) Trigger.Bubble else Trigger.Shake

    /** Shake needs the app in front, and `shakeToOpen` still lets an app switch it off. */
    fun shakeActive(trigger: Trigger, config: KillcamConfig, foreground: Boolean): Boolean =
        trigger == Trigger.Shake && config.shakeToOpen && foreground

    fun bubbleActive(trigger: Trigger): Boolean = trigger == Trigger.Bubble
}
