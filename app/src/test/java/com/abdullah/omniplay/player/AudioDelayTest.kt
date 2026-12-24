package com.abdullah.omniplay.player

import org.junit.Assert.assertEquals
import org.junit.Test

class AudioDelayTest {

    private fun stepped(times: Int, stepMs: Long): Long {
        var delay = 0L
        repeat(times) { delay = limitAudioDelay(delay + stepMs) }
        return delay
    }

    @Test
    fun `one step is a twentieth of a second`() {
        assertEquals(50L, stepped(1, AUDIO_DELAY_STEP_MS))
        assertEquals(-50L, stepped(1, -AUDIO_DELAY_STEP_MS))
    }

    @Test
    fun `a hundred steps reach the limit and no more pass it`() {
        assertEquals(4_950L, stepped(99, AUDIO_DELAY_STEP_MS))
        assertEquals(5_000L, stepped(100, AUDIO_DELAY_STEP_MS))
        assertEquals(5_000L, stepped(120, AUDIO_DELAY_STEP_MS))
        assertEquals(-5_000L, stepped(120, -AUDIO_DELAY_STEP_MS))
    }

    @Test
    fun `steps back from the limit land on zero`() {
        var delay = MAX_AUDIO_DELAY_MS
        repeat(100) { delay = limitAudioDelay(delay - AUDIO_DELAY_STEP_MS) }
        assertEquals(0L, delay)
    }
}
