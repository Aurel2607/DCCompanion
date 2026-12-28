package com.musictrainer.dccompanion

import com.musictrainer.dccompanion.persistence.CharacterCollectionDto
import com.musictrainer.dccompanion.persistence.CharacterDto
import com.musictrainer.dccompanion.persistence.LoadResult
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CharactersViewModelPersistenceTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private val stored = CharacterCollectionDto(
        version = 1, nextId = 8,
        characters = listOf(CharacterDto(id = 5, name = "Minou", strong = 3, smart = 2, cute = 4, heart = 2, friendship = 1))
    )

    @Test
    fun firstUseStartsEmptyAndReady() {
        val vm = CharactersViewModel(FakeCharacterStore(LoadResult.Missing))
        assertEquals(LoadStatus.Ready, vm.loadStatus)
        assertTrue(vm.characters.isEmpty())
    }

    @Test
    fun loadedCollectionRestoresCharactersPointsAndNextId() {
        val store = FakeCharacterStore(LoadResult.Loaded(stored))
        val vm = CharactersViewModel(store)
        assertEquals(LoadStatus.Ready, vm.loadStatus)
        val c = vm.characters.single()
        assertEquals(testCharacter(5, "Minou", 3, 2, 4, 2, 1), c)
        assertEquals(5, c.heartMax)
        vm.onCharacterAdded("Nouveau", 1, 1, 1)
        assertEquals(8, vm.characters.last().id)
        assertEquals(9, store.saved.last().nextId)
    }

    @Test
    fun modificationsAreLockedWhileLoading() {
        val store = FakeCharacterStore(LoadResult.Loaded(stored)).apply { loadGate = CompletableDeferred() }
        val vm = CharactersViewModel(store)
        assertEquals(LoadStatus.Loading, vm.loadStatus)
        vm.onCharacterAdded("X", 1, 1, 1)
        assertTrue(vm.characters.isEmpty())
        assertTrue(store.saved.isEmpty())
        store.loadGate!!.complete(Unit)
        assertEquals(LoadStatus.Ready, vm.loadStatus)
        assertEquals(1, vm.characters.size)
    }

    @Test
    fun loadFailureLocksCollectionAndNeverSaves() {
        val store = FakeCharacterStore(LoadResult.Failed(IOException("boom")))
        val vm = CharactersViewModel(store)
        assertTrue(vm.loadStatus is LoadStatus.Failed)
        vm.onCharacterAdded("X", 1, 1, 1)
        vm.onCharacterEdited(1, "Y", 2, 2, 2)
        vm.onHeartChanged(1, -1)
        vm.onCharacterDeleted(1)
        vm.onRetrySave()
        assertTrue(vm.characters.isEmpty())
        assertTrue(store.saved.isEmpty())
    }

    @Test
    fun retryLoadAfterFailureRecovers() {
        val store = FakeCharacterStore(LoadResult.Failed(IOException("boom")))
        val vm = CharactersViewModel(store)
        store.loadResult = LoadResult.Loaded(stored)
        vm.onRetryLoad()
        assertEquals(LoadStatus.Ready, vm.loadStatus)
        assertEquals(1, vm.characters.size)
        assertEquals(2, store.loadCount)
        assertTrue(store.saved.isEmpty()) // loading alone never writes
    }

    @Test
    fun everyModificationIsSavedInOrder() {
        val store = FakeCharacterStore()
        val vm = CharactersViewModel(store)
        vm.onCharacterAdded("A", 2, 2, 3)
        vm.onHeartChanged(1, -1)
        vm.onFriendshipChanged(1, -2)
        vm.onCharacterEdited(1, "B", 3, 3, 3)
        vm.onCharacterDeleted(1)
        assertEquals(5, store.saved.size)
        assertEquals(3, store.saved[1].characters.single().heart)
        assertEquals(1, store.saved[2].characters.single().friendship)
        assertEquals("B", store.saved[3].characters.single().name)
        assertTrue(store.saved[4].characters.isEmpty())
        assertEquals(2, store.saved[4].nextId) // next id is kept after deletion
    }

    @Test
    fun emptyCollectionIsSaved() {
        val store = FakeCharacterStore(LoadResult.Loaded(stored))
        val vm = CharactersViewModel(store)
        vm.onCharacterDeleted(5)
        assertTrue(store.saved.last().characters.isEmpty())
    }

    @Test
    fun saveFailureKeepsStateReportsErrorAndRetrySucceeds() {
        val store = FakeCharacterStore().apply { saveFailure = IOException("disk full") }
        val vm = CharactersViewModel(store)
        vm.onCharacterAdded("A", 2, 2, 2)
        assertTrue(vm.saveFailed)
        assertEquals(1, vm.characters.size) // memory state kept
        store.saveFailure = null
        vm.onRetrySave()
        assertFalse(vm.saveFailed)
        assertEquals("A", store.saved.last().characters.single().name)
    }

    @Test
    fun nextSuccessfulSaveClearsErrorAndWritesLatestState() {
        val store = FakeCharacterStore().apply { saveFailure = IOException("disk full") }
        val vm = CharactersViewModel(store)
        vm.onCharacterAdded("A", 2, 2, 2)
        store.saveFailure = null
        vm.onCharacterAdded("B", 2, 2, 2)
        assertFalse(vm.saveFailed)
        assertEquals(listOf("A", "B"), store.saved.last().characters.map { it.name })
    }
}
