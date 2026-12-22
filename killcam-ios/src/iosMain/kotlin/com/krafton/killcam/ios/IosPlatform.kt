@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package com.krafton.killcam.ios

import com.krafton.killcam.core.KillcamCore
import com.krafton.killcam.core.model.ActionResult
import com.krafton.killcam.core.model.InfoSection
import com.krafton.killcam.core.model.KeyValue
import com.krafton.killcam.core.model.TimelineEvent
import com.krafton.killcam.core.model.TimelineType
import com.krafton.killcam.core.platform.ActionRegistry
import com.krafton.killcam.core.platform.DatabaseProvider
import com.krafton.killcam.core.platform.FilesProvider
import com.krafton.killcam.core.platform.KillcamPlatform
import com.krafton.killcam.core.platform.MmkvProvider
import com.krafton.killcam.core.platform.PrefsProvider
import com.krafton.killcam.core.platform.RemoteConfigProvider
import kotlinx.cinterop.useContents
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import platform.Foundation.NSBundle
import platform.Foundation.NSLocale
import platform.Foundation.NSTimeZone
import platform.Foundation.NSURL
import platform.Foundation.currentLocale
import platform.Foundation.localeIdentifier
import platform.Foundation.localTimeZone
import platform.UIKit.UIApplication
import platform.UIKit.UIDevice
import platform.UIKit.UIScreen
import kotlin.coroutines.resume

/**
 * What the core needs from an iPhone: the app's name, bundle id and version from its main bundle, the device, and the
 * run-time actions. Sources for the storage panels and screenshots are added as they are built; until then those
 * answers stay null and the dashboard shows the panel as not integrated.
 */
internal class IosPlatform(private val main: CoroutineDispatcher = Dispatchers.Main, buildTypeName: String? = null) : KillcamPlatform {
    lateinit var core: KillcamCore

    private fun plist(key: String): String? = NSBundle.mainBundle.objectForInfoDictionaryKey(key) as? String

    override val platform: String = "ios"
    override val appName: String = plist("CFBundleDisplayName") ?: plist("CFBundleName") ?: "App"
    override val packageName: String = NSBundle.mainBundle.bundleIdentifier ?: "unknown"
    override val versionName: String = plist("CFBundleShortVersionString") ?: "0"
    override val versionCode: Long = plist("CFBundleVersion")?.toLongOrNull() ?: 0L

    /** What the app named (`start(buildType:)`, from the Xcode configuration), else its Info.plist's `KillcamBuildType`; else unnamed. */
    override val buildType: String = buildTypeName ?: plist("KillcamBuildType") ?: "unknown"

    override val deviceName: String = UIDevice.currentDevice.let { "${it.model} · iOS ${it.systemVersion}" }

    override fun infoSections(): List<InfoSection> {
        val device = UIDevice.currentDevice
        val (width, height) = UIScreen.mainScreen.bounds.useContents { size.width to size.height }
        return listOf(
            InfoSection(
                "Device",
                listOf(
                    KeyValue("Model", device.model),
                    KeyValue("System", "${device.systemName} ${device.systemVersion}"),
                    KeyValue("Screen", "${width.toInt()} × ${height.toInt()} pt, scale ${UIScreen.mainScreen.scale.toInt()}×"),
                    KeyValue("Locale", NSLocale.currentLocale.localeIdentifier),
                    KeyValue("Time zone", NSTimeZone.localTimeZone.name),
                ),
            ),
            InfoSection(
                "App",
                listOf(
                    KeyValue("Bundle id", packageName),
                    KeyValue("Version", "$versionName ($versionCode)"),
                ),
            ),
        )
    }

    override val viewTree: com.krafton.killcam.core.platform.ViewTreeProvider = IosViewTree(main) { screenCapture != null }

    override val prefs: PrefsProvider? = IosPrefsProvider()
    override val databases: DatabaseProvider? = null
    override val files: FilesProvider? = iosFilesProvider()
    override val mmkv: MmkvProvider? = null
    override val remoteConfig: RemoteConfigProvider? = null

    /** Set once the in-app UI exists; without it (headless tests) there is no window to capture. */
    @kotlin.concurrent.Volatile internal var screenCapture: IosScreenCapture? = null

    override suspend fun captureScreenshot(trigger: String): TimelineEvent? {
        val capture = screenCapture ?: return null
        return withContext(main) { capture.capture(trigger) }
    }

    override suspend fun runAction(action: ActionRegistry.Registered): ActionResult = withContext(main) {
        val result = core.actions.invoke(action.info.id)
        core.store.timeline(TimelineType.Custom, "Action: ${action.info.label}")
        result
    }

    override suspend fun openDeepLink(uri: String): ActionResult = withContext(main) {
        val url = NSURL.URLWithString(uri) ?: return@withContext ActionResult(false, "Not a valid link: $uri")
        val opened = suspendCancellableCoroutine { continuation ->
            UIApplication.sharedApplication.openURL(url, emptyMap<Any?, Any?>()) { ok -> continuation.resume(ok) }
        }
        if (opened) {
            core.store.timeline(TimelineType.Custom, "Deep link: $uri")
            ActionResult(true, "Opened $uri")
        } else {
            ActionResult(false, "Nothing on this device opens $uri")
        }
    }

    /** The phone's Wi-Fi IPv4 address (`en0`, else another `en*`), or null off Wi-Fi: what a laptop on the same network opens. */
    override fun lanAddress(): String? = IosNetworkAddress.wifiIpv4()
}
