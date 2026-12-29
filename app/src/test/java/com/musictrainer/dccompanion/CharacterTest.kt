package com.musictrainer.dccompanion

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CharacterTest {
    @Test
    fun newChatonIsAvailableWithFullPoints() {
        val c = Character.create(testUuid(1), "Minou", 3, 2, 4)
        assertTrue(c.isAvailable)
        assertFalse(c.isAssigned)
        assertFalse(c.isInPlay)
        assertEquals(5, c.heart)
        assertEquals(4, c.friendship)
        assertEquals(5, c.heartMax)
        assertEquals(4, c.friendshipMax)
    }

    @Test
    fun statesAreDerivedFromPlayerAndParticipation() {
        val assigned = availableChaton(1).assignedTo("Joueuse1")
        assertTrue(assigned.isAssigned && !assigned.isAvailable && !assigned.isInPlay)
        val inPlay = assigned.putInPlay()
        assertTrue(inPlay.isAssigned && inPlay.isInPlay)
        // Being in play implies being assigned.
        assertTrue(inPlay.removedFromPlay().isAssigned)
    }

    @Test
    fun statusCoversTheThreeStatesAndMatchesTheBooleanAccessors() {
        val free = availableChaton(1)
        val associated = free.assignedTo("Joueuse1")
        val inPlay = associated.putInPlay()

        assertEquals(CharacterStatus.FREE, free.status)
        assertEquals(CharacterStatus.ASSOCIATED, associated.status)
        assertEquals(CharacterStatus.IN_PLAY, inPlay.status)

        assertTrue(free.isAvailable && !free.isAssigned && !free.isInPlay)
        assertTrue(!associated.isAvailable && associated.isAssigned && !associated.isInPlay)
        assertTrue(!inPlay.isAvailable && inPlay.isAssigned && inPlay.isInPlay)
    }

    @Test
    fun statusFollowsTheAllowedTransitions() {
        val free = availableChaton(1)
        val associated = free.assignedTo("Joueuse1")
        val inPlay = associated.putInPlay()

        assertEquals(CharacterStatus.ASSOCIATED, associated.status) // FREE -> ASSOCIATED
        assertEquals(CharacterStatus.IN_PLAY, inPlay.status) // ASSOCIATED -> IN_PLAY
        assertEquals(CharacterStatus.ASSOCIATED, inPlay.removedFromPlay().status) // IN_PLAY -> ASSOCIATED
        assertEquals(CharacterStatus.FREE, associated.unassigned().status) // ASSOCIATED -> FREE
        // Only playerName / inPlay change: identity and data are kept through the whole cycle.
        assertEquals(free, inPlay.removedFromPlay().unassigned())
    }

    @Test
    fun statusInvariantsAreStillEnforced() {
        // FREE + in play is not a valid state, and an in-play Chaton cannot lose its player.
        assertThrows(IllegalArgumentException::class.java) { availableChaton(1).copy(inPlay = true) }
        assertThrows(IllegalArgumentException::class.java) { assignedChaton(1).putInPlay().unassigned() }
        assertThrows(IllegalArgumentException::class.java) { availableChaton(1).assignedTo("  ") }
    }

    @Test
    fun anAvailableChatonCannotBeInPlay() {
        assertThrows(IllegalArgumentException::class.java) { availableChaton(1).copy(inPlay = true) }
    }

    @Test
    fun playerNameIsNeverBlank() {
        assertThrows(IllegalArgumentException::class.java) { availableChaton(1).copy(playerName = "  ") }
    }

    @Test
    fun qualitiesAndPointsStayInBounds() {
        assertThrows(IllegalArgumentException::class.java) { Character.create(testUuid(1), "A", 0, 2, 2) }
        assertThrows(IllegalArgumentException::class.java) { Character.create(testUuid(1), "A", 7, 2, 2) }
        assertThrows(IllegalArgumentException::class.java) { availableChaton(1).copy(heart = 99) }
        assertThrows(IllegalArgumentException::class.java) { availableChaton(1).copy(friendship = -1) }
    }

    @Test
    fun puttingInAndRemovingFromPlayChangesNothingElse() {
        val c = assignedChaton(1).withHeart(-3).withFriendship(-2)
        val back = c.putInPlay().removedFromPlay()
        assertEquals(c, back)
        assertEquals(2, back.heart)
        assertEquals(2, back.friendship)
    }

    @Test
    fun pointsAreClampedToMaximums() {
        val c = availableChaton(1)
        assertEquals(c.heartMax, c.withHeart(+10).heart)
        assertEquals(0, c.withHeart(-10).heart)
        assertEquals(c.friendshipMax, c.withFriendship(+10).friendship)
        assertEquals(0, c.withFriendship(-10).friendship)
    }

    @Test
    fun editKeepsPointsClampedToNewMaximums() {
        val e = availableChaton(1).edited("Neuf", 1, 1, 1)
        assertEquals("Neuf", e.name)
        assertEquals(2, e.heart)
        assertEquals(1, e.friendship)
    }

    @Test
    fun playerKeyIgnoresCaseAndSurroundingSpaces() {
        assertEquals(playerKey(" JOUEUSE1 "), playerKey("joueuse1"))
    }
}
