package com.krafton.killcam.internal

import android.view.Window
import android.view.WindowManager

/**
 * Whether the app keeps this window out of screenshots (`FLAG_SECURE`), as it does for a PIN. Killcam then takes nothing
 * from it either: no frame, no view tree, and a touch without its position or the name of what was touched.
 */
internal fun Window.isHiddenFromCapture(): Boolean = attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0
