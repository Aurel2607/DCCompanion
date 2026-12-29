package com.musictrainer.dccompanion.persistence

import com.musictrainer.dccompanion.Character
import com.musictrainer.dccompanion.playerKey
import java.util.UUID

private val CANONICAL_UUID = Regex("[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}")

/**
 * Strict UUID parsing for stored ids: only the canonical 8-4-4-4-12 form (any letter case) is accepted, because
 * [UUID.fromString] alone also accepts shortened forms such as "1-1-1-1-1". Throws [IllegalArgumentException].
 * Compare ids as UUIDs, never as strings: "ABC…" and "abc…" are the same id.
 */
internal fun parseUuid(text: String): UUID {
    require(CANONICAL_UUID.matches(text)) { "Invalid UUID: $text" }
    return UUID.fromString(text)
}

/**
 * Serializable snapshot of the Chaton collection (chatons.json). Maximums are not stored: they are derived from the
 * Qualities. Available / assigned / in play are derived from [CharacterDto.playerName] and [CharacterDto.inPlay].
 *
 * Format versions: 1 = original (this file replaces characters.json and characterTemplates.json, which are only ever
 * read, once, by the migration).
 */
data class CharacterCollectionDto(
    val version: Int,
    val characters: List<CharacterDto>,
) {
    companion object {
        const val CURRENT_VERSION = 1

        fun of(characters: List<Character>) = CharacterCollectionDto(CURRENT_VERSION, characters.map { CharacterDto.of(it) })
    }

    /** Throws [IllegalArgumentException] if the data cannot describe a consistent collection. */
    fun validate() {
        require(version == CURRENT_VERSION) { "Unsupported data version: $version" }
        validateConsistency(toDomain()) // also checks the character invariants (Qualities, point bounds, in play => assigned)
    }

    fun toDomain(): List<Character> = characters.map { it.toDomain() }
}

/**
 * Collection-wide invariants shared by the file format, the manager's mutations and the migration:
 * unique ids, and one player for one Chaton (names compared ignoring case and surrounding spaces).
 */
fun validateConsistency(characters: List<Character>) {
    require(characters.map { it.id }.toSet().size == characters.size) { "Duplicate character ids" }
    val players = characters.mapNotNull { it.playerName }.map(::playerKey)
    require(players.toSet().size == players.size) { "A player is associated with several characters" }
}

data class CharacterDto(
    val id: String,
    val name: String,
    val strong: Int,
    val smart: Int,
    val cute: Int,
    val heart: Int,
    val friendship: Int,
    val playerName: String? = null, // null = available
    val inPlay: Boolean = false,
) {
    companion object {
        fun of(c: Character) =
            CharacterDto(c.id.toString(), c.name, c.strong, c.smart, c.cute, c.heart, c.friendship, c.playerName, c.inPlay)
    }

    /** The character invariants are those of [Character] itself. */
    fun toDomain() = Character(parseUuid(id), name, strong, smart, cute, heart, friendship, playerName, inPlay)
}
