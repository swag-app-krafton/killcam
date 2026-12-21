@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class, kotlin.experimental.ExperimentalNativeApi::class)

package com.krafton.killcam.ios

import kotlinx.cinterop.invoke
import kotlinx.cinterop.staticCFunction
import platform.Foundation.NSException
import platform.Foundation.NSGetUncaughtExceptionHandler
import platform.Foundation.NSSetUncaughtExceptionHandler
import kotlin.native.setUnhandledExceptionHook
import kotlin.native.terminateWithUnhandledException

/**
 * Records the crashes an iOS app can still report before it ends: an uncaught Objective-C or Swift-bridged exception and
 * an uncaught Kotlin exception. Each writes the session to disk (listed under Crashes after the next start, linked to
 * its replay), then lets the app's own handler, or the default, finish. Signal crashes (a bad pointer, a stack
 * overflow) leave no chance to write and are not recorded.
 */
internal object IosCrashHandler {
    private var installed = false

    /** Once per process: a second install would make the handler its own predecessor and call itself. */
    fun install() {
        if (installed) return
        installed = true
        val previous = NSGetUncaughtExceptionHandler()
        NSSetUncaughtExceptionHandler(
            staticCFunction { exception: NSException? ->
                if (exception != null) {
                    KillcamIos.fatal(
                        exception.name ?: "NSException",
                        exception.reason,
                        exception.callStackSymbols.joinToString("\n"),
                    )
                    IosCrashHandler.previousObjc?.invoke(exception)
                }
            },
        )
        // The handler above replaces the app's, so it calls the previous one after recording: a second reporter must still run.
        previousObjc = previous
        setUnhandledExceptionHook { throwable ->
            KillcamIos.fatal(throwable::class.qualifiedName ?: "Throwable", throwable.message, throwable.stackTraceToString())
            terminateWithUnhandledException(throwable)
        }
    }

    internal var previousObjc: kotlinx.cinterop.CPointer<kotlinx.cinterop.CFunction<(NSException?) -> Unit>>? = null
}
