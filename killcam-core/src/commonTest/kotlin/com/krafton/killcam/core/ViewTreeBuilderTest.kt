package com.krafton.killcam.core

import com.krafton.killcam.core.model.RawViewNode
import com.krafton.killcam.core.model.RawViewSnapshot
import com.krafton.killcam.core.model.ViewBounds
import com.krafton.killcam.core.viewtree.ViewTreeBuilder
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ViewTreeBuilderTest {
    private val box = ViewBounds(0, 0, 100, 100)

    private fun node(cls: String, vararg children: RawViewNode, semantics: Boolean = false, text: String? = null, password: Boolean = false) =
        RawViewNode(cls = cls, text = text, bounds = box, semantics = semantics, password = password, children = children.toList())

    /** SPEC-SWAGPAYAPP-0166/AC-2 */
    @Test
    fun classifiesEachNodeByItsDescriptionAlone() {
        val tree = ViewTreeBuilder.build(
            RawViewSnapshot(
                1080, 2400,
                root = node(
                    "android.widget.FrameLayout",
                    node("com.facebook.react.views.view.ReactViewGroup"),
                    node("androidx.compose.ui.platform.AndroidComposeView", node("Button", semantics = true, text = "Pay")),
                    node("RCTView"),
                    node("UIView"),
                ),
            ),
        )
        val root = assertNotNull(tree.root)
        assertEquals("native", root.runtime)
        assertEquals(listOf("react-native", "compose", "react-native", "native"), root.children.map { it.runtime })
        // A Compose view's semantics nodes stay its children.
        val composeView = root.children[1]
        assertEquals(1, composeView.children.size)
        assertEquals("compose", composeView.children[0].runtime)
        assertEquals("Pay", composeView.children[0].text)
    }

    /** SPEC-SWAGPAYAPP-0166/AC-3 */
    @Test
    fun aSecureWindowHasNoNodes() {
        val tree = ViewTreeBuilder.build(RawViewSnapshot(1080, 2400, secure = true, root = node("android.widget.FrameLayout", text = "123456")))
        assertTrue(tree.secure)
        assertNull(tree.root)
    }

    /** SPEC-SWAGPAYAPP-0166/AC-3 */
    @Test
    fun aPasswordFieldKeepsItsBoundsButNeverItsText() {
        val tree = ViewTreeBuilder.build(
            RawViewSnapshot(1080, 2400, root = node("android.widget.FrameLayout", node("android.widget.EditText", text = "hunter2", password = true))),
        )
        val field = assertNotNull(tree.root).children.single()
        assertNull(field.text)
        assertEquals(box, field.bounds)
    }
}
