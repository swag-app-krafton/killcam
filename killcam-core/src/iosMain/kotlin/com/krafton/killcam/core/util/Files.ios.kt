package com.krafton.killcam.core.util

import kotlinx.io.files.Path
import platform.Foundation.NSDate
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileModificationDate
import platform.Foundation.timeIntervalSince1970

@OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)
internal actual fun Path.lastModifiedMs(): Long {
    val attributes = NSFileManager.defaultManager.attributesOfItemAtPath(toString(), error = null) ?: return 0L
    val date = attributes[NSFileModificationDate] as? NSDate ?: return 0L
    return (date.timeIntervalSince1970 * 1000).toLong()
}
