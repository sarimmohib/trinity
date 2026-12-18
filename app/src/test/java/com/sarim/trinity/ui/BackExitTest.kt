package com.sarim.trinity.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** The two-press exit rule for system back. */
class BackExitTest {

    @Test
    fun nestedScreensUnwindInsteadOfExiting() {
        assertEquals(BackAction.Nested, backAction(null, startTab = 0, lastPromptAt = 0L, now = 1000L))
    }

    @Test
    fun anotherTabReturnsToTheStartTabFirst() {
        assertEquals(BackAction.Home, backAction(1, startTab = 0, lastPromptAt = 0L, now = 1000L))
        assertEquals(BackAction.Home, backAction(0, startTab = 3, lastPromptAt = 0L, now = 1000L))
        assertEquals(BackAction.Home, backAction(4, startTab = 1, lastPromptAt = 5000L, now = 5100L))
    }

    @Test
    fun theFirstBackOnTheStartTabOnlyPrompts() {
        assertEquals(BackAction.Prompt, backAction(0, startTab = 0, lastPromptAt = 0L, now = 5000L))
        assertEquals(BackAction.Prompt, backAction(4, startTab = 4, lastPromptAt = 0L, now = 5000L))
    }

    @Test
    fun aSecondBackInsideTheWindowExits() {
        assertEquals(BackAction.Exit, backAction(0, startTab = 0, lastPromptAt = 5000L, now = 5100L))
        assertEquals(BackAction.Exit, backAction(0, startTab = 0, lastPromptAt = 5000L, now = 7000L))
    }

    @Test
    fun aSecondBackTooLatePromptsAgain() {
        assertEquals(BackAction.Prompt, backAction(0, startTab = 0, lastPromptAt = 5000L, now = 7001L))
    }

    @Test
    fun aClockThatMovedBackwardsDoesNotExit() {
        assertEquals(BackAction.Prompt, backAction(0, startTab = 0, lastPromptAt = 5000L, now = 4000L))
    }
}
