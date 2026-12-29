package com.musictrainer.dccompanion.dataroot

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class RootFileResolutionTest {
    private fun dir(name: String, id: String = "id-$name") = ChildEntry(id, name, isDirectory = true)
    private fun file(name: String, id: String = "id-$name") = ChildEntry(id, name, isDirectory = false)

    @Test
    fun anExactMatchOfTheRightTypeIsFound() {
        val target = dir("referentiels")
        val r = resolveChild(listOf(file("notes.txt"), target, dir("autre")), "referentiels", expectDirectory = true)
        assertSame(target, (r as ChildResolution.Found).entry)
    }

    @Test
    fun noMatchIsNotFound() {
        assertEquals(ChildResolution.NotFound, resolveChild(listOf(dir("autre")), "referentiels", true))
        assertEquals(ChildResolution.NotFound, resolveChild(emptyList(), "talents.json", false))
    }

    @Test
    fun theNameIsMatchedExactly_caseIncluded() {
        assertEquals(ChildResolution.NotFound, resolveChild(listOf(file("Talents.json")), "talents.json", false))
        assertEquals(ChildResolution.NotFound, resolveChild(listOf(file("talents.json.bak")), "talents.json", false))
    }

    @Test
    fun severalDocumentsWithTheSameNameAreAmbiguous_theFirstIsNeverTaken() {
        val twice = listOf(file("talents.json", "id-1"), file("talents.json", "id-2"))
        assertEquals(ChildResolution.Ambiguous, resolveChild(twice, "talents.json", expectDirectory = false))
        assertEquals(ChildResolution.Ambiguous, resolveChild(listOf(dir("referentiels", "a"), dir("referentiels", "b")), "referentiels", true))
    }

    @Test
    fun aFolderAndAFileWithTheSameNameAreAmbiguousToo() {
        val mixed = listOf(dir("referentiels"), file("referentiels"))
        assertEquals(ChildResolution.Ambiguous, resolveChild(mixed, "referentiels", expectDirectory = true))
    }

    @Test
    fun aSingleMatchOfTheWrongTypeIsNotFound() {
        assertEquals(ChildResolution.NotFound, resolveChild(listOf(file("referentiels")), "referentiels", expectDirectory = true))
        assertEquals(ChildResolution.NotFound, resolveChild(listOf(dir("talents.json")), "talents.json", expectDirectory = false))
    }

    @Test
    fun otherFilesDoNotCountAsDuplicates() {
        val r = resolveChild(listOf(file("talents.json"), file("talents.json.old"), dir("talents")), "talents.json", false)
        assertTrue(r is ChildResolution.Found)
    }
}
