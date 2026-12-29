package com.musictrainer.dccompanion.talents

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Display lines and selectable talents (fictitious catalog). */
class TalentLinesTest {
    private fun def(id: String) = TalentDefinition(id, "Talent $id", "Description fictive de $id")
    private val catalog = TalentCatalog(1, listOf("d", "a", "c", "b").map(::def))

    @Test
    fun heldIdentifiersAreResolvedInTheirOwnOrder() {
        val lines = resolveTalentLines(listOf("b", "a"), catalog)
        assertEquals(listOf(TalentLine.Defined(def("b")), TalentLine.Defined(def("a"))), lines)
    }

    @Test
    fun anIdentifierWithoutDefinitionIsKeptAndSaysWhy() {
        val lines = resolveTalentLines(listOf("a", "disparu"), catalog)
        assertEquals(TalentLine.Unresolved("disparu", UnresolvedReason.NotInCatalog), lines[1])
        assertEquals(listOf("a", "disparu"), lines.map { it.id })
    }

    @Test
    fun withoutACatalogEveryIdentifierIsKeptAndTheReasonIsTheUnavailableReference() {
        val lines = resolveTalentLines(listOf("a", "b"), null)
        assertEquals(listOf("a", "b"), lines.map { it.id })
        assertTrue(lines.all { it == TalentLine.Unresolved(it.id, UnresolvedReason.CatalogUnavailable) })
        assertTrue(UnresolvedReason.entries.map { it.message }.toSet().size == UnresolvedReason.entries.size) // two distinct explanations
    }

    @Test
    fun noIdentifierMeansNoLine() {
        assertEquals(emptyList<TalentLine>(), resolveTalentLines(emptyList(), catalog))
        assertEquals(emptyList<TalentLine>(), resolveTalentLines(emptyList(), null))
    }

    @Test
    fun selectableTalentsFollowTheFileOrderWithoutThoseHeldOrExcluded() {
        val held = CharacterTalents(emptyList(), listOf("a"))
        assertEquals(listOf("d", "c", "b"), selectableTalents(catalog, held).map { it.id })
        assertEquals(listOf("d", "b"), selectableTalents(catalog, held, listOf("c")).map { it.id })
        assertEquals(listOf("d", "a", "c", "b"), selectableTalents(catalog, CharacterTalents.EMPTY).map { it.id })
    }

    @Test
    fun selectableTalentsExcludeInitialAndAcquiredAndHandleAnEmptyOrFullyHeldCatalog() {
        val held = CharacterTalents(listOf("a", "b"), listOf("c", "d"))
        assertEquals(emptyList<TalentDefinition>(), selectableTalents(catalog, held))
        assertEquals(emptyList<TalentDefinition>(), selectableTalents(TalentCatalog(1, emptyList()), CharacterTalents.EMPTY))
        // an identifier held but unknown to the catalog changes nothing in the choice
        assertEquals(4, selectableTalents(catalog, CharacterTalents(emptyList(), listOf("disparu"))).size)
    }

    @Test
    fun everyStateButAvailableExplainsWhyThereIsNoCatalog() {
        val states = listOf(
            TalentCatalogState.Loading, TalentCatalogState.RootNotConfigured,
            TalentCatalogState.RootUnavailable(RootUnavailableReason.PermissionLost),
            TalentCatalogState.RootUnavailable(RootUnavailableReason.FolderUnavailable),
            TalentCatalogState.RootUnavailable(RootUnavailableReason.ConfigurationUnreadable),
            TalentCatalogState.FileMissing,
            TalentCatalogState.Invalid(CatalogProblem(CatalogProblemKind.NotJson)),
        )
        states.forEach { assertTrue(it.unavailableMessage?.isNotBlank() == true) }
        assertEquals(states.size, states.map { it.unavailableMessage }.toSet().size)
        assertNull(TalentCatalogState.Available(catalog).unavailableMessage)
    }
}
