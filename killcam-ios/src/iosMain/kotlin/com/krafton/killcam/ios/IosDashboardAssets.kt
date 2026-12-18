@file:OptIn(kotlinx.cinterop.BetaInteropApi::class, kotlinx.cinterop.ExperimentalForeignApi::class)

package com.krafton.killcam.ios

import com.krafton.killcam.core.platform.AssetSource
import com.krafton.killcam.core.platform.DirectoryAssets
import kotlinx.io.files.Path
import platform.Foundation.NSBundle

/**
 * Where the dashboard's files are: `killcam-web/` and `killcam-replay/` sit at the root of the KillcamKit framework's
 * bundle (the packaging step copies them there).
 */
internal fun locateAssets(): AssetSource? {
    val framework = NSBundle.allFrameworks.filterIsInstance<NSBundle>().firstOrNull { it.bundleIdentifier == BUNDLE_ID }
    val root = framework?.resourcePath ?: return null
    return DirectoryAssets(Path(root))
}

internal const val BUNDLE_ID = "com.krafton.killcam.KillcamKit"
