@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package com.krafton.killcam.ios

import com.krafton.killcam.core.KillcamCore
import com.krafton.killcam.core.mock.NetworkConditionsEngine
import com.krafton.killcam.core.model.BreakOn
import com.krafton.killcam.core.model.BreakStage
import com.krafton.killcam.core.model.Header
import com.krafton.killcam.core.model.HttpBody
import com.krafton.killcam.core.model.MockAction
import com.krafton.killcam.core.model.MockFailure
import com.krafton.killcam.core.model.PausedCall
import com.krafton.killcam.core.model.ResumeAction
import com.krafton.killcam.core.net.Bodies
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import platform.Foundation.NSData

/** A request the app is about to send, as plain values. */
public class InspectorRequest(
    public val method: String,
    public val url: String,
    public val headers: Map<String, String>,
    public val body: NSData?,
)

/**
 * What to do with the call. [kind] is `proceed` (send it; the `edited…` fields hold a tester's changes made at a
 * breakpoint), `respond` (answer with [status], [headers] and [body] without sending) or `fail` (raise [failure], one of
 * `timeout`, `no_network`, `connection_reset`, `dns_failure`, `connection_refused`, `connect_timeout`,
 * `ssl_handshake`, `network_switch`, `canceled`). [callId] ties the later [InspectorExchange] to the Network entry.
 */
public class InspectorDecision internal constructor(
    public val kind: String,
    public val callId: String?,
    public val status: Int = 0,
    public val headers: Map<String, String> = emptyMap(),
    public val body: NSData? = null,
    public val failure: String? = null,
    public val editedMethod: String? = null,
    public val editedUrl: String? = null,
    public val editedHeaders: Map<String, String>? = null,
    public val editedBody: NSData? = null,
)

/** How a call that was sent ended: a response ([failure] null) or an error. */
public class InspectorExchange(
    public val callId: String?,
    public val status: Int,
    public val message: String?,
    public val protocol: String?,
    public val headers: Map<String, String>,
    public val body: NSData?,
    public val durationMs: Long,
    public val failure: String?,
)

/**
 * The iOS counterpart of Android's `KillcamInterceptor`, without the HTTP library: the app's network layer asks it what
 * to do before each call ([decide]: mock rules, simulated network conditions, delays, breakpoints) and tells it how
 * the call ended ([record]). It records the call under Network, redacting credential headers.
 *
 * Not on iOS yet: response-stage breakpoints, mid-body drops and bandwidth throttling (the call is failed or sent whole),
 * and repeat from the dashboard.
 */
public class KillcamInspector internal constructor(private val core: KillcamCore, private val redacted: () -> Set<String>) {
    private val limit: Long = core.store.limits.maxBodyBytes

    public suspend fun decide(request: InspectorRequest): InspectorDecision {
        val network = core.conditions.plan()
        val mock = core.mocks.match(request.method, request.url)
        val redactedNames = redacted()
        val sent = request.body?.toByteArray(limit)
        val sentSize = request.body?.length?.toLong() ?: 0L
        val contentType = request.headers.entries.firstOrNull { it.key.equals("Content-Type", true) }?.value
        val callId = core.store.beginCall(
            method = request.method,
            url = request.url,
            requestHeaders = request.headers.toHeaders(redactedNames),
            requestBody = sent?.let { Bodies.decode(it, sentSize, sentSize > it.size, contentType) },
            requestSize = sentSize,
            source = SOURCE,
            mockRuleId = mock?.id,
        )
        try {
            // The simulated network comes first: offline or a lost packet fails even a mocked call, and latency delays it.
            if (network != null) {
                if (network.delayMs > 0) delay(network.delayMs)
                network.failure?.let { return failed(callId, it) }
            }
            if (mock == null) return InspectorDecision("proceed", callId)
            if (mock.delayMs > 0) delay(mock.delayMs)
            return when (mock.action) {
                MockAction.Respond -> responded(callId, mock.status, mock.headers, mock.body.encodeToByteArray(), mock.id, mock.name)
                MockAction.Fail -> failed(callId, mock.failure)
                MockAction.Delay -> InspectorDecision("proceed", callId)
                MockAction.Breakpoint ->
                    if (mock.breakOn == BreakOn.Response) InspectorDecision("proceed", callId)
                    else breakAtRequest(request, mock.id, mock.name, callId, sentText(sent, sentSize, contentType), redactedNames)
            }
        } catch (e: CancellationException) {
            callId?.let { core.store.failCall(it, Canceled()) }
            throw e
        }
    }

    public fun record(exchange: InspectorExchange) {
        val id = exchange.callId ?: return
        val store = core.store
        if (exchange.failure != null) {
            store.failCall(id, CallFailure(exchange.failure))
            return
        }
        val redactedNames = redacted()
        val contentType = exchange.headers.entries.firstOrNull { it.key.equals("Content-Type", true) }?.value
        val bytes = exchange.body?.toByteArray(limit) ?: ByteArray(0)
        val size = exchange.body?.length?.toLong() ?: 0L
        store.completeCall(
            id = id,
            status = exchange.status,
            message = exchange.message?.ifEmpty { null },
            protocol = exchange.protocol,
            headers = exchange.headers.toHeaders(redactedNames),
            contentType = contentType,
            responseSize = size,
        )
        store.completeBody(id, Bodies.decode(bytes, size, size > bytes.size, contentType, exchange.headers.entries.firstOrNull { it.key.equals("Content-Encoding", true) }?.value))
    }

