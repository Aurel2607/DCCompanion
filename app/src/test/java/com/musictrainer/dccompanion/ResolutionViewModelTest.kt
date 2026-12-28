package com.musictrainer.dccompanion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ResolutionViewModelTest {
    private fun vm() = ResolutionViewModel().apply {
        onQualityValueSelected(4)
        onDifficultySelected(2)
        onCircumstancesSelected(1) // 3 dice
    }

    @Test
    fun resolvesWithActiveDiceOnly() {
        val vm = vm()
        listOf(2, 4, 6).forEachIndexed { i, f -> vm.onDieSelected(i, f) }
        vm.onDieSelected(3, 1) // hidden die must be ignored
        val r = vm.resolution
        assertTrue(r.complete)
        assertEquals(2, r.natural)
        assertTrue(r.success)
    }

    @Test
    fun incompleteUntilAllActiveDiceEntered() {
        val vm = vm()
        vm.onDieSelected(0, 2)
        assertFalse(vm.resolution.complete)
        vm.onDieSelected(1, 3); vm.onDieSelected(2, 4)
        assertTrue(vm.resolution.complete)
    }

    @Test
    fun selectingSameFaceClearsDieAndOtherFaceCorrects() {
        val vm = vm()
        vm.onDieSelected(0, 5)
        vm.onDieSelected(0, 2)
        assertEquals(2, vm.dice[0])
        vm.onDieSelected(0, 2)
        assertNull(vm.dice[0])
    }

    @Test
    fun changingSettingsRecomputesResolution() {
        val vm = vm()
        listOf(2, 4, 6).forEachIndexed { i, f -> vm.onDieSelected(i, f) }
        vm.onDifficultySelected(3)
        assertFalse(vm.resolution.success)
        vm.onFriendshipChanged(+1)
        assertTrue(vm.resolution.success)
        vm.onQualityValueSelected(6)
        assertEquals(3, vm.resolution.natural)
        vm.onCircumstancesSelected(0) // 2 dice
        assertEquals(2, vm.diceCount)
        assertEquals(2, vm.activeDice.size)
    }

    @Test
    fun friendshipIsBoundedZeroToFour() {
        val vm = vm()
        vm.onFriendshipChanged(-1)
        assertEquals(0, vm.friendship)
        repeat(6) { vm.onFriendshipChanged(+1) }
        assertEquals(4, vm.friendship)
    }

    @Test
    fun newTestClearsDiceAndFriendshipKeepsSettings() {
        val vm = vm()
        vm.onQualityTypeSelected(2)
        vm.onDieSelected(0, 1); vm.onFriendshipChanged(+2)
        vm.onNewTest()
        assertTrue(vm.dice.all { it == null })
        assertEquals(0, vm.friendship)
        assertEquals(2, vm.qualityType)
        assertEquals(4, vm.qualityValue)
        assertEquals(2, vm.difficulty)
        assertEquals(1, vm.circumstances)
    }
}
