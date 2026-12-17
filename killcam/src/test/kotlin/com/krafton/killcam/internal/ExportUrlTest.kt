package com.krafton.killcam.internal

import com.krafton.killcam.internal.ui.sessionIdFromExportUrl
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/** The in-app window turns every WebView download into a share; the URL says which session was asked for (F-006). */
class ExportUrlTest {
    @Test
    fun aSavedSessionsExportNamesThatSession() {
        assertEquals(
            "20261216-101500-ab12-s1",
            sessionIdFromExportUrl("http://127.0.0.1:8090/api/sessions/20261216-101500-ab12-s1/export"),
        )
    }

    @Test
    fun theLiveSessionsExportIsNoSpecificSession() {
        assertNull(sessionIdFromExportUrl("http://127.0.0.1:8090/api/sessions/live/export?x=1"))
    }

    @Test
    fun anUnsafeIdNamesNothing() {
        assertNull(sessionIdFromExportUrl("http://127.0.0.1:8090/api/sessions/../export"))
        assertNull(sessionIdFromExportUrl("http://127.0.0.1:8090/api/sessions/a%2Fb/export"))
    }

    @Test
    fun otherDownloadsNameNothing() {
        assertNull(sessionIdFromExportUrl("http://127.0.0.1:8090/api/network.har"))
        assertNull(sessionIdFromExportUrl("http://127.0.0.1:8090/api/sessions/abc"))
    }
}
