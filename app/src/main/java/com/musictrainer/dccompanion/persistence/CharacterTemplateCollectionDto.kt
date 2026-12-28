package com.musictrainer.dccompanion.persistence

import com.musictrainer.dccompanion.CharacterTemplate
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

/** Serializable snapshot of the template library (characterTemplates.json). Ids are UUID strings. */
data class CharacterTemplateCollectionDto(
    val version: Int,
    val templates: List<CharacterTemplateDto>,
) {
    companion object {
        const val CURRENT_VERSION = 1

        fun of(templates: List<CharacterTemplate>) = CharacterTemplateCollectionDto(
            CURRENT_VERSION, templates.map { CharacterTemplateDto.of(it) }
        )
    }

    /** Throws [IllegalArgumentException] if the data cannot describe a consistent library. */
    fun validate() {
        require(version == CURRENT_VERSION) { "Unsupported data version: $version" }
        val ids = templates.map { parseUuid(it.id) }
        require(ids.toSet().size == ids.size) { "Duplicate template ids" }
        templates.forEach { it.validate() }
    }

    fun toDomain(): List<CharacterTemplate> = templates.map { it.toDomain() }
}

data class CharacterTemplateDto(
    val id: String,
    val name: String,
    val strong: Int,
    val smart: Int,
    val cute: Int,
) {
    companion object {
        fun of(t: CharacterTemplate) = CharacterTemplateDto(t.id.toString(), t.name, t.strong, t.smart, t.cute)
    }

    /** The template invariants (Qualities 1..6) are those of [CharacterTemplate] itself. */
    fun validate() {
        toDomain()
    }

    fun toDomain() = CharacterTemplate(parseUuid(id), name, strong, smart, cute)
}
