package com.musictrainer.dccompanion

import com.musictrainer.dccompanion.persistence.CharacterCollectionDto
import com.musictrainer.dccompanion.persistence.JsonCharacterStore
import com.musictrainer.dccompanion.persistence.LoadResult
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** Player name: rules of the manager, naming, persistence format version 3 and migration from versions 1 and 2. */
@OptIn(ExperimentalCoroutinesApi::class)
class PlayerNameTest {
    @get:Rule val folder = TemporaryFolder()

    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private val file get() = File(folder.root, "characters.json")
    private val minou = CharacterTemplate(testUuid(3), "Minou", 4, 2, 5)
    private val felix = CharacterTemplate(testUuid(4), "Felix", 2, 2, 2)

    private fun newVm(store: FakeCharacterStore = FakeCharacterStore()) = CharactersViewModel(store)
    private fun CharactersViewModel.players() = characters.map { it.playerName }

    // --- naming ---

    @Test
    fun joueuseNamesStartAtOneAndSkipUsedOnes() {
        assertEquals("Joueuse1", nextDefaultPlayerName(emptyList()))
        assertEquals("Joueuse3", nextDefaultPlayerName(listOf("Joueuse1", "Joueuse2", "Alice")))
        assertEquals("Joueuse2", nextDefaultPlayerName(listOf("joueuse1", "Joueuse3"))) // case-insensitive, fills gaps
    }

    @Test
    fun chatonAndJoueuseShareTheSameGenerator() {
        assertEquals("Chaton2", nextAvailableName("Chaton", listOf("Chaton1")))
        assertEquals("Chaton2", nextDefaultName(listOf("Chaton1")))
    }

    // --- creation ---

    @Test
    fun manualCreationKeepsTheTypedNameTrimmed() {
        val vm = newVm()
        vm.onCharacterAdded("Minou", 2, 2, 2, "  Alice  ")
        assertEquals("Alice", vm.characters.single().playerName)
    }

    @Test
    fun blankOrWhitespaceNameGetsAutomaticJoueuseNames() {
        val vm = newVm()
        vm.onCharacterAdded("A", 2, 2, 2)
        vm.onCharacterAdded("B", 2, 2, 2, "")
        vm.onCharacterAdded("C", 2, 2, 2, "   ")
        assertEquals(listOf("Joueuse1", "Joueuse2", "Joueuse3"), vm.players())
    }

    @Test
    fun generatedNamesNeverCollideWithExistingOnes() {
        val vm = newVm()
        vm.onCharacterAdded("A", 2, 2, 2, "Joueuse2") // typed by hand
        vm.onCharacterAdded("B", 2, 2, 2)
        vm.onCharacterAdded("C", 2, 2, 2)
        assertEquals(listOf("Joueuse2", "Joueuse1", "Joueuse3"), vm.players())
        vm.onCharacterDeleted(vm.characters[1].id) // frees Joueuse1
        vm.onCharacterAdded("D", 2, 2, 2)
        assertEquals("Joueuse1", vm.characters.last().playerName)
    }

    @Test
    fun manualDuplicateNameIsAllowed() {
        val vm = newVm()
        vm.onCharacterAdded("A", 2, 2, 2, "Alice")
        vm.onCharacterAdded("B", 2, 2, 2, "Alice")
        vm.onCharacterAdded("C", 2, 2, 2, "alice")
        assertEquals(listOf("Alice", "Alice", "alice"), vm.players())
    }

    @Test
    fun creationFromTemplateUsesTypedOrGeneratedName() {
        val vm = newVm()
        assertTrue(vm.onCharacterAddedFromTemplate(minou, "Alice"))
        assertTrue(vm.onCharacterAddedFromTemplate(felix, " "))
        assertEquals(listOf("Alice", "Joueuse1"), vm.players())
        assertEquals(minou.id, vm.characters[0].templateId)
        assertEquals("Minou", vm.characters[0].name) // the template copy is unchanged
    }

    @Test
    fun putTemplateInPlayPassesThePlayerName() {
        val lib = CharacterTemplatesViewModel(FakeCharacterTemplateStore())
        val vm = newVm()
        lib.onTemplateAdded("Minou", 1, 1, 1)
        val id = lib.templates.single().id
        assertEquals(PutInPlayResult.Done, putTemplateInPlay(lib, vm, id, "Alice"))
        assertEquals("Alice", vm.characters.single().playerName)
    }

    // --- FIX-01 protections still apply at the effective confirmation (after the player name dialog) ---

