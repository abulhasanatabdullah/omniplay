package com.abdullah.omniplay.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RestoredQueueTest {

    private fun saved(current: Long) = SavedQueue(listOf(3, 1, 2), current, 5_000, listOf(1, 2, 3), true, "OFF")

    private fun available(vararg ids: Long) = ids.associateWith { it }

    @Test
    fun everythingStillThereComesBackAsItWas() {
        val queue = restoredQueue(saved(1), available(1, 2, 3))!!
        assertEquals(listOf(3L, 1L, 2L), queue.items)
        assertEquals(1, queue.index)
        assertEquals(5_000L, queue.positionMs)
        assertEquals(listOf(1L, 2L, 3L), queue.unshuffled)
    }

    @Test
    fun aMissingCurrentSongGivesWayToTheNextOneFromTheStart() {
        val queue = restoredQueue(saved(1), available(2, 3))!!
        assertEquals(listOf(3L, 2L), queue.items)
        assertEquals(1, queue.index)
        assertEquals(0L, queue.positionMs)
    }

    @Test
    fun aMissingLastSongGivesWayToTheOneBefore() {
        val queue = restoredQueue(saved(2), available(1, 3))!!
        assertEquals(1, queue.index)
        assertEquals(0L, queue.positionMs)
    }

    @Test
    fun nothingLeftMeansNoQueue() {
        assertNull(restoredQueue(saved(1), available(9)))
    }
}
