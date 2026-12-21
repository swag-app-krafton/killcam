package com.krafton.killcam.ios

import com.krafton.killcam.core.contract.ApiContractSuite
import com.krafton.killcam.core.contract.ContractHost
import com.krafton.killcam.core.platform.DirectoryAssets
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.files.SystemTemporaryDirectory
import kotlin.random.Random

/**
 * SPEC-SWAGPAYAPP-0160/AC-3: the same contract suite that runs against the JVM core, run against the iOS agent in the
 * simulator. Each test gets a fresh data folder, so a stored setting never leaks into the next test.
 */
class IosApiContractTest : ApiContractSuite() {
    override val platforms: List<String> = listOf("ios")

    /** UserDefaults and the sandbox's files have sources; SQLite, MMKV and Remote Config have none on iOS. */
    override val panelsWithoutSource: Map<String, String> = mapOf(
        "/api/db" to "db",
        "/api/mmkv" to "mmkv",
        "/api/remote-config" to "remote-config",
    )

    override fun startHost(platform: String): ContractHost {
        KillcamIos.stop()
        val dir = Path(SystemTemporaryDirectory, "killcam-ios-contract-${Random.nextLong().toULong()}")
        SystemFileSystem.createDirectories(dir)
        check(KillcamIos.startWith(DirectoryAssets(Path(TEST_ASSETS_DIR)), dir)) { "the iOS agent did not start" }
        return object : ContractHost {
            override val port: Int = KillcamIos.port

            override fun stop() {
                KillcamIos.stop()
                runCatching { deleteTree(dir) }
            }
        }
    }

    private fun deleteTree(path: Path) {
        if (SystemFileSystem.metadataOrNull(path)?.isDirectory == true) SystemFileSystem.list(path).forEach { deleteTree(it) }
        SystemFileSystem.delete(path, mustExist = false)
    }
}
