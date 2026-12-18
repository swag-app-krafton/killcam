package com.krafton.killcam.core

import kotlinx.serialization.json.Json
import com.krafton.killcam.core.util.secureRandomBytes
import com.krafton.killcam.core.util.secureRandomInt
import kotlinx.datetime.TimeZone
import kotlinx.datetime.toLocalDateTime
import kotlin.time.Instant

/**
 * The one JSON configuration used on the wire and on disk.
 *
 * `explicitNulls` keeps null fields present, which the dashboard contract
 * relies on; `ignoreUnknownKeys` lets an older app read a session written by a
 * newer Killcam without failing.
 */
public val KillcamJson: Json = Json {
    encodeDefaults = true
    explicitNulls = true
    ignoreUnknownKeys = true
}

public object Ids {
    private const val ALPHABET = "0123456789abcdefghijklmnopqrstuvwxyz"

    /** 12 base-36 characters: unique enough for one device's debug data, short in URLs. */
    public fun next(): String {
        val chars = CharArray(12)
        for (i in chars.indices) chars[i] = ALPHABET[secureRandomInt(ALPHABET.length)]
        return chars.concatToString()
    }

    /** Sortable, readable session ids such as `20260924-120301-k3f9`; they double as directory names. */
    public fun session(startMs: Long): String {
        val t = Instant.fromEpochMilliseconds(startMs).toLocalDateTime(TimeZone.currentSystemDefault())
        fun two(n: Int) = n.toString().padStart(2, '0')
        val stamp = "${t.year.toString().padStart(4, '0')}${two((t.month.ordinal + 1))}${two(t.day)}-${two(t.hour)}${two(t.minute)}${two(t.second)}"
        return "$stamp-${next().take(4)}"
    }

    /** Ids reach file paths, so anything outside this set is rejected before touching disk. */
    public fun isSafe(id: String): Boolean =
        id.isNotEmpty() && id.length <= 64 && id.all { it.isLetterOrDigit() || it == '-' || it == '_' }

    public fun token(bytes: Int = 24): String {
        return secureRandomBytes(bytes).joinToString("") { (it.toInt() and 0xff).toString(16).padStart(2, '0') }
    }

    public fun pin(): String = (0 until 6).joinToString("") { secureRandomInt(10).toString() }
}

/** Thrown by handlers to answer with a specific status and `{ error }` body. */
public class ApiException(public val status: Int, message: String) : Exception(message)

internal fun Throwable.stackTraceText(): String = stackTraceToString()
