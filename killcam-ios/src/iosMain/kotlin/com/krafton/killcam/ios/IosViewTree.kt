@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package com.krafton.killcam.ios

import com.krafton.killcam.core.model.RawViewNode
import com.krafton.killcam.core.model.RawViewSnapshot
import com.krafton.killcam.core.model.ViewBounds
import com.krafton.killcam.core.platform.ViewTreeProvider
import kotlinx.cinterop.useContents
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.withContext
import platform.Foundation.NSStringFromClass
import platform.Foundation.valueForKey
import platform.UIKit.UIAccessibilityElement
import platform.UIKit.accessibilityElements
import platform.UIKit.accessibilityFrame
import platform.UIKit.accessibilityLabel
import platform.UIKit.UIButton
import platform.UIKit.UIControl
import platform.UIKit.UILabel
import platform.UIKit.UITextField
import platform.UIKit.UITextView
import platform.UIKit.UIView
import platform.UIKit.UIWindow

/**
 * Reads the app's window for the view tree: its view hierarchy and, under a view that exposes them, its accessibility
 * elements (where Compose Multiplatform puts its semantics). It runs on the main thread, only when asked, and only
 * reads. A secure text field's text is never taken, and a window hidden from capture is reported secure with no nodes.
 */
internal class IosViewTree(private val main: CoroutineDispatcher, private val windowAvailable: () -> Boolean) : ViewTreeProvider {
    override suspend fun read(): RawViewSnapshot? = withContext(main) { readNow() }

    internal fun readNow(): RawViewSnapshot? {
        // Without the app's UI (a test binary has no UIApplication) there is no window to read.
        if (!windowAvailable()) return null
        val window = appWindow() ?: return null
        val (width, height) = window.bounds.useContents { size.width.toInt() to size.height.toInt() }
        if (window.isHiddenFromCapture()) return RawViewSnapshot(width, height, secure = true)
        return RawViewSnapshot(width, height, root = Walker(window).view(window, depth = 0))
    }

    private class Walker(private val window: UIWindow) {
        private var count = 0

        fun view(v: UIView, depth: Int): RawViewNode? {
            if (v.hidden || v.alpha <= 0.0 || count >= MAX_NODES || depth > MAX_DEPTH) return null
            count++
            val children = ArrayList<RawViewNode>()
            for (sub in v.subviews) (sub as? UIView)?.let { view(it, depth + 1)?.let(children::add) }
            for (element in v.accessibilityElements.orEmpty()) {
                when (element) {
                    is UIView -> Unit // already a subview
                    is UIAccessibilityElement -> element(element)?.let(children::add)
                }
            }
            val password = v is UITextField && v.secureTextEntry
            val (x, y, w, h) = v.convertRect(v.bounds, toView = null).useContents { listOf(origin.x, origin.y, size.width, size.height) }
            return RawViewNode(
                cls = v.`class`()?.let { NSStringFromClass(it) } ?: "UIView",
                text = textOf(v),
                // Key-value coding: Kotlin's UIKit bindings do not expose the identifier.
                id = v.valueForKey("accessibilityIdentifier") as? String,
                clickable = (v is UIControl && v.enabled) || !v.gestureRecognizers.isNullOrEmpty(),
                bounds = ViewBounds(x.toInt(), y.toInt(), (x + w).toInt(), (y + h).toInt()),
                password = password,
                children = children,
            )
        }

        private fun element(e: UIAccessibilityElement): RawViewNode? {
            if (count >= MAX_NODES) return null
            count++
            val (x, y, w, h) = e.accessibilityFrame.useContents { listOf(origin.x, origin.y, size.width, size.height) }
            val (ox, oy) = window.frame.useContents { origin.x to origin.y }
            return RawViewNode(
                cls = e.`class`()?.let { NSStringFromClass(it) } ?: "UIAccessibilityElement",
                text = e.accessibilityLabel,
                id = null,
                clickable = false,
                bounds = ViewBounds((x - ox).toInt(), (y - oy).toInt(), (x + w - ox).toInt(), (y + h - oy).toInt()),
                semantics = true,
            )
        }

        private fun textOf(v: UIView): String? = when (v) {
            is UILabel -> v.text
            is UIButton -> v.titleLabel?.text
            is UITextField -> v.text
            is UITextView -> v.text
            else -> v.accessibilityLabel
        }
    }

    private companion object {
        const val MAX_NODES = 5000
        const val MAX_DEPTH = 80
    }
}
