package com.musictrainer.dccompanion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.Parameterized

@RunWith(Parameterized::class)
class ResolutionTest(
    private val id: String,
    private val quality: Int,
    private val difficulty: Int,
    private val dice: List<Int>,
    private val friendship: Int,
    private val natural: Int,
    private val total: Int,
    private val success: Boolean,
    private val triple: Boolean,
) {
    companion object {
        @JvmStatic
        @Parameterized.Parameters(name = "{0}")
        fun data(): List<Array<Any>> = listOf(
            arrayOf("T01", 4, 2, listOf(2, 4, 6), 0, 2, 2, true, false),
            arrayOf("T02", 2, 1, listOf(3, 4, 5), 0, 0, 0, false, false),
            arrayOf("T03", 2, 1, listOf(6, 6, 6), 0, 0, 0, false, true),
            arrayOf("T04", 4, 3, listOf(2, 2, 2), 0, 3, 3, true, true),
            arrayOf("T05", 4, 3, listOf(2, 4, 6), 0, 2, 2, false, false),
            arrayOf("T06", 4, 2, listOf(4, 5), 0, 1, 1, false, false),
            arrayOf("T07", 4, 2, listOf(4, 4), 0, 2, 2, true, false),
            arrayOf("T08", 4, 3, listOf(2, 2, 2, 6), 0, 3, 3, true, true),
            arrayOf("T09", 4, 4, listOf(1, 2, 3, 4), 0, 4, 4, true, false),
            arrayOf("T10", 4, 4, listOf(2, 2, 3, 3), 0, 4, 4, true, false),
            arrayOf("T11", 2, 2, listOf(1, 4, 6), 1, 1, 2, true, false),
            arrayOf("T12", 4, 4, listOf(1, 2, 3), 2, 3, 4, true, false),
            arrayOf("T13", 1, 1, listOf(2, 3, 4), 1, 0, 1, true, false),
            arrayOf("T14", 1, 1, listOf(1, 2, 3), 0, 1, 1, true, false),
            arrayOf("T15", 6, 3, listOf(4, 5, 6), 0, 3, 3, true, false),
            arrayOf("T16", 2, 2, listOf(6, 6, 6, 1), 0, 1, 1, false, true),
        )
    }

    @Test
    fun vector() {
        val r = resolve(quality, difficulty, dice, friendship)
        assertEquals(id, true, r.complete)
        assertEquals(id, natural, r.natural)
        assertEquals(id, total, r.total)
        assertEquals(id, success, r.success)
        assertEquals(id, triple, r.triple)
    }
}

/** Not part of the parameterized class above, so it runs once instead of once per resolution vector. */
class ResolutionIncompleteTest {
    @Test
    fun partialInputIsIncomplete() {
        assertFalse(resolve(4, 2, listOf(2, null, 6), 0).complete)
    }
}
