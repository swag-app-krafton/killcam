package com.krafton.killcam.core.util

import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSThread
import platform.Security.SecRandomCopyBytes
import platform.Security.kSecRandomDefault

@OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)
internal actual fun secureRandomBytes(count: Int): ByteArray {
    val bytes = ByteArray(count)
    if (count == 0) return bytes
    val status = bytes.usePinned { SecRandomCopyBytes(kSecRandomDefault, count.toULong(), it.addressOf(0)) }
    check(status == 0) { "SecRandomCopyBytes failed: $status" }
    return bytes
}

internal actual fun currentThreadName(): String = NSThread.currentThread.name ?: if (NSThread.isMainThread) "main" else "thread"

internal actual val ioDispatcher: kotlinx.coroutines.CoroutineDispatcher = kotlinx.coroutines.Dispatchers.Default
