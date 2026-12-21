package com.krafton.killcam.core

import com.krafton.killcam.core.model.NavStackEntry
import com.krafton.killcam.core.model.TimelineType
import com.krafton.killcam.core.store.KillcamStore
import com.krafton.killcam.core.store.StoreLimits
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class NavigationStackTest {
    private fun entry(id: String, path: String, renderer: String = "compose", presentation: String = "page") =
        NavStackEntry(id, path, renderer, presentation)

    private fun labels(store: KillcamStore) = store.timeline().filter { it.type == TimelineType.Navigation }.map { it.label }

    @Test
    fun recordsStartPushPopReplaceAndReset() { // SPEC-SWAGPAYAPP-0165/AC-2
        val store = KillcamStore("s", StoreLimits())
        val home = entry("0", "/tabs")
        val settings = entry("1", "/pay/settings", "react-native")
        val detail = entry("2", "/pay/detail")
        store.navigationStack(listOf(home))
        store.navigationStack(listOf(home, settings))
        store.navigationStack(listOf(home, settings, detail))
        store.navigationStack(listOf(home, settings))
        store.navigationStack(listOf(home, entry("3", "/pay/other")))
        store.navigationStack(listOf(entry("9", "/login")))
        assertEquals(
            listOf("start /tabs", "push /pay/settings", "push /pay/detail", "pop to /pay/settings", "replace with /pay/other", "reset to /login"),
            labels(store),
        )
    }

    @Test
    fun aRepeatOfTheSameStackIsDropped() { // SPEC-SWAGPAYAPP-0165/AC-1
        val store = KillcamStore("s", StoreLimits())
        val stack = listOf(entry("0", "/tabs"), entry("1", "/pay/settings", "react-native"))
        store.navigationStack(stack)
        assertNull(store.navigationStack(stack))
        assertEquals(1, labels(store).size)
    }

    @Test
    fun theEventCarriesTheWholeStackAsJson() { // SPEC-SWAGPAYAPP-0165/AC-1
        val store = KillcamStore("s", StoreLimits())
        val event = store.navigationStack(listOf(entry("0", "/tabs"), NavStackEntry("1", "/pay/settings", "react-native", "sheet", params = mapOf("from" to "home"))))!!
        val json = event.data["stack"]!!.jsonPrimitive.content
        assertTrue("react-native" in json && "\"from\"" in json && "sheet" in json, json)
        assertEquals(2, store.navigationStack.size)
    }
}
