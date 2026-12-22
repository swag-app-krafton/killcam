package com.krafton.killcam.core.model

import kotlinx.serialization.Serializable

/** A node's bounds in the window, in pixels (Android) or points (iOS). */
@Serializable
public data class ViewBounds(val left: Int, val top: Int, val right: Int, val bottom: Int)

/**
 * One node as a platform reader saw it, before Killcam classifies it. [semantics] is true for a node taken from a
 * Compose view's accessibility semantics rather than from the view hierarchy. [password] marks a password or secure
 * text field, whose [text] the builder drops.
 */
public data class RawViewNode(
    val cls: String,
    val text: String? = null,
    val id: String? = null,
    val clickable: Boolean = false,
    val bounds: ViewBounds,
    val semantics: Boolean = false,
    val password: Boolean = false,
    val children: List<RawViewNode> = emptyList(),
)

/** What a reader returns: the foreground window's size and nodes. [secure] is true for a window hidden from capture. */
public data class RawViewSnapshot(
    val width: Int,
    val height: Int,
    val secure: Boolean = false,
    val root: RawViewNode? = null,
)

/** A node as the API serves it. [runtime] is `compose`, `react-native` or `native`. */
@Serializable
public data class ViewNode(
    val runtime: String,
    val cls: String,
    val text: String? = null,
    val id: String? = null,
    val clickable: Boolean = false,
    val bounds: ViewBounds,
    val children: List<ViewNode> = emptyList(),
)

/** The foreground window's tree. A secure window has [secure] true and no [root]. */
@Serializable
public data class ViewTree(
    val width: Int,
    val height: Int,
    val secure: Boolean = false,
    val root: ViewNode? = null,
)
