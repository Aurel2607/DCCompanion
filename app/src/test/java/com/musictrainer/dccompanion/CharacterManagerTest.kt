package com.musictrainer.dccompanion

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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** Lifecycle of a Chaton: available -> assigned -> in play -> out of play -> in play again, never copied or reset. */
@OptIn(ExperimentalCoroutinesApi::class)
class CharacterManagerTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun storeWith(vararg c: Character) = FakeCharacterStore(LoadResult.Loaded(CharacterCollectionDto.of(c.toList())))
    private fun vmWith(vararg c: Character, store: FakeCharacterStore = storeWith(*c)) = CharactersViewModel(store)

    private val ids = generateSequence(1) { it + 1 }.map { testUuid(900 + it) }.iterator()
    private fun managerWith(store: FakeCharacterStore) = testManager(store, newId = { ids.next() })

    // --- creation ---

    @Test
    fun createdChatonIsAvailableWithFullPointsAndAStableId() {
        val store = FakeCharacterStore()
        val m = managerWith(store)
        assertTrue(m.onCharacterCreated("Pixel", 3, 2, 4))
        val c = m.characters.single()
        assertEquals(testUuid(901), c.id)
        assertTrue(c.isAvailable)
        assertEquals(5, c.heart)
        assertEquals(4, c.friendship)
        assertEquals(1, store.saved.size)
    }

    @Test
    fun blankNameGetsFirstFreeDefaultName() {
        val m = managerWith(storeWith(availableChaton(1, "Chaton1")))
        m.onCharacterCreated("  ", 2, 2, 2)
        assertEquals("Chaton2", m.characters.last().name)
    }

    @Test
    fun invalidQualitiesAreRefusedAndNothingIsSaved() {
        val store = FakeCharacterStore()
        val m = managerWith(store)
        assertFalse(m.onCharacterCreated("X", 0, 2, 2))
        assertTrue(m.characters.isEmpty())
        assertTrue(store.saved.isEmpty())
    }

    // --- assignment ---

    @Test
    fun assigningMakesTheChatonAssignedButNotInPlay() {
        val vm = vmWith(availableChaton(1))
        assertEquals(AssignResult.Done, vm.onCharacterAssigned(testUuid(1), "Alice"))
        val c = vm.characters.single()
        assertTrue(c.isAssigned)
        assertEquals("Alice", c.playerName)
        assertFalse(c.isInPlay)
        assertEquals(testUuid(1), c.id) // same identity
    }

    @Test
    fun blankPlayerGetsFirstFreeAutomaticName() {
        val vm = vmWith(availableChaton(1), assignedChaton(2, "Joueuse1"))
        assertEquals(AssignResult.Done, vm.onCharacterAssigned(testUuid(1)))
        assertEquals("Joueuse2", vm.characters.first { it.id == testUuid(1) }.playerName)
    }

    @Test
    fun aPlayerCannotHaveTwoChatons_ignoringCaseAndSpaces() {
        val store = storeWith(availableChaton(1), assignedChaton(2, "Alice"))
        val vm = vmWith(store = store)
        assertEquals(AssignResult.PlayerNameTaken, vm.onCharacterAssigned(testUuid(1), "  ALICE "))
        assertTrue(vm.characters.first { it.id == testUuid(1) }.isAvailable)
        assertTrue(store.saved.isEmpty())
    }

    @Test
    fun anAssignedChatonCannotBeAssignedAgain() {
        val vm = vmWith(assignedChaton(1, "Alice"))
        assertEquals(AssignResult.NotAvailable, vm.onCharacterAssigned(testUuid(1), "Bob"))
        assertEquals("Alice", vm.characters.single().playerName)
    }

    @Test
    fun assigningAnUnknownChatonIsRefused() {
        val vm = vmWith(availableChaton(1))
        assertEquals(AssignResult.NotFound, vm.onCharacterAssigned(testUuid(99), "Bob"))
    }

    // --- in play ---

    @Test
    fun anAvailableChatonCannotBePutInPlay() {
        val vm = vmWith(availableChaton(1))
        assertEquals(PutInPlayResult.NotAssigned, vm.onPutInPlay(testUuid(1)))
        assertTrue(vm.inPlay.isEmpty())
    }

    @Test
    fun putInPlayDoesNotCopyTheChaton() {
        val vm = vmWith(assignedChaton(1, "Alice").withHeart(-2))
        assertEquals(PutInPlayResult.Done, vm.onPutInPlay(testUuid(1)))
        assertEquals(1, vm.characters.size) // no copy
        assertEquals(listOf(testUuid(1)), vm.inPlay.map { it.id })
        assertEquals(3, vm.inPlay.single().heart) // data untouched
    }

    @Test
    fun aChatonIsInPlayAtMostOnce() {
        val vm = vmWith(assignedChaton(1, "Alice", inPlay = true))
        assertEquals(PutInPlayResult.AlreadyInPlay, vm.onPutInPlay(testUuid(1)))
        assertEquals(1, vm.inPlay.size)
        assertEquals(1, vm.characters.size)
    }

    @Test
    fun removalFromPlayThenPutBackKeepsTheStateWithoutReset() {
        val store = storeWith(assignedChaton(1, "Alice", inPlay = true))
        val vm = vmWith(store = store)
        vm.onHeartChanged(testUuid(1), -4)
        vm.onFriendshipChanged(testUuid(1), -3)
        val before = vm.characters.single()
        assertTrue(vm.onRemovedFromPlay(testUuid(1)))
        // Removed: still there, still assigned, nothing lost.
        val removed = vm.characters.single()
        assertTrue(removed.isAssigned && !removed.isInPlay)
        assertEquals(before.copy(inPlay = false), removed)
        assertEquals(listOf(removed), vm.assignedOutOfPlay)
        assertEquals(PutInPlayResult.Done, vm.onPutInPlay(testUuid(1)))
        assertEquals(before, vm.characters.single())
        assertEquals(1, vm.characters.size)
    }

    @Test
    fun removingFromPlayNeverDeletes() {
        val vm = vmWith(assignedChaton(1, "Alice", inPlay = true))
        vm.onRemovedFromPlay(testUuid(1))
        assertEquals(1, vm.characters.size)
        assertFalse(vm.onCharacterDeleted(testUuid(1)))
        assertEquals(1, vm.characters.size)
    }

    // --- deletion, edition ---

    @Test
    fun onlyAnAvailableChatonCanBeDeleted() {
        val store = storeWith(availableChaton(1), assignedChaton(2, "Alice"), assignedChaton(3, "Bob", inPlay = true))
        val vm = vmWith(store = store)
        assertFalse(vm.onCharacterDeleted(testUuid(2)))
        assertFalse(vm.onCharacterDeleted(testUuid(3)))
        assertEquals(3, vm.characters.size)
        assertTrue(store.saved.isEmpty())
        assertTrue(vm.onCharacterDeleted(testUuid(1)))
        assertEquals(listOf(testUuid(2), testUuid(3)), vm.characters.map { it.id })
    }

    @Test
    fun editingKeepsIdentityAndAssignment() {
        val vm = vmWith(assignedChaton(1, "Alice", inPlay = true))
        vm.onCharacterEdited(testUuid(1), "Neuf", 2, 2, 2)
        val c = vm.characters.single()
        assertEquals(testUuid(1), c.id)
        assertEquals("Neuf", c.name)
        assertEquals("Alice", c.playerName)
        assertTrue(c.isInPlay)
    }

    @Test
    fun editingAnAvailableChatonNeverGivesItAPlayer() {
        val vm = vmWith(availableChaton(1))
        vm.onCharacterEdited(testUuid(1), "Neuf", 2, 2, 2, playerName = "Alice")
        assertTrue(vm.characters.single().isAvailable)
    }

    @Test
    fun editingCannotGiveAPlayerNameAlreadyUsed() {
        val store = storeWith(assignedChaton(1, "Alice"), assignedChaton(2, "Bob"))
        val vm = vmWith(store = store)
        assertFalse(vm.onCharacterEdited(testUuid(2), "Minou2", 3, 2, 4, playerName = " alice"))
        assertEquals("Bob", vm.characters.first { it.id == testUuid(2) }.playerName)
        assertTrue(store.saved.isEmpty())
    }

    @Test
    fun heartAndFriendshipStayWithinBounds() {
        val vm = vmWith(assignedChaton(1, "Alice", inPlay = true))
        repeat(20) { vm.onHeartChanged(testUuid(1), -1) }
        assertEquals(0, vm.characters.single().heart)
        repeat(20) { vm.onFriendshipChanged(testUuid(1), +1) }
        assertEquals(4, vm.characters.single().friendship)
    }

    @Test
    fun viewsAreDerivedFromTheSingleCollection() {
        val vm = vmWith(availableChaton(1), assignedChaton(2, "Alice"), assignedChaton(3, "Bob", inPlay = true))
        assertEquals(listOf(testUuid(1)), vm.available.map { it.id })
        assertEquals(listOf(testUuid(2), testUuid(3)), vm.assigned.map { it.id })
        assertEquals(listOf(testUuid(3)), vm.inPlay.map { it.id })
        assertEquals(listOf(testUuid(2)), vm.assignedOutOfPlay.map { it.id })
    }

    @Test
    fun nothingChangesWhileTheCollectionIsNotLoaded() {
        val store = FakeCharacterStore(LoadResult.Failed(RuntimeException("boom")))
        val vm = CharactersViewModel(store)
        assertFalse(vm.onCharacterCreated("X", 2, 2, 2))
        assertEquals(AssignResult.Unavailable, vm.onCharacterAssigned(testUuid(1), "A"))
        assertEquals(PutInPlayResult.Unavailable, vm.onPutInPlay(testUuid(1)))
        assertTrue(store.saved.isEmpty())
    }
}
