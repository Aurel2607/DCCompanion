package com.musictrainer.dccompanion.persistence

sealed interface TemplateLoadResult {
    /** No library yet: first use. */
    data object Missing : TemplateLoadResult

    /** Valid, validated data. */
    data class Loaded(val collection: CharacterTemplateCollectionDto) : TemplateLoadResult

    /** Data exists but could not be read or understood. It must not be overwritten. */
    data class Failed(val cause: Throwable) : TemplateLoadResult
}

interface ICharacterTemplateStore {
    suspend fun load(): TemplateLoadResult

    /** Failure is reported in the result, never thrown (except cancellation). */
    suspend fun save(collection: CharacterTemplateCollectionDto): Result<Unit>
}
