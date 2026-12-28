package com.musictrainer.dccompanion

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

/** State and events of the "Tirage" screen. In-memory only; survives Activity recreation. */
class ResolutionViewModel : ViewModel() {
    var qualityType by mutableIntStateOf(0); private set
    var qualityValue by mutableIntStateOf(3); private set
    var difficulty by mutableIntStateOf(2); private set // 1..4
    var circumstances by mutableIntStateOf(1); private set // 0 = disadvantage, 1 = normal, 2 = advantage
    var friendship by mutableIntStateOf(0); private set

    private val _dice = mutableStateListOf<Int?>(null, null, null, null)
    val dice: List<Int?> get() = _dice

    val diceCount: Int get() = circumstances + 2
    val activeDice: List<Int?> get() = _dice.take(diceCount)
    val resolution: Resolution get() = resolve(qualityValue, difficulty, activeDice, friendship)

    fun onQualityTypeSelected(index: Int) { qualityType = index.coerceIn(0, 2) }
    fun onQualityValueSelected(value: Int) { qualityValue = value.coerceIn(1, 6) }
    fun onDifficultySelected(value: Int) { difficulty = value.coerceIn(1, 4) }
    fun onCircumstancesSelected(index: Int) { circumstances = index.coerceIn(0, 2) }

    /** Selects [face] for die [index]; selecting the current face again clears the die. */
    fun onDieSelected(index: Int, face: Int) {
        if (index !in _dice.indices) return
        _dice[index] = if (_dice[index] == face) null else face
    }

    fun onFriendshipChanged(delta: Int) { friendship = (friendship + delta).coerceIn(0, 4) }

    /** Clears dice and spent friendship; settings are kept. */
    fun onNewTest() {
        for (i in _dice.indices) _dice[i] = null
        friendship = 0
    }
}
