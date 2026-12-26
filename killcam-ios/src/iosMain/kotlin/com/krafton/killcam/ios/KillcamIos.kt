@file:OptIn(kotlinx.cinterop.BetaInteropApi::class, kotlinx.cinterop.ExperimentalForeignApi::class)

package com.krafton.killcam.ios

import com.krafton.killcam.core.CoreConfig
import com.krafton.killcam.core.KillcamCore
import com.krafton.killcam.core.endpoints.EndpointRegistry
import com.krafton.killcam.core.flags.FlagChangeListener
import com.krafton.killcam.core.flags.FlagRegistry
import com.krafton.killcam.core.model.EndpointInput
import com.krafton.killcam.core.model.FlagType
import com.krafton.killcam.core.model.LogKind
import com.krafton.killcam.core.model.LogLevel
import com.krafton.killcam.core.model.MatchType
import com.krafton.killcam.core.model.NavStackEntry
import com.krafton.killcam.core.model.TimelineType
import com.krafton.killcam.core.net.SdkCalls
import com.krafton.killcam.core.platform.ActionRegistry
import com.krafton.killcam.core.platform.AssetSource
import com.krafton.killcam.core.platform.DashboardAssets
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.atomicfu.locks.synchronized
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import platform.Foundation.NSApplicationSupportDirectory
import platform.Foundation.NSFileManager
import platform.Foundation.NSLog
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask

private val DEFAULT_REDACTED = setOf("authorization", "proxy-authorization", "cookie", "set-cookie")

/** How loud a log line is; the dashboard's Logs panel filters by it. */
public enum class KillcamIosLevel { Verbose, Debug, Info, Warn, Error }

/** One screen of the app's navigation stack, as the Stack viewer shows it (the iOS twin of Android's `KillcamStackEntry`). */
public class KillcamIosStackEntry(
    public val id: String,
    public val path: String,
    public val renderer: String,
    public val presentation: String,
    public val title: String?,
    public val tab: String?,
    public val params: Map<String, String>,
)

/**
 * Killcam on iOS. [start] builds the core with an iOS platform and serves the dashboard on 127.0.0.1:8090 (the next
 * free port if taken). It takes no arguments: the app's name, version and build come from its bundle. A second call
 * does nothing. Swift reaches this through the `Killcam` facade that ships beside the framework.
 *
 * Everything below is optional. The registries (flags, actions, endpoints) and [setInfo] work before [start], like
 * Android's, and the log, timeline and call-record functions do nothing until Killcam runs.
 */
public object KillcamIos {
    private val lock = SynchronizedObject()
    private var running: KillcamCore? = null
    private var redacted: Set<String> = DEFAULT_REDACTED
    private var secretKeys: Set<String> = emptySet()
    private var flags = FlagRegistry()
    private var actions = ActionRegistry()
    private var endpoints = EndpointRegistry()
    private val pendingInfo = LinkedHashMap<String, String>()
    private val flagListeners = LinkedHashMap<Any, FlagChangeListener>()

    private var trigger: IosTrigger? = null
    private var touches: IosTouchTracker? = null

    private val core: KillcamCore? get() = synchronized(lock) { running }

    public val isInstalled: Boolean get() = core != null

    /** The port the dashboard answers on, or 0 before [start]. */
    public val port: Int get() = core?.port ?: 0

    /** `http://127.0.0.1:<port>`, or null before [start]. */
    public val localUrl: String? get() = port.takeIf { it != 0 }?.let { "http://127.0.0.1:$it" }

    /** Starts Killcam. Returns false, and logs why, if the server could not start. */
    public fun start(): Boolean = startWith(locateAssets(), withUi = true)

    /** [start], naming the build the dashboard shows (the Xcode configuration, as `devDebug` names an Android build). */
    public fun start(buildType: String): Boolean = startWith(locateAssets(), buildType = buildType, withUi = true)

    /** [start] with the dashboard's files (and optionally the data folder) given; tests use it, since a test binary has no framework bundle to read them from. */
    internal fun startWith(assets: AssetSource?, dataDir: Path? = null, main: CoroutineDispatcher = Dispatchers.Main, buildType: String? = null, withUi: Boolean = false, port: Int? = null): Boolean = synchronized(lock) {
        if (running != null) return true
        val platform = IosPlatform(main, buildType)
        val core = KillcamCore(platform, (dataDir ?: dataDirectory()).let { dir -> port?.let { CoreConfig(dataDir = dir, port = it) } ?: CoreConfig(dataDir = dir) }, flags = flags, actions = actions, endpoints = endpoints)
        platform.core = core
        core.secrets.name(secretKeys)
        pendingInfo.forEach { (key, value) -> core.extras[key] = value }
        assets?.let { DashboardAssets.source = it }
        try {
            core.start()
        } catch (e: Exception) {
            // No varargs: Kotlin/Native does not bridge a String through C varargs.
            NSLog("Killcam: could not start: " + (e.message ?: e.toString()).replace("%", "%%"))
            return false
        }
        running = core
        if (withUi) {
            val capture = IosScreenCapture(core).also { platform.screenCapture = it }
            touches = IosTouchTracker(core, capture).also { it.start() }
            trigger = IosTrigger(core) { mark("Bubble") }.also { it.start() }
            IosCrashHandler.install()
        }
        true
    }

