package com.abdullah.omniplay.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class LyricsTest {

    @Test
    fun timedLinesAreReadInOrderOfTime() {
        val lyrics = parseLyrics("[ti:Song]\n[00:12.50]second\n[00:01.5]first\n[01:00]third")!!
        assertEquals(listOf("first", "second", "third"), lyrics.lines)
        assertEquals(listOf(1_500L, 12_500L, 60_000L), lyrics.timesMs)
    }

    @Test
    fun aLineWithSeveralTimesIsRepeated() {
        val lyrics = parseLyrics("[00:01.00][00:03.00]chorus\n[00:02.00]verse")!!
        assertEquals(listOf("chorus", "verse", "chorus"), lyrics.lines)
    }

    @Test
    fun aPositiveOffsetBringsTheWordsForward() {
        assertEquals(listOf(1_500L), parseLyrics("[offset:+500]\n[00:02.00]a")!!.timesMs)
        assertEquals(listOf(2_500L), parseLyrics("[offset:-500]\n[00:02.00]a")!!.timesMs)
    }

    @Test
    fun wordTimesAreDropped() {
        assertEquals(listOf("one two"), parseLyrics("[00:01.00]<00:01.00>one <00:01.50>two")!!.lines)
    }

    @Test
    fun plainWordsKeepTheirBlankLinesAndBrackets() {
        val lyrics = parseLyrics("\r\n[Chorus]\r\nগান\r\n\r\nশেষ\r\n")!!
        assertFalse(lyrics.timed)
        assertEquals(listOf("[Chorus]", "গান", "", "শেষ"), lyrics.lines)
    }

    @Test
    fun nothingToShowIsNull() {
        assertNull(parseLyrics(" \n[ar:Someone]\n[00:01.00]\n"))
    }

    @Test
    fun theLineBeingSung() {
        val lyrics = parseLyrics("[00:01.00]a\n[00:02.00]b")!!
        assertEquals(-1, lyrics.lineAt(999))
        assertEquals(0, lyrics.lineAt(1_000))
        assertEquals(1, lyrics.lineAt(9_000))
    }

    @Test
    fun filesInOtherEncodingsAreRead() {
        assertEquals("গান", decodeText("গান".toByteArray()))
        assertEquals("গান", decodeText("গান".toByteArray(Charsets.UTF_16)))
        assertEquals("caf\u00e9", decodeText(byteArrayOf(0x63, 0x61, 0x66, 0xE9.toByte())))
        assertNull(decodeText(byteArrayOf(1, 0, 2)))
    }

    @Test
    fun usltFramesAreRead() {
        val lang = "eng".toByteArray()
        assertEquals("গান", decodeUslt(byteArrayOf(3) + lang + "d".toByteArray() + 0 + "গান".toByteArray()))
        val utf16 = byteArrayOf(1) + lang + byteArrayOf(-1, -2, 0, 0) + "গান".toByteArray(Charsets.UTF_16)
        assertEquals("গান", decodeUslt(utf16))
        assertNull(decodeUslt(byteArrayOf(3) + lang + 0))
    }
}
