package com.krafton.killcam.core.util

import kotlinx.io.buffered
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem
import kotlinx.io.readByteArray

/** The file operations the core needs, over `kotlinx-io` paths so the same code runs on the JVM and on iOS. */
internal fun Path.exists(): Boolean = SystemFileSystem.exists(this)

internal fun Path.isFile(): Boolean = SystemFileSystem.metadataOrNull(this)?.isRegularFile == true

internal fun Path.isDirectory(): Boolean = SystemFileSystem.metadataOrNull(this)?.isDirectory == true

internal fun Path.length(): Long = SystemFileSystem.metadataOrNull(this)?.size ?: 0L

internal fun Path.mkdirs() {
    SystemFileSystem.createDirectories(this)
}

internal fun Path.readBytes(): ByteArray = SystemFileSystem.source(this).buffered().use { it.readByteArray() }

internal fun Path.readText(): String = readBytes().decodeToString()

internal fun Path.writeBytes(bytes: ByteArray) {
    SystemFileSystem.sink(this).buffered().use { it.write(bytes) }
}

internal fun Path.writeText(text: String) = writeBytes(text.encodeToByteArray())

/** The entries of a directory, or none when it is missing or is a file. */
internal fun Path.children(): List<Path> =
    if (isDirectory()) runCatching { SystemFileSystem.list(this).toList() }.getOrDefault(emptyList()) else emptyList()

internal fun Path.delete(): Boolean = runCatching { SystemFileSystem.delete(this, mustExist = false) }.isSuccess

/** Deletes a file or a directory with everything under it; false when something stayed behind. */
internal fun Path.deleteRecursively(): Boolean {
    if (isDirectory()) children().forEach { it.deleteRecursively() }
    return delete() && !exists()
}

internal fun Path.copyTo(target: Path) {
    target.parent?.mkdirs()
    target.writeBytes(readBytes())
}

/** The path with `.` and `..` and links resolved, or the path itself when it does not exist yet. */
internal fun Path.canonical(): Path = runCatching { SystemFileSystem.resolve(this) }.getOrDefault(this)

/** `Path(parent, name)`, spelled so a call reads like `File(parent, name)` did. */
internal fun child(parent: Path, name: String): Path = Path(parent, name)

/** Milliseconds since the epoch of the last change, or 0 when the platform cannot tell. */
internal expect fun Path.lastModifiedMs(): Long
