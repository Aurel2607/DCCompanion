package com.musictrainer.dccompanion.talents

import com.musictrainer.dccompanion.testUuid
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The talents window draft: choices, confirmations, back navigation, reaction to the results. */
class TalentsDraftTest {
    private fun draft() = TalentsDraft(testUuid(1))

    @Test
    fun theDraftStartsOnTheMainViewWithNothingChosen() {
        val d = draft()
        assertEquals(TalentsView.Main, d.view)
        assertNull(d.first); assertNull(d.second); assertNull(d.message)
        assertFalse(d.canAttribute)
    }

    @Test
    fun aChoiceIsRecordedPerSlotAndReturnsToTheMainView() {
        val d = draft()
        d.openPickInitial(1)
        assertEquals(TalentsView.PickInitial(1), d.view)
        assertTrue(d.choose(1, "b"))
        assertEquals("b", d.second); assertNull(d.first)
        assertEquals(TalentsView.Main, d.view)
        assertFalse(d.canAttribute)
        assertTrue(d.choose(0, "a"))
        assertTrue(d.canAttribute)
    }

    @Test
    fun theSameTalentCannotBeChosenForBothSlots() {
        val d = draft()
        d.choose(0, "a")
        assertEquals(listOf("a"), d.excludedFor(1))
        assertEquals(emptyList<String>(), d.excludedFor(0))
        assertFalse(d.choose(1, "a"))
        assertNull(d.second)
        assertTrue(d.choose(0, "c")) // changing one's own slot is fine
        assertEquals("c", d.first)
    }

    @Test
    fun onlyTwoSlotsExist() {
        assertThrows(IllegalArgumentException::class.java) { draft().openPickInitial(2) }
    }

    @Test
    fun theAttributionNeedsBothChoicesAndAnExplicitConfirmation() {
        val d = draft()
        d.askAttribution()
        assertFalse(d.confirmingInitial) // nothing to confirm yet
        d.choose(0, "a"); d.askAttribution()
        assertFalse(d.confirmingInitial)
        d.choose(1, "b"); d.askAttribution()
        assertTrue(d.confirmingInitial)
        d.cancelAttribution()
        assertFalse(d.confirmingInitial)
        assertEquals("a" to "b", d.first to d.second) // cancelling keeps the choices
    }

    @Test
    fun aSuccessfulAttributionClearsTheChoicesAndAnyRefusal() {
        val d = draft()
        d.choose(0, "a"); d.choose(1, "b"); d.askAttribution()
        d.afterInitial(TalentResult.UnknownTalent)
        assertFalse(d.confirmingInitial)
        assertEquals(TalentResult.UnknownTalent.message, d.message)
        assertEquals("a" to "b", d.first to d.second) // refused: the choices stay, to be corrected
        d.afterInitial(TalentResult.Done)
        assertNull(d.first); assertNull(d.second); assertNull(d.message)
    }

    @Test
    fun anAcquisitionReturnsToTheMainViewOnSuccessAndStaysWithTheReasonOtherwise() {
        val d = draft()
        d.openPickAcquired()
        d.afterAcquired(TalentResult.CatalogUnavailable)
        assertEquals(TalentsView.PickAcquired, d.view)
        assertEquals(TalentResult.CatalogUnavailable.message, d.message)
        d.afterAcquired(TalentResult.Done)
        assertEquals(TalentsView.Main, d.view)
        assertNull(d.message)
    }

    @Test
    fun aRemovalIsConfirmedThenClosedWhateverTheResult() {
        val d = draft()
        d.askRemoval("x")
        assertEquals("x", d.confirmingRemoval)
        d.cancelRemoval()
        assertNull(d.confirmingRemoval)
        d.askRemoval("x"); d.afterRemoval(TalentResult.NotAcquired)
        assertNull(d.confirmingRemoval)
        assertEquals(TalentResult.NotAcquired.message, d.message)
        d.askRemoval("x")
        assertNull(d.message) // a new action makes the refusal obsolete
        d.afterRemoval(TalentResult.Done)
        assertNull(d.message)
    }

    @Test
    fun backClosesTheInnermostLayerFirstAndOnlyThenTheWindow() {
        val d = draft()
        assertFalse(d.back()) // main view, nothing open: the window itself closes
        d.openPickAcquired(); d.showInfo("x")
        assertTrue(d.back()); assertNull(d.infoId)
        assertTrue(d.back()); assertEquals(TalentsView.Main, d.view)
        d.choose(0, "a"); d.choose(1, "b"); d.askAttribution()
        assertTrue(d.back()); assertFalse(d.confirmingInitial)
        d.askRemoval("x")
        assertTrue(d.back()); assertNull(d.confirmingRemoval)
        assertFalse(d.back())
    }

    @Test
    fun theDraftHoldsIdentifiersOnlyNeverDefinitions() {
        // by construction (strings and flags): what the window shows is resolved from the current catalog each time
        val d = draft()
        d.choose(0, "a"); d.showInfo("a")
        assertEquals("a", d.first)
        assertEquals("a", d.infoId)
    }
}
