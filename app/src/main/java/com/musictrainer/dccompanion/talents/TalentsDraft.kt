package com.musictrainer.dccompanion.talents

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.UUID

/** What the talents window of a Chaton is showing. */
sealed interface TalentsView {
    data object Main : TalentsView
    /** Choosing one of the two initial talents ([slot] 0 or 1). */
    data class PickInitial(val slot: Int) : TalentsView
    data object PickAcquired : TalentsView
}

/**
 * The talents window of one Chaton, in progress: a DRAFT held by the ViewModel (like [com.musictrainer.dccompanion.BackpackDraft]),
 * so that it survives a rotation and the opening of the data folder window above it. It holds identifiers and
 * display state only, never a definition: what is shown is always resolved from the current catalog, so it cannot be
 * stale. Nothing reaches the manager from here; the ViewModel sends one call per confirmed action and reports the
 * [TalentResult] back through the `after…` methods. A process kill discards the draft.
 */
class TalentsDraft(val characterId: UUID) {
    var view by mutableStateOf<TalentsView>(TalentsView.Main); private set

    /** The two initial talents being chosen, not yet attributed. */
    var first by mutableStateOf<String?>(null); private set
    var second by mutableStateOf<String?>(null); private set

    /** The attribution of the initial talents is waiting for the explicit confirmation. */
    var confirmingInitial by mutableStateOf(false); private set

    /** The acquired talent whose removal is waiting for confirmation. */
    var confirmingRemoval by mutableStateOf<String?>(null); private set

    /** The talent whose description is shown. */
    var infoId by mutableStateOf<String?>(null); private set

    /** Reason of the last refusal; cleared by any new action. */
    var message by mutableStateOf<String?>(null); private set

    fun choice(slot: Int): String? = if (slot == 0) first else second
    fun otherChoice(slot: Int): String? = choice(1 - slot)

    /** Both chosen and different: the attribution can be proposed. */
    val canAttribute get() = first != null && second != null && first != second

    /** The identifiers that cannot be chosen for [slot]: the one chosen for the other slot. */
    fun excludedFor(slot: Int): List<String> = listOfNotNull(otherChoice(slot))

    fun openPickInitial(slot: Int) { require(slot in 0..1); message = null; view = TalentsView.PickInitial(slot) }
    fun openPickAcquired() { message = null; view = TalentsView.PickAcquired }

    /** Records the choice of the current picker; refused (false) when it is the other slot's choice. */
    fun choose(slot: Int, id: String): Boolean {
        if (id == otherChoice(slot)) return false
        if (slot == 0) first = id else second = id
        message = null
        view = TalentsView.Main
        return true
    }

    fun askAttribution() { if (canAttribute) { message = null; confirmingInitial = true } }
    fun cancelAttribution() { confirmingInitial = false }
    fun askRemoval(id: String) { message = null; confirmingRemoval = id }
    fun cancelRemoval() { confirmingRemoval = null }
    fun showInfo(id: String) { infoId = id }
    fun hideInfo() { infoId = null }

    /**
     * Back from a sub-view or an overlay: closes the innermost one. False when there is nothing to close, i.e. the
     * window itself is to be dismissed.
     */
    fun back(): Boolean = when {
        infoId != null -> { infoId = null; true }
        confirmingInitial -> { confirmingInitial = false; true }
        confirmingRemoval != null -> { confirmingRemoval = null; true }
        view != TalentsView.Main -> { view = TalentsView.Main; true }
        else -> false
    }

    /** Result of the confirmed attribution of both initial talents. */
    fun afterInitial(result: TalentResult) {
        confirmingInitial = false
        if (result == TalentResult.Done) { first = null; second = null; message = null } else message = result.message
    }

    /** Result of acquiring a talent chosen in the picker. */
    fun afterAcquired(result: TalentResult) {
        if (result == TalentResult.Done) { message = null; view = TalentsView.Main } else message = result.message
    }

    /** Result of the confirmed removal. */
    fun afterRemoval(result: TalentResult) {
        confirmingRemoval = null
        message = if (result == TalentResult.Done) null else result.message
    }
}
