package com.krafton.killcam.internal

import android.app.Activity
import android.graphics.Rect
import android.os.Handler
import android.text.InputType
import android.text.method.PasswordTransformationMethod
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityNodeProvider
import android.widget.TextView
import com.krafton.killcam.core.model.RawViewNode
import com.krafton.killcam.core.model.RawViewSnapshot
import com.krafton.killcam.core.model.ViewBounds
import com.krafton.killcam.core.platform.ViewTreeProvider
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/**
 * Reads the foreground activity's window for the view tree: the view hierarchy and, inside a Compose view, Compose's
 * accessibility semantics (the public API, no reflection on Compose). It runs on the main thread, only when asked,
 * and only reads: nothing here clicks, types or scrolls. A FLAG_SECURE window is reported secure with no nodes, and a
 * password field's text is never taken.
 */
internal class AndroidViewTree(
    private val currentActivity: () -> Activity?,
    private val main: Handler,
) : ViewTreeProvider {
    override suspend fun read(): RawViewSnapshot? = suspendCancellableCoroutine { cont ->
        main.post {
            try {
                cont.resume(readNow())
            } catch (t: Throwable) {
                cont.resumeWithException(t)
            }
        }
    }

    private fun readNow(): RawViewSnapshot? {
        val activity = currentActivity() ?: return null
        val window = activity.window
        val decor = window.decorView
        val secure = window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0
        if (secure) return RawViewSnapshot(decor.width, decor.height, secure = true)
        val origin = IntArray(2).also { decor.getLocationOnScreen(it) }
        return RawViewSnapshot(decor.width, decor.height, root = Walker(origin[0], origin[1]).view(decor, depth = 0))
    }

    /** One walk: [originX], [originY] are the window's top-left on screen, so semantics bounds become window-relative. */
    private class Walker(private val originX: Int, private val originY: Int) {
        private var count = 0

        fun view(v: View, depth: Int): RawViewNode? {
            if (v.visibility != View.VISIBLE || count >= MAX_NODES || depth > MAX_DEPTH) return null
            count++
            val loc = IntArray(2).also { v.getLocationInWindow(it) }
            val children = ArrayList<RawViewNode>()
            if (v.javaClass.name.startsWith(COMPOSE_VIEW)) {
                semantics(v)?.let { children += it }
            } else if (v is ViewGroup) {
                for (i in 0 until v.childCount) view(v.getChildAt(i), depth + 1)?.let { children += it }
            }
            val password = v is TextView && (v.transformationMethod is PasswordTransformationMethod || isPasswordInput(v.inputType))
            return RawViewNode(
                cls = v.javaClass.name,
                text = (v as? TextView)?.text?.toString() ?: v.contentDescription?.toString(),
                id = idOf(v),
                clickable = v.isClickable,
                bounds = ViewBounds(loc[0], loc[1], loc[0] + v.width, loc[1] + v.height),
                password = password,
                children = children,
            )
        }

        /** The semantics tree of a Compose view, from its accessibility node provider. Null when it offers none. */
        private fun semantics(v: View): RawViewNode? {
            val provider = v.accessibilityNodeProvider ?: return null
            val root = provider.createAccessibilityNodeInfo(View.NO_ID) ?: return null
            return try {
                node(provider, root, depth = 0)
            } finally {
                recycle(root)
            }
        }

        private fun node(provider: AccessibilityNodeProvider, info: AccessibilityNodeInfo, depth: Int): RawViewNode? {
            if (count >= MAX_NODES || depth > MAX_DEPTH) return null
            count++
            val rect = Rect().also { info.getBoundsInScreen(it) }
            val children = ArrayList<RawViewNode>()
            // A provider's nodes are not sealed, so getChild() refuses them: read each child's id and ask the provider.
            for (i in 0 until info.childCount) {
                val virtualId = childVirtualId(info, i) ?: continue
                val child = provider.createAccessibilityNodeInfo(virtualId) ?: continue
                try {
                    node(provider, child, depth + 1)?.let { children += it }
                } finally {
                    recycle(child)
                }
            }
            return RawViewNode(
                cls = info.className?.toString() ?: "semantics",
                text = info.text?.toString() ?: info.contentDescription?.toString(),
                id = info.viewIdResourceName,
                clickable = info.isClickable,
                bounds = ViewBounds(rect.left - originX, rect.top - originY, rect.right - originX, rect.bottom - originY),
                semantics = true,
                password = info.isPassword,
                children = children,
            )
        }

        /** The virtual id of [info]'s [index]th child; null when this Android does not give the id. */
        private fun childVirtualId(info: AccessibilityNodeInfo, index: Int): Int? = try {
            val packed = GET_CHILD_ID.invoke(info, index) as Long
            (packed shr VIRTUAL_ID_SHIFT).toInt()
        } catch (_: Throwable) {
            null
        }

        private fun idOf(v: View): String? {
            if (v.id != View.NO_ID) {
                runCatching { v.resources.getResourceEntryName(v.id) }.getOrNull()?.let { return it }
            }
            return v.tag as? String
        }

        private fun isPasswordInput(inputType: Int): Boolean {
            val variation = inputType and InputType.TYPE_MASK_VARIATION
            return when (inputType and InputType.TYPE_MASK_CLASS) {
                InputType.TYPE_CLASS_TEXT ->
                    variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                        variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                        variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD
                InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
                else -> false
            }
        }

        @Suppress("DEPRECATION")
        private fun recycle(info: AccessibilityNodeInfo) {
            // A no-op from API 33; before that the framework pools these.
            runCatching { info.recycle() }
        }
    }

    private companion object {
        const val COMPOSE_VIEW = "androidx.compose.ui.platform.AndroidComposeView"
        const val VIRTUAL_ID_SHIFT = 32
        val GET_CHILD_ID: java.lang.reflect.Method by lazy { AccessibilityNodeInfo::class.java.getMethod("getChildId", Int::class.javaPrimitiveType) }
        const val MAX_NODES = 5000
        const val MAX_DEPTH = 80
    }
}
