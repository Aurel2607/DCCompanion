package com.musictrainer.dccompanion.talents

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The talents value: invariants, rules, immutability. Every identifier is fictitious. */
class CharacterTalentsTest {
    private fun talents(initial: List<String> = emptyList(), acquired: List<String> = emptyList()) = CharacterTalents(initial, acquired)
    @Suppress("UnusedReceiverParameter")
    private fun CharacterTalents.changed(edit: TalentEdit) = (edit as TalentEdit.Changed).talents
    private fun refusal(edit: TalentEdit) = (edit as TalentEdit.Refused).result

    // --- Invariants ---

    @Test
    fun emptyHasNoTalentAndNoInitialTalents() {
        assertEquals(emptyList<String>(), CharacterTalents.EMPTY.all)
        assertFalse(CharacterTalents.EMPTY.hasInitialTalents)
        assertEquals(talents(), CharacterTalents.EMPTY)
    }

    @Test
    fun theConstructorAcceptsNoneOrExactlyTwoInitialTalents() {
        assertTrue(talents(listOf("a", "b")).hasInitialTalents)
        listOf(listOf("a"), listOf("a", "b", "c")).forEach { bad ->
            assertThrows(IllegalArgumentException::class.java) { talents(bad) }
        }
    }

    @Test
    fun theConstructorRefusesAnyDuplicateInitialAndAcquiredTogether() {
        assertThrows(IllegalArgumentException::class.java) { talents(listOf("a", "a")) }
        assertThrows(IllegalArgumentException::class.java) { talents(acquired = listOf("a", "b", "a")) }
        assertThrows(IllegalArgumentException::class.java) { talents(listOf("a", "b"), listOf("b")) }
    }

    @Test
    fun theConstructorRefusesInvalidIdentifiersInsteadOfRepairingThem() {
        listOf("", " ", "A", "1a", "_a", "a b", "a-b", "é", " a", "a ").forEach { bad ->
            assertThrows(IllegalArgumentException::class.java) { talents(acquired = listOf(bad)) }
            assertThrows(IllegalArgumentException::class.java) { talents(listOf(bad, "ok")) }
        }
        talents(acquired = listOf("a", "a1", "a_1", "z9_"))
    }

    @Test
    fun thereIsNoCapOnAcquiredTalents() {
        val many = List(500) { "talent_$it" }
        assertEquals(many, talents(listOf("a", "b"), many).acquired)
    }

    @Test
    fun allListsInitialThenAcquiredInOrderAndContainsFindsBoth() {
        val t = talents(listOf("b", "a"), listOf("z", "c"))
        assertEquals(listOf("b", "a", "z", "c"), t.all)
        assertTrue("a" in t && "c" in t)
        assertFalse("x" in t)
    }

    // --- Immutability ---

    @Test
    fun changingTheListsGivenToTheConstructorNeverChangesTheValue() {
        val initial = mutableListOf("a", "b")
        val acquired = mutableListOf("c")
        val t = talents(initial, acquired)
        initial[0] = "x"; initial.add("y"); acquired.clear(); acquired.add("w")
        assertEquals(listOf("a", "b"), t.initial)
        assertEquals(listOf("c"), t.acquired)
    }

    @Test
    fun theExposedListsCannotBeUsedToChangeTheValue() {
        val t = talents(listOf("a", "b"), listOf("c"))
        @Suppress("UNCHECKED_CAST")
        assertThrows(UnsupportedOperationException::class.java) { (t.initial as MutableList<String>).add("x") }
        @Suppress("UNCHECKED_CAST")
        assertThrows(UnsupportedOperationException::class.java) { (t.acquired as MutableList<String>).clear() }
        @Suppress("UNCHECKED_CAST")
        assertThrows(UnsupportedOperationException::class.java) { (t.initial as MutableList<String>)[0] = "x" }
        // `all` is a fresh list: changing it changes nothing either
        runCatching { @Suppress("UNCHECKED_CAST") (t.all as MutableList<String>).clear() }
        assertEquals(listOf("a", "b"), t.initial)
        assertEquals(listOf("c"), t.acquired)
    }

    @Test
    fun aRuleNeverChangesTheValueItIsAppliedTo() {
        val t = talents(listOf("a", "b"), listOf("c"))
        t.withAcquired("d"); t.withoutAcquired("c")
        assertEquals(talents(listOf("a", "b"), listOf("c")), t)
        val empty = CharacterTalents.EMPTY
        empty.withInitial("a", "b")
        assertEquals(talents(), empty)
    }

