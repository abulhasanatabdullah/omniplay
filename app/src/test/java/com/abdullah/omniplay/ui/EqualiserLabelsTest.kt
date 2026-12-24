package com.abdullah.omniplay.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class EqualiserLabelsTest {

    @Test
    fun `decibels carry a sign, except for none`() {
        assertEquals("+3", decibels(300))
        assertEquals("-2", decibels(-200))
        assertEquals("0", decibels(0))
        assertEquals("0", decibels(-3))
        assertEquals("+1.5", decibels(150))
    }

    @Test
    fun `kilohertz drop an empty fraction`() {
        assertEquals("3.6", kilohertz(3_600))
        assertEquals("14", kilohertz(14_000))
        assertEquals("1", kilohertz(1_000))
    }
}
