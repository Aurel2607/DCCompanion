package com.musictrainer.dccompanion

import com.musictrainer.dccompanion.persistence.BackpackDto
import com.musictrainer.dccompanion.persistence.CharacterCollectionDto
import com.musictrainer.dccompanion.persistence.CharacterDto
import com.musictrainer.dccompanion.persistence.LoadResult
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

/** BP-1: backpack mutation, creation and persistence through the manager (fictitious data only). */
@OptIn(ExperimentalCoroutinesApi::class)
class BackpackManagerTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private val id1 = testUuid(1)
    private fun storeWith(vararg c: Character) = FakeCharacterStore(LoadResult.Loaded(CharacterCollectionDto.of(c.toList())))
    private fun vmWith(store: FakeCharacterStore) = CharactersViewModel(store)
    private fun CharactersViewModel.backpackOf(id: java.util.UUID = id1) = characters.single { it.id == id }.backpack

    @Test
    fun createdChatonHasDefaultOrConfiguredBackpack() {
        val vm = vmWith(FakeCharacterStore(LoadResult.Missing))
        assertTrue(vm.onCharacterCreated("A", 2, 2, 2))
        assertTrue(vm.onCharacterCreated("B", 2, 2, 2, "  Besace ", 8))
        assertTrue(vm.onCharacterCreated("C", 2, 2, 2, "  ", 3))
        assertEquals(Backpack.default(), vm.characters[0].backpack)
        assertEquals(Backpack("Besace", 8, emptyList()), vm.characters[1].backpack)
        assertEquals(Backpack("Sac à dos", 3, emptyList()), vm.characters[2].backpack)
    }

    @Test
    fun creationWithAnInvalidCapacityIsRefusedAndSavesNothing() {
        val store = FakeCharacterStore(LoadResult.Missing)
        val vm = vmWith(store)
        assertFalse(vm.onCharacterCreated("A", 2, 2, 2, "", 0))
        assertFalse(vm.onCharacterCreated("A", 2, 2, 2, "", -1))
        assertTrue(vm.characters.isEmpty())
        assertTrue(store.saved.isEmpty())
    }

    @Test
    fun changesNameCapacityAndContentOfAnyStatus() {
        listOf(availableChaton(1), assignedChaton(1), assignedChaton(1, inPlay = true)).forEach { c ->
            val vm = vmWith(storeWith(c))
            assertEquals(BackpackResult.Done, vm.onBackpackChanged(id1, " Besace ", 7, listOf(" a ", "", "b", "a")))
            assertEquals(Backpack("Besace", 7, listOf("a", "b", "a")), vm.backpackOf())
            assertEquals(c.status, vm.characters.single().status) // nothing else changed
        }
    }

    @Test
    fun blankNameKeepsTheCurrentName() {
        val vm = vmWith(storeWith(availableChaton(1).withBackpack(Backpack("Besace", 5, emptyList()))))
        assertEquals(BackpackResult.Done, vm.onBackpackChanged(id1, "  ", 6, emptyList()))
        assertEquals("Besace", vm.backpackOf().name)
    }

    @Test
    fun anUnchangedRequestIsNotAnErrorAndSavesNothing() {
        val store = storeWith(availableChaton(1).withBackpack(Backpack("Besace", 5, listOf("a", "b"))))
        val vm = vmWith(store)
        assertEquals(BackpackResult.Unchanged, vm.onBackpackChanged(id1, "Besace", 5, listOf("a", "b")))
        assertEquals(BackpackResult.Unchanged, vm.onBackpackChanged(id1, " ", 5, listOf(" a", "", "b "))) // same after cleaning
        assertTrue(store.saved.isEmpty())
        assertFalse(vm.saveFailed)
    }

    @Test
    fun changingTheCapacityKeepsExistingItems() {
        val vm = vmWith(storeWith(availableChaton(1).withBackpack(Backpack("S", 5, listOf("a", "b", "c")))))
        assertEquals(BackpackResult.Done, vm.onBackpackChanged(id1, "S", 3, listOf("a", "b", "c"))) // exactly fits
        assertEquals(BackpackResult.Done, vm.onBackpackChanged(id1, "S", 10, listOf("a", "b", "c")))
        assertEquals(listOf("a", "b", "c"), vm.backpackOf().items)
    }

    @Test
    fun aCapacityTooSmallForTheContentIsRefusedAndNothingChanges() {
        val original = Backpack("S", 5, listOf("a", "b", "c"))
        val store = storeWith(availableChaton(1).withBackpack(original))
        val vm = vmWith(store)
        assertEquals(BackpackResult.OverCapacity, vm.onBackpackChanged(id1, "Autre", 2, listOf("a", "b", "c")))
        assertEquals(BackpackResult.OverCapacity, vm.onBackpackChanged(id1, "S", 5, List(6) { "x" }))
        assertEquals(original, vm.backpackOf())
        assertTrue(store.saved.isEmpty())
    }

    @Test
    fun aBackpackOf50ItemsCanBeCreatedChangedAndKeptWhenShrunk() {
        val vm = vmWith(FakeCharacterStore(LoadResult.Missing))
        assertTrue(vm.onCharacterCreated("A", 2, 2, 2, "Malle", 50))
        val id = vm.characters.single().id
        assertEquals(Backpack("Malle", 50, emptyList()), vm.backpackOf(id))
        val fifty = List(50) { "objet ${it + 1}" }
        assertEquals(BackpackResult.Done, vm.onBackpackChanged(id, "Malle", 50, fifty))
        assertEquals(fifty, vm.backpackOf(id).items)
        assertEquals(BackpackResult.OverCapacity, vm.onBackpackChanged(id, "Malle", 49, fifty))
        assertEquals(BackpackResult.OverCapacity, vm.onBackpackChanged(id, "Malle", 50, fifty + "de trop"))
        assertEquals(BackpackResult.Done, vm.onBackpackChanged(id, "Malle", 1000, fifty))
        assertEquals(fifty, vm.backpackOf(id).items)
    }

    @Test
    fun blankLinesDoNotCountAgainstTheCapacity() {
        val vm = vmWith(storeWith(availableChaton(1)))
        assertEquals(BackpackResult.Done, vm.onBackpackChanged(id1, "S", 2, listOf("a", "", "b", " ")))
        assertEquals(listOf("a", "b"), vm.backpackOf().items)
    }

    @Test
    fun invalidCapacityNotFoundAndUnavailableAreDistinctRefusals() {
        val vm = vmWith(storeWith(availableChaton(1)))
        assertEquals(BackpackResult.InvalidCapacity, vm.onBackpackChanged(id1, "S", 0, emptyList()))
        assertEquals(BackpackResult.InvalidCapacity, vm.onBackpackChanged(id1, "S", -3, emptyList()))
        assertEquals(BackpackResult.NotFound, vm.onBackpackChanged(testUuid(9), "S", 5, emptyList()))
        val loading = FakeCharacterStore(LoadResult.Loaded(CharacterCollectionDto.of(listOf(availableChaton(1))))).apply {
            loadGate = CompletableDeferred()
        }
        assertEquals(BackpackResult.Unavailable, vmWith(loading).onBackpackChanged(id1, "S", 5, emptyList()))
    }

    @Test
    fun onlyDoneRequestsASaveAndItWritesTheNewBackpack() {
        val store = storeWith(availableChaton(1))
        val vm = vmWith(store)
        vm.onBackpackChanged(id1, "S", 5, emptyList()) // Unchanged name? default name "Sac à dos" != "S" -> Done
        assertEquals(1, store.saved.size)
        assertEquals(BackpackDto("S", 5, emptyList()), store.saved.last().characters.single().backpack)
    }

    @Test
    fun otherMutationsKeepTheBackpack() {
        val bp = Backpack("Besace", 4, listOf("a", "b"))
        val vm = vmWith(storeWith(availableChaton(1).withBackpack(bp)))
        vm.onCharacterEdited(id1, "Nouveau", 3, 3, 3)
        assertEquals(bp, vm.backpackOf())
        vm.onCharacterAssigned(id1, "Alice")
        vm.onPutInPlay(id1)
        vm.onHeartChanged(id1, -1)
        vm.onFriendshipChanged(id1, -1)
        vm.onCharacterEdited(id1, "Encore", 2, 2, 2, "Alice")
        vm.onRemovedFromPlay(id1)
        vm.onCharacterUnassigned(id1)
        assertEquals(bp, vm.backpackOf())
        assertTrue(vm.characters.single().isAvailable)
    }

    @Test
    fun deletingAChatonDeletesItsBackpack() {
        val vm = vmWith(storeWith(availableChaton(1).withBackpack(Backpack("S", 5, listOf("a"))), availableChaton(2)))
        assertTrue(vm.onCharacterDeleted(id1))
        assertEquals(listOf(testUuid(2)), vm.characters.map { it.id })
    }

    @Test
    fun theCollectionExposedByTheManagerCannotBeUsedToChangeABackpack() {
        val vm = vmWith(storeWith(availableChaton(1).withBackpack(Backpack("S", 5, listOf("a")))))
        @Suppress("UNCHECKED_CAST")
        runCatching { (vm.characters as MutableList<Character>).clear() }
        @Suppress("UNCHECKED_CAST")
        runCatching { (vm.backpackOf().items as MutableList<String>).add("x") }
        assertEquals(listOf("a"), vm.backpackOf().items)
        assertEquals(1, vm.characters.size)
    }

    // --- Format v1 -> v2: reading is not migrating; the first save after a modification writes v2 ---

    private fun v1Store(vararg c: Character) = FakeCharacterStore(
        LoadResult.Loaded(CharacterCollectionDto(1, c.map { CharacterDto.of(it).copy(backpack = null, talents = null) }))
    )

    @Test
    fun aVersion1CollectionLoadsWithDefaultBackpacksAndIsNotWrittenByLoading() {
        val store = v1Store(availableChaton(1), assignedChaton(2, "Alice", inPlay = true))
        val vm = vmWith(store)
        assertEquals(LoadStatus.Ready, vm.loadStatus)
        assertTrue(vm.characters.all { it.backpack == Backpack.default() })
        assertTrue(store.saved.isEmpty())
        assertTrue(vm.isConfirmedOnDisk)
    }

    @Test
    fun theFirstEffectiveModificationWritesTheCurrentVersionWithoutLosingAnything() {
        val a = availableChaton(1)
        val b = assignedChaton(2, "Alice", inPlay = true)
        val store = v1Store(a, b)
        val vm = vmWith(store)
        vm.onBackpackChanged(id1, "Sac à dos", 5, emptyList()) // equals the default: Unchanged, still version 1 on disk
        assertTrue(store.saved.isEmpty())
        vm.onHeartChanged(b.id, -1)
        val written = store.saved.single()
        assertEquals(CharacterCollectionDto.CURRENT_VERSION, written.version)
        assertTrue(written.characters.all { it.backpack == BackpackDto.of(Backpack.default()) })
        assertEquals(listOf(a, b.withHeart(-1)), written.toDomain())
    }
}
