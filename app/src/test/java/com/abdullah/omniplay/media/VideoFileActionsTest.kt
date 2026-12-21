package com.abdullah.omniplay.media

import com.abdullah.omniplay.media.VideoFileActions.NameCheck
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoFileActionsTest {

    // --- splitName -------------------------------------------------------------------------

    @Test
    fun splitNameSeparatesTheExtension() =
        assertEquals("movie" to ".mp4", VideoFileActions.splitName("movie.mp4"))

    @Test
    fun splitNameUsesTheLastDot() =
        assertEquals("my.holiday.clip" to ".mkv", VideoFileActions.splitName("my.holiday.clip.mkv"))

    @Test
    fun splitNameWithoutExtensionKeepsItAll() =
        assertEquals("movie" to "", VideoFileActions.splitName("movie"))

    @Test
    fun splitNameTreatsALeadingDotAsPartOfTheName() =
        assertEquals(".hidden" to "", VideoFileActions.splitName(".hidden"))

    @Test
    fun splitNameWithTrailingDotHasADotExtension() =
        assertEquals("movie" to ".", VideoFileActions.splitName("movie."))

    @Test
    fun splitNameKeepsBengaliText() =
        assertEquals("বাংলা ছবি" to ".mp4", VideoFileActions.splitName("বাংলা ছবি.mp4"))

    // --- checkName -------------------------------------------------------------------------

    private fun okName(input: String, ext: String): String {
        val r = VideoFileActions.checkName(input, ext)
        assertTrue("expected Ok for '$input' but got $r", r is NameCheck.Ok)
        return (r as NameCheck.Ok).fullName
    }

    @Test
    fun checkNameAppendsTheOriginalExtension() = assertEquals("holiday.mp4", okName("holiday", ".mp4"))

    @Test
    fun checkNameTrimsSurroundingSpaces() = assertEquals("holiday.mp4", okName("  holiday  ", ".mp4"))

    @Test
    fun checkNameKeepsSeveralDotsInTheBase() = assertEquals("a.b.c.mkv", okName("a.b.c", ".mkv"))

    @Test
    fun checkNameWithNoExtensionAddsNothing() = assertEquals("holiday", okName("holiday", ""))

    @Test
    fun checkNameAcceptsBengali() = assertEquals("নতুন নাম.mp4", okName("নতুন নাম", ".mp4"))

    @Test
    fun checkNameRejectsEmptyAndBlank() {
        assertEquals(NameCheck.Empty, VideoFileActions.checkName("", ".mp4"))
        assertEquals(NameCheck.Empty, VideoFileActions.checkName("   ", ".mp4"))
    }

    @Test
    fun checkNameRejectsDotAndDoubleDot() {
        assertEquals(NameCheck.Empty, VideoFileActions.checkName(".", ".mp4"))
        assertEquals(NameCheck.Empty, VideoFileActions.checkName("..", ".mp4"))
        assertEquals(NameCheck.Empty, VideoFileActions.checkName(" .. ", ".mp4"))
    }

    @Test
    fun checkNameRejectsEveryIllegalCharacter() {
        for (ch in charArrayOf('/', '\\', ':', '*', '?', '"', '<', '>', '|')) {
            assertEquals(
                "'$ch' should be rejected",
                NameCheck.BadChars,
                VideoFileActions.checkName("a${ch}b", ".mp4"),
            )
        }
    }
}
