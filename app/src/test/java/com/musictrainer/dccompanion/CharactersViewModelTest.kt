package com.musictrainer.dccompanion

import org.junit.Assert.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CharactersViewModelTest {
    @Before fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())
    @After fun tearDown() = Dispatchers.resetMain()

    @Test
    fun addInitializesPointsAtMaximumAndGeneratesNames() {
        val vm = CharactersViewModel(FakeCharacterStore())
        vm.onCharacterAdded("  ", 5, 2, 1)
        vm.onCharacterAdded("", 2, 3, 3)
        vm.onCharacterAdded("Moustache", 1, 1, 1)
        assertEquals(listOf("Chaton1", "Chaton2", "Moustache"), vm.characters.map { it.name })
        assertEquals(7, vm.characters[0].heart)
        assertEquals(1, vm.characters[0].friendship)
        assertEquals(listOf(1, 2, 3), vm.characters.map { it.id })
    }

    @Test
    fun idsAreNotReusedAfterDeletion() {
        val vm = CharactersViewModel(FakeCharacterStore())
        vm.onCharacterAdded("A", 1, 1, 1)
        vm.onCharacterAdded("B", 1, 1, 1)
        vm.onCharacterDeleted(2)
        vm.onCharacterAdded("C", 1, 1, 1)
        assertEquals(listOf(1, 3), vm.characters.map { it.id })
    }

    @Test
    fun deletedAutomaticNameBecomesAvailableAgain() {
        val vm = CharactersViewModel(FakeCharacterStore())
        vm.onCharacterAdded("", 1, 1, 1)
        vm.onCharacterAdded("", 1, 1, 1)
        vm.onCharacterDeleted(1)
        vm.onCharacterAdded("", 1, 1, 1)
        assertEquals(listOf("Chaton2", "Chaton1"), vm.characters.map { it.name })
    }

    @Test
    fun editKeepsNameWhenBlankAndClampsPoints() {
        val vm = CharactersViewModel(FakeCharacterStore())
        vm.onCharacterAdded("Minou", 5, 5, 5)
        vm.onHeartChanged(1, -3) // 7/10
        vm.onCharacterEdited(1, "   ", 2, 2, 1)
        val c = vm.characters.single()
        assertEquals("Minou", c.name)
        assertEquals(4, c.heart)
        assertEquals(1, c.friendship)
    }

    @Test
    fun countersAreBoundedAndOnlyAffectTargetCharacter() {
        val vm = CharactersViewModel(FakeCharacterStore())
        vm.onCharacterAdded("A", 2, 2, 3)
        vm.onCharacterAdded("B", 2, 2, 3)
        vm.onHeartChanged(1, -10)
        vm.onFriendshipChanged(1, -10)
        assertEquals(0, vm.characters[0].heart)
        assertEquals(0, vm.characters[0].friendship)
        assertEquals(4, vm.characters[1].heart)
        vm.onHeartChanged(1, +10)
        assertEquals(4, vm.characters[0].heart)
    }

    @Test
    fun unknownIdIsIgnored() {
        val vm = CharactersViewModel(FakeCharacterStore())
        vm.onCharacterAdded("A", 1, 1, 1)
        vm.onHeartChanged(99, -1)
        vm.onCharacterEdited(99, "X", 6, 6, 6)
        vm.onCharacterDeleted(99)
        assertEquals(1, vm.characters.size)
        assertTrue(vm.characters.single().name == "A")
    }
}
