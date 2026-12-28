package com.musictrainer.dccompanion.persistence

import com.musictrainer.dccompanion.Character
import com.musictrainer.dccompanion.nextDefaultPlayerName

/**
 * Serializable snapshot of the character collection. Maximums are not stored: they are derived from the Qualities.
 *
 * Format versions: 1 = original; 2 = adds the optional [CharacterDto.templateId] (a template UUID string);
 * 3 = adds the mandatory [CharacterDto.playerName].
 * Version 1 files are read as characters created manually; files older than version 3 get automatic player names
 * (Joueuse1, Joueuse2, ... following the character ids). Nothing is rewritten at load: the file becomes version 3
 * on the next successful save.
 */
data class CharacterCollectionDto(
    val version: Int,
    val nextId: Int,
    val characters: List<CharacterDto>,
) {
    companion object {
        const val CURRENT_VERSION = 3

        fun of(nextId: Int, characters: List<Character>) = CharacterCollectionDto(
            CURRENT_VERSION, nextId, characters.map { CharacterDto.of(it) }
        )
    }

    /** Throws [IllegalArgumentException] if the data cannot describe a consistent collection. */
    fun validate() {
        require(version in 1..CURRENT_VERSION) { "Unsupported data version: $version" }
        if (version >= 3) require(characters.all { it.playerName != null }) { "Player names need to be present from data version 3" }
        toDomain() // character invariants (Qualities, point bounds, player name)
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

    /** Characters in file order; missing player names (older versions) are generated in character id order. */
    fun toDomain(): List<Character> {
        val used = characters.mapNotNull { it.playerName }.toMutableList()
        val generated = HashMap<Int, String>()
        characters.filter { it.playerName == null }.sortedBy { it.id }.forEach {
            val name = nextDefaultPlayerName(used)
            used += name
            generated[it.id] = name
        }
        return characters.map { it.toDomain(generated[it.id]) }
    }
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
    val playerName: String? = null, // null only in files older than version 3
) {
    companion object {
        fun of(c: Character) =
            CharacterDto(c.id, c.name, c.strong, c.smart, c.cute, c.heart, c.friendship, c.templateId?.toString(), c.playerName)
    }

    /** The character invariants (Qualities, point bounds) are those of [Character] itself. */
    fun validate() {
        toDomain(generatedPlayerName = "validation") // only checks the other fields; a missing name is the collection's concern
    }

    fun toDomain(generatedPlayerName: String? = null) = Character(
        id, name, strong, smart, cute, heart, friendship, templateId?.let(::parseUuid),
        playerName ?: requireNotNull(generatedPlayerName) { "Missing player name (character $id)" }
    )
}
