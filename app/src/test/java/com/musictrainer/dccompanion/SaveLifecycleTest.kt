package com.musictrainer.dccompanion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.musictrainer.dccompanion.persistence.CharacterCollectionDto
import com.musictrainer.dccompanion.persistence.LoadResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * One process-wide owner of the collection. ViewModels (here created and destroyed through a ViewModelStore, like an
 * Activity would) only consume it, so they can come and go without losing, duplicating or staling anything; saves are
 * ordered, one at a time, and a failure keeps the state in memory.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SaveLifecycleTest {
    private val store = FakeCharacterStore(
        LoadResult.Loaded(CharacterCollectionDto.of(listOf(availableChaton(1), assignedChaton(2, "Alice", inPlay = true))))
    )
    private lateinit var manager: CharacterManager

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        manager = testManager(store)
    }

    @After fun tearDown() = Dispatchers.resetMain()

    private fun vm(owner: ViewModelStore) =
        ViewModelProvider(owner, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <V : ViewModel> create(modelClass: Class<V>): V = CharactersViewModel(manager) as V
        })[CharactersViewModel::class.java]

    @Test
    fun aPendingSaveSurvivesTheViewModelDestruction() {
        val owner = ViewModelStore()
        store.control.hold = true
        vm(owner).onCharacterAssigned(testUuid(1), "Bob")
        assertFalse(manager.isConfirmedOnDisk)
        owner.clear() // the Activity/ViewModel goes away mid-write
        store.control.pending.single().succeed()
        assertTrue(manager.isConfirmedOnDisk)
        assertEquals("Bob", store.saved.single().toDomain().first { it.id == testUuid(1) }.playerName)
    }

    @Test
    fun aNewViewModelSeesTheSameStateNeverAStaleCopy() {
        val first = ViewModelStore()
        vm(first).onRemovedFromPlay(testUuid(2))
        first.clear()
        val again = vm(ViewModelStore())
        assertTrue(again.inPlay.isEmpty())
        assertEquals(2, again.characters.size)
        assertSame(manager.characters, again.characters)
    }

    @Test
    fun writesAreOrderedOneAtATimeAndOnlyTheLatestStateIsKept() {
        store.control.hold = true
        val vm = vm(ViewModelStore())
        vm.onHeartChanged(testUuid(2), -1)
        vm.onHeartChanged(testUuid(2), -1)
        vm.onHeartChanged(testUuid(2), -1)
        assertEquals(1, store.control.pending.size) // one write at a time; the later changes are conflated
        store.control.pending[0].succeed() // first write released: the latest snapshot follows
        assertEquals(2, store.control.pending.size)
        store.control.pending[1].succeed()
        assertEquals(1, store.control.maxInFlight)
        assertEquals(2, store.saved.last().toDomain().first { it.id == testUuid(2) }.heart)
        assertTrue(manager.isConfirmedOnDisk)
    }

    @Test
    fun aFailedSaveKeepsTheStateInMemoryAndRetryWritesIt() {
        val vm = vm(ViewModelStore())
        store.control.hold = true
        vm.onCharacterAssigned(testUuid(1), "Bob")
        store.control.pending.single().fail()
        assertTrue(vm.saveFailed)
        assertFalse(vm.isConfirmedOnDisk)
        assertEquals("Bob", vm.characters.first { it.id == testUuid(1) }.playerName) // still in memory
        store.control.hold = false
        vm.onRetrySave()
        assertFalse(vm.saveFailed)
        assertTrue(vm.isConfirmedOnDisk)
        assertEquals("Bob", store.saved.last().toDomain().first { it.id == testUuid(1) }.playerName)
    }

    @Test
    fun invalidOrNoOpChangesTriggerNoSave() {
        val vm = vm(ViewModelStore())
        vm.onPutInPlay(testUuid(2)) // already in play
        vm.onCharacterAssigned(testUuid(1), "alice") // player already used
        vm.onCharacterDeleted(testUuid(2)) // assigned: cannot be deleted
        vm.onRemovedFromPlay(testUuid(1)) // available: already out of play, no-op
        vm.onPutInPlay(testUuid(1)) // not assigned
        assertTrue(store.saved.isEmpty())
        assertTrue(vm.isConfirmedOnDisk)
    }

    @Test
    fun removalFromPlayIsPersistedWithoutLoss() {
        val vm = vm(ViewModelStore())
        vm.onHeartChanged(testUuid(2), -2)
        vm.onRemovedFromPlay(testUuid(2))
        val saved = store.saved.last().toDomain().first { it.id == testUuid(2) }
        assertEquals("Alice", saved.playerName)
        assertFalse(saved.inPlay)
        assertEquals(3, saved.heart)
        vm.onPutInPlay(testUuid(2))
        assertEquals(saved.copy(inPlay = true), store.saved.last().toDomain().first { it.id == testUuid(2) })
    }
}
