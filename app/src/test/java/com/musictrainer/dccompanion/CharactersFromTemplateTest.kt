package com.musictrainer.dccompanion

import com.musictrainer.dccompanion.persistence.CharacterCollectionDto
import com.musictrainer.dccompanion.persistence.CharacterDto
import com.musictrainer.dccompanion.persistence.LoadResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CharactersFromTemplateTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    private val minou = CharacterTemplate(testUuid(3), "Minou", 4, 2, 5)

    @Test
    fun instantiationCopiesSheetWithNewIdFullPointsAndOrigin() {
        val vm = CharactersViewModel(FakeCharacterStore())
        vm.onCharacterAdded("Manuel", 1, 1, 1) // id 1
        assertTrue(vm.onCharacterAddedFromTemplate(minou))
        val c = vm.characters.last()
        assertEquals(2, c.id) // new numeric id for the active character
        assertEquals(Character(2, "Minou", 4, 2, 5, heart = 6, friendship = 5, templateId = minou.id, playerName = "Joueuse2"), c)
    }

    @Test
    fun manualCharactersHaveNoTemplate() {
        val vm = CharactersViewModel(FakeCharacterStore())
        vm.onCharacterAdded("Manuel", 1, 1, 1)
        assertNull(vm.characters.single().templateId)
    }

    @Test
    fun secondInstantiationOfSameTemplateIsRefused() {
        val store = FakeCharacterStore()
        val vm = CharactersViewModel(store)
        assertTrue(vm.onCharacterAddedFromTemplate(minou))
        val saves = store.saved.size
        assertFalse(vm.onCharacterAddedFromTemplate(minou))
        assertFalse(vm.onCharacterAddedFromTemplate(minou.copy(name = "Renamed"))) // identity is the id
        assertEquals(1, vm.characters.size)
        assertEquals(saves, store.saved.size)
    }

    @Test
    fun identityIsTheIdNotTheName() {
        val vm = CharactersViewModel(FakeCharacterStore())
        vm.onCharacterAdded("Minou", 1, 1, 1) // manual character with the same name
        assertTrue(vm.onCharacterAddedFromTemplate(minou))
        assertTrue(vm.onCharacterAddedFromTemplate(CharacterTemplate(testUuid(4), "Minou", 1, 1, 1))) // other id, same name
        assertEquals(setOf(testUuid(3), testUuid(4)), vm.templateIdsInPlay)
    }

    @Test
    fun templateBecomesAvailableAgainAfterRemovalFromGroup() {
        val vm = CharactersViewModel(FakeCharacterStore())
        vm.onCharacterAddedFromTemplate(minou)
        assertEquals(setOf(minou.id), vm.templateIdsInPlay)
        vm.onCharacterDeleted(vm.characters.single().id)
        assertTrue(vm.templateIdsInPlay.isEmpty())
        assertTrue(vm.onCharacterAddedFromTemplate(minou))
    }

    @Test
    fun characterAndTemplateAreIndependent() {
        val vm = CharactersViewModel(FakeCharacterStore())
        vm.onCharacterAddedFromTemplate(minou)
        val id = vm.characters.single().id
        // Editing / playing the character does not touch the template (immutable value) and keeps the origin.
        vm.onCharacterEdited(id, "Autre", 1, 1, 1)
        vm.onHeartChanged(id, -1)
        assertEquals(CharacterTemplate(testUuid(3), "Minou", 4, 2, 5), minou)
        assertEquals(minou.id, vm.characters.single().templateId)
        // Editing the template afterwards does not change the active character, and keeps the template id.
        val edited = minou.edited("Modifié", 6, 6, 6)
        assertEquals("Modifié", edited.name)
        assertEquals(minou.id, edited.id)
        assertEquals("Autre", vm.characters.single().name)
        assertEquals(1, vm.characters.single().strong)
    }

    @Test
    fun instantiationIsRefusedWhileNotReady() {
        val vm = CharactersViewModel(FakeCharacterStore(LoadResult.Failed(RuntimeException("x"))))
        assertFalse(vm.onCharacterAddedFromTemplate(minou))
        assertTrue(vm.characters.isEmpty())
    }

    @Test
    fun uniquenessSurvivesRestart() {
        val persisted = CharacterCollectionDto(
            CharacterCollectionDto.CURRENT_VERSION, nextId = 2,
            characters = listOf(CharacterDto(1, "Minou", 4, 2, 5, 6, 5, templateId = minou.id.toString()))
        )
        val vm = CharactersViewModel(FakeCharacterStore(LoadResult.Loaded(persisted)))
        assertEquals(setOf(minou.id), vm.templateIdsInPlay)
        assertFalse(vm.onCharacterAddedFromTemplate(minou))
        assertEquals(1, vm.characters.size)
    }

    @Test
    fun templateReferenceIsSavedAsUuid() {
        val store = FakeCharacterStore()
        val vm = CharactersViewModel(store)
        vm.onCharacterAddedFromTemplate(minou)
        val dto = store.saved.last()
        assertEquals(CharacterCollectionDto.CURRENT_VERSION, dto.version)
        assertEquals(minou.id.toString(), dto.characters.single().templateId)
    }
}
