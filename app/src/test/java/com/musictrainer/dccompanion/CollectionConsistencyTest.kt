package com.musictrainer.dccompanion

import com.musictrainer.dccompanion.persistence.CharacterTemplateCollectionDto
import com.musictrainer.dccompanion.persistence.CharacterTemplateDto
import com.musictrainer.dccompanion.persistence.TemplateLoadResult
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

/** DC-01: the group and the library live in two files; a sheet must never be deletable while the disk may reference it. */
@OptIn(ExperimentalCoroutinesApi::class)
class CollectionConsistencyTest {
    private val minouId = testUuid(60)
    private val libraryFile = CharacterTemplateCollectionDto(1, listOf(CharacterTemplateDto(minouId.toString(), "Minou", 3, 2, 4)))

    private val groupStore = FakeCharacterStore()
    private val libraryStore = FakeCharacterTemplateStore(TemplateLoadResult.Loaded(libraryFile))
    private lateinit var group: CharactersViewModel
    private lateinit var library: CharacterTemplatesViewModel

    // ViewModels must be created after setMain, or their coroutines would not run on the test dispatcher.
    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        group = CharactersViewModel(groupStore)
        library = CharacterTemplatesViewModel(libraryStore)
    }

    @After fun tearDown() = Dispatchers.resetMain()
    private val minou get() = library.templates.single { it.id == minouId }

    /** Minou is in play and both files are saved. */
    private fun minouInPlaySaved(): Int {
        assertTrue(group.onCharacterAddedFromTemplate(minou))
        return group.characters.single().id
    }

    private fun deleteMinou() = deleteTemplate(library, group, minouId)

    @Test
    fun removalSaveFailed_deletionRefused() {
        val charId = minouInPlaySaved()
        groupStore.saveFailure = java.io.IOException("disk")
        group.onCharacterDeleted(charId)

        assertTrue(group.saveFailed)
        assertEquals(DeleteResult.GroupNotConfirmed, deleteMinou())
        assertEquals(1, library.templates.size)
    }

    @Test
    fun removalSaveInProgress_deletionRefused() {
        val charId = minouInPlaySaved()
        groupStore.control.hold = true
        group.onCharacterDeleted(charId)

        assertEquals(DeleteResult.GroupNotConfirmed, deleteMinou())
        groupStore.control.pending.single().succeed()
        assertEquals(DeleteResult.Done, deleteMinou())
    }

    @Test
    fun removalSaved_deletionAllowed() {
        val charId = minouInPlaySaved()
        group.onCharacterDeleted(charId)

        assertEquals(DeleteResult.Done, deleteMinou())
        assertTrue(library.templates.isEmpty())
    }

    @Test
    fun deletionStaysRefusedWhileTheGroupIsInUse() {
        minouInPlaySaved()
        assertEquals(DeleteResult.InPlay, deleteMinou())
    }

    @Test
    fun quickAddThenRemoveDuringIntermediateSave_deletionRefusedUntilFinalSave() {
        groupStore.control.hold = true
        assertTrue(group.onCharacterAddedFromTemplate(minou))   // write #1 (with the reference) starts
        group.onCharacterDeleted(group.characters.single().id)   // memory now equals the empty group, write #2 queued
        assertTrue(group.characters.isEmpty())

        // Memory shows no reference, but write #1 may land on disk with one.
        assertEquals(DeleteResult.GroupNotConfirmed, deleteMinou())

        groupStore.control.pending[0].succeed()                  // disk now references Minou
        assertEquals(DeleteResult.GroupNotConfirmed, deleteMinou())
        assertEquals(2, groupStore.control.pending.size)

        groupStore.control.pending[1].succeed()                  // disk is empty again
        assertEquals(DeleteResult.Done, deleteMinou())
    }

    // ---- Putting a sheet in play ----

    private fun newSheetId(): java.util.UUID {
        library.onTemplateAdded("Nouvelle", 2, 2, 2)
        return library.templates.last().id
    }

    @Test
    fun newSheetBeingSaved_putInPlayRefused() {
        libraryStore.control.hold = true
        val id = newSheetId()

        assertEquals(PutInPlayResult.LibraryNotConfirmed, putTemplateInPlay(library, group, id))
        assertTrue(group.characters.isEmpty())
    }

    @Test
    fun newSheetSaveFailed_putInPlayRefused() {
        libraryStore.control.hold = true
        val id = newSheetId()
        libraryStore.control.pending.single().fail()

        assertTrue(library.saveFailed)
        assertEquals(PutInPlayResult.LibraryNotConfirmed, putTemplateInPlay(library, group, id))
        assertTrue(group.characters.isEmpty())
    }

    @Test
    fun newSheetSaved_putInPlayAllowed() {
        libraryStore.control.hold = true
        val id = newSheetId()
        libraryStore.control.pending.single().succeed()

        assertEquals(PutInPlayResult.Done, putTemplateInPlay(library, group, id))
        assertEquals(id, group.characters.single().templateId)
    }

    @Test
    fun sheetDeletedSinceThePickerWasOpened_putInPlayRefused() {
        val pickedFromOldList = minou          // what the picker showed
        assertEquals(DeleteResult.Done, deleteMinou())

        assertEquals(PutInPlayResult.TemplateGone, putTemplateInPlay(library, group, pickedFromOldList.id))
        assertTrue(group.characters.isEmpty())
    }

    @Test
    fun sheetAlreadyInPlay_putInPlayRefused() {
        minouInPlaySaved()
        assertEquals(PutInPlayResult.AlreadyInPlay, putTemplateInPlay(library, group, minouId))
        assertEquals(1, group.characters.size)
    }

    @Test
    fun libraryRecoversAfterFailedSave_retryAllowsPutInPlay() {
        libraryStore.saveFailure = java.io.IOException("disk")
        val id = newSheetId()
        assertEquals(PutInPlayResult.LibraryNotConfirmed, putTemplateInPlay(library, group, id))

        libraryStore.saveFailure = null
        library.onRetrySave()
        assertFalse(library.saveFailed)
        assertEquals(PutInPlayResult.Done, putTemplateInPlay(library, group, id))
    }

    // ---- Ordering of asynchronous saves ----

    @Test
    fun severalChangesDuringSuspendedWrite_noConcurrentWriteAndLatestStateSavedLast() {
        groupStore.control.hold = true
        group.onCharacterAdded("A", 1, 1, 1)     // write #1 starts and is suspended
        group.onCharacterAdded("B", 1, 1, 1)
        group.onCharacterAdded("C", 1, 1, 1)
        group.onCharacterDeleted(group.characters.first().id)

        assertEquals(1, groupStore.control.pending.size)       // nothing else started meanwhile
        assertFalse(group.isConfirmedOnDisk)

        groupStore.control.pending[0].succeed()                // intermediate state lands
        assertFalse(group.isConfirmedOnDisk)                   // memory is already ahead of it
        assertEquals(2, groupStore.control.pending.size)       // exactly one follow-up write, with the latest state
        assertEquals(listOf("B", "C"), groupStore.control.pending[1].snapshot.characters.map { it.name })

        groupStore.control.pending[1].succeed()
        assertEquals(1, groupStore.control.maxInFlight)
        assertEquals(listOf("B", "C"), groupStore.saved.last().characters.map { it.name })
        assertTrue(group.isConfirmedOnDisk)
    }

    @Test
    fun severalLibraryChangesDuringSuspendedWrite_noConcurrentWriteAndLatestStateSavedLast() {
        libraryStore.control.hold = true
        library.onTemplateAdded("A", 1, 1, 1)
        library.onTemplateAdded("B", 1, 1, 1)
        library.onTemplateDeleted(minouId, TemplatesInPlay.Known(emptySet()))

        assertEquals(1, libraryStore.control.pending.size)
        libraryStore.control.pending[0].succeed()
        assertEquals(2, libraryStore.control.pending.size)
        libraryStore.control.pending[1].succeed()

        assertEquals(1, libraryStore.control.maxInFlight)
        assertEquals(listOf("A", "B"), libraryStore.saved.last().templates.map { it.name })
        assertTrue(library.isConfirmedOnDisk)
    }

    @Test
    fun failedIntermediateWriteFollowedByNewerSuccess_confirmsLatestState() {
        groupStore.control.hold = true
        group.onCharacterAdded("A", 1, 1, 1)
        group.onCharacterAdded("B", 1, 1, 1)
        groupStore.control.pending[0].fail()
        assertFalse(group.isConfirmedOnDisk)
        groupStore.control.pending[1].succeed()

        assertTrue(group.isConfirmedOnDisk)
        assertFalse(group.saveFailed)
    }

    // ---- Recovery ----

    @Test
    fun recoveryAfterFailedSave_retryConfirmsAndReopensDeletion() {
        val charId = minouInPlaySaved()
        groupStore.saveFailure = java.io.IOException("disk")
        group.onCharacterDeleted(charId)
        assertEquals(DeleteResult.GroupNotConfirmed, deleteMinou())

        groupStore.saveFailure = null
        group.onRetrySave()

        assertFalse(group.saveFailed)
        assertTrue(group.isConfirmedOnDisk)
        assertEquals(DeleteResult.Done, deleteMinou())
    }

    @Test
    fun unreadableOrLoadingGroup_neitherConfirmedNorDeletionAllowed() {
        val loading = FakeCharacterStore().apply { loadGate = kotlinx.coroutines.CompletableDeferred() }
        val loadingGroup = CharactersViewModel(loading)
        assertFalse(loadingGroup.isConfirmedOnDisk)
        assertEquals(DeleteResult.GroupNotConfirmed, deleteTemplate(library, loadingGroup, minouId))
    }
}
