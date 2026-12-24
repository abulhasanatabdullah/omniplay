package com.abdullah.omniplay.player

import kotlin.random.Random
import org.junit.Assert.assertEquals
import org.junit.Test

class QueueOrderTest {

    private val songs = listOf("a", "b", "c", "d", "e")

    @Test fun shufflingKeepsTheCurrentFileFirstAndLosesNothing() {
        val shuffled = shuffledFrom(songs, 2, Random(1))
        assertEquals("c", shuffled.first())
        assertEquals(songs, shuffled.sorted())
    }

    @Test fun anIndexOutsideTheQueueChangesNothing() {
        assertEquals(songs, shuffledFrom(songs, -1))
    }

    @Test fun turningShuffleOffBringsBackTheOrder() {
        assertEquals(songs, restoredOrder(songs, shuffledFrom(songs, 3, Random(7))) { it })
    }

    @Test fun removedFilesStayOutAndAddedOnesGoLast() {
        assertEquals(listOf("a", "c", "x"), restoredOrder(listOf("a", "b", "c"), listOf("c", "x", "a")) { it })
    }
}
