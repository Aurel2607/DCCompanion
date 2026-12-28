package com.musictrainer.dccompanion

import org.junit.Assert.assertEquals
import org.junit.Test

class DefaultNameTest {
    @Test
    fun firstNameWhenEmpty() = assertEquals("Chaton1", nextDefaultName(emptyList()))

    @Test
    fun skipsUsedNames() =
        assertEquals("Chaton3", nextDefaultName(listOf("Chaton1", "Chaton2", "Bob")))

    @Test
    fun reusesFreedNumberAfterDeletion() =
        assertEquals("Chaton2", nextDefaultName(listOf("Chaton1", "Chaton3")))

    @Test
    fun manuallyTypedAutoNameIsNotReused() {
        val names = mutableListOf("Chaton2") // typed by hand
        assertEquals("Chaton1", nextDefaultName(names))
        names.add("Chaton1")
        assertEquals("Chaton3", nextDefaultName(names))
    }

    @Test
    fun manualChaton1BlocksAutomaticOne() =
        assertEquals("Chaton2", nextDefaultName(listOf("Chaton1")))

    @Test
    fun comparisonIgnoresCase() =
        assertEquals("Chaton2", nextDefaultName(listOf("chaton1")))
}
