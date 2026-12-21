@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package com.krafton.killcam.ios

import com.krafton.killcam.core.KillcamCore
import kotlinx.cinterop.useContents
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import platform.CoreGraphics.CGRectMake
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.UIKit.NSLayoutConstraint
import platform.UIKit.UIActivityViewController
import platform.UIKit.UIAlertAction
import platform.UIKit.UIAlertActionStyleDefault
import platform.UIKit.UIAlertController
import platform.UIKit.UIAlertControllerStyleAlert
import platform.UIKit.UIApplication
import platform.UIKit.UIColor
import platform.UIKit.UIPasteboard
import platform.UIKit.UISceneActivationStateForegroundActive
import platform.UIKit.UIScrollViewContentInsetAdjustmentBehavior
import platform.UIKit.UIViewController
import platform.UIKit.UIWindow
import platform.UIKit.UIWindowLevelAlert
import platform.UIKit.UIWindowScene
import platform.UIKit.systemBackgroundColor
import platform.WebKit.WKNavigationAction
import platform.WebKit.WKNavigationActionPolicy
import platform.WebKit.WKNavigationDelegateProtocol
import platform.WebKit.WKScriptMessage
import platform.WebKit.WKScriptMessageHandlerProtocol
import platform.WebKit.WKUserContentController
import platform.WebKit.WKUserScript
import platform.WebKit.WKUserScriptInjectionTime
import platform.WebKit.WKWebView
import platform.WebKit.WKWebViewConfiguration
import platform.darwin.NSObject

/** The foreground window scene, if the app has one yet (`Killcam.start()` runs in `App.init`, before any scene exists). */
internal fun foregroundScene(): UIWindowScene? =
    UIApplication.sharedApplication.connectedScenes.filterIsInstance<UIWindowScene>()
        .firstOrNull { it.activationState == UISceneActivationStateForegroundActive }

/**
 * The in-app window: a full-screen web view over the app, on the loopback dashboard (`/?embed=1`), with the native
 * bridge. It loads nothing else. Opened by shake or by the bubble.
 */
internal class IosInspectorWindow(private val core: KillcamCore, private val connection: () -> String) {
    private var window: UIWindow? = null
    private var web: WKWebView? = null
    private val scope = CoroutineScope(Dispatchers.Default)

    val isOpen: Boolean get() = window != null

    private val handler = object : NSObject(), WKScriptMessageHandlerProtocol {
        override fun userContentController(userContentController: WKUserContentController, didReceiveScriptMessage: WKScriptMessage) {
            val body = didReceiveScriptMessage.body as? Map<*, *> ?: return
            calls.dispatch(body["fn"] as? String, (body["args"] as? List<*>) ?: emptyList<Any>())
        }
    }

    private val navigation = object : NSObject(), WKNavigationDelegateProtocol {
        override fun webView(webView: WKWebView, decidePolicyForNavigationAction: WKNavigationAction, decisionHandler: (WKNavigationActionPolicy) -> Unit) {
            val url = decidePolicyForNavigationAction.request.URL
            val allowed = isDashboardUrl(url?.scheme, url?.host, url?.port?.intValue, core.port)
            decisionHandler(if (allowed) WKNavigationActionPolicy.WKNavigationActionPolicyAllow else WKNavigationActionPolicy.WKNavigationActionPolicyCancel)
        }
    }

    private val calls = NativeCalls(
        close = ::close,
        shareBundle = { share(null) },
        shareSession = { id -> share(id.takeIf { it != "live" }) },
        setWifiSharing = { on ->
            core.setWifiEnabled(on)
            web?.evaluateJavaScript(NativeBridgeScript.update(connection()), null)
        },
        copy = { UIPasteboard.generalPasteboard.string = it },
        setChrome = { background, _ -> parseHex(background)?.let { web?.superview?.backgroundColor = it } },
    )

