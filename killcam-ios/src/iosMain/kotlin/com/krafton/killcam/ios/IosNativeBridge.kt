package com.krafton.killcam.ios

import kotlinx.serialization.json.JsonPrimitive

/**
 * `window.KillcamNative` for the in-app window, as Android's `addJavascriptInterface` offers it. A web view can only
 * message native code asynchronously, so each call is posted to the `killcam` handler, and `getConnection` (which the
 * dashboard reads synchronously) answers from a JSON string the native side keeps current.
 */
internal object NativeBridgeScript {
    const val HANDLER = "killcam"

    /** The script injected at document start; [connectionJson] is what `getConnection()` answers first. */
    fun source(connectionJson: String): String = """
        (function () {
          var post = function (fn, args) { window.webkit.messageHandlers.$HANDLER.postMessage({ fn: fn, args: args || [] }); };
          window.__killcamConnection = ${JsonPrimitive(connectionJson)};
          window.KillcamNative = {
            close: function () { post('close'); },
            shareBundle: function () { post('shareBundle'); },
            shareSession: function (id) { post('shareSession', [String(id)]); },
            getConnection: function () { return window.__killcamConnection; },
            setWifiSharing: function (on) { post('setWifiSharing', [!!on]); },
            copy: function (text) { post('copy', [String(text)]); },
            setChrome: function (background, light) { post('setChrome', [String(background), !!light]); }
          };
        })();
    """.trimIndent()

    /** Script that hands the page a newer connection and tells it, as Android's `notifyPage("connection")` does. */
    fun update(connectionJson: String): String =
        "window.__killcamConnection = ${JsonPrimitive(connectionJson)};" +
            "window.dispatchEvent(new CustomEvent('killcam-native', { detail: { type: 'connection' } }));"
}

/** What the page may ask the phone to do; one function per bridge method. */
internal class NativeCalls(
    private val close: () -> Unit,
    private val shareBundle: () -> Unit,
    private val shareSession: (String) -> Unit,
    private val setWifiSharing: (Boolean) -> Unit,
    private val copy: (String) -> Unit,
    private val setChrome: (String, Boolean) -> Unit,
) {
    /** Runs the call the page posted; false for a name or arguments it does not know. */
    fun dispatch(fn: String?, args: List<*>): Boolean {
        when (fn) {
            "close" -> close()
            "shareBundle" -> shareBundle()
            "shareSession" -> shareSession(args.firstOrNull() as? String ?: return false)
            "setWifiSharing" -> setWifiSharing(args.firstOrNull() as? Boolean ?: return false)
            "copy" -> copy(args.firstOrNull() as? String ?: return false)
            "setChrome" -> setChrome(args.getOrNull(0) as? String ?: return false, args.getOrNull(1) as? Boolean ?: false)
            else -> return false
        }
        return true
    }
}

/**
 * Only Killcam's own dashboard may load in the window: loopback on the agent's port. Another loopback service, such as
 * a Metro server, never gets `window.KillcamNative`.
 */
internal fun isDashboardUrl(scheme: String?, host: String?, port: Int?, agentPort: Int): Boolean =
    scheme == "about" || (scheme == "http" && (host == "127.0.0.1" || host == "localhost") && port == agentPort)