    @Test
    fun equalityDependsOnTheContentAndTheOrder() {
        assertEquals(talents(listOf("a", "b"), listOf("c", "d")), talents(listOf("a", "b"), listOf("c", "d")))
        assertEquals(talents(listOf("a", "b")).hashCode(), talents(listOf("a", "b")).hashCode())
        assertNotEquals(talents(acquired = listOf("c", "d")), talents(acquired = listOf("d", "c")))
        assertNotEquals(talents(listOf("a", "b")), talents(acquired = listOf("a", "b")))
    }

    // --- Initial talents ---

    @Test
    fun initialTalentsAreAttributedTogetherAndInOrder() {
        val t = CharacterTalents.EMPTY
        assertEquals(talents(listOf("b", "a")), t.changed(t.withInitial("b", "a")))
    }

    @Test
    fun initialTalentsAreRefusedWhenInvalidIdenticalOrAlreadyAttributed() {
        val t = CharacterTalents.EMPTY
        assertEquals(TalentResult.InvalidId, refusal(t.withInitial("A", "b")))
        assertEquals(TalentResult.InvalidId, refusal(t.withInitial("a", "")))
        assertEquals(TalentResult.SameInitialTalents, refusal(t.withInitial("a", "a")))
        val attributed = talents(listOf("a", "b"))
        assertEquals(TalentResult.InitialAlreadyAssigned, refusal(attributed.withInitial("c", "d")))
        assertEquals(TalentResult.InitialAlreadyAssigned, refusal(attributed.withInitial("a", "b"))) // not even the same ones
    }

    @Test
    fun initialTalentsAreRefusedWhenOneIsAlreadyAcquiredAndTheAcquiredOnesAreKept() {
        val t = talents(acquired = listOf("a", "c"))
        assertEquals(TalentResult.AlreadyHeld, refusal(t.withInitial("a", "b")))
        assertEquals(TalentResult.AlreadyHeld, refusal(t.withInitial("b", "c")))
        assertEquals(talents(listOf("x", "y"), listOf("a", "c")), t.changed(t.withInitial("x", "y")))
    }

    // --- Acquired talents ---

    @Test
    fun acquiredTalentsAreAppendedInOrderWithoutInitialTalents() {
        var t = CharacterTalents.EMPTY
        listOf("b", "a", "c").forEach { t = t.changed(t.withAcquired(it)) }
        assertEquals(listOf("b", "a", "c"), t.acquired)
        assertFalse(t.hasInitialTalents)
    }

    @Test
    fun anAcquiredTalentIsRefusedWhenInvalidOrAlreadyHeldWhicheverTheKind() {
        val t = talents(listOf("a", "b"), listOf("c"))
        assertEquals(TalentResult.InvalidId, refusal(t.withAcquired("Nope")))
        assertEquals(TalentResult.AlreadyHeld, refusal(t.withAcquired("a")))
        assertEquals(TalentResult.AlreadyHeld, refusal(t.withAcquired("c")))
    }

    @Test
    fun anAcquiredTalentIsRemovedAndTheOthersKeepTheirOrder() {
        val t = talents(listOf("a", "b"), listOf("c", "d", "e"))
        assertEquals(talents(listOf("a", "b"), listOf("c", "e")), t.changed(t.withoutAcquired("d")))
    }

    @Test
    fun removalRefusesInitialTalentsAndUnknownOnesWithoutAnyFormatCheck() {
        val t = talents(listOf("a", "b"), listOf("c"))
        assertEquals(TalentResult.InitialNotRemovable, refusal(t.withoutAcquired("a")))
        assertEquals(TalentResult.NotAcquired, refusal(t.withoutAcquired("zz")))
        assertEquals(TalentResult.NotAcquired, refusal(t.withoutAcquired("Not valid")))
    }

    @Test
    fun aRemovedTalentCanBeAcquiredAgainAndAReleasedOneCanBecomeInitial() {
        val t = talents(acquired = listOf("a", "c"))
        val without = t.changed(t.withoutAcquired("a"))
        assertEquals(talents(listOf("a", "b"), listOf("c")), without.changed(without.withInitial("a", "b")))
        assertEquals(talents(acquired = listOf("c", "a")), without.changed(without.withAcquired("a")))
    }
}