    private fun sentText(bytes: ByteArray?, size: Long, contentType: String?): String? =
        bytes?.let { Bodies.decode(it, size, size > it.size, contentType).text }

    private fun responded(callId: String?, status: Int, headers: List<Header>, body: ByteArray, ruleId: String, ruleName: String): InspectorDecision {
        val contentType = headers.firstOrNull { it.name.equals("Content-Type", true) }?.value ?: "application/json"
        val all = headers.associate { it.name to it.value }.let { given ->
            buildMap {
                putAll(given)
                if (given.keys.none { it.equals("Content-Type", true) }) put("Content-Type", contentType)
                put("X-Killcam-Mock", ruleName)
            }
        }
        if (callId != null) {
            core.store.completeCall(callId, status, reason(status), "http/1.1", all.toHeaders(redacted()), contentType, body.size.toLong(), ruleId)
            core.store.completeBody(callId, Bodies.decode(body, body.size.toLong(), false, contentType))
        }
        return InspectorDecision("respond", callId, status = status, headers = all, body = body.toNSData())
    }

    private fun failed(callId: String?, failure: MockFailure): InspectorDecision {
        val kind = kindOf(failure)
        callId?.let { core.store.failCall(it, CallFailure(kind)) }
        return InspectorDecision("fail", callId, failure = kind)
    }

    /** Holds the request for a tester and returns it as they left it, or the failure they chose. */
    private suspend fun breakAtRequest(
        request: InspectorRequest,
        ruleId: String,
        ruleName: String,
        callId: String?,
        text: String?,
        redactedNames: Set<String>,
    ): InspectorDecision {
        val editable = text != null || request.body == null && request.method !in setOf("GET", "HEAD")
        val resume = core.breakpoints.awaitResume({ pausedId, at, deadline ->
            PausedCall(
                id = pausedId, callId = callId, ruleId = ruleId, ruleName = ruleName, stage = BreakStage.Request,
                pausedMs = at, deadlineMs = deadline, method = request.method, url = request.url,
                requestHeaders = request.headers.toHeaders(redactedNames), requestBody = text, requestBodyEditable = editable,
                status = null, responseHeaders = emptyList(), responseBody = null, responseBodyEditable = false,
            )
        }) { false } ?: return InspectorDecision("fail", callId, failure = "canceled")
        if (resume.action == ResumeAction.Fail) return failed(callId, resume.failure)
        val headers = resume.headers?.let { edited -> unredact(edited, request.headers) }
        val body = resume.body?.takeIf { editable }
        if (resume.method == null && resume.url == null && headers == null && body == null) return InspectorDecision("proceed", callId)
        if (callId != null) {
            val method = resume.method ?: request.method
            val url = resume.url ?: request.url
            val shown = headers ?: request.headers
            core.store.editRequest(callId, method, url, shown.toHeaders(redactedNames), body?.let { Bodies.decode(it.encodeToByteArray(), it.encodeToByteArray().size.toLong(), false, null) }, body?.encodeToByteArray()?.size?.toLong() ?: 0L)
        }
        return InspectorDecision(
            "proceed", callId,
            editedMethod = resume.method, editedUrl = resume.url, editedHeaders = headers,
            editedBody = body?.encodeToByteArray()?.toNSData(),
        )
    }

    /** A header sent back as redacted keeps its real value. */
    private fun unredact(edited: List<Header>, original: Map<String, String>): Map<String, String> =
        edited.associate { h ->
            h.name to if (h.value == REDACTED) original.entries.firstOrNull { it.key.equals(h.name, true) }?.value ?: h.value else h.value
        }

    private fun kindOf(failure: MockFailure): String = when (failure) {
        MockFailure.Timeout -> "timeout"
        MockFailure.NoNetwork -> "no_network"
        MockFailure.ConnectionReset -> "connection_reset"
        MockFailure.DnsFailure -> "dns_failure"
        MockFailure.ConnectionRefused -> "connection_refused"
        MockFailure.ConnectTimeout -> "connect_timeout"
        MockFailure.SslHandshake -> "ssl_handshake"
        MockFailure.NetworkSwitch -> "network_switch"
        MockFailure.UnexpectedEof -> "connection_reset"
    }

    private fun reason(status: Int): String? = when (status) {
        200 -> "OK"; 201 -> "Created"; 202 -> "Accepted"; 204 -> "No Content"
        400 -> "Bad Request"; 401 -> "Unauthorized"; 403 -> "Forbidden"; 404 -> "Not Found"; 409 -> "Conflict"
        422 -> "Unprocessable Entity"; 429 -> "Too Many Requests"
        500 -> "Internal Server Error"; 502 -> "Bad Gateway"; 503 -> "Service Unavailable"; 504 -> "Gateway Timeout"
        else -> "Mocked"
    }

    private class CallFailure(kind: String) : Exception(describe(kind))
    private class Canceled : Exception("Canceled")

    private companion object {
        const val SOURCE = "ios"

        fun describe(kind: String): String = when (kind) {
            "timeout" -> "The request timed out"
            "no_network" -> "The Internet connection appears to be offline"
            "connection_reset" -> "The network connection was lost"
            "dns_failure" -> "A server with the specified hostname could not be found"
            "connection_refused" -> "Could not connect to the server"
            "connect_timeout" -> "The connection timed out"
            "ssl_handshake" -> "A TLS error caused the secure connection to fail"
            "network_switch" -> "The network connection was lost during a network change"
            else -> kind
        }
    }
}
