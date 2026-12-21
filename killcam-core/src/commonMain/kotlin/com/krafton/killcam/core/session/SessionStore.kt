package com.krafton.killcam.core.session

import kotlinx.atomicfu.locks.synchronized
import kotlinx.atomicfu.locks.SynchronizedObject

import com.krafton.killcam.core.Ids
import com.krafton.killcam.core.KillcamJson
import com.krafton.killcam.core.model.SessionBundle
import com.krafton.killcam.core.model.SessionSummary
import com.krafton.killcam.core.store.JsonFile
import kotlinx.serialization.json.JsonObject
import com.krafton.killcam.core.util.StoreZipWriter
import com.krafton.killcam.core.util.child
import com.krafton.killcam.core.util.children
import com.krafton.killcam.core.util.copyTo
import com.krafton.killcam.core.util.delete
import com.krafton.killcam.core.util.deleteRecursively
import com.krafton.killcam.core.util.isDirectory
import com.krafton.killcam.core.util.isFile
import com.krafton.killcam.core.util.mkdirs
import com.krafton.killcam.core.util.readBytes
import com.krafton.killcam.core.util.writeBytes
import kotlinx.io.Buffer
import kotlinx.io.Sink
import kotlinx.io.files.Path
import kotlinx.io.readByteArray

/**
 * Session data on disk: `<root>/<sessionId>/screenshots/<id>.jpg`, plus
 * `session.json` (the full [SessionBundle]) and `summary.json` once a session
 * is saved, either by a tester or by the crash handler as the process dies.
 *
 * On startup, directories of earlier sessions that were never saved are
 * deleted: their screenshots belong to a run nobody asked to keep.
 */
