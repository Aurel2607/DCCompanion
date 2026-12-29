package com.musictrainer.dccompanion.talents

import com.musictrainer.dccompanion.CharactersViewModel
import com.musictrainer.dccompanion.FakeCharacterStore
import com.musictrainer.dccompanion.FakeTalentCatalog
import com.musictrainer.dccompanion.assignedChaton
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
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** TAL-3: what the group talents window shows, derived from the Chatons and the reference (fictitious data only). */
@OptIn(ExperimentalCoroutinesApi::class)
class PartyTalentsTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private fun def(id: String) = TalentDefinition(id, "Talent $id", "Description fictive de $id")
    private val catalog = TalentCatalog(1, listOf("a", "b", "c", "d").map(::def))
    private fun inPlay(n: Int, talents: CharacterTalents = CharacterTalents.EMPTY) =
        assignedChaton(n, inPlay = true).withTalents(talents)

    // --- Scope and order: the same Chatons, in the same order, as the backpacks view (vm.inPlay) ---

    @Test
    fun theSectionsAreTheChatonsInPlayInTheOrderOfThePartieScreen() {
        val vm = CharactersViewModel(
            testManager(
                FakeCharacterStore(
                    LoadResult.Loaded(
                        CharacterCollectionDto.of(
                            listOf(
                                inPlay(3, CharacterTalents(listOf("a", "b"), emptyList())),
                                availableChaton(1),
                                assignedChaton(2), // assigned, not in play
                                inPlay(5),
                                inPlay(4, CharacterTalents(listOf("c", "d"), emptyList())),
                            )
                        )
                    )
                ),
                talentCatalog = FakeTalentCatalog(catalog)
            )
        )
        val sections = partyTalentSections(vm.inPlay, catalog)
        assertEquals(vm.inPlay.map { it.id }, sections.map { it.characterId })
        assertEquals(listOf(testUuid(3), testUuid(5), testUuid(4)), sections.map { it.characterId })
        assertEquals(vm.inPlay.map { it.name }, sections.map { it.name })
    }

    @Test
    fun noChatonInPlayMeansNoSection() {
        assertEquals(emptyList<PartyTalentSection>(), partyTalentSections(emptyList(), catalog))
        assertEquals(emptyList<PartyTalentSection>(), partyTalentSections(emptyList(), null))
    }

    // --- Content of a section ---

    @Test
    fun theLinesAreTheInitialThenTheAcquiredTalentsInOrder() {
        val s = partyTalentSections(listOf(inPlay(1, CharacterTalents(listOf("b", "a"), listOf("d", "c")))), catalog).single()
        assertEquals(listOf("b", "a", "d", "c"), s.lines.map { it.id })
        assertTrue(s.lines.all { it is TalentLine.Defined })
        assertFalse(s.initialToFill)
    }

    @Test
    fun aChatonWithoutInitialTalentsIsFlaggedWhateverItsAcquiredTalents() {
        val none = partyTalentSections(listOf(inPlay(1)), catalog).single()
        assertTrue(none.initialToFill)
        assertEquals(emptyList<TalentLine>(), none.lines)
        val onlyAcquired = partyTalentSections(listOf(inPlay(2, CharacterTalents(emptyList(), listOf("c")))), catalog).single()
        assertTrue(onlyAcquired.initialToFill)
        assertEquals(listOf("c"), onlyAcquired.lines.map { it.id })
    }

    @Test
    fun anIdentifierWithoutDefinitionIsKeptWithTheReasonWhenTheReferenceIsAvailable() {
        val s = partyTalentSections(listOf(inPlay(1, CharacterTalents(listOf("a", "disparu"), listOf("zz")))), catalog).single()
        assertEquals(TalentLine.Defined(def("a")), s.lines[0])
        assertEquals(TalentLine.Unresolved("disparu", UnresolvedReason.NotInCatalog), s.lines[1])
        assertEquals(TalentLine.Unresolved("zz", UnresolvedReason.NotInCatalog), s.lines[2])
    }

    @Test
    fun withoutAReferenceEveryIdentifierIsKeptAndNothingIsHidden() {
        val s = partyTalentSections(listOf(inPlay(1, CharacterTalents(listOf("a", "b"), listOf("c")))), null).single()
        assertEquals(listOf("a", "b", "c"), s.lines.map { it.id })
        assertTrue(s.lines.all { it == TalentLine.Unresolved(it.id, UnresolvedReason.CatalogUnavailable) })
    }

    @Test
    fun theLineKeysAreStablePerChatonAndTalentEvenWhenTwoChatonsShareATalent() {
        val sections = partyTalentSections(
            listOf(
                inPlay(1, CharacterTalents(listOf("a", "b"), emptyList())),
                inPlay(2, CharacterTalents(listOf("a", "c"), emptyList())),
            ),
            catalog
        )
        val keys = sections.flatMap { s -> s.lines.map { "talent-${s.characterId}-${it.id}" } }
        assertEquals(keys.size, keys.toSet().size)
    }

    // --- Always derived, never kept ---

    @Test
    fun theSectionsFollowTheCurrentChatonsAndTheCurrentReference() {
        val c = inPlay(1, CharacterTalents(listOf("a", "b"), emptyList()))
        val before = partyTalentSections(listOf(c), catalog)
        val updated = c.withTalents(CharacterTalents(listOf("a", "b"), listOf("c")))
        val after = partyTalentSections(listOf(updated), TalentCatalog(1, listOf(def("a"))))
        assertEquals(listOf("a", "b"), before.single().lines.map { it.id })
        assertEquals(listOf("a", "b", "c"), after.single().lines.map { it.id })
        assertEquals(TalentLine.Unresolved("b", UnresolvedReason.NotInCatalog), after.single().lines[1]) // reference changed
        assertEquals(listOf("a", "b"), c.talents.initial) // the source Chaton is untouched
    }

    @Test
    fun theDescriptionComesFromTheCurrentReferenceNotFromACopy() {
        val line = resolveTalentLines(listOf("a"), catalog).single() as TalentLine.Defined
        assertEquals("Talent a", line.definition.name)
        val changed = TalentCatalog(1, listOf(TalentDefinition("a", "Nouveau nom", "Nouvelle description")))
        // the window keeps only the identifier and resolves it again against the reference of the moment
        assertEquals("Nouveau nom", (resolveTalentLines(listOf(line.id), changed).single() as TalentLine.Defined).definition.name)
        assertEquals(UnresolvedReason.CatalogUnavailable, (resolveTalentLines(listOf(line.id), null).single() as TalentLine.Unresolved).reason)
    }

    @Test
    fun theLabelIsTheNameOrTheBareIdentifier() {
        assertEquals("Talent a", TalentLine.Defined(def("a")).label)
        assertEquals("disparu", TalentLine.Unresolved("disparu", UnresolvedReason.NotInCatalog).label)
    }
}
