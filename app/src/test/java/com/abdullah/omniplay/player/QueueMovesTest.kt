package com.abdullah.omniplay.player

import com.abdullah.omniplay.data.moved
import org.junit.Assert.assertEquals
import org.junit.Test

class QueueMovesTest {

    private val queue = listOf("a", "b", "c", "d")

    @Test
    fun aLaterItemLandsAfterTheCurrentOne() {
        assertEquals(listOf("a", "b", "d", "c"), queue.moved(3, nextSlot(3, 1)))
    }

    @Test
    fun anEarlierItemLandsAfterTheCurrentOne() {
        assertEquals(listOf("b", "c", "a", "d"), queue.moved(0, nextSlot(0, 2)))
    }

    @Test
    fun aNewItemGoesRightAfter() {
        assertEquals(3, nextSlot(-1, 2))
    }

    @Test
    fun theSlotIsWhereTheItemEndsUp() {
        // Playing "c", the third of four.
        assertEquals(2, queueSlot(existing = 0, current = 2, size = 4, next = true))
        assertEquals(3, queueSlot(existing = 3, current = 2, size = 4, next = true))
        assertEquals(3, queueSlot(existing = -1, current = 2, size = 4, next = true))
        assertEquals(3, queueSlot(existing = 0, current = 2, size = 4, next = false))
        assertEquals(4, queueSlot(existing = -1, current = 2, size = 4, next = false))
    }
}
