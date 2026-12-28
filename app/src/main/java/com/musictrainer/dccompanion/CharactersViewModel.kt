package com.musictrainer.dccompanion

import androidx.compose.runtime.mutableStateListOf
import androidx.lifecycle.ViewModel

/** State and events of the "Suivi personnages" screen. In-memory only; survives Activity recreation. */
class CharactersViewModel : ViewModel() {
    private val _characters = mutableStateListOf<Character>()
    val characters: List<Character> get() = _characters

    private var nextId = 1

    /** Blank name -> first free "ChatonN". */
    fun onCharacterAdded(name: String, strong: Int, smart: Int, cute: Int) {
        val finalName = name.trim().ifEmpty { nextDefaultName(_characters.map { it.name }) }
        _characters.add(Character.create(nextId++, finalName, strong, smart, cute))
    }

    /** Blank name keeps the current one; current points are clamped to the new maximums. */
    fun onCharacterEdited(id: Int, name: String, strong: Int, smart: Int, cute: Int) {
        update(id) { it.edited(name.trim().ifEmpty { it.name }, strong, smart, cute) }
    }

    fun onCharacterDeleted(id: Int) { _characters.removeAll { it.id == id } }

    fun onHeartChanged(id: Int, delta: Int) = update(id) { it.withHeart(delta) }

    fun onFriendshipChanged(id: Int, delta: Int) = update(id) { it.withFriendship(delta) }

    private fun update(id: Int, transform: (Character) -> Character) {
        val i = _characters.indexOfFirst { it.id == id }
        if (i >= 0) _characters[i] = transform(_characters[i])
    }
}
