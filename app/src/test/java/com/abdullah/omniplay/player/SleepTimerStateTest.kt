package com.abdullah.omniplay.player

import org.junit.Assert.assertEquals
import org.junit.Test

class SleepTimerStateTest {

    @Test
    fun whatIsLeftIsCarriedOver() =
        assertEquals(400L, SleepTimerState(endsAtMs = 1_000L).remainingMs(600L))

    @Test
    fun anOverdueTimerFiresAtOnce() =
        assertEquals(0L, SleepTimerState(endsAtMs = 1_000L).remainingMs(5_000L))
}
