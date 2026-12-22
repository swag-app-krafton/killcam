package com.krafton.killcam

import android.os.Handler
import android.os.Looper
import android.widget.LinearLayout
import androidx.compose.ui.platform.AndroidComposeView
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.ext.junit.rules.ActivityScenarioRule
import com.facebook.react.views.view.ReactViewGroup
import com.krafton.killcam.core.model.ViewNode
import com.krafton.killcam.core.viewtree.ViewTreeBuilder
import com.krafton.killcam.internal.AndroidViewTree
import kotlinx.coroutines.runBlocking
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@RunWith(AndroidJUnit4::class)
class ViewTreeReaderTest {
    @get:Rule
    val scenario = ActivityScenarioRule(TestActivity::class.java)

    private fun flatten(node: ViewNode?): List<ViewNode> =
        if (node == null) emptyList() else listOf(node) + node.children.flatMap(::flatten)

    /** SPEC-SWAGPAYAPP-0166/AC-7 */
    @Test
    fun aWindowWithAComposeViewAndAReactNativeViewYieldsANodeOfEachRuntime() {
        lateinit var activity: TestActivity
        scenario.scenario.onActivity { a ->
            activity = a
            val column = LinearLayout(a).apply { orientation = LinearLayout.VERTICAL }
            column.addView(ReactViewGroup(a), LinearLayout.LayoutParams(300, 200))
            column.addView(AndroidComposeView(a), LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 300))
            a.setContentView(column)
        }

        val snapshot = runBlocking { AndroidViewTree({ activity }, Handler(Looper.getMainLooper())).read() }
        val nodes = flatten(ViewTreeBuilder.build(assertNotNull(snapshot)).root)

        val reactNative = nodes.firstOrNull { it.runtime == "react-native" }
        assertNotNull(reactNative, "a react-native node")
        assertTrue(reactNative.bounds.right > reactNative.bounds.left, "react-native bounds")

        val compose = nodes.firstOrNull { it.runtime == "compose" && it.text == "Pay now" }
        assertNotNull(compose, "a compose node with the text; got ${nodes.map { it.runtime + ':' + it.cls + ':' + it.text }}")
        assertTrue(compose.clickable)
        assertTrue(compose.bounds.right > compose.bounds.left, "compose bounds")
    }
}
