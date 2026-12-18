package com.krafton.killcam.core.store

import com.krafton.killcam.core.KillcamJson
import kotlinx.serialization.KSerializer
import com.krafton.killcam.core.util.child
import com.krafton.killcam.core.util.delete
import com.krafton.killcam.core.util.isFile
import com.krafton.killcam.core.util.mkdirs
import com.krafton.killcam.core.util.readText
import com.krafton.killcam.core.util.writeText
import kotlinx.io.files.Path
import kotlinx.io.files.SystemFileSystem

/**
 * A value persisted as one JSON file, written via temp-file + rename so a
 * crash mid-write (Killcam runs in apps being debugged, crashes are the point)
 * leaves the previous version rather than a truncated file.
 */
public class JsonFile<T>(private val file: Path, private val serializer: KSerializer<T>) {
    public fun read(): T? = runCatching {
        if (!file.isFile()) return null
        KillcamJson.decodeFromString(serializer, file.readText())
    }.getOrNull()

    public fun write(value: T) {
        val parent = file.parent
        parent?.mkdirs()
        val temp = if (parent != null) child(parent, file.name + ".tmp") else Path(file.name + ".tmp")
        temp.writeText(KillcamJson.encodeToString(serializer, value))
        runCatching { SystemFileSystem.atomicMove(temp, file) }.onFailure {
            file.delete()
            SystemFileSystem.atomicMove(temp, file)
        }
    }
}