    fun open(): Boolean {
        if (window != null) return true
        val scene = foregroundScene() ?: return false
        val config = WKWebViewConfiguration()
        config.userContentController.addScriptMessageHandler(handler, NativeBridgeScript.HANDLER)
        config.userContentController.addUserScript(
            WKUserScript(NativeBridgeScript.source(connection()), WKUserScriptInjectionTime.WKUserScriptInjectionTimeAtDocumentStart, true),
        )
        val controller = UIViewController(nibName = null, bundle = null)
        val view = controller.view
        // The web view stays inside the safe area, so the dashboard header (and its close button) never sits under the
        // notch, the status bar or the home indicator. The view behind it shows through those areas; setChrome recolours it
        // to the dashboard's own background.
        view.backgroundColor = UIColor.systemBackgroundColor
        val page = WKWebView(frame = view.bounds, configuration = config)
        page.navigationDelegate = navigation
        page.scrollView.contentInsetAdjustmentBehavior = UIScrollViewContentInsetAdjustmentBehavior.UIScrollViewContentInsetAdjustmentNever
        page.translatesAutoresizingMaskIntoConstraints = false
        view.addSubview(page)
        val guide = view.safeAreaLayoutGuide
        NSLayoutConstraint.activateConstraints(
            listOf(
                page.topAnchor.constraintEqualToAnchor(guide.topAnchor),
                page.bottomAnchor.constraintEqualToAnchor(guide.bottomAnchor),
                page.leadingAnchor.constraintEqualToAnchor(guide.leadingAnchor),
                page.trailingAnchor.constraintEqualToAnchor(guide.trailingAnchor),
            ),
        )
        val fresh = UIWindow(windowScene = scene)
        fresh.windowLevel = UIWindowLevelAlert + 1
        fresh.rootViewController = controller
        fresh.makeKeyAndVisible()
        web = page
        window = fresh
        page.loadRequest(platform.Foundation.NSURLRequest(NSURL(string = "http://127.0.0.1:${core.port}/?embed=1")))
        return true
    }

    fun close() {
        web?.configuration?.userContentController?.removeScriptMessageHandlerForName(NativeBridgeScript.HANDLER)
        window?.hidden = true
        window = null
        web = null
    }

    /** Zips the session (the live one when [sessionId] is null) and offers it to the share sheet. */
    private fun share(sessionId: String?) {
        scope.launch {
            val file = runCatching {
                val bundle = if (sessionId == null) core.liveBundle() else core.bundle(sessionId) ?: error("Session not found. It may have been deleted.")
                val path = Path(NSTemporaryDirectory().trimEnd('/') + "/killcam-share-${bundle.session.id}.zip")
                SystemFileSystem.sink(path).buffered().use { core.sessions.export(bundle, core.har(bundle), it) }
                path.toString()
            }
            withContext(Dispatchers.Main) {
                val host = window?.rootViewController
                file.onSuccess { path ->
                    val sheet = UIActivityViewController(activityItems = listOf(NSURL.fileURLWithPath(path)), applicationActivities = null)
                    // The zip holds the session as captured, so it is deleted as soon as the sheet is done with it.
                    sheet.completionWithItemsHandler = { _, _, _, _ -> NSFileManager.defaultManager.removeItemAtPath(path, null) }
                    host?.presentViewController(sheet, animated = true, completion = null)
                }.onFailure { error ->
                    val alert = UIAlertController.alertControllerWithTitle("Could not share", error.message ?: "Unknown error", UIAlertControllerStyleAlert)
                    alert.addAction(UIAlertAction.actionWithTitle("OK", UIAlertActionStyleDefault, null))
                    host?.presentViewController(alert, animated = true, completion = null)
                }
            }
        }
    }
}

internal fun parseHex(text: String): UIColor? {
    val hex = text.removePrefix("#")
    if (hex.length != 6) return null
    val value = hex.toLongOrNull(16) ?: return null
    return UIColor(
        red = ((value shr 16) and 0xFF) / 255.0,
        green = ((value shr 8) and 0xFF) / 255.0,
        blue = (value and 0xFF) / 255.0,
        alpha = 1.0,
    )
}

/** What `getConnection()` answers: the port, how to reach it over USB, and the Wi-Fi address and PIN while sharing. */
internal fun connectionJson(core: KillcamCore): String {
    val status = core.status(remote = false)
    return JsonObject(
        mapOf(
            "port" to JsonPrimitive(status.port),
            "usbCommand" to JsonPrimitive("iproxy ${status.port} ${status.port}"),
            "wifiEnabled" to JsonPrimitive(status.wifiEnabled),
            "wifiUrl" to (status.wifiUrl?.let { JsonPrimitive(it) } ?: JsonNull),
            "pin" to (if (status.wifiEnabled) JsonPrimitive(core.access.pin) else JsonNull),
        ),
    ).toString()
}
