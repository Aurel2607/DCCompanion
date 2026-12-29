package com.musictrainer.dccompanion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** BP-1: the Backpack value and its invariants (fictitious data only). */
class BackpackTest {
    @Test
    fun defaultBackpackIsNamedSacADosWithCapacity5AndEmpty() {
        val b = Backpack.default()
        assertEquals("Sac à dos", b.name)
        assertEquals(5, b.capacity)
        assertTrue(b.items.isEmpty())
    }

    @Test
    fun aNewChatonStartsWithTheDefaultBackpack() {
        assertEquals(Backpack.default(), availableChaton(1).backpack)
    }

    @Test
    fun constructorRefusesBrokenInvariants() {
        listOf<() -> Unit>(
            { Backpack("", 5, emptyList()) },
            { Backpack("  ", 5, emptyList()) },
            { Backpack(" Sac", 5, emptyList()) },
            { Backpack("S", 0, emptyList()) },
            { Backpack("S", -1, emptyList()) },
            { Backpack("S", 2, listOf("a", "b", "c")) },
            { Backpack("S", 5, listOf("")) },
            { Backpack("S", 5, listOf("  ")) },
            { Backpack("S", 5, listOf(" a")) },
        ).forEach { assertThrows(IllegalArgumentException::class.java) { it() } }
    }

    @Test
    fun capacityBoundsAreAccepted() {
        Backpack("S", 1, listOf("a"))
        Backpack("S", 50, List(50) { "objet $it" }) // no upper bound: any strictly positive capacity
        Backpack("S", Int.MAX_VALUE, emptyList())
    }

    @Test
    fun normalizedTrimsDropsBlankLinesKeepsOrderAndDuplicates() {
        val b = Backpack.normalized("  Besace ", 5, listOf(" b ", "", "a", "   ", "b"))
        assertEquals("Besace", b.name)
        assertEquals(listOf("b", "a", "b"), b.items)
    }

    @Test
    fun normalizedBlankNameBecomesTheDefaultName() {
        assertEquals("Sac à dos", Backpack.normalized("  ", 3).name)
    }

    @Test
    fun longTextsAreAccepted() {
        val long = "x".repeat(500)
        assertEquals(long, Backpack.normalized("S", 5, listOf(long)).items.single())
    }

    @Test
    fun itemsCannotBeChangedFromOutside() {
        val source = mutableListOf("a")
        val b = Backpack("S", 5, source)
        source += "b" // the caller's list is not shared
        assertEquals(listOf("a"), b.items)
        @Suppress("UNCHECKED_CAST")
        assertThrows(UnsupportedOperationException::class.java) { (b.items as MutableList<String>).add("c") }
        assertEquals(listOf("a"), b.items)
    }

    @Test
    fun equalityIsByValue() {
        assertEquals(Backpack("S", 5, listOf("a")), Backpack("S", 5, listOf("a")))
        assertEquals(Backpack("S", 5, listOf("a")).hashCode(), Backpack("S", 5, listOf("a")).hashCode())
        assertNotEquals(Backpack("S", 5, listOf("a", "b")), Backpack("S", 5, listOf("b", "a"))) // order matters
        assertNotEquals(Backpack("S", 5, emptyList()), Backpack("S", 6, emptyList()))
        assertNotEquals(Backpack("S", 5, emptyList()), Backpack("T", 5, emptyList()))
    }

    @Test
    fun statusChangesAndEditsKeepTheBackpack() {
        val bp = Backpack("Besace", 3, listOf("a", "b"))
        val c = availableChaton(1).withBackpack(bp)
        val cycle = c.assignedTo("Alice").putInPlay().withHeart(-1).withFriendship(-1).removedFromPlay().unassigned()
        assertEquals(bp, cycle.backpack)
        assertEquals(bp, c.assignedTo("Alice").edited("Autre", 2, 2, 2).backpack)
        assertEquals(bp, c.assignedTo("Alice").edited("Autre", 1, 1, 1, "Bob").backpack)
    }
}
