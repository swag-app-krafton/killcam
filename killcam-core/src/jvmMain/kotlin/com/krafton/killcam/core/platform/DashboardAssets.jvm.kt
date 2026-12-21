package com.krafton.killcam.core.platform

internal actual val platformAssets: AssetSource = AssetSource { path ->
    DashboardAssets::class.java.classLoader.getResourceAsStream(path)?.use { it.readBytes() }
}
