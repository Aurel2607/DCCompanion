package com.musictrainer.dccompanion

import com.musictrainer.dccompanion.persistence.IMapStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MapViewModelTest {
    private class FakeMapStore(var uri: String? = null, var saves: Int = 0) : IMapStore {
        override fun load() = uri
        override fun save(uri: String?) { this.uri = uri; saves++ }
    }

    @Test
    fun noMapByDefault() {
        assertNull(MapViewModel(FakeMapStore()).mapUri.value)
    }

    @Test
    fun savedReferenceIsRestored() {
        assertEquals("content://maps/a", MapViewModel(FakeMapStore("content://maps/a")).mapUri.value)
    }

    @Test
    fun choosingAMapPersistsIt() {
        val store = FakeMapStore()
        val vm = MapViewModel(store)
        vm.onMapChosen("content://maps/b")
        assertEquals("content://maps/b", vm.mapUri.value)
        assertEquals("content://maps/b", store.uri)
    }

    @Test
    fun choosingTheSameMapDoesNotSaveAgain() {
        val store = FakeMapStore("content://maps/a")
        MapViewModel(store).onMapChosen("content://maps/a")
        assertEquals(0, store.saves)
    }
}
