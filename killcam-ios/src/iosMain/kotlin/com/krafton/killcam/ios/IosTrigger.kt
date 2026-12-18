@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.krafton.killcam.ios

import com.krafton.killcam.core.KillcamCore
import com.krafton.killcam.core.model.Trigger
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue

/**
 * Opens the in-app window the way the tester chose: shake by default, the bubble when they picked it from the Killcam
 * menu. The choice is read when Killcam starts and applied live when it changes. The app has no scene yet when
 * `Killcam.start()` runs, so the choice is applied again each time the app becomes active.
 */
internal class IosTrigger(private val core: KillcamCore, private val mark: () -> Unit) {
    val window = IosInspectorWindow(core) { connectionJson(core) }
    private val shake = IosShakeDetector { window.open() }
    private val bubble = IosBubble(onOpen = { window.open() }, onMark = mark)

    fun start() {
        apply()
        core.trigger.onChange { dispatch_async(dispatch_get_main_queue()) { apply() } }
        NSNotificationCenter.defaultCenter.addObserverForName(UIApplicationDidBecomeActiveNotification, null, NSOperationQueue.mainQueue) { apply() }
    }

    fun stop() {
        shake.stop()
        bubble.hide()
        window.close()
    }

    private fun apply() {
        when (core.trigger.current) {
            Trigger.Shake -> { bubble.hide(); shake.start() }
            Trigger.Bubble -> { shake.stop(); bubble.show() }
        }
    }
}
