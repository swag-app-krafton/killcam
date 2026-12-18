@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package com.krafton.killcam.ios

import com.krafton.killcam.core.KillcamCore
import com.krafton.killcam.core.model.TimelineType
import kotlinx.cinterop.ObjCAction
import kotlinx.cinterop.useContents
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import platform.Foundation.NSNotificationCenter
import platform.Foundation.NSOperationQueue
import platform.Foundation.NSSelectorFromString
import platform.UIKit.UIApplication
import platform.UIKit.UIApplicationDidBecomeActiveNotification
import platform.UIKit.UIApplicationState
import platform.UIKit.UIGestureRecognizer
import platform.UIKit.UIGestureRecognizerDelegateProtocol
import platform.UIKit.UIGestureRecognizerStateBegan
import platform.UIKit.UIGestureRecognizerStateEnded
import platform.UIKit.UILongPressGestureRecognizer
import platform.UIKit.UIPanGestureRecognizer
import platform.UIKit.UITapGestureRecognizer
import platform.UIKit.UIWindow
import platform.darwin.NSObject
import platform.darwin.dispatch_after
import platform.darwin.dispatch_async
import platform.darwin.dispatch_get_main_queue
import platform.darwin.dispatch_time
import platform.darwin.DISPATCH_TIME_NOW

/**
 * Records the user's taps, long presses and swipes on the session timeline, and the frame after each. Three standard
 * recognisers sit on the app's window; none cancels or delays a touch, and each runs beside every other recogniser, so
 * the app behaves as it does without Killcam. A tap names no target: React Native and Compose draw inside one host view.
 */
internal class IosTouchTracker(private val core: KillcamCore, private val capture: IosScreenCapture) {
    private var window: UIWindow? = null

    private val target = object : NSObject() {
        @ObjCAction fun tapped(gesture: UITapGestureRecognizer) {
            if (gesture.state == UIGestureRecognizerStateEnded) record("tap", gesture)
        }

        @ObjCAction fun held(gesture: UILongPressGestureRecognizer) {
            if (gesture.state == UIGestureRecognizerStateBegan) record("long_press", gesture)
        }

        @ObjCAction fun panned(gesture: UIPanGestureRecognizer) {
            if (gesture.state != UIGestureRecognizerStateEnded) return
            val view = window ?: return
            val (end, move) = gesture.locationInView(view).useContents { x to y } to gesture.translationInView(view).useContents { x to y }
            record("swipe", gesture, startX = end.first - move.first, startY = end.second - move.second)
        }
    }

    private val allowAll = object : NSObject(), UIGestureRecognizerDelegateProtocol {
        override fun gestureRecognizer(gestureRecognizer: UIGestureRecognizer, shouldRecognizeSimultaneouslyWithGestureRecognizer: UIGestureRecognizer) = true
    }

    private val recognisers: List<UIGestureRecognizer> = listOf(
        UITapGestureRecognizer(target, NSSelectorFromString("tapped:")),
        UILongPressGestureRecognizer(target, NSSelectorFromString("held:")),
        UIPanGestureRecognizer(target, NSSelectorFromString("panned:")),
    ).onEach {
        it.cancelsTouchesInView = false
        it.delaysTouchesBegan = false
        it.delaysTouchesEnded = false
        it.delegate = allowAll
    }

    fun start() {
        // Not attached here: `start()` runs in the app's `init`, before UIKit has an application or a scene.
        observer = NSNotificationCenter.defaultCenter.addObserverForName(UIApplicationDidBecomeActiveNotification, null, NSOperationQueue.mainQueue) { attach() }
        dispatch_async(dispatch_get_main_queue()) { if (UIApplication.sharedApplication.applicationState == UIApplicationState.UIApplicationStateActive) attach() }
    }

    private var observer: platform.darwin.NSObjectProtocol? = null

    fun stop() {
        observer?.let { NSNotificationCenter.defaultCenter.removeObserver(it) }
        observer = null
        detach()
    }

    private fun detach() {
        window?.let { w -> recognisers.forEach { w.removeGestureRecognizer(it) } }
        window = null
    }

    private fun attach() {
        val next = appWindow() ?: return
        if (next === window) return
        detach()
        recognisers.forEach { next.addGestureRecognizer(it) }
        window = next
    }

    private fun record(kind: String, gesture: UIGestureRecognizer, startX: Double? = null, startY: Double? = null) {
        val view = window ?: return
        val (width, height) = view.bounds.useContents { size.width to size.height }
        if (width <= 0.0 || height <= 0.0) return
        val (x, y) = gesture.locationInView(view).useContents { x to y }
        val fromX = startX ?: x
        val fromY = startY ?: y
        core.store.timeline(
            TimelineType.Tap,
            kind,
            buildJsonObject {
                put("x", JsonPrimitive(fromX / width))
                put("y", JsonPrimitive(fromY / height))
                put("gesture", JsonPrimitive(kind))
                put("target", JsonNull)
                if (kind == "swipe") {
                    put("x2", JsonPrimitive(x / width))
                    put("y2", JsonPrimitive(y / height))
                }
            },
        )
        // The frame after the app has reacted.
        dispatch_after(dispatch_time(DISPATCH_TIME_NOW, AFTER_TAP_NS), dispatch_get_main_queue()) { capture.capture("after-tap") }
    }

    private companion object {
        const val AFTER_TAP_NS = 700_000_000L
    }
}
