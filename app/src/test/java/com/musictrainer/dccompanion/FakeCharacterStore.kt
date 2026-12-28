package com.musictrainer.dccompanion

import com.musictrainer.dccompanion.persistence.CharacterCollectionDto
import com.musictrainer.dccompanion.persistence.ICharacterStore
import com.musictrainer.dccompanion.persistence.LoadResult
import kotlinx.coroutines.CompletableDeferred

class FakeCharacterStore(var loadResult: LoadResult = LoadResult.Missing) : ICharacterStore {
    /** When set, load() suspends until completed (to observe the Loading state). */
    var loadGate: CompletableDeferred<Unit>? = null
    var saveFailure: Throwable? = null
    /** Set [SaveControl.hold] to suspend every save until the test completes it. */
    val control = SaveControl<CharacterCollectionDto>()
    var loadCount = 0
    /** Snapshots whose write succeeded, in order: the last one is what is on disk. */
    val saved = mutableListOf<CharacterCollectionDto>()

    override suspend fun load(): LoadResult {
        loadCount++
        loadGate?.await()
        return loadResult
    }

    override suspend fun save(collection: CharacterCollectionDto): Result<Unit> {
        if (control.hold) {
            val result = control.run(collection)
            if (result.isSuccess) saved += collection
            return result
        }
        saveFailure?.let { return Result.failure(it) }
        saved += collection
        return Result.success(Unit)
    }
}
