@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package com.krafton.killcam.ios

import kotlinx.cinterop.ObjCAction
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGPointMake
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSSelectorFromString
import platform.UIKit.UIColor
import platform.UIKit.UIGestureRecognizerStateBegan
import platform.UIKit.UILongPressGestureRecognizer
import platform.UIKit.UIPanGestureRecognizer
import platform.UIKit.UITapGestureRecognizer
import platform.UIKit.UIView
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowLevelAlert
import platform.darwin.NSObject

/**
 * The floating red dot, shown only when the tester chose the bubble. Tap opens the window, long press marks the moment,
 * drag moves it. It is a small window of its own, so it never covers the app beyond its own size.
 */
internal class IosBubble(private val onOpen: () -> Unit, private val onMark: () -> Unit) {
    private var window: UIWindow? = null

    private val target = object : NSObject() {
        @ObjCAction fun tapped() = onOpen()

        @ObjCAction fun held(gesture: UILongPressGestureRecognizer) {
            if (gesture.state == UIGestureRecognizerStateBegan) onMark()
        }

        @ObjCAction fun dragged(gesture: UIPanGestureRecognizer) {
            val bubble = window ?: return
            val move = gesture.translationInView(bubble)
            move.useContents {
                bubble.setCenter(CGPointMake(bubble.center.useContents { x } + x, bubble.center.useContents { y } + y))
            }
            gesture.setTranslation(CGPointMake(0.0, 0.0), inView = bubble)
        }
    }

    fun show(): Boolean {
        if (window != null) return true
        val scene = foregroundScene() ?: return false
        val bubble = UIWindow(windowScene = scene)
        bubble.setFrame(CGRectMake(12.0, 120.0, SIZE, SIZE))
        bubble.windowLevel = UIWindowLevelAlert
        bubble.backgroundColor = UIColor.redColor
        bubble.layer.cornerRadius = SIZE / 2
        bubble.alpha = 0.85
        // A white ring, so the dot still shows on a red screen.
        bubble.layer.borderWidth = 3.0
        bubble.layer.borderColor = UIColor.whiteColor.CGColor
        bubble.rootViewController = UIViewController(nibName = null, bundle = null)
        bubble.addGestureRecognizer(UITapGestureRecognizer(target, NSSelectorFromString("tapped")))
        bubble.addGestureRecognizer(UILongPressGestureRecognizer(target, NSSelectorFromString("held:")))
        bubble.addGestureRecognizer(UIPanGestureRecognizer(target, NSSelectorFromString("dragged:")))
        bubble.hidden = false
        window = bubble
        return true
    }

    fun hide() {
        window?.hidden = true
        window = null
    }

    private companion object {
        const val SIZE = 48.0
    }
}