    @Test
    fun confirmationRefusedWhenTheSheetWasDeletedMeanwhile() {
        val lib = CharacterTemplatesViewModel(FakeCharacterTemplateStore())
        val vm = newVm()
        lib.onTemplateAdded("Minou", 1, 1, 1)
        val id = lib.templates.single().id // picked, then the name dialog stays open...
        assertEquals(DeleteResult.Done, deleteTemplate(lib, vm, id))
        assertEquals(PutInPlayResult.TemplateGone, putTemplateInPlay(lib, vm, id, "Alice"))
        assertTrue(vm.characters.isEmpty())
    }

    @Test
    fun confirmationRefusedWhenTheSheetIsAlreadyInPlay() {
        val lib = CharacterTemplatesViewModel(FakeCharacterTemplateStore())
        val vm = newVm()
        lib.onTemplateAdded("Minou", 1, 1, 1)
        val id = lib.templates.single().id
        assertEquals(PutInPlayResult.Done, putTemplateInPlay(lib, vm, id, "Alice"))
        assertEquals(PutInPlayResult.AlreadyInPlay, putTemplateInPlay(lib, vm, id, "Bob"))
        assertEquals(listOf("Alice"), vm.players())
    }

    @Test
    fun confirmationRefusedWhileTheLibraryIsNotConfirmedOnDisk() {
        val store = FakeCharacterTemplateStore()
        val lib = CharacterTemplatesViewModel(store)
        val vm = newVm()
        store.control.hold = true
        lib.onTemplateAdded("Minou", 1, 1, 1) // save pending
        val id = lib.templates.single().id
        assertEquals(PutInPlayResult.LibraryNotConfirmed, putTemplateInPlay(lib, vm, id, "Alice"))
        assertTrue(vm.characters.isEmpty())
    }

    // --- modification ---

    @Test
    fun blankPlayerFieldStillSavesTheOtherChanges() {
        val store = FakeCharacterStore()
        val vm = newVm(store)
        vm.onCharacterAdded("A", 2, 2, 2, "Alice")
        val id = vm.characters.single().id
        vm.onCharacterEdited(id, "Renamed", 4, 3, 5, "")
        val saved = store.saved.last().characters.single()
        assertEquals("Renamed", saved.name)
        assertEquals(listOf(4, 3, 5), listOf(saved.strong, saved.smart, saved.cute))
        assertEquals("Alice", saved.playerName)
    }

    @Test
    fun editChangesThePlayerName() {
        val vm = newVm()
        vm.onCharacterAdded("A", 2, 2, 2, "Alice")
        val id = vm.characters.single().id
        vm.onCharacterEdited(id, "A", 2, 2, 2, " Bob ")
        assertEquals("Bob", vm.characters.single().playerName)
    }

    @Test
    fun emptyEditKeepsTheCurrentPlayerName() {
        val vm = newVm()
        vm.onCharacterAdded("A", 2, 2, 2, "Alice")
        val id = vm.characters.single().id
        vm.onCharacterEdited(id, "A2", 3, 3, 3, "   ")
        val c = vm.characters.single()
        assertEquals("Alice", c.playerName)
        assertEquals("A2", c.name)
        vm.onCharacterEdited(id, "A2", 3, 3, 3) // omitted = unchanged
        assertEquals("Alice", vm.characters.single().playerName)
    }

    @Test
    fun editToAnAlreadyUsedNameIsAllowed() {
        val vm = newVm()
        vm.onCharacterAdded("A", 2, 2, 2, "Alice")
        vm.onCharacterAdded("B", 2, 2, 2, "Bob")
        vm.onCharacterEdited(vm.characters[1].id, "B", 2, 2, 2, "Alice")
        assertEquals(listOf("Alice", "Alice"), vm.players())
    }

    @Test
    fun editedPlayerNameIsSavedAndNoOpEditDoesNotSave() {
        val store = FakeCharacterStore()
        val vm = newVm(store)
        vm.onCharacterAdded("A", 2, 2, 2, "Alice")
        val saves = store.saved.size
        vm.onCharacterEdited(vm.characters.single().id, "A", 2, 2, 2, "Alice") // nothing changes
        assertEquals(saves, store.saved.size)
        vm.onCharacterEdited(vm.characters.single().id, "A", 2, 2, 2, "Bob")
        assertEquals(saves + 1, store.saved.size)
        assertEquals("Bob", store.saved.last().characters.single().playerName)
    }

    @Test
    fun templatesAreNotTouchedByPlayerNames() {
        // The model of a library sheet has no player: only the active Character does.
        assertFalse(CharacterTemplate::class.java.declaredFields.any { it.name.contains("player", ignoreCase = true) })
    }

    @Test
    fun blankPlayerNameIsRefusedByTheModel() {
        val failed = runCatching { Character(1, "A", 2, 2, 2, 4, 2, playerName = " ") }
        assertTrue(failed.exceptionOrNull() is IllegalArgumentException)
    }

    // --- persistence ---