public class SessionStore(
    private val root: Path,
    public val liveId: String,
    private val maxSaved: Int = 10,
    private val maxScreenshots: Int = 300,
) {
    private val lock = SynchronizedObject()
    private val liveShots = ArrayDeque<String>()

    init {
        root.mkdirs()
        shotsDir(liveId).mkdirs()
        prune()
    }

    private fun dirOf(id: String): Path = child(root, id)

    private fun shotsDir(id: String): Path = child(dirOf(id), "screenshots")

    private fun summaryFile(id: String) = JsonFile(child(dirOf(id), "summary.json"), SessionSummary.serializer())

    private fun bundleFile(id: String) = JsonFile(child(dirOf(id), "session.json"), SessionBundle.serializer())

    // ------------------------------------------------------ screenshots ----

    /** Stores a JPEG for the live session and returns its id; the oldest are dropped past the cap. */
    public fun saveScreenshot(jpeg: ByteArray): String {
        val id = Ids.next()
        child(shotsDir(liveId), "$id.jpg").writeBytes(jpeg)
        val evicted = synchronized(lock) {
            liveShots.addLast(id)
            buildList { while (liveShots.size > maxScreenshots) add(liveShots.removeFirst()) }
        }
        evicted.forEach { child(shotsDir(liveId), "$it.jpg").delete() }
        return id
    }

    public fun screenshot(sessionId: String, shotId: String): Path? {
        if (!Ids.isSafe(sessionId) || !Ids.isSafe(shotId)) return null
        return child(shotsDir(sessionId), "$shotId.jpg").takeIf { it.isFile() }
    }

    public fun screenshotCount(sessionId: String): Int =
        if (sessionId == liveId) synchronized(lock) { liveShots.size }
        else shotsDir(sessionId).children().size

    // --------------------------------------------------------- sessions ----

    /**
     * Persists [bundle] under its session id. For the live session (crash
     * path) that is the live directory itself; a manual save uses a new id and
     * copies the screenshots so the snapshot stays intact as the session goes on.
     */
    public fun save(bundle: SessionBundle) {
        val id = bundle.session.id
        require(Ids.isSafe(id)) { "Bad session id" }
        if (id != liveId) {
            val target = shotsDir(id).also { it.mkdirs() }
            val referenced = bundle.timeline.mapNotNull { it.screenshotId }.toSet()
            for (shot in referenced) {
                val source = child(shotsDir(liveId), "$shot.jpg")
                if (source.isFile()) source.copyTo(child(target, "$shot.jpg"))
            }
        }
        bundleFile(id).write(bundle)
        summaryFile(id).write(bundle.session)
    }

    public fun saved(): List<SessionSummary> =
        root.children()
            .filter { it.isDirectory() }
            .mapNotNull { summaryFile(it.name).read() }
            .sortedByDescending { it.startMs }

    public fun load(id: String): SessionBundle? =
        if (Ids.isSafe(id)) bundleFile(id).read() else null

    public fun delete(id: String): Boolean {
        if (!Ids.isSafe(id) || id == liveId) return false
        return dirOf(id).takeIf { it.isDirectory() }?.deleteRecursively() ?: false
    }

    /**
     * Writes a bug bundle zip: session.json, network.har, screenshots, a README for whoever receives it, and
     * replay.html, which plays the session offline (left out when the dashboard's replay page was not built into
     * this artifact). Each part is encoded and written in turn; the zip stores its entries uncompressed, so the writer needs no
     * working buffer beyond the part in hand (this runs inside the app being debugged).
     */
    public fun export(bundle: SessionBundle, har: JsonObject, out: Sink) {
        StoreZipWriter(out).use { zip ->
            zip.entry("session.json", KillcamJson.encodeToString(SessionBundle.serializer(), bundle).encodeToByteArray())

            // Frames the live session evicted are named by early events but have no file: replay.html must not name them.
            val kept = bundle.timeline.mapNotNull { it.screenshotId }.distinct().filter { screenshot(bundle.session.id, it) != null }.toSet()
            val replayTemplate = ReplayPage.template()?.takeIf(ReplayPage::hasTag)
            if (replayTemplate != null) {
                val shown = bundle.copy(timeline = bundle.timeline.map { if (it.screenshotId != null && it.screenshotId !in kept) it.copy(screenshotId = null) else it })
                val page = Buffer()
                ReplayPage.writeTo(replayTemplate, KillcamJson.encodeToString(SessionBundle.serializer(), shown), page)
                zip.entry("replay.html", page.readByteArray())
            }

            zip.entry("network.har", KillcamJson.encodeToString(JsonObject.serializer(), har).encodeToByteArray())

            for (shot in kept) {
                val file = screenshot(bundle.session.id, shot) ?: continue
                zip.entry("screenshots/$shot.jpg", file.readBytes())
            }

            zip.entry("README.txt", readme(bundle, hasReplay = replayTemplate != null).encodeToByteArray())
        }
    }

    private fun readme(bundle: SessionBundle, hasReplay: Boolean): String = buildString {
        appendLine("Killcam bug bundle")
        appendLine("==================")
        appendLine("App:      ${bundle.app.appName} ${bundle.app.versionName} (${bundle.app.versionCode}) ${bundle.app.buildType}")
        appendLine("Device:   ${bundle.app.deviceName}")
        appendLine("Session:  ${bundle.session.id} (${bundle.session.reason.name.lowercase()})")
        bundle.session.crash?.let { appendLine("Crash:    ${it.exception}: ${it.message ?: ""}") }
        appendLine()
        if (hasReplay) appendLine("replay.html    plays the session offline: unzip the whole bundle, then open it in a browser")
        appendLine("session.json   network calls, logs, crashes and the replay timeline")
        appendLine("network.har    open in Chrome DevTools, Charles or Proxyman")
        appendLine("screenshots/   frames referenced by timeline events (screenshotId)")
        appendLine()
        appendLine("This bundle holds request and response bodies and screenshots exactly as captured, including personal")
        appendLine("and payment data. Share it only with people who should see them.")
    }

    private fun prune() {
        val dirs = root.children().filter { it.isDirectory() && it.name != liveId }
        val (saved, unsaved) = dirs.partition { child(it, "summary.json").isFile() }
        unsaved.forEach { it.deleteRecursively() }
        saved.sortedByDescending { it.name }.drop(maxSaved).forEach { it.deleteRecursively() }
    }
}
