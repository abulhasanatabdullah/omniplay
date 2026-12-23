package com.abdullah.omniplay.data

import org.junit.Assert.assertEquals
import org.junit.Test

class ReorderTest {

    private val list = listOf("a", "b", "c", "d")

    @Test
    fun movesDownAndUp() {
        assertEquals(listOf("b", "c", "a", "d"), list.moved(0, 2))
        assertEquals(listOf("d", "a", "b", "c"), list.moved(3, 0))
    }

    @Test
    fun outsideTheListChangesNothing() {
        assertEquals(list, list.moved(-1, 2))
        assertEquals(list, list.moved(0, 4))
    }
}
