package com.abdullah.omniplay.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class LargeScreenTest {

    @Test
    fun `a phone keeps the bottom bar either way up`() {
        assertFalse(isLargeWindow(360, 800))
        assertFalse(isLargeWindow(800, 360))
        assertFalse(isLargeWindow(480, 1040))
        assertFalse(isLargeWindow(1040, 480))
    }

    @Test
    fun `a tablet gets the rail either way up`() {
        assertTrue(isLargeWindow(800, 1280))
        assertTrue(isLargeWindow(1280, 800))
    }

    @Test
    fun `a foldable gets the rail only when unfolded`() {
        assertFalse(isLargeWindow(360, 840))
        assertTrue(isLargeWindow(673, 841))
        assertTrue(isLargeWindow(841, 673))
    }

    @Test
    fun `the rail starts at exactly 600dp on both sides`() {
        assertTrue(isLargeWindow(600, 600))
        assertFalse(isLargeWindow(599, 960))
        assertFalse(isLargeWindow(960, 599))
    }

    @Test
    fun `half of a split tablet screen goes by its own size`() {
        assertFalse(isLargeWindow(400, 1280))
        assertTrue(isLargeWindow(640, 800))
    }

    @Test
    fun `a list leaves space only beyond its widest`() {
        assertEquals(0, spaceBesideList(593))
        assertEquals(0, spaceBesideList(LIST_MAX_DP))
        assertEquals(480, spaceBesideList(1200))
    }
}
