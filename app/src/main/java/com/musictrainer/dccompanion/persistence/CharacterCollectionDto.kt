package com.musictrainer.dccompanion.persistence

import com.musictrainer.dccompanion.Character

/**
 * Serializable snapshot of the character collection. Maximums are not stored: they are derived from the Qualities.
 *
 * Format versions: 1 = original; 2 = adds the optional [CharacterDto.templateId] (a template UUID string).
 * Version 1 files are read as characters created manually and are rewritten as version 2 on the next save.
 */
data class CharacterCollectionDto(
    val version: Int,
    val nextId: Int,
    val characters: List<CharacterDto>,
) {
    companion object {
        const val CURRENT_VERSION = 2

        fun of(nextId: Int, characters: List<Character>) = CharacterCollectionDto(
            CURRENT_VERSION, nextId, characters.map { CharacterDto.of(it) }
        )
    }

    /** Throws [IllegalArgumentException] if the data cannot describe a consistent collection. */
    fun validate() {
        require(version in 1..CURRENT_VERSION) { "Unsupported data version: $version" }
        characters.forEach { it.validate() }
        val ids = characters.map { it.id }
        require(nextId >= 1) { "nextId ($nextId) must be at least 1" }
        require(ids.all { it >= 1 }) { "Character ids start at 1" }
        require(ids.toSet().size == ids.size) { "Duplicate character ids" }
        require(ids.all { it < nextId }) { "nextId ($nextId) must be greater than every character id" }
        // Compared as UUIDs: two spellings of the same id (e.g. different letter case) are one template.
        val templateIds = characters.mapNotNull { it.templateId?.let(::parseUuid) }
        require(templateIds.toSet().size == templateIds.size) { "A template is used by several characters" }
        require(version >= 2 || templateIds.isEmpty()) { "Template references need data version 2" }
    }

    fun toDomain(): List<Character> = characters.map { it.toDomain() }
}

data class CharacterDto(
    val id: Int,
    val name: String,
    val strong: Int,
    val smart: Int,
    val cute: Int,
    val heart: Int,
    val friendship: Int,
    val templateId: String? = null, // UUID of the originating template, null = created manually
) {
    companion object {
        fun of(c: Character) =
            CharacterDto(c.id, c.name, c.strong, c.smart, c.cute, c.heart, c.friendship, c.templateId?.toString())
    }

    /** The character invariants (Qualities, point bounds) are those of [Character] itself. */
    fun validate() {
        toDomain()
    }

    fun toDomain() = Character(id, name, strong, smart, cute, heart, friendship, templateId?.let(::parseUuid))
}
