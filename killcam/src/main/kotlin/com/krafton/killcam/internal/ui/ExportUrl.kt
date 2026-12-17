package com.krafton.killcam.internal.ui

import com.krafton.killcam.core.Ids

private val EXPORT_PATH = Regex("""/api/sessions/([^/?#]+)/export(?:[?#].*)?$""")

/**
 * The saved session a WebView download asked for: the id in `/api/sessions/{id}/export`. Null for the live
 * session, for any other download, and for an id that is not a safe session id, so a caller shares the live session.
 */
internal fun sessionIdFromExportUrl(url: String): String? {
    val id = EXPORT_PATH.find(url)?.groupValues?.get(1) ?: return null
    return id.takeIf { it != "live" && Ids.isSafe(it) }
}
