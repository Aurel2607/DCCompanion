package com.musictrainer.dccompanion

import com.musictrainer.dccompanion.persistence.CharacterTemplateCollectionDto
import com.musictrainer.dccompanion.persistence.ICharacterTemplateStore
import com.musictrainer.dccompanion.persistence.TemplateLoadResult
import kotlinx.coroutines.CompletableDeferred

class FakeCharacterTemplateStore(
    var loadResult: TemplateLoadResult = TemplateLoadResult.Missing,
) : ICharacterTemplateStore {
    var loadGate: CompletableDeferred<Unit>? = null
    var saveFailure: Throwable? = null
    /** Set [SaveControl.hold] to suspend every save until the test completes it. */
    val control = SaveControl<CharacterTemplateCollectionDto>()
    val saved = mutableListOf<CharacterTemplateCollectionDto>()

    override suspend fun load(): TemplateLoadResult {
        loadGate?.await()
        return loadResult
    }

    override suspend fun save(collection: CharacterTemplateCollectionDto): Result<Unit> {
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
