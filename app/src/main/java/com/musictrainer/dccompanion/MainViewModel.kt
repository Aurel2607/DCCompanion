package com.musictrainer.dccompanion

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel

/** Single owner of all UI state; survives Activity recreation (rotation). In-memory only. */
class MainViewModel : ViewModel() {
    // Navigation
    var tab by mutableIntStateOf(0)

    // Draw settings
    var qualityType by mutableIntStateOf(0)
    var qualityValue by mutableIntStateOf(3)
    var difficulty by mutableIntStateOf(2) // 1..4
    var circ by mutableIntStateOf(1) // dice count = circ + 2

    // Draw input
    var friendship by mutableIntStateOf(0)
    val dice = mutableStateListOf<Int?>(null, null, null, null)

    // Characters
    val characters = mutableStateListOf<Character>()
    private var nextId = 1
    fun newId() = nextId++
}
