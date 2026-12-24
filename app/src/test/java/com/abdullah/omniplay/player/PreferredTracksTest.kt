package com.abdullah.omniplay.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PreferredTracksTest {

    @Test
    fun `a subtitle file wins over the preferred subtitle language`() {
        val wanted = PreferredLanguages(audio = "bn", text = "en")
        assertEquals(wanted, wanted.forFile(hasSubtitleFile = false))
        assertEquals(PreferredLanguages(audio = "bn"), wanted.forFile(hasSubtitleFile = true))
    }

    @Test
    fun `libmpv is left alone when no language is set`() {
        assertNull(mpvTrackOptions(PreferredLanguages(), pickedAudio = "2", pickedText = "no"))
        assertEquals("", mpvLanguageList(null))
    }

    @Test
    fun `libmpv chooses again for a new file`() {
        assertEquals("aid=auto,sid=auto", mpvTrackOptions(PreferredLanguages("bn", "en"), null, null))
        assertEquals("aid=auto", mpvTrackOptions(PreferredLanguages(audio = "bn"), null, "3"))
        assertEquals("bn,ben", mpvLanguageList("bn"))
    }

    @Test
    fun `a file loaded again keeps the tracks picked by hand`() {
        assertEquals("aid=2,sid=no", mpvTrackOptions(PreferredLanguages("bn", "en"), "2", "no"))
    }
}
