package com.musictrainer.dccompanion

import androidx.lifecycle.ViewModel
import com.musictrainer.dccompanion.persistence.IMapStore
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Holds the reference of the chosen map image (null: none chosen yet) and persists it on every change. */
class MapViewModel(private val store: IMapStore) : ViewModel() {
    private val _mapUri = MutableStateFlow(store.load())
    val mapUri: StateFlow<String?> = _mapUri

    fun onMapChosen(uri: String) {
        if (uri == _mapUri.value) return
        store.save(uri)
        _mapUri.value = uri
    }
}
