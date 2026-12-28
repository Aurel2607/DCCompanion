package com.musictrainer.dccompanion.persistence

import com.musictrainer.dccompanion.CharacterTemplate
import java.util.UUID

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
        val ids = templates.map { it.id }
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

    fun validate() {
        UUID.fromString(id) // throws IllegalArgumentException if malformed
        require(strong in 1..6 && smart in 1..6 && cute in 1..6) { "Quality out of range for template $id" }
    }

    fun toDomain() = CharacterTemplate(UUID.fromString(id), name, strong, smart, cute)
}
