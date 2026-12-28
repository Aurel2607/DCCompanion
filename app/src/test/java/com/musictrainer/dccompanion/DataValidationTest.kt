package com.musictrainer.dccompanion

import com.musictrainer.dccompanion.persistence.CharacterCollectionDto
import com.musictrainer.dccompanion.persistence.CharacterDto
import com.musictrainer.dccompanion.persistence.CharacterTemplateCollectionDto
import com.musictrainer.dccompanion.persistence.CharacterTemplateDto
import com.musictrainer.dccompanion.persistence.JsonCharacterStore
import com.musictrainer.dccompanion.persistence.JsonCharacterTemplateStore
import com.musictrainer.dccompanion.persistence.LoadResult
import com.musictrainer.dccompanion.persistence.TemplateLoadResult
import com.musictrainer.dccompanion.ui.characters.PickerState
import com.musictrainer.dccompanion.ui.characters.pickerStateOf
import java.io.File
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** DC-04 (UUID uniqueness), DC-11 (invariants at the manager boundary) and DC-07 (picker states). */
@OptIn(ExperimentalCoroutinesApi::class)
class DataValidationTest {
    @get:Rule val folder = TemporaryFolder()

    private val lower = UUID(0L, 0xabcdefL).toString()           // 00000000-0000-0000-0000-000000abcdef
    private val upper = lower.uppercase()                         // same id, other spelling

    private val groupStore = FakeCharacterStore()
    private val libraryStore = FakeCharacterTemplateStore()
    private lateinit var group: CharacterGroupManager
    private lateinit var library: TemplateLibraryManager

