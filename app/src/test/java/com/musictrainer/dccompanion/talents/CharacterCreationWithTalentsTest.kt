package com.musictrainer.dccompanion.talents

import com.musictrainer.dccompanion.Backpack
import com.musictrainer.dccompanion.CreateResult
import com.musictrainer.dccompanion.FakeCharacterStore
import com.musictrainer.dccompanion.FakeTalentCatalog
import com.musictrainer.dccompanion.persistence.LoadResult
import com.musictrainer.dccompanion.testManager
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

/** TAL-2B: creation of a Chaton together with its two initial talents (fictitious data only). */
@OptIn(ExperimentalCoroutinesApi::class)
class CharacterCreationWithTalentsTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun env(catalog: FakeTalentCatalog = FakeTalentCatalog.of("a", "b", "c")): Pair<com.musictrainer.dccompanion.CharacterManager, FakeCharacterStore> {
        val store = FakeCharacterStore(LoadResult.Missing)
        return testManager(store, talentCatalog = catalog) to store
    }

    private fun com.musictrainer.dccompanion.CharacterManager.createWith(first: String, second: String, capacity: Int = 5) =
        onCharacterCreatedWithTalents("Minou", 2, 2, 2, "Besace", capacity, first, second)

    @Test
    fun theChatonIsCreatedWithItsTwoInitialTalentsAndSavedOnce() {
        val (m, store) = env()
        assertEquals(CreateResult.Created, m.createWith("b", "a"))
        val c = m.characters.single()
        assertEquals(CharacterTalents(listOf("b", "a"), emptyList()), c.talents)
        assertEquals(Backpack("Besace", 5, emptyList()), c.backpack)
        assertEquals(1, store.saved.size)
        assertEquals(c, store.saved.single().toDomain().single())
    }

    @Test
    fun theCreationWithoutTalentsIsUnchangedAndLeavesThemToBeFilledIn() {
        val (m, store) = env(FakeTalentCatalog(null))
        assertTrue(m.onCharacterCreated("Minou", 2, 2, 2, "Besace", 5))
        assertEquals(CharacterTalents.EMPTY, m.characters.single().talents)
        assertFalse(m.characters.single().talents.hasInitialTalents)
        assertEquals(1, store.saved.size)
    }

    @Test
    fun bothCreationsBuildTheChatonThroughTheSameRules() {
        val (m, _) = env()
        m.onCharacterCreated("", 3, 2, 4)
        m.onCharacterCreatedWithTalents("", 3, 2, 4, "", Backpack.DEFAULT_CAPACITY, "a", "b")
        val (plain, withTalents) = m.characters
        assertEquals("Chaton1", plain.name)   // blank name -> first free default name, in both
        assertEquals("Chaton2", withTalents.name)
        assertEquals(plain.copy(id = withTalents.id, name = withTalents.name, talents = withTalents.talents), withTalents)
    }

    @Test
    fun refusedTalentsCreateNothingAndSaveNothing() {
        val (m, store) = env()
        assertEquals(CreateResult.TalentsRefused(TalentResult.SameInitialTalents), m.createWith("a", "a"))
        assertEquals(CreateResult.TalentsRefused(TalentResult.InvalidId), m.createWith("A", "b"))
        assertEquals(CreateResult.TalentsRefused(TalentResult.UnknownTalent), m.createWith("a", "zz"))
        assertEquals(CreateResult.TalentsRefused(TalentResult.UnknownTalent), m.createWith("zz", "a"))
        assertTrue(m.characters.isEmpty())
        assertTrue(store.saved.isEmpty())
    }

    @Test
    fun anUnavailableCatalogRefusesTheTalentsAndNeverCreatesAutomatically() {
        val catalog = FakeTalentCatalog.of("a", "b")
        val (m, store) = env(catalog)
        catalog.catalog = null // became unavailable after the choice was made
        assertEquals(CreateResult.TalentsRefused(TalentResult.CatalogUnavailable), m.createWith("a", "b"))
        assertTrue(m.characters.isEmpty())
        assertTrue(store.saved.isEmpty())
        // the explicit creation without talents stays possible
        assertTrue(m.onCharacterCreated("Minou", 2, 2, 2))
        assertEquals(1, m.characters.size)
    }

    @Test
    fun anInvalidCapacityRefusesTheCreationItselfEvenWithValidTalents() {
        val (m, store) = env()
        assertEquals(CreateResult.Invalid, m.createWith("a", "b", capacity = 0))
        assertTrue(m.characters.isEmpty())
        assertTrue(store.saved.isEmpty())
    }

    @Test
    fun anUnloadedCollectionRefusesTheCreation() {
        val m = testManager(FakeCharacterStore(LoadResult.Failed(IllegalStateException("fictitious"))), talentCatalog = FakeTalentCatalog.of("a", "b"))
        assertEquals(CreateResult.Invalid, m.createWith("a", "b"))
        assertTrue(m.characters.isEmpty())
    }

    @Test
    fun thePairIsKeptAsAttributedAndCannotBeChangedAfterwards() {
        val (m, _) = env()
        m.createWith("a", "b")
        val id = m.characters.single().id
        assertEquals(TalentResult.InitialAlreadyAssigned, m.onInitialTalentsAssigned(id, "b", "c"))
        assertEquals(TalentResult.InitialNotRemovable, m.onTalentRemoved(id, "a"))
    }
}
