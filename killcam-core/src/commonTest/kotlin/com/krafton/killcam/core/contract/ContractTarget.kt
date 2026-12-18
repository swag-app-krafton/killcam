package com.krafton.killcam.core.contract

import com.krafton.killcam.core.CoreConfig
import com.krafton.killcam.core.KillcamCore
import com.krafton.killcam.core.model.ActionResult
import com.krafton.killcam.core.model.InfoSection
import com.krafton.killcam.core.model.KeyValue
import com.krafton.killcam.core.model.TimelineEvent
import com.krafton.killcam.core.platform.ActionRegistry
import com.krafton.killcam.core.platform.DatabaseProvider
import com.krafton.killcam.core.platform.FilesProvider
import com.krafton.killcam.core.platform.KillcamPlatform
import com.krafton.killcam.core.platform.MmkvProvider
import com.krafton.killcam.core.platform.PrefsProvider
import com.krafton.killcam.core.platform.RemoteConfigProvider
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlin.random.Random

/**
 * A platform with none of the optional providers: what a host that integrates only the network, log and crash
 * streams looks like. The contract suite uses it to prove the not-integrated answers.
 */
internal class ContractPlatform(override val platform: String = "ios") : KillcamPlatform {
    override val appName = "Contract App"
    override val packageName = "com.example.contract"
    override val versionName = "1.2.3"
    override val versionCode = 123L
    override val buildType = "debug"
    override val deviceName = "Contract device"

    override fun infoSections() = listOf(InfoSection("Device", listOf(KeyValue("Model", "Contract"))))

    override val prefs: PrefsProvider? = null
    override val databases: DatabaseProvider? = null
    override val files: FilesProvider? = null
    override val mmkv: MmkvProvider? = null
    override val remoteConfig: RemoteConfigProvider? = null

    override suspend fun captureScreenshot(trigger: String): TimelineEvent? = null
    override suspend fun runAction(action: ActionRegistry.Registered) = ActionResult(ok = true, message = "ran ${action.info.label}")
    override suspend fun openDeepLink(uri: String) = ActionResult(ok = true, message = "opened $uri")
    override fun lanAddress(): String? = null
}

/** One running Killcam server on a scratch directory; [stop] removes the directory. */
internal class ContractTarget(platformName: String = "ios") {
    val dir: Path = Path(SystemTemporaryDirectory, "killcam-contract-${Random.nextLong().toULong()}")
        .also { SystemFileSystem.createDirectories(it) }
    val core: KillcamCore =
        KillcamCore(
            ContractPlatform(platformName),
            // Away from 8090, so a running dashboard or demo cannot answer for the suite.
            CoreConfig(dataDir = Path(dir, "killcam"), port = 19_000 + Random.nextInt(0, 900)),
        )
    val port: Int = core.start()
    val base: String get() = "http://127.0.0.1:$port"

    fun stop() {
        core.stop()
        runCatching { deleteTree(dir) }
    }

    private fun deleteTree(path: Path) {
        if (SystemFileSystem.metadataOrNull(path)?.isDirectory == true) {
            SystemFileSystem.list(path).forEach { deleteTree(it) }
        }
        SystemFileSystem.delete(path, mustExist = false)
    }
}
