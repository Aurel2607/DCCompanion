package com.musictrainer.dccompanion.talents

import com.musictrainer.dccompanion.CharactersViewModel
import com.musictrainer.dccompanion.FakeCharacterStore
import com.musictrainer.dccompanion.FakeTalentCatalog
import com.musictrainer.dccompanion.availableChaton
import com.musictrainer.dccompanion.persistence.CharacterCollectionDto
import com.musictrainer.dccompanion.persistence.LoadResult
import com.musictrainer.dccompanion.testManager
import com.musictrainer.dccompanion.testUuid
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** TAL-2B: the talents window through the ViewModel (the draft is what a rotation keeps). Fictitious data only. */
@OptIn(ExperimentalCoroutinesApi::class)
class CharactersViewModelTalentsTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private val id1 = testUuid(1)

    private class Env(val store: FakeCharacterStore, val catalog: FakeTalentCatalog) {
        val vm = CharactersViewModel(testManager(store, talentCatalog = catalog))
        val talents get() = vm.characters.single().talents
    }

    private fun env(catalog: FakeTalentCatalog = FakeTalentCatalog.of("a", "b", "c", "d"), talents: CharacterTalents = CharacterTalents.EMPTY) =
        Env(
            FakeCharacterStore(LoadResult.Loaded(CharacterCollectionDto.of(listOf(availableChaton(1).withTalents(talents))))),
            catalog
        )

    @Test
    fun theWindowOpensOnAnExistingChatonOnly() {
        val e = env()
        e.vm.onTalentsOpened(testUuid(99))
        assertNull(e.vm.talentsDraft)
        e.vm.onTalentsOpened(id1)
        assertEquals(id1, e.vm.talentsDraft?.characterId)
        e.vm.onTalentsDismissed()
        assertNull(e.vm.talentsDraft)
    }

    @Test
    fun theDraftIsTheSameObjectWhateverHappensAroundIt() {
        val e = env()
        e.vm.onTalentsOpened(id1)
        val draft = e.vm.talentsDraft!!
        draft.choose(0, "a")
        // what a rotation, the data folder window or a catalog change do to the window: nothing to the draft
        e.catalog.catalog = null
        e.catalog.catalog = FakeTalentCatalog.of("a", "b").catalog
        assertSame(draft, e.vm.talentsDraft)
        assertEquals("a", e.vm.talentsDraft?.first)
    }

    @Test
    fun choosingCallsNothingOnTheManagerBeforeTheConfirmation() {
        val e = env()
        e.vm.onTalentsOpened(id1)
        val d = e.vm.talentsDraft!!
        d.choose(0, "a"); d.choose(1, "b"); d.askAttribution()
        assertEquals(CharacterTalents.EMPTY, e.talents)
        assertTrue(e.store.saved.isEmpty())
    }

    @Test
    fun theConfirmationAttributesBothInOneSaveAndClearsTheChoices() {
        val e = env()
        e.vm.onTalentsOpened(id1)
        val d = e.vm.talentsDraft!!
        d.choose(0, "b"); d.choose(1, "a"); d.askAttribution()
        e.vm.onInitialTalentsConfirmed()
        assertEquals(listOf("b", "a"), e.talents.initial)
        assertEquals(1, e.store.saved.size)
        assertNull(d.first); assertNull(d.second)
        assertTrue(!d.confirmingInitial)
        assertNotNull(e.vm.talentsDraft) // the window stays open
    }

    @Test
    fun aConfirmationWithoutBothChoicesDoesNothing() {
        val e = env()
        e.vm.onTalentsOpened(id1)
        e.vm.talentsDraft!!.choose(0, "a")
        e.vm.onInitialTalentsConfirmed()
        assertEquals(CharacterTalents.EMPTY, e.talents)
        assertTrue(e.store.saved.isEmpty())
    }

    @Test
    fun aConfirmationRefusedBecauseTheCatalogIsGoneKeepsTheChoicesAndSaysWhy() {
        val e = env()
        e.vm.onTalentsOpened(id1)
        val d = e.vm.talentsDraft!!
        d.choose(0, "a"); d.choose(1, "b"); d.askAttribution()
        e.catalog.catalog = null
        e.vm.onInitialTalentsConfirmed()
        assertEquals(TalentResult.CatalogUnavailable.message, d.message)
        assertEquals("a" to "b", d.first to d.second)
        assertEquals(CharacterTalents.EMPTY, e.talents)
        assertTrue(e.store.saved.isEmpty())
    }

    @Test
    fun anAcquiredTalentIsAddedFromThePickerThenTheWindowReturnsToItsMainView() {
        val e = env(talents = CharacterTalents(listOf("a", "b"), emptyList()))
        e.vm.onTalentsOpened(id1)
        e.vm.talentsDraft!!.openPickAcquired()
        e.vm.onTalentAcquired("c")
        assertEquals(listOf("c"), e.talents.acquired)
        assertEquals(TalentsView.Main, e.vm.talentsDraft!!.view)
        e.vm.talentsDraft!!.openPickAcquired()
        e.vm.onTalentAcquired("c") // already held
        assertEquals(TalentResult.AlreadyHeld.message, e.vm.talentsDraft!!.message)
        assertEquals(1, e.store.saved.size)
    }

    @Test
    fun anAcquiredTalentIsRemovedOnConfirmationEvenWithoutCatalogButAnInitialOneNever() {
        val e = env(talents = CharacterTalents(listOf("a", "b"), listOf("c", "disparu")))
        e.catalog.catalog = null
        e.vm.onTalentsOpened(id1)
        val d = e.vm.talentsDraft!!
        d.askRemoval("disparu")
        assertEquals(listOf("c", "disparu"), e.talents.acquired) // nothing before the confirmation
        e.vm.onTalentRemovalConfirmed()
        assertEquals(listOf("c"), e.talents.acquired)
        d.askRemoval("a")
        e.vm.onTalentRemovalConfirmed()
        assertEquals(TalentResult.InitialNotRemovable.message, d.message)
        assertEquals(listOf("a", "b"), e.talents.initial)
        assertEquals(1, e.store.saved.size)
    }

    @Test
    fun withoutAnOpenWindowTheRelaysDoNothing() {
        val e = env()
        e.vm.onInitialTalentsConfirmed(); e.vm.onTalentAcquired("a"); e.vm.onTalentRemovalConfirmed()
        assertEquals(CharacterTalents.EMPTY, e.talents)
        assertTrue(e.store.saved.isEmpty())
    }
}
