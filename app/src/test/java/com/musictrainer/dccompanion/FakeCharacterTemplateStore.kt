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
    val saved = mutableListOf<CharacterTemplateCollectionDto>()

    override suspend fun load(): TemplateLoadResult {
        loadGate?.await()
        return loadResult
    }

    override suspend fun save(collection: CharacterTemplateCollectionDto): Result<Unit> {
        saveFailure?.let { return Result.failure(it) }
        saved += collection
        return Result.success(Unit)
    }
}
