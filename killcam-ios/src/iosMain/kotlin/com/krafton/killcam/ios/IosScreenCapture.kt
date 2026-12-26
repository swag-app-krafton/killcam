@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package com.krafton.killcam.ios

import com.krafton.killcam.core.KillcamCore
import com.krafton.killcam.core.model.TimelineEvent
import kotlinx.cinterop.useContents
import platform.UIKit.UIGraphicsImageRenderer
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowLevelNormal

/** The app's own window: Killcam's window and bubble sit above the normal level and are never in a frame. */
internal fun appWindow(): UIWindow? {
    val windows = foregroundScene()?.windows?.filterIsInstance<UIWindow>()?.filter { it.windowLevel == UIWindowLevelNormal } ?: return null
    return windows.firstOrNull { it.isKeyWindow() } ?: windows.firstOrNull()
}

/** Frames from the app's window, stored on the session timeline; none while it is hidden from capture. Main thread only. */
internal class IosScreenCapture(private val core: KillcamCore) {
    fun capture(trigger: String): TimelineEvent? {
        val window = appWindow() ?: return null
        if (window.isHiddenFromCapture()) {
            core.noteHiddenScreen()
            return null
        }
        val (width, height) = window.bounds.useContents { size.width to size.height }
        if (width <= 0.0 || height <= 0.0) return null
        val data = UIGraphicsImageRenderer(bounds = window.bounds).JPEGDataWithCompressionQuality(JPEG_QUALITY) {
            window.drawViewHierarchyInRect(window.bounds, afterScreenUpdates = false)
        }
        return core.recordScreenshot(data.toByteArray(), width.toInt(), height.toInt(), trigger)
    }

    private companion object {
        const val JPEG_QUALITY = 0.5
    }
}
