package com.musictrainer.dccompanion

import java.util.UUID

/**
 * Reusable character sheet. Its [id] is a permanent random UUID, generated once at creation and never changed:
 * it is the template's identity (not its name) and needs no shared counter, so it cannot collide with
 * references kept elsewhere even if the library file is lost and rebuilt.
 */
data class CharacterTemplate(
    val id: UUID,
    val name: String,
    val strong: Int,
    val smart: Int,
    val cute: Int,
) {
    init {
        require(strong in 1..6 && smart in 1..6 && cute in 1..6) { "Qualities must be between 1 and 6" }
    }

    val heartMax get() = strong + smart
    val friendshipMax get() = cute

    /** Editing a template never touches characters already created from it, and keeps its [id]. */
    fun edited(name: String, strong: Int, smart: Int, cute: Int) = copy(name = name, strong = strong, smart = smart, cute = cute)
}

/** Ids of the templates currently used by active characters: those templates are "in play". */
fun templateIdsOf(characters: List<Character>): Set<UUID> = characters.mapNotNull { it.templateId }.toSet()

/** Which templates are in play, or [Unknown] when the active group cannot be read (loading or failed). */
sealed interface TemplatesInPlay {
    fun allowsDeletionOf(id: UUID): Boolean

    data class Known(val ids: Set<UUID>) : TemplatesInPlay {
        override fun allowsDeletionOf(id: UUID) = id !in ids
    }

    /** Whether a template is in play cannot be determined, so none may be deleted. */
    data object Unknown : TemplatesInPlay {
        override fun allowsDeletionOf(id: UUID) = false
    }
}
