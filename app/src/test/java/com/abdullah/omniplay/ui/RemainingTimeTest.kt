package com.abdullah.omniplay.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class RemainingTimeTest {
    private val min = 60_000L

    @Test fun unknownDurationShowsNothing() =
        assertEquals(RemainingText.None, remainingText(0L, 30_000L))

    @Test fun negativeDurationShowsNothing() =
        assertEquals(RemainingText.None, remainingText(-1L, 0L))

    @Test fun underAMinuteLeft() =
        assertEquals(RemainingText.LessThanMinute, remainingText(10 * min, 10 * min - 59_999L))

    @Test fun exactlyAMinuteLeft() =
        assertEquals(RemainingText.Minutes(1), remainingText(10 * min, 9 * min))

    @Test fun minutesAreRoundedDown() =
        assertEquals(RemainingText.Minutes(4), remainingText(10 * min, 5 * min + 30_000L))

    @Test fun positionPastTheEndIsUnderAMinute() =
        assertEquals(RemainingText.LessThanMinute, remainingText(10 * min, 11 * min))

    @Test fun longVideoCountsInMinutes() =
        assertEquals(RemainingText.Minutes(120), remainingText(150 * min, 30 * min))
}
