// Killcam for iOS: the one file an app compiles to enable it. It ships beside KillcamKit.xcframework and is compiled only
// in the configurations that carry Killcam, so the app's own code is the single line
//
//     #if SWAG_KILLCAM
//     Killcam.start()
//     #endif
//
// Everything else is wired from here: the dashboard server, and the app's network inspector, which this file
// implements and installs with `IosNetworkInspection` so each call the app sends passes through Killcam.
import Foundation
import KillcamKit
import SwagCore
import UIKit

enum Killcam {
    /// Starts Killcam once. Safe to call again; does nothing the second time.
    static func start() {
        guard KillcamIos.shared.start(buildType: buildType) else { return }
        // The app's own credential headers, so Killcam masks them without the app naming any.
        KillcamIos.shared.redactHeaders(names: Array(IosNetworkInspection.shared.credentialHeaders))
        IosNetworkInspection.shared.install(inspector: NetworkBridge())
    }

    /// The dashboard's address on the phone, for the Wi-Fi sharing screen and the logs.
    static var localURL: String? { KillcamIos.shared.localUrl }

    /// The Xcode configuration this build was made in: the app's four Killcam configurations each set one condition.
    private static var buildType: String {
        #if KILLCAM_Debug_Dev
        return "debugDev"
        #elseif KILLCAM_Debug_Uat
        return "debugUat"
        #elseif KILLCAM_ReleaseQA_Dev
        return "devReleaseQA"
        #elseif KILLCAM_ReleaseQA_Uat
        return "uatReleaseQA"
        #else
        return "unknown"
        #endif
    }
}

/// Forwards the app's network calls to Killcam's inspector: mocks, simulated network conditions, delays, breakpoints and
/// the Network panel's record. Types are named by module because both frameworks export a type called `InspectorDecision`.
private final class NetworkBridge: NSObject, SwagCore.NetworkInspector {
    var credentialHeaders: Set<String> { IosNetworkInspection.shared.credentialHeaders }

    func decide(request: SwagCore.InspectedRequest) async throws -> SwagCore.InspectorDecision {
        guard let inspector = KillcamIos.shared.inspector else {
            return SwagCore.InspectorDecisionProceed(token: nil, method: nil, url: nil, headers: nil, body: nil)
        }
        let body = request.body.flatMap { $0.data(using: .utf8) }
        let decision = try await inspector.decide(
            request: KillcamKit.InspectorRequest(method: request.method, url: request.url, headers: request.headers, body: body)
        )
        switch decision.kind {
        case "respond":
            return SwagCore.InspectorDecisionRespond(
                status: decision.status,
                headers: decision.headers,
                body: Self.text(decision.body) ?? ""
            )
        case "fail":
            return SwagCore.InspectorDecisionFail(fault: Self.fault(decision.failure))
        default:
            return SwagCore.InspectorDecisionProceed(
                token: decision.callId,
                method: decision.editedMethod,
                url: decision.editedUrl,
                headers: decision.editedHeaders,
                body: decision.editedBody.flatMap { Self.text($0) }
            )
        }
    }

    func record(exchange: SwagCore.InspectedExchange) {
        KillcamIos.shared.inspector?.record(
            exchange: KillcamKit.InspectorExchange(
                callId: exchange.token,
                status: exchange.status?.int32Value ?? 0,
                message: nil,
                protocol: nil,
                headers: exchange.headers,
                body: exchange.body.flatMap { $0.data(using: .utf8) },
                durationMs: exchange.durationMs,
                failure: exchange.failure
            )
        )
    }

    private static func text(_ data: Data?) -> String? {
        data.flatMap { String(data: $0, encoding: .utf8) ?? String(data: $0, encoding: .isoLatin1) }
    }

    private static func fault(_ name: String?) -> SwagCore.FaultKind {
        switch name {
        case "no_network": return .noNetwork
        case "connection_reset": return .connectionReset
        case "dns_failure": return .dnsFailure
        case "connection_refused": return .connectionRefused
        case "connect_timeout": return .connectTimeout
        case "ssl_handshake": return .sslHandshake
        case "network_switch": return .networkSwitch
        case "canceled": return .canceled
        default: return .timeout
        }
    }
}