    @Before fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        group = CharacterGroupManager(groupStore, testScope())
        library = TemplateLibraryManager(libraryStore, testScope(), { UUID(0L, 1L) }) // constant: provokes duplicates
    }

    @After fun tearDown() = Dispatchers.resetMain()

    // ---- DC-04: UUIDs are compared as UUIDs ----

    private fun char(id: Int, templateId: String?) = CharacterDto(id, "C$id", 2, 2, 2, 4, 2, templateId = templateId)

    @Test
    fun sameTemplateUuidInDifferentCaseCountsAsADuplicate_group() {
        val dto = CharacterCollectionDto(2, 3, listOf(char(1, lower), char(2, upper)))
        assertThrows(IllegalArgumentException::class.java) { dto.validate() }
    }

    @Test
    fun sameTemplateUuidInDifferentCaseCountsAsADuplicate_library() {
        val dto = CharacterTemplateCollectionDto(
            1, listOf(CharacterTemplateDto(lower, "A", 2, 2, 2), CharacterTemplateDto(upper, "B", 2, 2, 2))
        )
        assertThrows(IllegalArgumentException::class.java) { dto.validate() }
    }

    @Test
    fun sameUuidInTwoSpellingsIsRefusedAtLoadAndTheFilesArePreserved() = runTest {
        val groupFile = File(folder.root, "characters.json")
        val groupJson = """{"version":2,"nextId":3,"characters":[
            {"id":1,"name":"A","strong":2,"smart":2,"cute":2,"heart":4,"friendship":2,"templateId":"$lower"},
            {"id":2,"name":"B","strong":2,"smart":2,"cute":2,"heart":4,"friendship":2,"templateId":"$upper"}]}"""
        groupFile.writeText(groupJson)
        assertTrue(JsonCharacterStore(groupFile).load() is LoadResult.Failed)
        assertEquals(groupJson, groupFile.readText())

        val libraryFile = File(folder.root, "characterTemplates.json")
        val libraryJson = """{"version":1,"templates":[
            {"id":"$lower","name":"A","strong":2,"smart":2,"cute":2},
            {"id":"$upper","name":"B","strong":2,"smart":2,"cute":2}]}"""
        libraryFile.writeText(libraryJson)
        assertTrue(JsonCharacterTemplateStore(libraryFile).load() is TemplateLoadResult.Failed)
        assertEquals(libraryJson, libraryFile.readText())
    }

    @Test
    fun nonCanonicalUuidsAreInvalid() {
        // java.util.UUID.fromString alone would accept this shortened form.
        assertThrows(IllegalArgumentException::class.java) { char(1, "1-1-1-1-1").validate() }
        assertThrows(IllegalArgumentException::class.java) { CharacterTemplateDto("1-1-1-1-1", "A", 2, 2, 2).validate() }
    }

    @Test
    fun distinctUuidsAndEitherCaseRemainValid() {
        CharacterCollectionDto(2, 3, listOf(char(1, upper), char(2, null))).validate()
        CharacterTemplateCollectionDto(1, listOf(CharacterTemplateDto(upper, "A", 2, 2, 2))).validate()
    }

    // ---- DC-11: invariants live in the domain, validated before any state change or save ----

    @Test
    fun domainRefusesInvalidCharactersAndTemplates() {
        assertThrows(IllegalArgumentException::class.java) { testNewCharacter(1, "A", 0, 3, 3) }
        assertThrows(IllegalArgumentException::class.java) { testCharacter(1, "A", 3, 3, 3, heart = 7, friendship = 0) }
        assertThrows(IllegalArgumentException::class.java) { testCharacter(1, "A", 3, 3, 3, heart = 0, friendship = 4) }
        assertThrows(IllegalArgumentException::class.java) { testCharacter(1, "A", 3, 3, 3, heart = -1, friendship = 0) }
    }

    @Test
    fun invalidCharacterMutationsKeepTheStateAndDoNotSave() {
        group.onCharacterAdded("A", 2, 2, 2)
        val before = group.characters.toList()
        val savesBefore = groupStore.saved.size

        group.onCharacterAdded("Bad", 0, 2, 2)
        group.onCharacterAdded("Bad", 2, 7, 2)
        group.onCharacterEdited(before.single().id, "X", 2, 2, 9)
        group.onCharacterEdited(before.single().id, "X", -1, 2, 2)

        assertEquals(before, group.characters)
        assertEquals(savesBefore, groupStore.saved.size)
        assertTrue(group.isConfirmedOnDisk)
        group.onCharacterAdded("Next", 2, 2, 2)                 // the id counter was not consumed by the refusals
        assertEquals(listOf(1, 2), group.characters.map { it.id })
    }

    @Test
    fun validQualitiesLoweredClampPointsAndAreSaved() {
        // Max points shrink from 12/6 to 2/1 while the character holds 12/6: points are clamped, edit is accepted.
        group.onCharacterAdded("A", 6, 6, 6)
        group.onCharacterEdited(1, "A", 1, 1, 1)

        val c = group.characters.single()
        assertEquals(listOf(2, 1), listOf(c.heart, c.friendship))
        assertEquals(2, groupStore.saved.size)
        groupStore.saved.forEach { it.validate() }
    }

    @Test
    fun duplicateTemplateInPlayIsRefusedWithoutSaving() {
        val t = CharacterTemplate(UUID(0L, 5L), "Minou", 3, 2, 4)
        assertTrue(group.onCharacterAddedFromTemplate(t))
        val saves = groupStore.saved.size
        assertTrue(!group.onCharacterAddedFromTemplate(t))
        assertEquals(1, group.characters.size)
        assertEquals(saves, groupStore.saved.size)
    }

    @Test
    fun duplicateTemplateIdIsRefusedWithoutSaving() {
        library.onTemplateAdded("A", 2, 2, 2)                   // newId always returns the same UUID
        val saves = libraryStore.saved.size
        library.onTemplateAdded("B", 2, 2, 2)

        assertEquals(listOf("A"), library.templates.map { it.name })
        assertEquals(saves, libraryStore.saved.size)
        assertTrue(library.isConfirmedOnDisk)
    }

    @Test
    fun everySavedSnapshotIsLoadableWhateverTheMutations() {
        group.onCharacterAdded("A", 2, 2, 2)
        group.onCharacterAdded("B", 6, 6, 6)
        group.onCharacterAdded("Bad", 9, 9, 9)
        group.onHeartChanged(1, 99)
        group.onHeartChanged(2, -99)
        group.onFriendshipChanged(2, 99)
        group.onCharacterEdited(2, "B", 1, 1, 1)                // maxima shrink: points are clamped, not refused
        group.onCharacterDeleted(1)
        group.onCharacterDeleted(42)

        assertTrue(groupStore.saved.isNotEmpty())
        groupStore.saved.forEach { it.validate() }
        val b = group.characters.single()
        assertEquals(listOf(0, 1), listOf(b.heart, b.friendship))   // heart 0 stays 0; friendship 6 clamped to the new max 1
    }

    @Test
    fun exposedCollectionsAreReadOnlyEvenWhenCast() {
        group.onCharacterAdded("A", 2, 2, 2)
        library.onTemplateAdded("T", 2, 2, 2)

        @Suppress("UNCHECKED_CAST")
        val characters = group.characters as MutableList<Character>
        assertThrows(UnsupportedOperationException::class.java) { characters.clear() }
        assertThrows(UnsupportedOperationException::class.java) { characters.add(group.characters.first()) }
        @Suppress("UNCHECKED_CAST")
        val templates = library.templates as MutableList<CharacterTemplate>
        assertThrows(UnsupportedOperationException::class.java) { templates.clear() }

        assertEquals(1, group.characters.size)
        assertEquals(1, library.templates.size)
    }

    @Test
    fun theViewIsLive() {
        val view = group.characters
        group.onCharacterAdded("A", 2, 2, 2)
        assertEquals(1, view.size)
    }

    // ---- DC-07: the picker never hides a read error behind "empty" ----

    private val sheet = CharacterTemplate(UUID(0L, 9L), "Minou", 3, 2, 4)

    @Test
    fun pickerDistinguishesLoadingFailedEmptyAndAvailable() {
        assertEquals(PickerState.Loading, pickerStateOf(LoadStatus.Loading, emptyList()))
        assertEquals(PickerState.Failed("boom"), pickerStateOf(LoadStatus.Failed("boom"), emptyList()))
        assertEquals(PickerState.Empty, pickerStateOf(LoadStatus.Ready, emptyList()))
        assertEquals(PickerState.Available(listOf(sheet)), pickerStateOf(LoadStatus.Ready, listOf(sheet)))
    }

    @Test
    fun unreadableLibraryIsNotEmptyAndRetryRecovers() {
        val failing = FakeCharacterTemplateStore(TemplateLoadResult.Failed(java.io.IOException("unreadable")))
        val lib = TemplateLibraryManager(failing, testScope())
        assertTrue(pickerStateOf(lib.loadStatus, lib.templates) is PickerState.Failed)

        failing.loadResult = TemplateLoadResult.Loaded(CharacterTemplateCollectionDto.of(listOf(sheet)))
        lib.onRetryLoad()
        assertEquals(PickerState.Available(listOf(sheet)), pickerStateOf(lib.loadStatus, lib.templates))
    }
}
