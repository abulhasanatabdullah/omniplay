package com.abdullah.omniplay.data

import org.junit.Assert.assertEquals
import org.junit.Test

class MediaAccessTest {

    @Test
    fun `full wins over selected`() {
        assertEquals(MediaAccess.FULL, MediaAccess.of(fullGranted = true, selectedGranted = true))
        assertEquals(MediaAccess.FULL, MediaAccess.of(fullGranted = true, selectedGranted = false))
    }

    @Test
    fun `only the picked videos is partial`() {
        assertEquals(MediaAccess.PARTIAL, MediaAccess.of(fullGranted = false, selectedGranted = true))
    }

    @Test
    fun `nothing granted is none`() {
        assertEquals(MediaAccess.NONE, MediaAccess.of(fullGranted = false, selectedGranted = false))
    }
}
