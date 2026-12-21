package com.krafton.killcam.core.mock

import com.krafton.killcam.core.model.PausedCall
import com.krafton.killcam.core.model.ResumeRequest
import kotlinx.coroutines.runBlocking

/**
 * The blocking form the OkHttp interceptor needs: it holds the app's request thread until the call is resumed,
 * cancelled or timed out. An interrupted thread gives up and returns null, as the call's cancellation does.
 */
public fun BreakpointManager.pause(
    build: (id: String, pausedMs: Long, deadlineMs: Long) -> PausedCall,
    isCancelled: () -> Boolean,
): ResumeRequest? = try {
    runBlocking { awaitResume(build, isCancelled) }
} catch (e: InterruptedException) {
    Thread.currentThread().interrupt()
    null
}
