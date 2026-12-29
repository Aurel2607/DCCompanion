package com.musictrainer.dccompanion

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import java.util.UUID

/**
 * The backpack being edited in its dialog: a DRAFT held by [CharactersViewModel], so that it (and the open dialog)
 * survives a rotation, like the data of the ViewModel, without going through a size-limited saved-state Bundle: the
 * number of objects is not bounded by it. Nothing reaches [CharacterManager] before [save], which sends name, capacity
 * and the whole content, including an object typed in [newItem] and not yet added, in a single call.
 * A process kill discards the draft (as it does for every other dialog).
 */
class BackpackDraft(val characterId: UUID, initial: Backpack) {
    /** One object being edited. The stable [key] keeps its row when others are added or removed. */
    class Item(val key: Int, text: String) {
        var text by mutableStateOf(text)
    }

    private var nextKey = initial.items.size

    var name by mutableStateOf(initial.name)
    var capacityText by mutableStateOf(initial.capacity.toString())
    val items = mutableStateListOf<Item>().apply { initial.items.forEachIndexed { i, t -> add(Item(i, t)) } }
    /** Text typed in "Nouvel objet", not yet added to [items]. */
    var newItem by mutableStateOf("")
    /** Reason of the last refusal; cleared by any change of the draft (see [changed]). */
    var error by mutableStateOf<String?>(null)

    /** Objects counted for the occupancy: the non-blank ones, including the pending [newItem]. */
    val filled get() = items.count { it.text.isNotBlank() } + if (newItem.isNotBlank()) 1 else 0

    /** The typed capacity when it is a strictly positive integer, else null. */
    val capacity get() = capacityText.toIntOrNull()?.takeIf(Backpack::isValidCapacity)

    val isOverCapacity get() = capacity?.let { filled > it } == true

    /** Any edit makes the previous refusal obsolete. */
    fun changed() { error = null }

    /** Adds [newItem] (trimmed) to the list; false when it is blank. */
    fun addNewItem(): Boolean {
        if (newItem.isBlank()) return false
        items.add(Item(nextKey++, newItem.trim()))
        newItem = ""
        error = null
        return true
    }

    fun remove(item: Item) {
        items.remove(item)
        error = null
    }

    /**
     * Sends the whole draft through [apply] (one call). An unparsable capacity is sent as 0 so the manager's own rule
     * produces the refusal. Returns true when the dialog may close ([BackpackResult.Done] or [BackpackResult.Unchanged]);
     * otherwise the draft is kept as it is and [error] holds the reason.
     */
    fun save(apply: (name: String, capacity: Int, items: List<String>) -> BackpackResult): Boolean {
        val result = apply(name, capacityText.toIntOrNull() ?: 0, items.map { it.text } + newItem)
        val closes = result == BackpackResult.Done || result == BackpackResult.Unchanged
        error = if (closes) null else result.message
        return closes
    }
}
