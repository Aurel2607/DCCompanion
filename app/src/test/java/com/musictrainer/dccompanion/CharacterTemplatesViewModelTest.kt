package com.musictrainer.dccompanion

import com.musictrainer.dccompanion.persistence.CharacterTemplateCollectionDto
import com.musictrainer.dccompanion.persistence.CharacterTemplateDto
import com.musictrainer.dccompanion.persistence.TemplateLoadResult
import java.io.IOException
import java.util.UUID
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

/** Predictable UUIDs for tests: 00000000-0000-0000-0000-000000000001, ...002, ... */
fun testUuid(n: Int): UUID = UUID(0L, n.toLong())

private fun sequentialIds(): () -> UUID {
    var n = 0
    return { testUuid(++n) }
}

@OptIn(ExperimentalCoroutinesApi::class)
class CharacterTemplatesViewModelTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private val known = TemplatesInPlay.Known(emptySet())
    private val stored = CharacterTemplateCollectionDto(
        1, templates = listOf(CharacterTemplateDto(testUuid(50).toString(), "Minou", 3, 2, 4))
    )

    @Test
    fun createEditAndDelete() {
        val store = FakeCharacterTemplateStore()
        val vm = CharacterTemplatesViewModel(store, sequentialIds())
        vm.onTemplateAdded("Minou", 3, 2, 4)
        vm.onTemplateAdded("  ", 1, 1, 1)
        assertEquals(listOf("Minou", "Chaton1"), vm.templates.map { it.name })
        vm.onTemplateEdited(testUuid(1), "Moustache", 5, 5, 5)
        assertEquals(CharacterTemplate(testUuid(1), "Moustache", 5, 5, 5), vm.templates[0])
        vm.onTemplateEdited(testUuid(1), "  ", 6, 6, 6) // blank keeps the name
        assertEquals("Moustache", vm.templates[0].name)
        assertTrue(vm.onTemplateDeleted(testUuid(2), known))
        assertEquals(listOf(testUuid(1)), vm.templates.map { it.id })
        assertEquals(listOf(testUuid(1).toString()), store.saved.last().templates.map { it.id })
    }

    @Test
    fun uuidIsGeneratedOnlyAtCreationAndKeptByEditsAndSaves() {
        var generated = 0
        val store = FakeCharacterTemplateStore()
        val vm = CharacterTemplatesViewModel(store) { generated++; testUuid(7) }
        vm.onTemplateAdded("A", 1, 1, 1)
        vm.onTemplateEdited(testUuid(7), "B", 2, 2, 2)
        vm.onRetrySave()
        assertEquals(1, generated)
        assertEquals(testUuid(7), vm.templates.single().id)
        assertEquals(testUuid(7).toString(), store.saved.last().templates.single().id)
    }

    @Test
    fun outOfRangeQualitiesAreRefusedNotClamped() {
        // Behaviour changed on purpose (FIX-03): this test used to expect clamping to listOf(1, 6, 3).
        val store = FakeCharacterTemplateStore()
        val vm = CharacterTemplatesViewModel(store, sequentialIds())
        vm.onTemplateAdded("X", 0, 9, 3)
        assertTrue(vm.templates.isEmpty())
        assertTrue(store.saved.isEmpty())

        vm.onTemplateAdded("Ok", 1, 6, 3)                       // bounds themselves stay valid
        val ok = vm.templates.single()
        assertEquals(listOf(1, 6, 3), listOf(ok.strong, ok.smart, ok.cute))
        val saves = store.saved.size

        vm.onTemplateEdited(ok.id, "Y", 7, 2, 2)
        vm.onTemplateEdited(ok.id, "Y", 2, 0, 2)
        assertEquals(ok, vm.templates.single())                 // unchanged
        assertEquals(saves, store.saved.size)                   // nothing saved
    }

    @Test(expected = IllegalArgumentException::class)
    fun domainRejectsOutOfRangeQualities() {
        CharacterTemplate(testUuid(1), "X", 7, 1, 1)
    }

    @Test
    fun defaultGeneratorProducesDistinctIds() {
        val vm = CharacterTemplatesViewModel(FakeCharacterTemplateStore())
        repeat(500) { vm.onTemplateAdded("T", 1, 1, 1) }
        assertEquals(500, vm.templates.map { it.id }.toSet().size)
    }

    @Test
    fun restoredCatalogKeepsItsUuids() {
        val store = FakeCharacterTemplateStore(TemplateLoadResult.Loaded(stored))
        val vm = CharacterTemplatesViewModel(store, sequentialIds())
        assertEquals(LoadStatus.Ready, vm.loadStatus)
        assertEquals(CharacterTemplate(testUuid(50), "Minou", 3, 2, 4), vm.templates.single())
        vm.onTemplateAdded("Nouveau", 1, 1, 1)
        assertEquals(listOf(testUuid(50), testUuid(1)), vm.templates.map { it.id })
        // saving writes the very same UUID back
        assertEquals(testUuid(50).toString(), store.saved.last().templates.first().id)
    }

    @Test
    fun templateInPlayCannotBeDeletedButIsAfterLeavingTheGroup() {
        val store = FakeCharacterTemplateStore()
        val vm = CharacterTemplatesViewModel(store, sequentialIds())
        vm.onTemplateAdded("A", 1, 1, 1)
        val savedBefore = store.saved.size
        assertFalse(vm.onTemplateDeleted(testUuid(1), TemplatesInPlay.Known(setOf(testUuid(1)))))
        assertEquals(1, vm.templates.size)
        assertEquals(savedBefore, store.saved.size)
        assertTrue(vm.onTemplateDeleted(testUuid(1), TemplatesInPlay.Known(emptySet())))
    }

    @Test
    fun deletionIsRefusedWhenGroupStateIsUnknown() {
        val store = FakeCharacterTemplateStore()
        val vm = CharacterTemplatesViewModel(store, sequentialIds())
        vm.onTemplateAdded("A", 1, 1, 1)
        val savedBefore = store.saved.size
        assertFalse(vm.onTemplateDeleted(testUuid(1), TemplatesInPlay.Unknown))
        assertEquals(1, vm.templates.size)
        assertEquals(savedBefore, store.saved.size)
    }

    @Test
    fun modificationsLockedWhileLoading() {
        val store = FakeCharacterTemplateStore(TemplateLoadResult.Loaded(stored)).apply { loadGate = CompletableDeferred() }
        val vm = CharacterTemplatesViewModel(store, sequentialIds())
        vm.onTemplateAdded("X", 1, 1, 1)
        assertFalse(vm.onTemplateDeleted(testUuid(50), known))
        assertTrue(vm.templates.isEmpty() && store.saved.isEmpty())
        store.loadGate!!.complete(Unit)
        assertEquals(1, vm.templates.size)
    }

    @Test
    fun loadFailureLocksLibraryAndNeverSaves() {
        val store = FakeCharacterTemplateStore(TemplateLoadResult.Failed(IOException("boom")))
        val vm = CharacterTemplatesViewModel(store, sequentialIds())
        assertTrue(vm.loadStatus is LoadStatus.Failed)
        vm.onTemplateAdded("X", 1, 1, 1)
        vm.onTemplateEdited(testUuid(1), "Y", 2, 2, 2)
        assertFalse(vm.onTemplateDeleted(testUuid(1), known))
        vm.onRetrySave()
        assertTrue(vm.templates.isEmpty())
        assertTrue(store.saved.isEmpty())
        store.loadResult = TemplateLoadResult.Loaded(stored)
        vm.onRetryLoad()
        assertEquals(LoadStatus.Ready, vm.loadStatus)
        assertTrue(store.saved.isEmpty()) // loading alone never writes
    }

    @Test
    fun saveFailureKeepsStateAndRetrySucceeds() {
        val store = FakeCharacterTemplateStore().apply { saveFailure = IOException("disk full") }
        val vm = CharacterTemplatesViewModel(store, sequentialIds())
        vm.onTemplateAdded("A", 1, 1, 1)
        assertTrue(vm.saveFailed)
        assertEquals(1, vm.templates.size)
        store.saveFailure = null
        vm.onRetrySave()
        assertFalse(vm.saveFailed)
        assertEquals("A", store.saved.last().templates.single().name)
    }

    @Test
    fun everyModificationIsSavedInOrder() {
        val store = FakeCharacterTemplateStore()
        val vm = CharacterTemplatesViewModel(store, sequentialIds())
        vm.onTemplateAdded("A", 1, 1, 1)
        vm.onTemplateEdited(testUuid(1), "B", 2, 2, 2)
        vm.onTemplateDeleted(testUuid(1), known)
        assertEquals(3, store.saved.size)
        assertEquals("B", store.saved[1].templates.single().name)
        assertTrue(store.saved[2].templates.isEmpty())
    }
}