    @Test
    fun saveAndRestoreRoundTrip() = runTest {
        val vm = CharactersViewModel(JsonCharacterStore(file, UnconfinedTestDispatcher()))
        vm.onCharacterAdded("A", 2, 2, 2, "Alice")
        vm.onCharacterAdded("B", 3, 3, 3)
        assertEquals(CharacterCollectionDto.CURRENT_VERSION, JSONObject(file.readText()).getInt("version"))
        assertEquals(3, CharacterCollectionDto.CURRENT_VERSION)

        val reloaded = CharactersViewModel(JsonCharacterStore(file, UnconfinedTestDispatcher()))
        assertEquals(vm.characters.toList(), reloaded.characters.toList())
        assertEquals(listOf("Alice", "Joueuse1"), reloaded.players())
    }

    // --- migration ---

    private val v1Json = """
        {"version":1,"nextId":9,"characters":[
          {"id":5,"name":"Bob","strong":6,"smart":6,"cute":6,"heart":12,"friendship":0},
          {"id":2,"name":"Minou","strong":3,"smart":2,"cute":4,"heart":2,"friendship":1}
        ]}
    """.trimIndent()

    private val v2Json = """
        {"version":2,"nextId":9,"characters":[
          {"id":5,"name":"Bob","strong":6,"smart":6,"cute":6,"heart":12,"friendship":0,"templateId":"${testUuid(7)}"},
          {"id":2,"name":"Minou","strong":3,"smart":2,"cute":4,"heart":2,"friendship":1}
        ]}
    """.trimIndent()

    @Test
    fun version1FileGetsDeterministicNamesInIdOrderWithoutLosingData() = runTest {
        file.writeText(v1Json)
        val vm = CharactersViewModel(JsonCharacterStore(file, UnconfinedTestDispatcher()))
        assertEquals(LoadStatus.Ready, vm.loadStatus)
        // File order is kept; names follow the ids (2 -> Joueuse1, 5 -> Joueuse2).
        assertEquals(listOf(5, 2), vm.characters.map { it.id })
        assertEquals(listOf("Joueuse2", "Joueuse1"), vm.players())
        assertEquals(listOf("Bob", "Minou"), vm.characters.map { it.name })
        assertEquals(listOf(12, 2), vm.characters.map { it.heart })
        assertEquals(listOf(0, 1), vm.characters.map { it.friendship })
        assertEquals(v1Json, file.readText()) // no rewrite at load
    }

    @Test
    fun version2FileKeepsTemplateReferencesAndNextIdAndIsUpgradedOnFirstSave() = runTest {
        file.writeText(v2Json)
        val vm = CharactersViewModel(JsonCharacterStore(file, UnconfinedTestDispatcher()))
        assertEquals(testUuid(7), vm.characters.first { it.id == 5 }.templateId)
        assertEquals(v2Json, file.readText())

        vm.onHeartChanged(2, +1) // first successful save
        val written = JSONObject(file.readText())
        assertEquals(3, written.getInt("version"))
        assertEquals(9, written.getInt("nextId"))
        val byId = (0 until written.getJSONArray("characters").length())
            .map { written.getJSONArray("characters").getJSONObject(it) }.associateBy { it.getInt("id") }
        assertEquals("Joueuse1", byId.getValue(2).getString("playerName"))
        assertEquals("Joueuse2", byId.getValue(5).getString("playerName"))
        assertEquals(testUuid(7).toString(), byId.getValue(5).getString("templateId"))

        vm.onCharacterAdded("Nouveau", 1, 1, 1)
        assertEquals(9, vm.characters.last().id) // nextId preserved
        assertEquals("Joueuse3", vm.characters.last().playerName)
    }

    @Test
    fun migratedNamesAreStableAcrossReloads() = runTest {
        file.writeText(v1Json)
        val first = (JsonCharacterStore(file).load() as LoadResult.Loaded).collection.toDomain()
        val second = (JsonCharacterStore(file).load() as LoadResult.Loaded).collection.toDomain()
        assertEquals(first, second)
    }

    @Test
    fun version3FileRequiresAPlayerNameAndIsPreserved() = runTest {
        val content =
            """{"version":3,"nextId":2,"characters":[{"id":1,"name":"A","strong":2,"smart":2,"cute":1,"heart":1,"friendship":0}]}"""
        file.writeText(content)
        assertTrue(JsonCharacterStore(file).load() is LoadResult.Failed)
        assertEquals(content, file.readText())
    }

    @Test
    fun blankPlayerNameInFileIsRejectedAndPreserved() = runTest {
        val content =
            """{"version":3,"nextId":2,"characters":[{"id":1,"name":"A","strong":2,"smart":2,"cute":1,"heart":1,"friendship":0,"playerName":" "}]}"""
        file.writeText(content)
        assertTrue(JsonCharacterStore(file).load() is LoadResult.Failed)
        assertEquals(content, file.readText())
    }
}
