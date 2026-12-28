package com.musictrainer.dccompanion

import androidx.lifecycle.ViewModel
import java.util.UUID

/** Initial loading state of the persisted collection. */
sealed interface LoadStatus {
    data object Loading : LoadStatus
    data object Ready : LoadStatus
    /** The stored data could not be read: the collection is unknown, so it is locked and never saved. */
    data class Failed(val message: String) : LoadStatus
}

/**
 * Consumer of the application-wide [CharacterGroupManager] for the "Suivi personnages" screen: it only exposes its
 * state and forwards events. It owns no copy and no save, so destroying it loses nothing.
 */
class CharactersViewModel(private val group: CharacterGroupManager) : ViewModel() {
    val characters: List<Character> get() = group.characters
    val loadStatus: LoadStatus get() = group.loadStatus
    val saveFailed: Boolean get() = group.saveFailed
    val isConfirmedOnDisk: Boolean get() = group.isConfirmedOnDisk
    val templateIdsInPlay: Set<UUID> get() = group.templateIdsInPlay
    /** For deletion decisions: known only when the group is confirmed on disk. */
    val templatesInPlay: TemplatesInPlay get() = group.templatesInPlay
    /** For display (badge): the current in-memory group, whatever the state of its save. */
    val templatesInPlayForDisplay: TemplatesInPlay get() = group.templatesInPlayForDisplay

    fun onRetryLoad() = group.onRetryLoad()
    fun onRetrySave() = group.onRetrySave()
    fun onCharacterAdded(name: String, strong: Int, smart: Int, cute: Int, playerName: String = "") =
        group.onCharacterAdded(name, strong, smart, cute, playerName)
    fun onCharacterAddedFromTemplate(template: CharacterTemplate, playerName: String = ""): Boolean =
        group.onCharacterAddedFromTemplate(template, playerName)
    fun onCharacterEdited(id: Int, name: String, strong: Int, smart: Int, cute: Int, playerName: String = "") =
        group.onCharacterEdited(id, name, strong, smart, cute, playerName)
    fun onCharacterDeleted(id: Int) = group.onCharacterDeleted(id)
    fun onHeartChanged(id: Int, delta: Int) = group.onHeartChanged(id, delta)
    fun onFriendshipChanged(id: Int, delta: Int) = group.onFriendshipChanged(id, delta)
}
