package com.krafton.killcam.internal

import android.app.Activity
import android.os.Handler
import android.text.InputType
import android.text.method.PasswordTransformationMethod
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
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
 * semantics tree (its public API, no reflection). It runs on the main thread, only when asked,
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

        /** Spends one node of the budget; false once it is used up. */
        private fun take(): Boolean = count < MAX_NODES && ++count > 0

        fun view(v: View, depth: Int): RawViewNode? {
            if (v.visibility != View.VISIBLE || depth > MAX_DEPTH || !take()) return null
            val loc = IntArray(2).also { v.getLocationInWindow(it) }
            val children = ArrayList<RawViewNode>()
            // A Compose host view contributes its semantics tree, found by its public interface (R8 renames the class).
            // Its child views, if any (interop), are walked as well.
            ComposeSemantics.read(v, ::take)?.let { children += it }
            if (v is ViewGroup) {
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
    }

    private companion object {
        const val MAX_NODES = 5000
        const val MAX_DEPTH = 80
    }
}
