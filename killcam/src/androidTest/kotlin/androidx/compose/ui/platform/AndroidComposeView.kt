package androidx.compose.ui.platform

import android.content.Context
import android.graphics.Rect
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeProvider

/**
 * Stands in for Compose's host view: the reader finds it by this exact class name and reads the semantics from its
 * accessibility node provider, as it does for the real one. The device tests have no Compose compiler, so the real
 * view is proven on the app itself; this proves the reader's handling of what the provider gives.
 */
class AndroidComposeView(context: Context) : ViewGroup(context) {
    override fun onLayout(changed: Boolean, l: Int, t: Int, r: Int, b: Int) = Unit

    override fun getAccessibilityNodeProvider(): AccessibilityNodeProvider = object : AccessibilityNodeProvider() {
        override fun createAccessibilityNodeInfo(virtualViewId: Int): AccessibilityNodeInfo? {
            val info = AccessibilityNodeInfo(this@AndroidComposeView, virtualViewId)
            when (virtualViewId) {
                View.NO_ID -> {
                    info.className = "android.view.View"
                    info.addChild(this@AndroidComposeView, 1)
                    info.setBoundsInScreen(Rect(0, 0, 1000, 300))
                }
                1 -> {
                    info.className = "android.widget.Button"
                    info.text = "Pay now"
                    info.viewIdResourceName = "pay-now"
                    info.isClickable = true
                    info.setBoundsInScreen(Rect(20, 20, 520, 160))
                }
                else -> return null
            }
            return info
        }

        override fun performAction(virtualViewId: Int, action: Int, arguments: Bundle?) = false
    }
}
