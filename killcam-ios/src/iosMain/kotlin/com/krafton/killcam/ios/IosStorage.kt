@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlinx.cinterop.BetaInteropApi::class)

package com.krafton.killcam.ios

import com.krafton.killcam.core.model.FileRoot
import com.krafton.killcam.core.model.PrefEntry
import com.krafton.killcam.core.model.PrefFile
import com.krafton.killcam.core.model.PrefType
import com.krafton.killcam.core.platform.DirectoryFilesProvider
import com.krafton.killcam.core.platform.FilesProvider
import com.krafton.killcam.core.platform.PrefsProvider
import kotlinx.cinterop.toKString
import kotlinx.io.files.Path
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSDocumentDirectory
import platform.Foundation.NSLibraryDirectory
import platform.Foundation.NSNumber
import platform.Foundation.NSSearchPathForDirectoriesInDomains
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUserDefaults
import platform.Foundation.NSUserDomainMask

/**
 * The Prefs panel's source on iOS: the app's standard `UserDefaults`, as one file named `UserDefaults`. Keys the system
 * adds itself (`Apple…`, `NS…`, `AK…`, input-method and locale settings) are left out, as they are not the app's.
 */
internal class IosPrefsProvider(private val defaults: NSUserDefaults = NSUserDefaults.standardUserDefaults) : PrefsProvider {
    override fun files(): List<PrefFile> = listOf(PrefFile(FILE, entries(FILE)?.size ?: 0, 0))

    override fun entries(file: String): List<PrefEntry>? {
        if (file != FILE) return null
        return defaults.dictionaryRepresentation().entries
            .mapNotNull { (key, value) -> (key as? String)?.takeUnless(::isSystemKey)?.let { entryOf(it, value) } }
            .sortedBy { it.key.lowercase() }
    }

    override fun put(file: String, entry: PrefEntry): PrefEntry {
        require(file == FILE) { "No such preferences file: $file" }
        when (entry.type) {
            PrefType.String -> defaults.setObject(entry.value, forKey = entry.key)
            PrefType.Boolean -> defaults.setBool(entry.value.toBoolean(), forKey = entry.key)
            PrefType.Int, PrefType.Long -> defaults.setInteger(entry.value.toLong(), forKey = entry.key)
            PrefType.Float -> defaults.setDouble(entry.value.toDouble(), forKey = entry.key)
            PrefType.StringSet -> defaults.setObject(entry.value.split(',').map { it.trim() }.filter { it.isNotEmpty() }, forKey = entry.key)
        }
        return entry
    }

    override fun remove(file: String, key: String): Boolean {
        if (file != FILE || defaults.objectForKey(key) == null) return false
        defaults.removeObjectForKey(key)
        return true
    }

    private fun entryOf(key: String, value: Any?): PrefEntry = when (value) {
        is Boolean -> PrefEntry(key, PrefType.Boolean, value.toString())
        is NSNumber -> numberEntry(key, value)
        is String -> PrefEntry(key, PrefType.String, value)
        is List<*> -> PrefEntry(key, PrefType.StringSet, value.joinToString(", "))
        else -> PrefEntry(key, PrefType.String, value.toString())
    }

    private fun numberEntry(key: String, number: NSNumber): PrefEntry = when (number.objCType?.toKString()?.firstOrNull()) {
        'c', 'B' -> PrefEntry(key, PrefType.Boolean, (number.intValue != 0).toString())
        'f', 'd' -> PrefEntry(key, PrefType.Float, number.doubleValue.toString())
        'q', 'l', 'Q', 'L' -> PrefEntry(key, PrefType.Long, number.longLongValue.toString())
        else -> PrefEntry(key, PrefType.Int, number.longLongValue.toString())
    }

    companion object {
        const val FILE = "UserDefaults"

        private val SYSTEM_PREFIXES = listOf("Apple", "NS", "AK", "com.apple.", "PayloadUUID", "INNextHearbeatDate", "AddingEmojiKeybordHandled")

        fun isSystemKey(key: String): Boolean = SYSTEM_PREFIXES.any { key.startsWith(it) }
    }
}

/** The Files panel's roots on iOS: the app sandbox's Documents, Library, Caches and tmp folders that exist. */
internal fun iosFilesProvider(): FilesProvider {
    fun directory(kind: platform.Foundation.NSSearchPathDirectory): String? =
        (NSSearchPathForDirectoriesInDomains(kind, NSUserDomainMask, true).firstOrNull() as? String)
    val roots = listOfNotNull(
        directory(NSDocumentDirectory)?.let { FileRoot("documents", "Documents", it) to Path(it) },
        directory(NSLibraryDirectory)?.let { FileRoot("library", "Library", it) to Path(it) },
        directory(NSCachesDirectory)?.let { FileRoot("caches", "Caches", it) to Path(it) },
        NSTemporaryDirectory().trimEnd('/').let { FileRoot("tmp", "tmp", it) to Path(it) },
    )
    return DirectoryFilesProvider(roots)
}
