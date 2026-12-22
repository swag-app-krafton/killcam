package com.krafton.killcam.core.viewtree

import com.krafton.killcam.core.model.RawViewNode
import com.krafton.killcam.core.model.RawViewSnapshot
import com.krafton.killcam.core.model.ViewNode
import com.krafton.killcam.core.model.ViewTree

/**
 * Turns a platform reader's neutral nodes into the tree the API serves. Pure, so both platforms share it.
 *
 * A node is `compose` when it came from Compose semantics or its class names Compose, `react-native` when its class
 * names React Native's view classes (Android `com.facebook.react`, iOS `RCT`/`React`), else `native`. A secure window
 * has no nodes at all; a password field keeps its class and bounds but never its text.
 */
public object ViewTreeBuilder {
    public fun build(snapshot: RawViewSnapshot): ViewTree =
        if (snapshot.secure) {
            ViewTree(snapshot.width, snapshot.height, secure = true)
        } else {
            ViewTree(snapshot.width, snapshot.height, secure = false, root = snapshot.root?.let(::node))
        }

    public fun runtimeOf(node: RawViewNode): String = when {
        node.semantics -> "compose"
        node.cls.contains("compose", ignoreCase = true) -> "compose"
        node.cls.startsWith("com.facebook.react") || node.cls.startsWith("RCT") || node.cls.startsWith("React") -> "react-native"
        else -> "native"
    }

    private fun node(raw: RawViewNode): ViewNode = ViewNode(
        runtime = runtimeOf(raw),
        cls = raw.cls,
        text = if (raw.password) null else raw.text?.takeIf { it.isNotEmpty() },
        id = raw.id?.takeIf { it.isNotEmpty() },
        clickable = raw.clickable,
        bounds = raw.bounds,
        children = raw.children.map(::node),
    )
}
