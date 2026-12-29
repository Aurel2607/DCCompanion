package com.musictrainer.dccompanion.persistence

import com.musictrainer.dccompanion.Backpack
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
 * read, once, by the migration); 2 = adds the mandatory backpack of every Chaton. A version 1 file is read as
 * "every Chaton has the default, empty backpack" ([CharacterDto.backpack] is null) and is only rewritten, as version 2,
 * by the first save that follows a modification. Saves always write version 2.
 */
data class CharacterCollectionDto(
    val version: Int,
    val characters: List<CharacterDto>,
) {
    companion object {
        const val CURRENT_VERSION = 2

        fun of(characters: List<Character>) = CharacterCollectionDto(CURRENT_VERSION, characters.map { CharacterDto.of(it) })
    }

    /** Throws [IllegalArgumentException] if the data cannot describe a consistent collection. */
    fun validate() {
        require(version in 1..CURRENT_VERSION) { "Unsupported data version: $version" }
        // The absence of a backpack is normal in version 1 only; in version 2 it is a corruption, never defaulted.
        characters.forEach {
            require((version == 1) == (it.backpack == null)) {
                if (version == 1) "Unexpected backpack in a version 1 file (character ${it.id})"
                else "Missing backpack (character ${it.id})"
            }
        }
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
    val backpack: BackpackDto? = null, // null only in a version 1 file (see CharacterCollectionDto)
) {
    companion object {
        fun of(c: Character) = CharacterDto(
            c.id.toString(), c.name, c.strong, c.smart, c.cute, c.heart, c.friendship, c.playerName, c.inPlay,
            BackpackDto.of(c.backpack)
        )
    }

    /** The character invariants are those of [Character] itself; a missing backpack (version 1) is the default one. */
    fun toDomain() = Character(
        parseUuid(id), name, strong, smart, cute, heart, friendship, playerName, inPlay,
        backpack?.toDomain() ?: Backpack.default()
    )
}

data class BackpackDto(val name: String, val capacity: Int, val items: List<String>) {
    companion object {
        fun of(b: Backpack) = BackpackDto(b.name, b.capacity, b.items)
    }

    /** Strict: the [Backpack] invariants apply as they are; nothing stored is repaired. */
    fun toDomain() = Backpack(name, capacity, items)
}
