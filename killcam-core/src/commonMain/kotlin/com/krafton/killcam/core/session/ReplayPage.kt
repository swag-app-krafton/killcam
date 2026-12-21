package com.krafton.killcam.core.session

import com.krafton.killcam.core.platform.DashboardAssets
import kotlinx.io.Buffer
import kotlinx.io.Sink
import kotlinx.io.readString
import kotlinx.io.writeString

/**
 * `replay.html` in a bug bundle: the dashboard's Replay as one self-contained page (built by
 * `dashboard/vite.standalone.config.ts` into `killcam-replay/replay.html`), with the session's JSON written into
 * its data tag so it opens from a double-click, with no phone or server. Frames are read from `screenshots/` beside it.
 */
public object ReplayPage {
    private const val RESOURCE = "killcam-replay/replay.html"
    private const val TAG = """<script id="killcam-session" type="application/json"></script>"""
    private const val OPEN = """<script id="killcam-session" type="application/json">"""

    /** The built template, or null in a build where the dashboard has not been built. */
    public fun template(): String? =
        DashboardAssets.read(RESOURCE)?.decodeToString()

    /** True when [template] has the data tag exactly once, so [writeTo] and [render] can fill it. */
    public fun hasTag(template: String): Boolean {
        val at = template.indexOf(TAG)
        return at >= 0 && template.indexOf(TAG, at + TAG.length) < 0
    }

    /**
     * Writes [template] to [out] (UTF-8) with its data tag holding [bundleJson], and returns true; returns false,
     * writing nothing, unless [hasTag]. The JSON is escaped as it streams, so a session of tens of megabytes is not
     * copied again as one more string inside the host app's process. `<` and the two line separators go out as
     * `\u` escapes, which JSON reads back as the same text, so nothing a session holds (an HTML error page as a
     * response body, `<!--`) can end or confuse the tag. [out] is flushed, not closed.
     */
    public fun writeTo(template: String, bundleJson: String, out: Sink): Boolean {
        if (!hasTag(template)) return false
        val at = template.indexOf(TAG)
        out.writeString(template, 0, at)
        out.writeString(OPEN)
        var from = 0
        for (i in bundleJson.indices) {
            val escape = when (bundleJson[i]) {
                '<' -> "\\u003c"
                '\u2028' -> "\\u2028"
                '\u2029' -> "\\u2029"
                else -> continue
            }
            out.writeString(bundleJson, from, i)
            out.writeString(escape)
            from = i + 1
        }
        out.writeString(bundleJson, from, bundleJson.length)
        out.writeString("</script>")
        out.writeString(template, at + TAG.length, template.length)
        out.flush()
        return true
    }

    /** [template] with its data tag holding [bundleJson] (as [writeTo] writes it), or null unless [hasTag]. */
    public fun render(template: String, bundleJson: String): String? {
        val out = Buffer()
        return if (writeTo(template, bundleJson, out)) out.readString() else null
    }
}
