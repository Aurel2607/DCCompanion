package com.musictrainer.dccompanion

import org.junit.Assert.assertEquals
import org.junit.Test

class CharacterTest {
    @Test
    fun maximumsAndInitialPoints() {
        val c = Character.create(1, "A", 5, 2, 1)
        assertEquals(7, c.heartMax)
        assertEquals(1, c.friendshipMax)
        assertEquals(7, c.heart)
        assertEquals(1, c.friendship)
    }

    @Test
    fun countersAreBounded() {
        val c = Character.create(1, "A", 2, 2, 3)
        assertEquals(4, c.withHeart(+1).heart)
        assertEquals(0, c.withHeart(-10).heart)
        assertEquals(3, c.withFriendship(+1).friendship)
        assertEquals(0, c.withFriendship(-10).friendship)
    }

    @Test
    fun editClampsCurrentPoints() {
        val c = Character.create(1, "A", 5, 5, 5).withHeart(-3) // 7/10
        val down = c.edited("B", 2, 2, 1)
        assertEquals(4, down.heart)
        assertEquals(1, down.friendship)
        val up = down.edited("B", 6, 6, 6)
        assertEquals(4, up.heart) // not refilled
        assertEquals(12, up.heartMax)
    }
}
