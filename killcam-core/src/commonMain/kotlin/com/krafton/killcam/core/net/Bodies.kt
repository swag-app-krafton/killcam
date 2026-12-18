package com.krafton.killcam.core.net

import com.krafton.killcam.core.model.HttpBody
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi

/**
 * Inflates a gzip (`gzip = true`) or zlib (`false`) stream. Truncated or damaged input yields what inflated before the
 * cut, or null when nothing did.
 */
internal expect fun inflateBody(bytes: ByteArray, gzip: Boolean): ByteArray?

/** Decodes [bytes] in the named charset; a name the platform lacks decodes as UTF-8. */
internal expect fun decodeBodyText(bytes: ByteArray, charsetName: String?): String

/** Turns captured body bytes into the wire [HttpBody]: decoded text when it is text, base64 otherwise. */
@OptIn(ExperimentalEncodingApi::class)
public object Bodies {

    public fun decode(
        bytes: ByteArray,
        totalSize: Long,
        truncated: Boolean,
        contentType: String?,
        contentEncoding: String? = null,
    ): HttpBody {
        val plain = decompress(bytes, contentEncoding)
        val charset = charsetOf(contentType)
        return if (plain != null && (isTextual(contentType) || (contentType == null && looksLikeText(plain)))) {
            HttpBody(
                text = decodeBodyText(plain, charset),
                base64 = null,
                size = totalSize,
                truncated = truncated,
                contentType = contentType,
            )
        } else {
            HttpBody(
                text = null,
                base64 = Base64.Default.encode(plain ?: bytes),
                size = totalSize,
                truncated = truncated,
                contentType = contentType,
            )
        }
    }

    /** A body the app declined to expose (one-shot, duplex, streaming upload). */
    public fun omitted(reason: String, size: Long, contentType: String?): HttpBody =
        HttpBody(text = "[$reason]", base64 = null, size = size, truncated = true, contentType = contentType)

    /** `application/json; charset=utf-8` -> `application/json`. */
    public fun mimeOf(contentType: String?): String? =
        contentType?.substringBefore(';')?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }

    public fun isTextual(contentType: String?): Boolean {
        val mime = mimeOf(contentType) ?: return false
        return mime.startsWith("text/") ||
            mime.endsWith("/json") || mime.endsWith("+json") ||
            mime.endsWith("/xml") || mime.endsWith("+xml") ||
            mime.endsWith("/javascript") || mime.endsWith("/ecmascript") ||
            mime == "application/x-www-form-urlencoded" ||
            mime == "application/graphql" ||
            mime == "application/x-ndjson" ||
            mime == "application/problem+json"
    }

    private fun charsetOf(contentType: String?): String? {
        val param = contentType?.split(';')?.drop(1)
            ?.map { it.trim() }
            ?.firstOrNull { it.startsWith("charset=", ignoreCase = true) }
            ?: return null
        return param.substringAfter('=').trim('"', ' ').takeIf { it.isNotEmpty() }
    }

    /** Heuristic for bodies without a content type: mostly printable UTF-8 in the first 512 chars. */
    internal fun looksLikeText(bytes: ByteArray): Boolean {
        if (bytes.isEmpty()) return true
        val sample = bytes.decodeToString(0, minOf(bytes.size, 512))
        val bad = sample.count { it == '�' || (it.category == CharCategory.CONTROL && it != '\n' && it != '\r' && it != '\t') }
        return bad <= sample.length / 50
    }

    /**
     * Undoes `gzip`/`deflate` so a body the app requested compressed is still
     * readable. Truncated input yields whatever decompressed before the cut.
     * Returns null for encodings we cannot read (e.g. `br`), which then ship as base64.
     */
    internal fun decompress(bytes: ByteArray, contentEncoding: String?): ByteArray? {
        val encoding = contentEncoding?.trim()?.lowercase()
        if (encoding.isNullOrEmpty() || encoding == "identity") return bytes
        return when (encoding) {
            "gzip", "x-gzip" -> inflateBody(bytes, gzip = true)
            "deflate" -> inflateBody(bytes, gzip = false)
            else -> null
        }
    }
}
