package com.abdullah.omniplay.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class QualityLabelTest {

    @Test
    fun `common sizes, either way up`() {
        assertEquals("4K", qualityLabel(3840, 2160))
        assertEquals("1080p", qualityLabel(1920, 1080))
        assertEquals("1080p", qualityLabel(1080, 1920))
        assertEquals("720p", qualityLabel(1280, 720))
        assertEquals("360p", qualityLabel(640, 360))
    }

    @Test
    fun `a letterboxed film is named by its width`() {
        assertEquals("1080p", qualityLabel(1920, 800))
    }

    @Test
    fun `unknown size has no label`() {
        assertNull(qualityLabel(0, 1080))
        assertNull(qualityLabel(1920, 0))
    }
}
