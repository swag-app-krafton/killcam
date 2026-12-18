@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package com.krafton.killcam.ios

import kotlinx.cinterop.useContents
import platform.CoreMotion.CMAccelerometerData
import platform.CoreMotion.CMMotionManager
import platform.Foundation.NSDate
import platform.Foundation.NSOperationQueue
import platform.Foundation.timeIntervalSince1970
import kotlin.math.sqrt

/**
 * Detects a shake from the accelerometer: a reading above [THRESHOLD_G] times gravity, at most once a second. UIKit's own
 * shake event would need a hook in the app's responder chain, which the app does not carry for Killcam. The simulator
 * has no accelerometer, so shake works on a device only.
 */
internal class IosShakeDetector(private val onShake: () -> Unit) {
    private val motion = CMMotionManager()
    private var lastAt = 0.0

    val isAvailable: Boolean get() = motion.accelerometerAvailable

    fun start() {
        if (!motion.accelerometerAvailable || motion.accelerometerActive) return
        motion.accelerometerUpdateInterval = INTERVAL_SECONDS
        motion.startAccelerometerUpdatesToQueue(NSOperationQueue.mainQueue) { data: CMAccelerometerData?, _ ->
            val g = data?.acceleration?.useContents { sqrt(x * x + y * y + z * z) } ?: return@startAccelerometerUpdatesToQueue
            val now = NSDate().timeIntervalSince1970
            if (isShake(g) && now - lastAt > DEBOUNCE_SECONDS) {
                lastAt = now
                onShake()
            }
        }
    }

    fun stop() {
        if (motion.accelerometerActive) motion.stopAccelerometerUpdates()
    }

    companion object {
        const val THRESHOLD_G = 2.7
        private const val INTERVAL_SECONDS = 0.05
        private const val DEBOUNCE_SECONDS = 1.0

        fun isShake(magnitudeG: Double): Boolean = magnitudeG > THRESHOLD_G
    }
}
