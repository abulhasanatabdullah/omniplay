package com.abdullah.omniplay.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackPrefsTest {

    @Test
    fun `nothing is set by default`() {
        val prefs = PlaybackPrefs()
        assertNull(prefs.audioLanguage)
        assertNull(prefs.subtitleLanguage)
        assertNull(prefs.startSpeed)
    }

    @Test
    fun `a picked speed is kept only while the switch is on`() {
        assertNull(PlaybackPrefs().withPickedSpeed(1.5f).startSpeed)
        assertEquals(1f, PlaybackPrefs().withPickedSpeed(1.5f).speed, 0f)
        assertEquals(1.5f, PlaybackPrefs(rememberSpeed = true).withPickedSpeed(1.5f).startSpeed!!, 0f)
    }

    @Test
    fun `turning the switch off forgets the speed`() {
        val off = PlaybackPrefs(rememberSpeed = true, speed = 1.5f).withRememberSpeed(false)
        assertNull(off.startSpeed)
        assertEquals(1f, off.withRememberSpeed(true).startSpeed!!, 0f)
    }

    @Test
    fun `stored values that make no sense are not used`() {
        assertEquals(1f, PlaybackPrefs.speedFrom(0f), 0f)
        assertEquals(1f, PlaybackPrefs.speedFrom(Float.NaN), 0f)
        assertEquals(1.25f, PlaybackPrefs.speedFrom(1.25f), 0f)
        assertNull(PlaybackPrefs.languageFrom("xx"))
        assertNull(PlaybackPrefs.languageFrom(null))
        assertEquals("bn", PlaybackPrefs.languageFrom("bn"))
    }

    @Test
    fun `every spelling of a language is known`() {
        assertEquals(listOf("bn", "ben"), trackLanguageCodes("bn"))
        assertEquals(listOf("de", "deu", "ger"), trackLanguageCodes("de"))
        assertEquals(listOf("he", "heb"), trackLanguageCodes("he"))
        assertTrue(PlaybackPrefs.LANGUAGES.all { trackLanguageCodes(it).size >= 2 })
    }
}
