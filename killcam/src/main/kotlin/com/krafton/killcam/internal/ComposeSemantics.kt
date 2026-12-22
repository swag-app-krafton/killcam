package com.krafton.killcam.internal

import android.view.View
import androidx.compose.ui.InternalComposeUiApi
import androidx.compose.ui.node.RootForTest
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.krafton.killcam.core.model.RawViewNode
import com.krafton.killcam.core.model.ViewBounds
import kotlin.math.roundToInt

/**
 * A Compose view's semantics tree, read through Compose's own public API: the host view implements [RootForTest].
 * Compose is compileOnly, so an app without it simply gets no semantics (the interface is then missing, which [present]
 * catches). Read only; a password field's text is never taken.
 */
@OptIn(InternalComposeUiApi::class)
internal object ComposeSemantics {
    private val present: Boolean by lazy {
        try {
            RootForTest::class.java
            true
        } catch (_: Throwable) {
            false
        }
    }

    /** The semantics tree of [view] when it hosts Compose; null otherwise. [take] spends one node of the walk's budget. */
    fun read(view: View, take: () -> Boolean): RawViewNode? {
        if (!present) return null
        return try {
            val owner = (view as? RootForTest)?.semanticsOwner ?: return null
            node(owner.unmergedRootSemanticsNode, depth = 0, take = take)
        } catch (_: Throwable) {
            null
        }
    }

    private fun node(n: SemanticsNode, depth: Int, take: () -> Boolean): RawViewNode? {
        if (depth > MAX_DEPTH || !take()) return null
        val config = n.config
        val password = config.contains(SemanticsProperties.Password)
        val text = if (password) {
            null
        } else {
            config.getOrNull(SemanticsProperties.EditableText)?.text
                ?: config.getOrNull(SemanticsProperties.Text)?.joinToString(" ") { it.text }
                ?: config.getOrNull(SemanticsProperties.ContentDescription)?.joinToString(" ")
        }
        val b = n.boundsInWindow
        val children = n.children.mapNotNull { node(it, depth + 1, take) }
        return RawViewNode(
            cls = config.getOrNull(SemanticsProperties.Role)?.let { "Compose $it" } ?: "Compose",
            text = text,
            id = config.getOrNull(SemanticsProperties.TestTag),
            clickable = config.contains(SemanticsActions.OnClick),
            bounds = ViewBounds(b.left.roundToInt(), b.top.roundToInt(), b.right.roundToInt(), b.bottom.roundToInt()),
            semantics = true,
            password = password,
            children = children,
        )
    }

    private const val MAX_DEPTH = 80
}
