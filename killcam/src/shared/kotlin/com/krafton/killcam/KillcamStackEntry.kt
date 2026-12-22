package com.krafton.killcam

/**
 * One screen on the app's navigation stack, for [Killcam.navigationStack] (the dashboard's stack viewer).
 *
 * @property id unique per entry, so two entries with one [path] stay apart.
 * @property path the screen's address or name, e.g. `/pay/settings`.
 * @property renderer the runtime that draws it: `"compose"` or `"react-native"` (any other word is shown as it is).
 * @property presentation `"page"` or `"sheet"`.
 * @property params shown in the viewer exactly as given: nothing is masked.
 */
public data class KillcamStackEntry @JvmOverloads constructor(
    val id: String,
    val path: String,
    val renderer: String,
    val presentation: String = "page",
    val title: String? = null,
    val tab: String? = null,
    val params: Map<String, String> = emptyMap(),
)
