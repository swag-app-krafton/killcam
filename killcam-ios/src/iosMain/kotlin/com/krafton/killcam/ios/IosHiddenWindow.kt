package com.krafton.killcam.ios

import platform.QuartzCore.CALayer
import platform.UIKit.UITextField
import platform.UIKit.UIView

/**
 * Whether the app keeps this window out of screenshots, as it does for a PIN. iOS has no flag for it as Android's
 * FLAG_SECURE: an app puts the window's layer inside a text field's, and while that field is set for secure entry the system
 * leaves the window out. So this looks for such a field around it. Killcam then takes nothing from the window either: no
 * frame, no view tree, and a touch without its position. Main thread only.
 */
internal fun UIView.isHiddenFromCapture(): Boolean {
    var around: CALayer? = layer.superlayer
    while (around != null) {
        if ((around.delegate as? UITextField)?.secureTextEntry == true) return true
        around = around.superlayer
    }
    return false
}