    /** Stops the server and forgets what the app registered; for tests, since an app starts Killcam once per launch. */
    public fun stop() {
        synchronized(lock) {
            trigger?.stop()
            trigger = null
            touches?.stop()
            touches = null
            running?.stop()
            running = null
            flags = FlagRegistry()
            actions = ActionRegistry()
            endpoints = EndpointRegistry()
            secretKeys = emptySet()
            pendingInfo.clear()
            flagListeners.clear()
        }
    }

    // ------------------------------------------------------------------ network --

    /** A fatal error as the crash handler reports it: recorded, and the session written to disk before the app ends. */
    internal fun fatal(type: String, message: String?, stackTrace: String?) {
        core?.onFatalError(type, message, stackTrace, "main")
    }

    /** Opens the in-app window now, as a shake or the bubble does. False before [start] or while the app has no foreground scene. */
    public fun open(): Boolean = trigger?.window?.open() ?: false

    /** Closes the in-app window. */
    public fun close() {
        trigger?.window?.close()
    }

    /** Header names whose values Killcam masks before storing a call, besides the credentials it masks always. */
    public fun redactHeaders(names: Collection<String>) {
        synchronized(lock) { redacted = DEFAULT_REDACTED + names.map { it.lowercase() } }
    }

    /**
     * MMKV and `UserDefaults` keys whose values Killcam never shows, such as the one a PIN is stored under: hidden in the
     * panels and in everything recorded, and a file that holds one (the MMKV file itself) is not served. Works before [start].
     */
    public fun redactKeys(names: Collection<String>) {
        synchronized(lock) {
            secretKeys = names.toSet()
            running?.secrets?.name(secretKeys)
        }
    }

    private fun currentRedacted(): Set<String> = synchronized(lock) { redacted }

    /** What the app's network layer calls to be mocked, delayed, failed or paused, and to record each call. Null before [start]. */
    public val inspector: KillcamInspector? get() = core?.let { KillcamInspector(it, ::currentRedacted) }

    /**
     * A call made outside the app's network client (a vendor SDK on its own session), listed under Network with method
     * `SDK`, URL `sdk://<source>/<name>`, [request] as its JSON body, [response] as the response body and [outcome] as the
     * status text. Call it once the call has finished; it ended now and took [durationMs]. Mocks, simulated conditions
     * and repeat never apply to it.
     */
    public fun recordCall(
        source: String,
        name: String,
        request: Map<String, String?>,
        response: String?,
        outcome: String,
        durationMs: Long,
        failed: Boolean,
    ) {
        val core = core ?: return
        SdkCalls.record(core.store, source, name, request, response, outcome, durationMs, failed)
    }

    // --------------------------------------------------------------------- logs --

    public fun log(level: KillcamIosLevel, tag: String, message: String) {
        core?.store?.log(level.toCore(), tag, message, kind = LogKind.Log)
    }

    /** A log line with attributes, shown beside it. */
    public fun log(level: KillcamIosLevel, tag: String, message: String, attributes: Map<String, String>) {
        core?.store?.log(level.toCore(), tag, message, kind = LogKind.Log, attributes = attributes)
    }

    /** An analytics event, shown in Logs (kind "event"). */
    public fun event(name: String, properties: Map<String, String>) {
        core?.store?.log(LogLevel.Info, "event", name, kind = LogKind.Event, attributes = properties)
    }

    /** An error that is not a Kotlin exception (a Swift error, a JavaScript error), listed under Crashes as non-fatal unless [fatal]. */
    public fun recordError(type: String, message: String?, stackTrace: String?, fatal: Boolean) {
        core?.recordError(type, message, stackTrace, fatal)
    }

    // ----------------------------------------------------------------- timeline --

    /** The screen the user is now on; the replay and the Network panel group by it. */
    public fun screen(name: String, properties: Map<String, String>) {
        val core = core ?: return
        if (name == core.store.currentScreen) return
        core.store.timeline(TimelineType.Screen, name, properties.toJson())
        // The frame once the new screen has drawn.
        val capture = (core.platform as? IosPlatform)?.screenCapture ?: return
        platform.darwin.dispatch_after(
            platform.darwin.dispatch_time(platform.darwin.DISPATCH_TIME_NOW, 400_000_000L),
            platform.darwin.dispatch_get_main_queue(),
        ) { capture.capture("screen") }
    }

