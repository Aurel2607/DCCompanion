package com.musictrainer.dccompanion.talents

import com.musictrainer.dccompanion.Character
import com.musictrainer.dccompanion.FakeCharacterStore
import com.musictrainer.dccompanion.FakeTalentCatalog
import com.musictrainer.dccompanion.LoadStatus
import com.musictrainer.dccompanion.availableChaton
import com.musictrainer.dccompanion.assignedChaton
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
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** TAL-2A: talent mutations through the manager, with a fictitious catalog (no real content anywhere). */
@OptIn(ExperimentalCoroutinesApi::class)
class CharacterManagerTalentsTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private val id1 = testUuid(1)
    private val id2 = testUuid(2)

    private class Env(val store: FakeCharacterStore, catalog: FakeTalentCatalog) {
        val manager = testManager(store, talentCatalog = catalog)
        fun talentsOf(n: Int) = manager.characters.single { it.id == testUuid(n) }.talents
        fun lastSaved(n: Int) = store.saved.last().toDomain().single { it.id == testUuid(n) }.talents
    }

    private fun env(catalog: FakeTalentCatalog, vararg c: Character) =
        Env(FakeCharacterStore(LoadResult.Loaded(CharacterCollectionDto.of(c.toList()))), catalog)

    private fun catalog() = FakeTalentCatalog.of("a", "b", "c", "d")

    // --- Attribution of the initial talents ---

    @Test
    fun theTwoInitialTalentsAreAttributedOnceAnySavedWhateverTheStatus() {
        listOf(availableChaton(1), assignedChaton(1), assignedChaton(1, inPlay = true)).forEach { c ->
            val e = env(catalog(), c)
            assertEquals(TalentResult.Done, e.manager.onInitialTalentsAssigned(id1, "b", "a"))
            assertEquals(listOf("b", "a"), e.talentsOf(1).initial)
            assertEquals(1, e.store.saved.size)
            assertEquals(e.talentsOf(1), e.lastSaved(1))
            assertEquals(c.status, e.manager.characters.single().status)
        }
    }

    @Test
    fun initialTalentsAreNeverModifiedOnceAttributed() {
        val e = env(catalog(), availableChaton(1))
        e.manager.onInitialTalentsAssigned(id1, "a", "b")
        assertEquals(TalentResult.InitialAlreadyAssigned, e.manager.onInitialTalentsAssigned(id1, "c", "d"))
        assertEquals(TalentResult.InitialNotRemovable, e.manager.onTalentRemoved(id1, "a"))
        assertEquals(TalentResult.AlreadyHeld, e.manager.onTalentAcquired(id1, "b"))
        assertEquals(listOf("a", "b"), e.talentsOf(1).initial)
        assertEquals(1, e.store.saved.size)
    }

    @Test
    fun initialTalentsRefusedForIdenticalInvalidOrAlreadyAcquiredLeaveEverythingUntouched() {
        val e = env(catalog(), availableChaton(1))
        e.manager.onTalentAcquired(id1, "c")
        val saves = e.store.saved.size
        assertEquals(TalentResult.SameInitialTalents, e.manager.onInitialTalentsAssigned(id1, "a", "a"))
        assertEquals(TalentResult.InvalidId, e.manager.onInitialTalentsAssigned(id1, "a", "B"))
        assertEquals(TalentResult.AlreadyHeld, e.manager.onInitialTalentsAssigned(id1, "a", "c"))
        assertEquals(CharacterTalents(emptyList(), listOf("c")), e.talentsOf(1))
        assertEquals(saves, e.store.saved.size)
    }

    @Test
    fun bothInitialTalentsMustExistInTheCatalogOrNothingIsAttributed() {
        val e = env(catalog(), availableChaton(1))
        assertEquals(TalentResult.UnknownTalent, e.manager.onInitialTalentsAssigned(id1, "a", "zz"))
        assertEquals(TalentResult.UnknownTalent, e.manager.onInitialTalentsAssigned(id1, "zz", "a"))
        assertEquals(CharacterTalents.EMPTY, e.talentsOf(1))
        assertTrue(e.store.saved.isEmpty())
    }

    // --- Acquired talents ---

    @Test
    fun acquiredTalentsAreAddedWithoutLimitAndRemovedOneByOne() {
        val ids = List(60) { "t$it" }
        val e = env(FakeTalentCatalog.of(*ids.toTypedArray()), availableChaton(1))
        ids.forEach { assertEquals(TalentResult.Done, e.manager.onTalentAcquired(id1, it)) }
        assertEquals(ids, e.talentsOf(1).acquired)
        assertEquals(TalentResult.Done, e.manager.onTalentRemoved(id1, "t10"))
        assertEquals(ids - "t10", e.lastSaved(1).acquired)
        assertEquals(61, e.store.saved.size) // one save per effective change
    }

    @Test
    fun anAcquiredTalentMustExistInTheCatalogAndNotBeHeld() {
        val e = env(catalog(), availableChaton(1))
        assertEquals(TalentResult.UnknownTalent, e.manager.onTalentAcquired(id1, "zz"))
        assertEquals(TalentResult.InvalidId, e.manager.onTalentAcquired(id1, "Zz"))
        assertEquals(TalentResult.Done, e.manager.onTalentAcquired(id1, "a"))
        assertEquals(TalentResult.AlreadyHeld, e.manager.onTalentAcquired(id1, "a"))
        assertEquals(listOf("a"), e.talentsOf(1).acquired)
        assertEquals(1, e.store.saved.size)
    }

    @Test
    fun removingATalentThatIsNotAcquiredIsRefused() {
        val e = env(catalog(), availableChaton(1))
        assertEquals(TalentResult.NotAcquired, e.manager.onTalentRemoved(id1, "a"))
        assertTrue(e.store.saved.isEmpty())
    }

    // --- Catalog unavailable ---

    @Test
    fun withoutACatalogNothingIsAttributedButAcquiredTalentsCanStillBeRemoved() {
        val catalog = catalog()
        val e = env(catalog, availableChaton(1))
        e.manager.onTalentAcquired(id1, "a")
        e.manager.onTalentAcquired(id1, "b")
        catalog.catalog = null
        assertEquals(TalentResult.CatalogUnavailable, e.manager.onTalentAcquired(id1, "c"))
        assertEquals(TalentResult.CatalogUnavailable, e.manager.onInitialTalentsAssigned(id1, "c", "d"))
        val consulted = catalog.consultations
        assertEquals(TalentResult.Done, e.manager.onTalentRemoved(id1, "a"))
        assertEquals(consulted, catalog.consultations) // removal does not even look at the catalog
        assertEquals(listOf("b"), e.talentsOf(1).acquired)
        assertEquals(listOf("b"), e.lastSaved(1).acquired)
    }

    @Test
    fun theRulesRefuseBeforeTheCatalogIsConsulted() {
        val catalog = FakeTalentCatalog(null)
        val e = env(catalog, availableChaton(1).withTalents(CharacterTalents(listOf("a", "b"), listOf("c"))))
        assertEquals(TalentResult.AlreadyHeld, e.manager.onTalentAcquired(id1, "c"))
        assertEquals(TalentResult.InitialAlreadyAssigned, e.manager.onInitialTalentsAssigned(id1, "x", "y"))
        assertEquals(TalentResult.InvalidId, e.manager.onTalentAcquired(id1, "X"))
        assertEquals(0, catalog.consultations)
    }

    // --- Identifiers whose definition is gone ---

    @Test
    fun storedIdentifiersUnknownToTheCatalogAreKeptThroughEveryOtherChangeAndCanBeRemoved() {
        val orphan = CharacterTalents(listOf("disparu_1", "disparu_2"), listOf("disparu_3", "disparu_4"))
        val e = env(catalog(), availableChaton(1).withTalents(orphan))
        assertEquals(LoadStatus.Ready, e.manager.loadStatus)
        e.manager.onHeartChanged(id1, -1)
        e.manager.onTalentAcquired(id1, "a")
        assertEquals(CharacterTalents(orphan.initial, orphan.acquired + "a"), e.lastSaved(1))
        e.manager.onTalentRemoved(id1, "disparu_3")
        assertEquals(listOf("disparu_4", "a"), e.talentsOf(1).acquired)
        assertEquals(TalentResult.InitialNotRemovable, e.manager.onTalentRemoved(id1, "disparu_1"))
    }

    @Test
    fun aLaterChangeOfTheCatalogNeverTouchesWhatIsAlreadyAttributed() {
        val catalog = catalog()
        val e = env(catalog, availableChaton(1))
        e.manager.onInitialTalentsAssigned(id1, "a", "b")
        e.manager.onTalentAcquired(id1, "c")
        catalog.catalog = TalentCatalog(1, emptyList())
        e.manager.onHeartChanged(id1, -1)
        assertEquals(CharacterTalents(listOf("a", "b"), listOf("c")), e.lastSaved(1))
    }

    // --- Collection ---

    @Test
    fun talentsBelongToTheirChatonAndSeveralChatonsMayHoldTheSameTalent() {
        val e = env(catalog(), availableChaton(1), assignedChaton(2))
        assertEquals(TalentResult.Done, e.manager.onInitialTalentsAssigned(id1, "a", "b"))
        assertEquals(TalentResult.Done, e.manager.onInitialTalentsAssigned(id2, "a", "b"))
        assertEquals(TalentResult.Done, e.manager.onTalentAcquired(id1, "c"))
        assertEquals(listOf("c"), e.talentsOf(1).acquired)
        assertEquals(emptyList<String>(), e.talentsOf(2).acquired)
    }

    @Test
    fun talentsSurviveEveryOtherModificationOfTheChaton() {
        val e = env(catalog(), assignedChaton(1))
        e.manager.onInitialTalentsAssigned(id1, "a", "b")
        e.manager.onTalentAcquired(id1, "c")
        val expected = e.talentsOf(1)
        e.manager.onHeartChanged(id1, -1)
        e.manager.onFriendshipChanged(id1, -1)
        assertEquals(expected, e.talentsOf(1))
        assertEquals(expected, e.lastSaved(1))
    }

    @Test
    fun anUnknownChatonIsNotFoundAndAnUnloadedCollectionIsUnavailable() {
        val e = env(catalog(), availableChaton(1))
        assertEquals(TalentResult.NotFound, e.manager.onTalentAcquired(testUuid(99), "a"))
        assertEquals(TalentResult.NotFound, e.manager.onTalentRemoved(testUuid(99), "a"))
        assertEquals(TalentResult.NotFound, e.manager.onInitialTalentsAssigned(testUuid(99), "a", "b"))

        val locked = Env(FakeCharacterStore(LoadResult.Failed(IllegalStateException("fictitious"))), catalog())
        assertEquals(TalentResult.Unavailable, locked.manager.onTalentAcquired(id1, "a"))
        assertEquals(TalentResult.Unavailable, locked.manager.onTalentRemoved(id1, "a"))
        assertEquals(TalentResult.Unavailable, locked.manager.onInitialTalentsAssigned(id1, "a", "b"))
        assertTrue(locked.store.saved.isEmpty())
    }

    @Test
    fun everyRefusalHasAMessageAndOnlyDoneHasNone() {
        TalentResult.entries.forEach { assertEquals(it == TalentResult.Done, it.message == null) }
    }
}
