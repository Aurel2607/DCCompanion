package com.musictrainer.dccompanion.talents

import java.util.Collections

/** Outcome of a change to a Chaton's talents, shared by [CharacterTalents] (rules) and the manager (state, catalog). */
enum class TalentResult(val message: String?) {
    Done(null),
    Unavailable("Modification des talents impossible : les données des Chatons ne sont pas disponibles."),
    NotFound("Ce Chaton n'existe plus."),
    InvalidId("Identifiant de talent invalide."),
    SameInitialTalents("Les deux talents initiaux doivent être différents."),
    InitialAlreadyAssigned("Les talents initiaux de ce Chaton sont déjà attribués et ne peuvent plus être modifiés."),
    AlreadyHeld("Ce Chaton possède déjà ce talent."),
    CatalogUnavailable("Référentiel des talents indisponible : impossible de vérifier ce talent."),
    UnknownTalent("Ce talent n'existe pas dans le référentiel."),
    NotAcquired("Ce talent n'est pas un talent acquis de ce Chaton."),
    InitialNotRemovable("Un talent initial ne peut pas être retiré."),
}

/** Result of one pure rule check on a [CharacterTalents]: the new value, or the reason of the refusal. */
sealed interface TalentEdit {
    data class Changed(val talents: CharacterTalents) : TalentEdit
    data class Refused(val result: TalentResult) : TalentEdit
}

/**
 * The talents of one Chaton, as identifiers only: the two [initial] talents (none until they are attributed, then
 * exactly two, distinct, and never removable or replaceable) and the [acquired] ones (any number, in the order
 * acquired, addable and removable). A talent is held at most once, initial and acquired together.
 *
 * Immutable value: the constructor copies the lists it receives and exposes read-only views of its own copies, so
 * neither the caller's lists nor the exposed ones can change it afterwards. The constructor is strict and holds the
 * invariants (it is what the file format uses: stored talents that break them are rejected, never repaired).
 *
 * It knows nothing of the catalog: an identifier whose definition is no longer available is kept like any other.
 * Whether a talent exists is checked once, when it is attributed, by the manager (see [TalentResult.UnknownTalent]).
 */
class CharacterTalents(initial: List<String>, acquired: List<String>) {
    val initial: List<String> = Collections.unmodifiableList(initial.toList())
    val acquired: List<String> = Collections.unmodifiableList(acquired.toList())

    init {
        require(this.initial.size == 0 || this.initial.size == INITIAL_COUNT) { "A Chaton has no initial talent or exactly $INITIAL_COUNT" }
        require(all.all { TalentDefinition.isValidId(it) }) { "Invalid talent id" }
        require(all.toSet().size == all.size) { "A talent is held only once" }
    }

    /** Initial then acquired talents. A new list each time. */
    val all: List<String> get() = initial + acquired

    val hasInitialTalents: Boolean get() = initial.isNotEmpty()

    operator fun contains(id: String) = id in initial || id in acquired

    /** Attributes the two initial talents, once and together. */
    fun withInitial(first: String, second: String): TalentEdit = when {
        !TalentDefinition.isValidId(first) || !TalentDefinition.isValidId(second) -> TalentEdit.Refused(TalentResult.InvalidId)
        first == second -> TalentEdit.Refused(TalentResult.SameInitialTalents)
        hasInitialTalents -> TalentEdit.Refused(TalentResult.InitialAlreadyAssigned)
        first in acquired || second in acquired -> TalentEdit.Refused(TalentResult.AlreadyHeld)
        else -> TalentEdit.Changed(CharacterTalents(listOf(first, second), acquired))
    }

    fun withAcquired(id: String): TalentEdit = when {
        !TalentDefinition.isValidId(id) -> TalentEdit.Refused(TalentResult.InvalidId)
        id in this -> TalentEdit.Refused(TalentResult.AlreadyHeld)
        else -> TalentEdit.Changed(CharacterTalents(initial, acquired + id))
    }

    /** Needs no catalog and no valid format: whatever was acquired can be removed, even if its definition is gone. */
    fun withoutAcquired(id: String): TalentEdit = when {
        id in initial -> TalentEdit.Refused(TalentResult.InitialNotRemovable)
        id !in acquired -> TalentEdit.Refused(TalentResult.NotAcquired)
        else -> TalentEdit.Changed(CharacterTalents(initial, acquired - id))
    }

    override fun equals(other: Any?) = other is CharacterTalents && initial == other.initial && acquired == other.acquired
    override fun hashCode() = initial.hashCode() * 31 + acquired.hashCode()
    override fun toString() = "CharacterTalents(initial=$initial, acquired=$acquired)"

    companion object {
        const val INITIAL_COUNT = 2

        val EMPTY = CharacterTalents(emptyList(), emptyList())
    }
}

/**
 * What the Chatons need from the talents catalog: the catalog while it is available, otherwise null (not configured,
 * unavailable, missing, invalid, loading). Passed EXPLICITLY to every consumer so that a forgotten wiring cannot pass
 * for an unavailable catalog.
 */
fun interface ITalentCatalogSource {
    fun current(): TalentCatalog?
}