    /**
     * The app's whole navigation stack, bottom first, reported on every change (a repeat of the same stack is dropped).
     * Feeds the Stack tab and the replay, and the top entry becomes the current screen.
     */
    public fun navigationStack(entries: List<KillcamIosStackEntry>) {
        val core = core ?: return
        core.store.navigationStack(
            entries.map { NavStackEntry(it.id, it.path, it.renderer, it.presentation, it.title, it.tab, it.params) },
        )
        entries.lastOrNull()?.let { screen(it.path, emptyMap()) }
    }

    /** A custom replay marker, such as "deeplink: swag://pay". */
    public fun timeline(label: String, properties: Map<String, String>) {
        core?.store?.timeline(TimelineType.Custom, label, properties.toJson())
    }

    /** Bookmarks this moment in the replay. */
    public fun mark(label: String) {
        core?.store?.timeline(TimelineType.Mark, label)
    }

    /** A row in the dashboard's Device panel, such as `setInfo("Environment", "staging")`. Null removes it. */
    public fun setInfo(key: String, value: String?) {
        synchronized(lock) { if (value == null) pendingInfo.remove(key) else pendingInfo[key] = value }
        val extras = core?.extras ?: return
        if (value == null) extras.remove(key) else extras[key] = value
    }

    // -------------------------------------------------------------------- flags --

    /** Declares a boolean flag and returns its effective value (override, else remote, else default). */
    public fun booleanFlag(key: String, default: Boolean, description: String?, group: String?): Boolean =
        flags.register(key, FlagType.Boolean, default.toString(), description, group).toBooleanStrictOrNull() ?: default

    public fun stringFlag(key: String, default: String, description: String?, group: String?): String =
        flags.register(key, FlagType.String, default, description, group)

    public fun intFlag(key: String, default: Int, description: String?, group: String?): Int =
        flags.register(key, FlagType.Int, default.toString(), description, group).toIntOrNull() ?: default

    public fun doubleFlag(key: String, default: Double, description: String?, group: String?): Double =
        flags.register(key, FlagType.Double, default.toString(), description, group).toDoubleOrNull() ?: default

    /** A JSON-valued flag, returned as its JSON text. */
    public fun jsonFlag(key: String, default: String, description: String?, group: String?): String =
        flags.register(key, FlagType.Json, default, description, group)

    /** Pushes the value from the app's real flag source. Null clears it. */
    public fun setRemoteFlag(key: String, value: String?) {
        flags.setRemote(key, value)
    }

    /** Called with the key whenever a tester changes a flag in the dashboard. Returns a token for [removeFlagListener]. */
    public fun addFlagListener(listener: (String) -> Unit): Any {
        val adapter = FlagChangeListener { listener(it) }
        val token = Any()
        synchronized(lock) { flagListeners[token] = adapter }
        flags.addListener(adapter)
        return token
    }

    public fun removeFlagListener(token: Any) {
        synchronized(lock) { flagListeners.remove(token) }?.let(flags::removeListener)
    }

    // ------------------------------------------------------ actions, endpoints --

    /** A button in the dashboard's Actions panel. [action] runs on the main thread and may return a message for the tester. */
    public fun registerAction(label: String, description: String?, group: String?, action: () -> String?) {
        actions.register(label, description, group, action)
    }

    /**
     * Adds an endpoint to the catalogue testers pick from ("/page/fetch"), so mock rules, failures and breakpoints can
     * target it by name. [urlPattern] defaults to [key], matched as "URL contains".
     */
    public fun registerEndpoint(key: String, method: String?, name: String?, group: String?, description: String?, urlPattern: String?) {
        endpoints.register(
            EndpointInput(key = key, name = name, method = method, urlPattern = urlPattern, matchType = MatchType.Contains, group = group, description = description),
        )
    }

    // ---------------------------------------------------------------- internals --

    private fun KillcamIosLevel.toCore(): LogLevel = when (this) {
        KillcamIosLevel.Verbose -> LogLevel.Verbose
        KillcamIosLevel.Debug -> LogLevel.Debug
        KillcamIosLevel.Info -> LogLevel.Info
        KillcamIosLevel.Warn -> LogLevel.Warn
        KillcamIosLevel.Error -> LogLevel.Error
    }

    private fun Map<String, String>.toJson(): JsonObject = JsonObject(mapValues { JsonPrimitive(it.value) })

    /** Killcam's private folder inside Application Support: sessions, mocks and the flag overrides live there. */
    private fun dataDirectory(): Path {
        val base = (NSFileManager.defaultManager.URLsForDirectory(NSApplicationSupportDirectory, NSUserDomainMask).firstOrNull() as? NSURL)
            ?.path ?: error("No Application Support directory")
        return Path(base, "killcam").also { SystemFileSystem.createDirectories(it) }
    }
}
