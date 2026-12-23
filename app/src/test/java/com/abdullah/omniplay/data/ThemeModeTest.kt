package com.abdullah.omniplay.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeModeTest {

    @Test
    fun `a fresh install or an unknown value is dark`() {
        assertEquals(ThemeMode.DARK, ThemeMode.from(null))
        assertEquals(ThemeMode.DARK, ThemeMode.from("SEPIA"))
        assertEquals(ThemeMode.LIGHT, ThemeMode.from("LIGHT"))
    }

    @Test
    fun `only system follows the system`() {
        assertTrue(ThemeMode.DARK.isDark(systemDark = false))
        assertFalse(ThemeMode.LIGHT.isDark(systemDark = true))
        assertTrue(ThemeMode.SYSTEM.isDark(systemDark = true))
        assertFalse(ThemeMode.SYSTEM.isDark(systemDark = false))
    }
}
