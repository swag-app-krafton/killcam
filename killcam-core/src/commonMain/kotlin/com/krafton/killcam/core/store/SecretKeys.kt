package com.krafton.killcam.core.store

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.concurrent.Volatile

/** What a secret's value is replaced with, as a masked header's is. */
public const val REDACTED_VALUE: String = "██ redacted"

/**
 * The stored keys the app named as secret (`redactKeys`): an MMKV or preferences key, such as the one its app PIN is under.
 * Their values are hidden in the MMKV and Prefs panels, in everything the store records (so in sessions, bundles and
 * exports too), and a file that holds one is not served. A database's cells are not looked at. Safe to call from any thread.
 */
public class SecretKeys {
    private class Named(val key: String) {
        val bytes: ByteArray = key.encodeToByteArray()

        // `"KEY":"v"`, `KEY=v`, `KEY: v` and JSON inside a JSON string (`\"KEY\":\"v\"`): a quoted value up to its closing
        // quote, then a bare one up to a delimiter.
        private val lead = "(\\b${Regex.escape(key)}\\b\\\\*[\"']?\\s*[:=]\\s*)"
        private val quoted = Regex("$lead(\\\\*[\"'])(.*?)(\\2)")
        private val bare = Regex("$lead([^\\s\"'\\\\,;&}\\])]+)")

        fun hide(text: String): String =
            bare.replace(quoted.replace(text) { it.groupValues[1] + it.groupValues[2] + REDACTED_VALUE + it.groupValues[4] }) {
                it.groupValues[1] + REDACTED_VALUE
            }
    }

    @Volatile private var named: List<Named> = emptyList()

    /** Replaces the names. An empty list hides nothing. */
    public fun name(keys: Collection<String>) {
        named = keys.filter { it.isNotEmpty() }.distinct().map(::Named)
    }

    public operator fun contains(key: String): Boolean = named.any { it.key == key }

    /** [text] with the value written after any of the keys replaced. */
    public fun hide(text: String): String = named.fold(text) { shown, secret -> if (secret.key in shown) secret.hide(shown) else shown }

    /** [json] with each such key's value replaced, at any depth and inside its strings. */
    public fun hide(json: JsonObject): JsonObject = if (named.isEmpty()) json else hideIn(json) as JsonObject

    private fun hideIn(json: JsonElement): JsonElement = when (json) {
        is JsonObject -> JsonObject(json.mapValues { (key, value) -> if (key in this) JsonPrimitive(REDACTED_VALUE) else hideIn(value) })
        is JsonArray -> JsonArray(json.map(::hideIn))
        is JsonPrimitive -> if (json.isString) JsonPrimitive(hide(json.content)) else json
    }

    /** Whether a file with these bytes names one of the keys, so holds its value or has held it. */
    public fun isIn(bytes: ByteArray): Boolean = named.any { holds(bytes, it.bytes) }

    private fun holds(bytes: ByteArray, name: ByteArray): Boolean =
        (0..bytes.size - name.size).any { start -> name.indices.all { bytes[start + it] == name[it] } }
}
