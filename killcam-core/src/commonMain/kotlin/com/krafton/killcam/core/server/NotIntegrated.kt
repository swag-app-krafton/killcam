package com.krafton.killcam.core.server

import com.krafton.killcam.core.model.NotIntegrated

/** The panels that need a host-side provider. A panel without one answers [NotIntegrated], never a server error. */
internal enum class Panel(val id: String, val label: String, val iosCounterpart: String) {
    Prefs("prefs", "Preferences", "UserDefaults"),
    Db("db", "Databases", "SQLite files in the app container"),
    Files("files", "Files", "the app's sandbox folders"),
    Mmkv("mmkv", "MMKV", "MMKV stores"),
    RemoteConfig("remote-config", "Remote Config", "Firebase Remote Config"),
    ViewTree("viewtree", "View tree", "the key window's views"),
}

internal class NotIntegratedException(val panel: Panel) : Exception("${panel.id} is not integrated") {
    fun answer(platform: String): NotIntegrated = NotIntegrated(
        panel = panel.id,
        todo = if (platform == "ios") {
            "TODO: ${panel.label} is not integrated on iOS yet. Killcam will read ${panel.iosCounterpart} in a future release."
        } else {
            "TODO: this build does not give Killcam a ${panel.label} source. Register one when the app integrates Killcam."
        },
    )
}
