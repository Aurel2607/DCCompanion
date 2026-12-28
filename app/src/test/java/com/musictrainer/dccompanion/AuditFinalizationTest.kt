package com.musictrainer.dccompanion

import com.musictrainer.dccompanion.persistence.CharacterCollectionDto
import com.musictrainer.dccompanion.persistence.CharacterTemplateCollectionDto
import com.musictrainer.dccompanion.persistence.CharacterTemplateDto
import com.musictrainer.dccompanion.persistence.JsonCharacterStore
import com.musictrainer.dccompanion.persistence.LoadResult
import com.musictrainer.dccompanion.persistence.TemplateLoadResult
import java.io.File
import java.io.IOException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** AUDIT-01 R1 (badge vs deletion), R2 (no-op changes), R3 (nextId validation). */
@OptIn(ExperimentalCoroutinesApi::class)
class AuditFinalizationTest {
    @get:Rule val folder = TemporaryFolder()

    private val minouId = testUuid(80)
    private val sheet = CharacterTemplate(minouId, "Minou", 3, 2, 4)
    private val groupStore = FakeCharacterStore()
    private val libraryStore = FakeCharacterTemplateStore(
        TemplateLoadResult.Loaded(CharacterTemplateCollectionDto(1, listOf(CharacterTemplateDto(minouId.toString(), "Minou", 3, 2, 4))))
    )
    private lateinit var group: CharacterGroupManager
    private lateinit var library: TemplateLibraryManager

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        group = CharacterGroupManager(groupStore, testScope())
        library = TemplateLibraryManager(libraryStore, testScope())
    }

    @After fun tearDown() = Dispatchers.resetMain()

    // ---- R3: nextId ----

    @Test
    fun nextIdBelowOneIsRefusedByTheRealStoreAndTheFileIsPreserved() = runTest {
        val file = File(folder.root, "characters.json")
        for (json in listOf(
            """{"version":2,"nextId":0,"characters":[]}""",
            """{"version":2,"nextId":-3,"characters":[]}""",
            """{"version":1,"nextId":0,"characters":[]}""",
        )) {
            file.writeText(json)
            assertTrue(json, JsonCharacterStore(file).load() is LoadResult.Failed)
            assertEquals(json, file.readText())
        }
    }

    @Test
    fun emptyCollectionWithNextIdOneIsStillValid_andOtherIdChecksRemain() = runTest {
        val file = File(folder.root, "characters.json")
        file.writeText("""{"version":2,"nextId":1,"characters":[]}""")
        assertTrue(JsonCharacterStore(file).load() is LoadResult.Loaded)

        val c = """{"id":1,"name":"A","strong":2,"smart":2,"cute":2,"heart":4,"friendship":2}"""
        file.writeText("""{"version":2,"nextId":1,"characters":[$c]}""")        // id must be < nextId
        assertTrue(JsonCharacterStore(file).load() is LoadResult.Failed)
        file.writeText("""{"version":2,"nextId":5,"characters":[$c,$c]}""")      // duplicate ids
        assertTrue(JsonCharacterStore(file).load() is LoadResult.Failed)
    }

    @Test
    fun managerReportsALoadFailureForInvalidNextId() = runTest {
        val file = File(folder.root, "characters.json")
        file.writeText("""{"version":2,"nextId":0,"characters":[]}""")
        val g = CharacterGroupManager(JsonCharacterStore(file, UnconfinedTestDispatcher()), testScope())
        assertTrue(g.loadStatus is LoadStatus.Failed)
        g.onCharacterAdded("A", 2, 2, 2)                      // locked: nothing is written over the invalid file
        assertEquals("""{"version":2,"nextId":0,"characters":[]}""", file.readText())
        assertThrows(IllegalArgumentException::class.java) { CharacterCollectionDto(2, 0, emptyList()).validate() }
    }

    // ---- R2: changes without effect ----

    @Test
    fun noOpGroupChangesCreateNoRevisionAndNoSave() {
        group.onCharacterAdded("A", 2, 2, 2)                   // 4/2 points, full
        val saves = groupStore.saved.size
        assertTrue(group.isConfirmedOnDisk)

        group.onCharacterEdited(1, "A", 2, 2, 2)               // identical
        group.onCharacterEdited(1, "  ", 2, 2, 2)              // blank name keeps the current one
        group.onHeartChanged(1, 5)                             // already at max
        group.onFriendshipChanged(1, 5)
        group.onCharacterEdited(99, "X", 2, 2, 2)              // unknown id
        group.onCharacterDeleted(99)

        assertEquals(saves, groupStore.saved.size)
        assertTrue(group.isConfirmedOnDisk)                    // confirmation kept
        assertFalse(group.saveFailed)
    }

    @Test
    fun noOpGroupChangeWhileASaveIsInProgressStartsNothing() {
        groupStore.control.hold = true
        group.onCharacterAdded("A", 2, 2, 2)
        group.onCharacterEdited(1, "A", 2, 2, 2)
        group.onHeartChanged(1, 1)
        assertEquals(1, groupStore.control.pending.size)       // still only the first write
        groupStore.control.pending.single().succeed()
        assertEquals(1, groupStore.control.pending.size)       // and no follow-up write
        assertTrue(group.isConfirmedOnDisk)
    }

    @Test
    fun noOpChangeKeepsAnExistingSaveFailureAndTheExplicitRetry() {
        groupStore.saveFailure = IOException("disk")
        group.onCharacterAdded("A", 2, 2, 2)
        assertTrue(group.saveFailed)

        groupStore.saveFailure = null
        group.onCharacterEdited(1, "A", 2, 2, 2)               // no effect: must neither retry nor hide the failure
        assertTrue(group.saveFailed)
        assertFalse(group.isConfirmedOnDisk)
        assertTrue(groupStore.saved.isEmpty())

        group.onRetrySave()                                    // the explicit mechanism still works
        assertFalse(group.saveFailed)
        assertTrue(group.isConfirmedOnDisk)
    }

    @Test
    fun realGroupChangeStillSaves() {
        group.onCharacterAdded("A", 2, 2, 2)
        group.onHeartChanged(1, -1)
        assertEquals(2, groupStore.saved.size)
    }

    @Test
    fun noOpLibraryChangesCreateNoRevisionAndNoSave() {
        library.onTemplateAdded("B", 2, 2, 2)
        val saves = libraryStore.saved.size
        assertTrue(library.isConfirmedOnDisk)

        val b = library.templates.last()
        library.onTemplateEdited(b.id, "B", 2, 2, 2)
        library.onTemplateEdited(b.id, "", 2, 2, 2)
        library.onTemplateEdited(testUuid(999), "X", 2, 2, 2)  // unknown id

        assertEquals(saves, libraryStore.saved.size)
        assertTrue(library.isConfirmedOnDisk)
    }

    @Test
    fun noOpLibraryChangeKeepsAnExistingSaveFailureAndTheExplicitRetry() {
        libraryStore.saveFailure = IOException("disk")
        library.onTemplateAdded("B", 2, 2, 2)
        assertTrue(library.saveFailed)

        libraryStore.saveFailure = null
        library.onTemplateEdited(library.templates.last().id, "B", 2, 2, 2)
        assertTrue(library.saveFailed)
        assertFalse(library.isConfirmedOnDisk)

        library.onRetrySave()
        assertFalse(library.saveFailed)
        assertTrue(library.isConfirmedOnDisk)
    }

    // ---- R1: display (memory) vs deletion (confirmed on disk) ----

    @Test
    fun badgeSurvivesAPendingSaveButDeletionStaysForbidden() {
        val groupVm = CharactersViewModel(group)
        val libraryVm = CharacterTemplatesViewModel(library)
        groupStore.control.hold = true
        assertTrue(group.onCharacterAddedFromTemplate(sheet))          // save in progress

        assertEquals(TemplatesInPlay.Known(setOf(minouId)), groupVm.templatesInPlayForDisplay)
        assertEquals(TemplatesInPlay.Unknown, groupVm.templatesInPlay)
        assertEquals(DeleteResult.GroupNotConfirmed, deleteTemplate(libraryVm, groupVm, minouId))

        groupStore.control.pending.single().succeed()
        assertEquals(TemplatesInPlay.Known(setOf(minouId)), groupVm.templatesInPlayForDisplay)
        assertEquals(TemplatesInPlay.Known(setOf(minouId)), groupVm.templatesInPlay)
        assertEquals(DeleteResult.InPlay, deleteTemplate(libraryVm, groupVm, minouId))
    }

    @Test
    fun badgeSurvivesAFailedSaveButDeletionStaysForbidden() {
        val groupVm = CharactersViewModel(group)
        val libraryVm = CharacterTemplatesViewModel(library)
        groupStore.saveFailure = IOException("disk")
        assertTrue(group.onCharacterAddedFromTemplate(sheet))

        assertTrue(group.saveFailed)
        assertEquals(TemplatesInPlay.Known(setOf(minouId)), groupVm.templatesInPlayForDisplay)
        assertEquals(TemplatesInPlay.Unknown, groupVm.templatesInPlay)
        assertEquals(DeleteResult.GroupNotConfirmed, deleteTemplate(libraryVm, groupVm, minouId))
    }

    @Test
    fun displayStateIsUnknownWhileTheGroupIsNotLoaded() {
        val loading = CharacterGroupManager(FakeCharacterStore().apply { loadGate = CompletableDeferred() }, testScope())
        assertEquals(TemplatesInPlay.Unknown, loading.templatesInPlayForDisplay)
        val failed = CharacterGroupManager(
            FakeCharacterStore(LoadResult.Failed(IOException("unreadable"))), testScope()
        )
        assertEquals(TemplatesInPlay.Unknown, failed.templatesInPlayForDisplay)
    }

    @Test
    fun displayShowsRemovalImmediatelyButDeletionWaitsForConfirmation() {
        val groupVm = CharactersViewModel(group)
        val libraryVm = CharacterTemplatesViewModel(library)
        assertTrue(group.onCharacterAddedFromTemplate(sheet))
        groupStore.control.hold = true
        group.onCharacterDeleted(1)

        assertEquals(TemplatesInPlay.Known(emptySet()), groupVm.templatesInPlayForDisplay)   // no badge anymore
        assertEquals(DeleteResult.GroupNotConfirmed, deleteTemplate(libraryVm, groupVm, minouId))
        groupStore.control.pending.single().succeed()
        assertEquals(DeleteResult.Done, deleteTemplate(libraryVm, groupVm, minouId))
    }
}
