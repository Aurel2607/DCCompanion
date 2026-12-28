package com.musictrainer.dccompanion

import java.io.IOException
import kotlinx.coroutines.CompletableDeferred

/** One write request held by a fake store until the test decides how it ends. */
class PendingSave<T>(val snapshot: T) {
    internal val outcome = CompletableDeferred<Throwable?>()
    fun succeed() { outcome.complete(null) }
    fun fail() { outcome.complete(IOException("disk full")) }
}

/**
 * Lets a test suspend each write of a fake store and make it succeed or fail individually.
 * Tracks how many writes ran at the same time (must never exceed 1).
 */
class SaveControl<T> {
    var hold = false
    val pending = mutableListOf<PendingSave<T>>()
    var inFlight = 0; private set
    var maxInFlight = 0; private set

    suspend fun run(snapshot: T): Result<Unit> {
        inFlight++
        maxInFlight = maxOf(maxInFlight, inFlight)
        try {
            val p = PendingSave(snapshot)
            pending += p
            val error = p.outcome.await()
            return if (error == null) Result.success(Unit) else Result.failure(error)
        } finally {
            inFlight--
        }
    }
}
