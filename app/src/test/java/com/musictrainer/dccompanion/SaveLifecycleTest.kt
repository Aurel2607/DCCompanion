package com.musictrainer.dccompanion

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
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
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * DC-02 / DC-09: one process-wide owner per file. ViewModels (here created and destroyed through a ViewModelStore,
 * like an Activity would) only consume it, so they can come and go without losing, duplicating or staling anything.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class SaveLifecycleTest {
    private val minouId = testUuid(70)
    private val libraryFile = CharacterTemplateCollectionDto(1, listOf(CharacterTemplateDto(minouId.toString(), "Minou", 3, 2, 4)))

    private val groupStore = FakeCharacterStore()
    private val libraryStore = FakeCharacterTemplateStore(TemplateLoadResult.Loaded(libraryFile))
    private lateinit var group: CharacterGroupManager
    private lateinit var library: TemplateLibraryManager

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        group = CharacterGroupManager(groupStore, testScope())
        library = TemplateLibraryManager(libraryStore, testScope())
    }

    @After fun tearDown() = Dispatchers.resetMain()

    private inline fun <reified T : ViewModel> create(owner: ViewModelStore, crossinline build: () -> T): T =
        ViewModelProvider(owner, object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <V : ViewModel> create(modelClass: Class<V>): V = build() as V
        })[T::class.java]

    private fun charactersVm(owner: ViewModelStore) = create(owner) { CharactersViewModel(group) }
    private fun templatesVm(owner: ViewModelStore) = create(owner) { CharacterTemplatesViewModel(library) }

    private fun savedNames() = groupStore.saved.last().characters.map { it.name }

    // ---- DC-02: destruction of the ViewModel ----

    @Test
    fun viewModelDestroyedDuringSuspendedSave_noChangeIsLost() {
        val owner = ViewModelStore()
        val vm = charactersVm(owner)
        groupStore.control.hold = true
        vm.onCharacterAdded("A", 1, 1, 1)      // write #1 suspended
        vm.onCharacterAdded("B", 1, 1, 1)      // latest change, waiting behind it
        owner.clear()                          // Activity finished for good

        groupStore.control.pending[0].succeed()
        assertEquals(2, groupStore.control.pending.size)   // the follow-up write still starts
        groupStore.control.pending[1].succeed()

        assertEquals(listOf("A", "B"), savedNames())
        assertTrue(group.isConfirmedOnDisk)
    }

    @Test
    fun newViewModelFindsCurrentStateWithoutReloadingAStaleFile() {
        val first = ViewModelStore()
        val vm1 = charactersVm(first)
        groupStore.control.hold = true
        vm1.onCharacterAdded("A", 1, 1, 1)     // not yet on disk
        first.clear()

        val vm2 = charactersVm(ViewModelStore())
        assertEquals(listOf("A"), vm2.characters.map { it.name })   // the file would still say "empty"
        assertEquals(LoadStatus.Ready, vm2.loadStatus)
        assertFalse(vm2.isConfirmedOnDisk)
        groupStore.control.pending.single().succeed()
        assertTrue(vm2.isConfirmedOnDisk)
        assertEquals(1, groupStore.loadCount)                       // loaded once for the whole process
    }

    @Test
    fun templateLibraryAlsoSurvivesViewModelDestruction() {
        val owner = ViewModelStore()
        val vm = templatesVm(owner)
        libraryStore.control.hold = true
        vm.onTemplateAdded("A", 1, 1, 1)
        vm.onTemplateAdded("B", 1, 1, 1)
        owner.clear()

        libraryStore.control.pending[0].succeed()
        libraryStore.control.pending[1].succeed()

        assertEquals(listOf("Minou", "A", "B"), libraryStore.saved.last().templates.map { it.name })
        assertTrue(library.isConfirmedOnDisk)
    }

    // ---- DC-09: several consumers, one copy, one writer ----

    @Test
    fun twoViewModelsShareTheSameCollection() {
        val a = charactersVm(ViewModelStore())
        val b = charactersVm(ViewModelStore())
        a.onCharacterAdded("A", 1, 1, 1)
        b.onCharacterAdded("B", 1, 1, 1)
        a.onCharacterDeleted(a.characters.first().id)

        assertEquals(listOf("B"), a.characters.map { it.name })
        assertEquals(a.characters, b.characters)
        assertEquals(listOf("B"), savedNames())            // no stale copy ever overwrote the other's change
        assertEquals(1, groupStore.loadCount)
    }

    @Test
    fun noConcurrentWritesWhateverTheNumberOfViewModels() {
        val a = charactersVm(ViewModelStore())
        val b = charactersVm(ViewModelStore())
        groupStore.control.hold = true
        a.onCharacterAdded("A", 1, 1, 1)
        b.onCharacterAdded("B", 1, 1, 1)
        a.onCharacterAdded("C", 1, 1, 1)
        assertEquals(1, groupStore.control.pending.size)
        groupStore.control.pending[0].succeed()
        groupStore.control.pending[1].succeed()

        assertEquals(1, groupStore.control.maxInFlight)
        assertEquals(2, groupStore.control.pending.size)   // the 3 changes were coalesced into one follow-up write
        assertEquals(listOf("A", "B", "C"), savedNames())
    }

    @Test
    fun saveTrackingAndErrorsAreSharedAndSurviveViewModels() {
        val first = ViewModelStore()
        val vm1 = charactersVm(first)
        groupStore.control.hold = true
        vm1.onCharacterAdded("A", 1, 1, 1)
        groupStore.control.pending[0].fail()
        first.clear()

        val vm2 = charactersVm(ViewModelStore())
        assertTrue(vm2.saveFailed)                          // the error is not forgotten with the old ViewModel
        assertFalse(vm2.isConfirmedOnDisk)
        groupStore.control.hold = false
        vm2.onRetrySave()
        assertFalse(vm2.saveFailed)
        assertTrue(vm2.isConfirmedOnDisk)
        assertEquals(listOf("A"), savedNames())
    }

    @Test
    fun viewModelsAreOnlyViewsOnTheManager() {
        val vm = charactersVm(ViewModelStore())
        assertSame(group.characters, vm.characters)
    }

    // ---- FIX-01 guarantees still hold across ViewModels ----

    @Test
    fun deletionStillRefusedUntilGroupIsConfirmed_evenAfterViewModelDestruction() {
        val first = ViewModelStore()
        val vm1 = charactersVm(first)
        val lib = templatesVm(ViewModelStore())
        assertEquals(PutInPlayResult.Done, putTemplateInPlay(lib, vm1, minouId))
        groupStore.control.hold = true
        vm1.onCharacterDeleted(vm1.characters.single().id)  // removal save in progress
        first.clear()

        val vm2 = charactersVm(ViewModelStore())
        assertEquals(DeleteResult.GroupNotConfirmed, deleteTemplate(lib, vm2, minouId))
        groupStore.control.pending.single().succeed()
        assertEquals(DeleteResult.Done, deleteTemplate(lib, vm2, minouId))
    }

    @Test
    fun putInPlayStillRefusedUntilLibraryIsConfirmed_evenAfterViewModelDestruction() {
        val first = ViewModelStore()
        val lib1 = templatesVm(first)
        libraryStore.control.hold = true
        lib1.onTemplateAdded("Nouvelle", 2, 2, 2)
        val id = lib1.templates.last().id
        first.clear()

        val lib2 = templatesVm(ViewModelStore())
        val vm = charactersVm(ViewModelStore())
        assertEquals(PutInPlayResult.LibraryNotConfirmed, putTemplateInPlay(lib2, vm, id))
        libraryStore.control.pending.single().succeed()
        assertEquals(PutInPlayResult.Done, putTemplateInPlay(lib2, vm, id))
    }

    @Test
    fun groupAndLibraryRemainIndependentFiles() {
        charactersVm(ViewModelStore()).onCharacterAdded("A", 1, 1, 1)
        assertEquals(1, groupStore.saved.size)
        assertTrue(libraryStore.saved.isEmpty())
        assertEquals(1, groupStore.saved.count())
    }
}
