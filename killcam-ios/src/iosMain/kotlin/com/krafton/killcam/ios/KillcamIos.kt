@file:OptIn(kotlinx.cinterop.BetaInteropApi::class, kotlinx.cinterop.ExperimentalForeignApi::class)

package com.krafton.killcam.ios

import com.krafton.killcam.core.CoreConfig
import com.krafton.killcam.core.KillcamCore
import com.krafton.killcam.core.platform.AssetSource
import com.krafton.killcam.core.platform.DashboardAssets
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSLog
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask

/**
 * Killcam on iOS. [start] builds the core with an iOS platform and serves the dashboard on 127.0.0.1:8090 (the next
 * free port if taken). It takes no arguments: the app's name, version and build come from its bundle. A second call
 * does nothing. Swift reaches this through the `Killcam` facade that ships beside the framework.
 */
public object KillcamIos {
    private val lock = SynchronizedObject()
    private var running: KillcamCore? = null

    public val isInstalled: Boolean get() = synchronized(lock) { running != null }

    /** The port the dashboard answers on, or 0 before [start]. */
    public val port: Int get() = synchronized(lock) { running?.port ?: 0 }

    /** `http://127.0.0.1:<port>`, or null before [start]. */
    public val localUrl: String? get() = port.takeIf { it != 0 }?.let { "http://127.0.0.1:$it" }

    /** Starts Killcam. Returns false, and logs why, if the server could not start. */
    public fun start(): Boolean = startWith(locateAssets())

    /** [start] with the dashboard's files (and optionally the data folder) given; tests use it, since a test binary has no framework bundle to read them from. */
    internal fun startWith(assets: AssetSource?, dataDir: Path? = null): Boolean = synchronized(lock) {
        if (running != null) return true
        val platform = IosPlatform()
        val core = KillcamCore(platform, CoreConfig(dataDir = dataDir ?: dataDirectory()))
        platform.core = core
        assets?.let { DashboardAssets.source = it }
        try {
            core.start()
        } catch (e: Exception) {
            NSLog("Killcam: could not start: %s", e.message ?: e.toString())
            return false
        }
        running = core
        true
    }

    /** Stops the server; mainly for tests. */
    public fun stop() {
        synchronized(lock) {
            running?.stop()
            running = null
        }
    }

    /** Killcam's private folder inside Application Support: sessions, mocks and the flag overrides live there. */
    private fun dataDirectory(): Path {
        val base = (NSFileManager.defaultManager.URLsForDirectory(NSApplicationSupportDirectory, NSUserDomainMask).firstOrNull() as? NSURL)
            ?.path ?: error("No Application Support directory")
        return Path(base, "killcam").also { SystemFileSystem.createDirectories(it) }
    }
}
