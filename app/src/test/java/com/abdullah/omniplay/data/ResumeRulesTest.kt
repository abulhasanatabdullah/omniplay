package com.abdullah.omniplay.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ResumeRulesTest {

    private val duration = 120_000L

    @Test
    fun positionUnderFiveSecondsIsDiscarded() {
        assertFalse(ResumeStore.shouldKeep(0L, duration))
        assertFalse(ResumeStore.shouldKeep(4_999L, duration))
    }

    @Test
    fun positionAtFiveSecondsIsKept() {
        assertTrue(ResumeStore.shouldKeep(5_000L, duration))
        assertTrue(ResumeStore.shouldKeep(5_001L, duration))
    }

    @Test
    fun positionWithinLastFifteenSecondsIsDiscarded() {
        assertFalse(ResumeStore.shouldKeep(duration - 15_000L, duration))
        assertFalse(ResumeStore.shouldKeep(duration - 1L, duration))
        assertFalse(ResumeStore.shouldKeep(duration, duration))
    }

    @Test
    fun positionJustBeforeTheEndWindowIsKept() {
        assertTrue(ResumeStore.shouldKeep(duration - 15_001L, duration))
    }

    @Test
    fun unknownDurationOnlyAppliesTheStartRule() {
        assertFalse(ResumeStore.shouldKeep(4_999L, 0L))
        assertTrue(ResumeStore.shouldKeep(5_000L, 0L))
        assertTrue(ResumeStore.shouldKeep(10_000_000L, 0L))
    }

    @Test
    fun veryShortFileIsNeverResumable() {
        // Shorter than the 15 s end window: every position is "near the end".
        assertFalse(ResumeStore.shouldKeep(5_000L, 14_000L))
        assertFalse(ResumeStore.shouldKeep(5_000L, 20_000L))
        assertTrue(ResumeStore.shouldKeep(5_000L, 20_001L))
    }
}
