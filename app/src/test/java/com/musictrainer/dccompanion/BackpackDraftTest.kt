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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** BP-2: the backpack draft and the dialog lifecycle held by the ViewModel (fictitious data only). */
@OptIn(ExperimentalCoroutinesApi::class)
class BackpackDraftTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private val id1 = testUuid(1)
    private fun vmWith(vararg c: Character) =
        CharactersViewModel(FakeCharacterStore(LoadResult.Loaded(CharacterCollectionDto.of(c.toList()))))

    private class Calls {
        val list = mutableListOf<Triple<String, Int, List<String>>>()
        fun reply(result: BackpackResult): (String, Int, List<String>) -> BackpackResult =
            { n, c, i -> list += Triple(n, c, i); result }
    }

    @Test
    fun theDraftStartsFromTheCurrentBackpack() {
        val d = BackpackDraft(id1, Backpack("Besace", 4, listOf("a", "b")))
        assertEquals("Besace", d.name)
        assertEquals("4", d.capacityText)
        assertEquals(listOf("a", "b"), d.items.map { it.text })
        assertEquals(2, d.filled)
        assertEquals(4, d.capacity)
        assertFalse(d.isOverCapacity)
    }

    @Test
    fun addingTrimsKeepsOrderIgnoresBlankAndClearsThePendingText() {
        val d = BackpackDraft(id1, Backpack.default())
        d.newItem = "   "
        assertFalse(d.addNewItem())
        d.newItem = " corde "
        assertTrue(d.addNewItem())
        d.newItem = "lampe"
        assertTrue(d.addNewItem())
        assertEquals(listOf("corde", "lampe"), d.items.map { it.text })
        assertEquals("", d.newItem)
        assertEquals(2, d.items.map { it.key }.toSet().size)
    }

    @Test
    fun aPendingObjectCountsForTheOccupancyAndIsSentOnSave() {
        val d = BackpackDraft(id1, Backpack("S", 2, listOf("a")))
        d.newItem = "b"
        assertEquals(2, d.filled)
        val calls = Calls()
        assertTrue(d.save(calls.reply(BackpackResult.Done)))
        assertEquals(listOf(Triple("S", 2, listOf("a", "b"))), calls.list) // one call, the pending object included
    }

    @Test
    fun theOccupancyIgnoresBlankRowsAndFlagsAnOverflow() {
        val d = BackpackDraft(id1, Backpack("S", 2, listOf("a", "b")))
        d.items[0].text = "  "
        assertEquals(1, d.filled)
        d.items[0].text = "a"
        d.newItem = "c"
        assertTrue(d.isOverCapacity)
        d.capacityText = "abc"
        assertNull(d.capacity)
        assertFalse(d.isOverCapacity)
    }

    @Test
    fun doneAndUnchangedClose_otherResultsKeepTheDraftAndShowTheReason() {
        listOf(BackpackResult.Done, BackpackResult.Unchanged).forEach {
            assertTrue(BackpackDraft(id1, Backpack.default()).save(Calls().reply(it)))
        }
        listOf(BackpackResult.OverCapacity, BackpackResult.InvalidCapacity, BackpackResult.NotFound, BackpackResult.Unavailable)
            .forEach { refusal ->
                val d = BackpackDraft(id1, Backpack("S", 5, listOf("a")))
                d.newItem = "typed"
                assertFalse(d.save(Calls().reply(refusal)))
                assertEquals(refusal.message, d.error)
                assertEquals("typed", d.newItem) // draft untouched
                assertEquals(listOf("a"), d.items.map { it.text })
                d.changed()
                assertNull(d.error)
            }
    }

    @Test
    fun anUnparsableCapacityIsSentAsZeroSoTheManagerRefusesIt() {
        val d = BackpackDraft(id1, Backpack.default())
        d.capacityText = ""
        val calls = Calls()
        d.save(calls.reply(BackpackResult.InvalidCapacity))
        assertEquals(0, calls.list.single().second)
    }

    @Test
    fun aLargeDraftIsNotLimited() {
        val big = List(2000) { "objet $it" }
        val vm = vmWith(availableChaton(1).withBackpack(Backpack("Malle", 5000, big)))
        vm.onBackpackOpened(id1)
        val d = vm.backpackDraft!!
        assertEquals(2000, d.items.size)
        d.newItem = "dernier"
        vm.onBackpackSaved()
        assertNull(vm.backpackDraft)
        assertEquals(big + "dernier", vm.characters.single().backpack.items)
    }

    @Test
    fun theViewModelKeepsTheDraftUntilItIsSavedOrDismissed() {
        val vm = vmWith(availableChaton(1))
        assertNull(vm.backpackDraft)
        vm.onBackpackOpened(id1)
        assertNotNull(vm.backpackDraft)
        val d = vm.backpackDraft!!
        d.newItem = "pending"
        assertSame(d, vm.backpackDraft) // what a rotation sees: same ViewModel, same draft, same typed text
        assertEquals("pending", vm.backpackDraft!!.newItem)
        vm.onBackpackDismissed()
        assertNull(vm.backpackDraft)
        assertTrue(vm.characters.single().backpack.items.isEmpty()) // cancelling saved nothing
    }

    @Test
    fun savingThroughTheViewModelClosesOnDoneAndOnUnchanged() {
        val vm = vmWith(availableChaton(1))
        vm.onBackpackOpened(id1)
        vm.backpackDraft!!.newItem = "corde"
        vm.onBackpackSaved()
        assertNull(vm.backpackDraft)
        assertEquals(listOf("corde"), vm.characters.single().backpack.items)
        vm.onBackpackOpened(id1)
        vm.onBackpackSaved() // nothing changed: Unchanged, no error, the dialog closes
        assertNull(vm.backpackDraft)
    }

    @Test
    fun aRefusalKeepsTheDialogAndTheDraft() {
        val vm = vmWith(availableChaton(1))
        vm.onBackpackOpened(id1)
        val d = vm.backpackDraft!!
        d.capacityText = "1"
        d.newItem = "a"; d.addNewItem()
        d.newItem = "b"
        vm.onBackpackSaved() // 2 objects for a capacity of 1
        assertSame(d, vm.backpackDraft)
        assertEquals(BackpackResult.OverCapacity.message, d.error)
        assertEquals("b", d.newItem)
        assertTrue(vm.characters.single().backpack.items.isEmpty())
    }

    @Test
    fun openingAnUnknownChatonDoesNothing() {
        val vm = vmWith(availableChaton(1))
        vm.onBackpackOpened(testUuid(9))
        assertNull(vm.backpackDraft)
    }
}
