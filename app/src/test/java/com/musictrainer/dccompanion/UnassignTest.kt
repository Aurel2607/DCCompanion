package com.musictrainer.dccompanion

import com.musictrainer.dccompanion.persistence.CharacterCollectionDto
import com.musictrainer.dccompanion.persistence.JsonCharacterStore
import com.musictrainer.dccompanion.persistence.LoadResult
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** DEV-01.3: unassigning removes only the association with the player (fictitious data only). */
@OptIn(ExperimentalCoroutinesApi::class)
class UnassignTest {
    @get:Rule val folder = TemporaryFolder()

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun storeWith(vararg c: Character) = FakeCharacterStore(LoadResult.Loaded(CharacterCollectionDto.of(c.toList())))
    private fun vmWith(store: FakeCharacterStore) = CharactersViewModel(store)

    /** An assigned Chaton that has lived a little: distinctive points, not in play. */
    private val worn = assignedChaton(1, "Alice").withHeart(-3).withFriendship(-2)

    @Test
    fun unassigningAnOutOfPlayChatonMakesItAvailableAgain() {
        val vm = vmWith(storeWith(worn))
        assertEquals(UnassignResult.Done, vm.onCharacterUnassigned(testUuid(1)))
        val c = vm.characters.single()
        assertTrue(c.isAvailable)
        assertFalse(c.isAssigned)
        assertFalse(c.isInPlay)
        assertEquals(listOf(c), vm.available)
        assertTrue(vm.assigned.isEmpty())
    }

    @Test
    fun identityAndAllDataAreKept() {
        val vm = vmWith(storeWith(worn))
        vm.onCharacterUnassigned(testUuid(1))
        // Only the association changed.
        assertEquals(worn.copy(playerName = null), vm.characters.single())
        assertEquals(testUuid(1), vm.characters.single().id)
        assertEquals(2, vm.characters.single().heart)
        assertEquals(2, vm.characters.single().friendship)
        assertEquals(1, vm.characters.size)
    }

    @Test
    fun aChatonInPlayCannotBeUnassigned() {
        val store = storeWith(assignedChaton(1, "Alice", inPlay = true))
        val vm = vmWith(store)
        assertEquals(UnassignResult.InPlay, vm.onCharacterUnassigned(testUuid(1)))
        assertEquals("Alice", vm.characters.single().playerName)
        assertTrue(vm.characters.single().isInPlay)
        assertTrue(store.saved.isEmpty())
    }

    @Test
    fun itMustFirstBeRemovedFromPlay() {
        val vm = vmWith(storeWith(assignedChaton(1, "Alice", inPlay = true)))
        assertTrue(vm.onRemovedFromPlay(testUuid(1)))
        assertEquals(UnassignResult.Done, vm.onCharacterUnassigned(testUuid(1)))
        assertTrue(vm.characters.single().isAvailable)
    }

    @Test
    fun anAvailableOrUnknownChatonIsRefusedWithoutSaving() {
        val store = storeWith(availableChaton(1))
        val vm = vmWith(store)
        assertEquals(UnassignResult.NotAssigned, vm.onCharacterUnassigned(testUuid(1)))
        assertEquals(UnassignResult.NotFound, vm.onCharacterUnassigned(testUuid(99)))
        assertTrue(store.saved.isEmpty())
        assertTrue(vm.isConfirmedOnDisk)
    }

    @Test
    fun nothingChangesWhileTheCollectionIsNotLoaded() {
        val store = FakeCharacterStore(LoadResult.Failed(RuntimeException("boom")))
        val vm = vmWith(store)
        assertEquals(UnassignResult.Unavailable, vm.onCharacterUnassigned(testUuid(1)))
        assertTrue(store.saved.isEmpty())
    }

    @Test
    fun theFormerPlayerIsFreedForAnotherChaton() {
        val vm = vmWith(storeWith(worn, availableChaton(2)))
        // Before: the player already has a Chaton.
        assertEquals(AssignResult.PlayerNameTaken, vm.onCharacterAssigned(testUuid(2), " alice "))
        assertEquals(UnassignResult.Done, vm.onCharacterUnassigned(testUuid(1)))
        // After: free again, whatever the case of the name.
        assertEquals(AssignResult.Done, vm.onCharacterAssigned(testUuid(2), "ALICE"))
        assertEquals("ALICE", vm.characters.first { it.id == testUuid(2) }.playerName)
        assertTrue(vm.characters.first { it.id == testUuid(1) }.isAvailable)
    }

    @Test
    fun aNewAssignmentDoesNotResetTheChaton() {
        val vm = vmWith(storeWith(worn))
        vm.onCharacterUnassigned(testUuid(1))
        assertEquals(AssignResult.Done, vm.onCharacterAssigned(testUuid(1), "Bob"))
        assertEquals(worn.copy(playerName = "Bob"), vm.characters.single()) // same points, same identity, new player
        // It can be put in play again with its state intact.
        assertEquals(PutInPlayResult.Done, vm.onPutInPlay(testUuid(1)))
        assertEquals(2, vm.characters.single().heart)
    }

    @Test
    fun onlyAnAvailableChatonCanStillBeDeleted() {
        val vm = vmWith(storeWith(worn))
        assertFalse(vm.onCharacterDeleted(testUuid(1))) // assigned
        vm.onCharacterUnassigned(testUuid(1))
        assertTrue(vm.onCharacterDeleted(testUuid(1))) // available again
        assertTrue(vm.characters.isEmpty())
    }

    @Test
    fun unassignmentIsPersistedAndRestoredWithoutLoss() = runTest {
        val file = File(folder.root, "chatons.json")
        val first = testManager(JsonCharacterStore(file, Dispatchers.Main))
        // Build the state through the manager so the whole path is exercised.
        first.onCharacterCreated("Pixel", 3, 2, 4)
        val id = first.characters.single().id
        first.onCharacterAssigned(id, "Alice")
        first.onHeartChanged(id, -3)
        first.onCharacterUnassigned(id)
        val expected = first.characters.single()
        assertTrue(first.isConfirmedOnDisk)

        // "Restart": a new manager reads only what is on disk.
        val restored = testManager(JsonCharacterStore(file, Dispatchers.Main)).characters.single()
        assertEquals(expected, restored)
        assertTrue(restored.isAvailable)
        assertEquals(id, restored.id)
        assertEquals(2, restored.heart)
        assertFalse(file.readText().contains("playerName")) // the association is really gone from the file
    }

    @Test
    fun unassignmentIsSavedOnce_andAFailedSaveKeepsTheStateInMemory() {
        val store = storeWith(worn)
        val vm = vmWith(store)
        store.control.hold = true
        vm.onCharacterUnassigned(testUuid(1))
        store.control.pending.single().fail()
        assertTrue(vm.saveFailed)
        assertTrue(vm.characters.single().isAvailable) // still in memory, retry possible
        store.control.hold = false
        vm.onRetrySave()
        assertFalse(vm.saveFailed)
        assertTrue(store.saved.last().toDomain().single().isAvailable)
    }
}
