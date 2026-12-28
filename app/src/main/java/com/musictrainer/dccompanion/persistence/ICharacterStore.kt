package com.musictrainer.dccompanion.persistence

sealed interface LoadResult {
    /** No data yet: first use. */
    data object Missing : LoadResult

    /** Valid, validated data. */
    data class Loaded(val collection: CharacterCollectionDto) : LoadResult

    /** Data exists but could not be read or understood. It must not be overwritten. */
    data class Failed(val cause: Throwable) : LoadResult
}

interface ICharacterStore {
    suspend fun load(): LoadResult

    /** Failure is reported in the result, never thrown (except cancellation). */
    suspend fun save(collection: CharacterCollectionDto): Result<Unit>
}
