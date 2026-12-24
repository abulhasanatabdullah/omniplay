package com.abdullah.omniplay.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SongFailuresTest {

    private val failures = SongFailures()
    private val ids = listOf(10L, 20L, 30L)

    private fun fail(index: Int, wrap: Boolean = false, queue: List<Long> = ids): Int? {
        failures.seen(queue[index], 0L, playing = false, failed = false)
        failures.seen(queue[index], 0L, playing = false, failed = true)
        return failures.next(queue, index, wrap)
    }

    private fun play(id: Long, untilMs: Long) {
        failures.seen(id, 0L, playing = true, failed = false)
        failures.seen(id, untilMs, playing = true, failed = false)
    }

    @Test
    fun aBadSongIsSkipped() = assertEquals(1, fail(0))

    @Test
    fun theLastSongStopsTheQueue() = assertNull(fail(2))

    @Test
    fun repeatAllGoesRound() = assertEquals(0, fail(2, wrap = true))

    @Test
    fun repeatAllStopsOnceAllHaveFailed() {
        assertEquals(2, fail(1, wrap = true))
        assertEquals(0, fail(2, wrap = true))
        assertNull(fail(0, wrap = true))
    }

    @Test
    fun aLoneSongUnderRepeatStops() = assertNull(fail(0, wrap = true, queue = listOf(10L)))

    @Test
    fun startingWithoutPlayingDoesNotForgetFailures() {
        val two = listOf(10L, 20L)
        assertEquals(1, fail(0, wrap = true, queue = two))
        play(20L, untilMs = 500L)
        failures.seen(20L, 500L, playing = false, failed = true)
        assertNull(failures.next(two, 1, wrap = true))
    }

    @Test
    fun aSongThatPlayedForgetsFailures() {
        assertEquals(1, fail(0, wrap = true))
        play(20L, untilMs = 5_000L)
        assertEquals(0, fail(2, wrap = true))
    }

    @Test
    fun theSongBeingFinishedIsNotBlamedForTheNextOne() {
        val two = listOf(10L, 20L)
        play(10L, untilMs = 60_000L)
        failures.seen(10L, 60_000L, playing = false, failed = true)
        assertEquals(1, failures.next(two, 0, wrap = true))
        assertEquals(0, fail(1, wrap = true, queue = two))
    }

    @Test
    fun theSameSongQueuedTwiceDoesNotGoRoundForEver() {
        val twice = listOf(10L, 10L)
        play(10L, untilMs = 60_000L)
        failures.seen(10L, 60_000L, playing = false, failed = true)
        assertEquals(1, failures.next(twice, 0, wrap = true))
        assertNull(fail(1, wrap = true, queue = twice))
    }

    @Test
    fun havingStoppedItStaysStoppedUntilTriedAgain() {
        val one = listOf(10L)
        assertNull(fail(0, queue = one))
        // The same error reported again, say because repeat was changed.
        failures.seen(10L, 0L, playing = false, failed = true)
        assertNull(failures.next(ids, 0, wrap = true))
        // Play was pressed: the error went away, then came back.
        assertEquals(1, fail(0))
    }
}
