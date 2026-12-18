// Killcam for iOS: the one file an app compiles to enable it. It ships beside KillcamKit.xcframework and is added to the
// app's target only in the configurations that carry Killcam, so the app's own code is the single line
//
//     #if SWAG_KILLCAM
//     Killcam.start()
//     #endif
//
// Everything else (the log, the shake, the in-app window, the network inspector) is wired from here.
import Foundation
import KillcamKit
import UIKit

enum Killcam {
    /// Starts Killcam once. Safe to call again; does nothing the second time.
    static func start() {
        guard KillcamIos.shared.start() else { return }
    }

    /// The dashboard's address on the phone, for the Wi-Fi sharing screen and the logs.
    static var localURL: String? { KillcamIos.shared.localUrl }
}
