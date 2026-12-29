package com.musictrainer.dccompanion

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import com.musictrainer.dccompanion.talents.TalentsDraft
import java.util.UUID

/** Initial loading state of the persisted collection. */
sealed interface LoadStatus {
    data object Loading : LoadStatus
    data object Ready : LoadStatus
    /** The stored data could not be read or migrated: the collection is unknown, so it is locked and never saved. */
    data class Failed(val message: String) : LoadStatus
}

/**
 * Consumer of the application-wide [CharacterManager] for the "Partie" and "Chatons" screens: it only exposes its
 * state and forwards events. It owns no copy and no save, so destroying it loses nothing (only the transient
 * backpack draft, see [BackpackDraft]).
 */
class CharactersViewModel(private val manager: CharacterManager) : ViewModel() {
    val characters: List<Character> get() = manager.characters
    /** Chatons without a player. */
    val available: List<Character> get() = manager.characters.filter { it.isAvailable }
    /** Chatons associated with a player, in play or not. */
    val assigned: List<Character> get() = manager.characters.filter { it.isAssigned }
    /** Assigned Chatons taking part in the current game. */
    val inPlay: List<Character> get() = manager.characters.filter { it.isInPlay }
    /** Assigned Chatons that can still be put in play. */
    val assignedOutOfPlay: List<Character> get() = manager.characters.filter { it.isAssigned && !it.isInPlay }

    val loadStatus: LoadStatus get() = manager.loadStatus
    val saveFailed: Boolean get() = manager.saveFailed
    val isConfirmedOnDisk: Boolean get() = manager.isConfirmedOnDisk

    fun onRetryLoad() = manager.onRetryLoad()
    fun onRetrySave() = manager.onRetrySave()
    fun onCharacterCreated(
        name: String, strong: Int, smart: Int, cute: Int,
        backpackName: String = "", backpackCapacity: Int = Backpack.DEFAULT_CAPACITY,
    ) = manager.onCharacterCreated(name, strong, smart, cute, backpackName, backpackCapacity)
    fun onCharacterCreatedWithTalents(
        name: String, strong: Int, smart: Int, cute: Int,
        backpackName: String, backpackCapacity: Int, firstTalent: String, secondTalent: String,
    ): CreateResult = manager.onCharacterCreatedWithTalents(
        name, strong, smart, cute, backpackName, backpackCapacity, firstTalent, secondTalent
    )
    fun onBackpackChanged(id: UUID, name: String, capacity: Int, items: List<String>): BackpackResult =
        manager.onBackpackChanged(id, name, capacity, items)

    /** The talents window in progress (null = closed). Kept here so it survives a rotation; see [TalentsDraft]. */
    var talentsDraft by mutableStateOf<TalentsDraft?>(null); private set

    /** Opens the talents window of the Chaton; nothing happens if it no longer exists. */
    fun onTalentsOpened(id: UUID) {
        if (manager.characters.none { it.id == id }) return
        talentsDraft = TalentsDraft(id)
    }

    fun onTalentsDismissed() { talentsDraft = null }

    /** Sends the two chosen initial talents in one call, after the explicit confirmation. */
    fun onInitialTalentsConfirmed() {
        val d = talentsDraft ?: return
        val first = d.first
        val second = d.second
        if (first == null || second == null) return
        d.afterInitial(manager.onInitialTalentsAssigned(d.characterId, first, second))
    }

    fun onTalentAcquired(talentId: String) {
        val d = talentsDraft ?: return
        d.afterAcquired(manager.onTalentAcquired(d.characterId, talentId))
    }

    /** Removes the acquired talent whose removal was confirmed. */
    fun onTalentRemovalConfirmed() {
        val d = talentsDraft ?: return
        val id = d.confirmingRemoval ?: return
        d.afterRemoval(manager.onTalentRemoved(d.characterId, id))
    }

    /** The backpack dialog in progress (null = closed). Kept here so it survives a rotation; see [BackpackDraft]. */
    var backpackDraft by mutableStateOf<BackpackDraft?>(null); private set

    /** Opens the dialog on the current backpack of the Chaton; nothing happens if it no longer exists. */
    fun onBackpackOpened(id: UUID) {
        val c = manager.characters.firstOrNull { it.id == id } ?: return
        backpackDraft = BackpackDraft(id, c.backpack)
    }

    /** Throws the draft away. */
    fun onBackpackDismissed() { backpackDraft = null }

    /** Saves the whole draft in one call; the dialog closes on Done/Unchanged, otherwise draft and dialog stay. */
    fun onBackpackSaved() {
        val draft = backpackDraft ?: return
        if (draft.save { name, capacity, items -> manager.onBackpackChanged(draft.characterId, name, capacity, items) }) {
            backpackDraft = null
        }
    }
    fun onCharacterAssigned(id: UUID, playerName: String = ""): AssignResult = manager.onCharacterAssigned(id, playerName)
    fun onCharacterUnassigned(id: UUID): UnassignResult = manager.onCharacterUnassigned(id)
    fun onPutInPlay(id: UUID): PutInPlayResult = manager.onPutInPlay(id)
    fun onRemovedFromPlay(id: UUID) = manager.onRemovedFromPlay(id)
    fun onCharacterEdited(id: UUID, name: String, strong: Int, smart: Int, cute: Int, playerName: String = "") =
        manager.onCharacterEdited(id, name, strong, smart, cute, playerName)
    fun onCharacterDeleted(id: UUID) = manager.onCharacterDeleted(id)
    fun onHeartChanged(id: UUID, delta: Int) = manager.onHeartChanged(id, delta)
    fun onFriendshipChanged(id: UUID, delta: Int) = manager.onFriendshipChanged(id, delta)
}
