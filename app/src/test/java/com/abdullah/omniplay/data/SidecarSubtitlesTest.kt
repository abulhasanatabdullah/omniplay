package com.abdullah.omniplay.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SidecarSubtitlesTest {

    private val folder = "/storage/emulated/0/Movies"

    /** The file name chosen for [video], both given relative to the folder. */
    private fun match(
        video: String,
        vararg subtitles: String,
        languages: List<String> = listOf("bn", "en"),
        preferred: String? = null,
    ) =
        matchSidecars(mapOf(1L to "$folder/$video"), subtitles.map { "$folder/$it" }, languages, preferred)[1L]
            ?.removePrefix("$folder/")

    @Test
    fun `the same name matches`() {
        assertEquals("film.srt", match("film.mp4", "other.srt", "film.srt"))
        assertEquals("film.vtt", match("film.mkv", "film.vtt"))
    }

    @Test
    fun `the plain name beats a language suffix`() {
        assertEquals("film.srt", match("film.mp4", "film.bn.srt", "film.srt"))
    }

    @Test
    fun `the phone's languages come first, in their order`() {
        assertEquals("film.bn.srt", match("film.mp4", "film.ar.srt", "film.en.srt", "film.bn.srt"))
        assertEquals("film.en.srt", match("film.mp4", "film.ar.srt", "film.en.srt"))
        assertEquals("film.en.srt", match("film.mp4", "film.en.srt", "film.bn.srt", languages = listOf("en", "bn")))
    }

    @Test
    fun `the preferred language beats the phone's and the plain name`() {
        val files = arrayOf("film.srt", "film.bn.srt", "film.ara.srt")
        assertEquals("film.ara.srt", match("film.mp4", *files, preferred = "ar"))
        assertEquals("film.srt", match("film.mp4", *files, preferred = "hi"))
        assertEquals("film.bn.srt", match("film.mp4", "film.bn.srt", "film.en.srt", preferred = "hi"))
    }

    @Test
    fun `another language is better than none`() {
        assertEquals("film.ar.srt", match("film.mp4", "film.fr.srt", "film.ar.srt"))
    }

    @Test
    fun `three-letter codes and regions count as languages`() {
        assertEquals("film.ben.srt", match("film.mp4", "film.en.srt", "film.ben.srt"))
        assertEquals("film.pt-BR.srt", match("film.mp4", "film.pt-BR.srt"))
        assertEquals("film.en_US.srt", match("film.mp4", "film.en_US.srt"))
    }

    @Test
    fun `a suffix that is not a language does not match`() {
        assertNull(match("film.mp4", "film.2.srt", "film.part.srt", "film.zz.srt", "film.s01e02.srt"))
        assertNull(match("film.mp4", "film2.srt", "film bn.srt", "my film.srt"))
    }

    @Test
    fun `dots in the name are part of the name`() {
        assertEquals("A.Film.2020.srt", match("A.Film.2020.mp4", "A.Film.srt", "A.Film.2020.srt"))
        assertEquals("A.Film.2020.bn.srt", match("A.Film.2020.mp4", "A.Film.2020.bn.srt"))
    }

    @Test
    fun `other kinds of file are left alone`() {
        assertNull(match("film.mp4", "film.lrc", "film.txt", "film"))
    }

    @Test
    fun `only the same folder counts`() {
        assertNull(match("film.mp4", "Subs/film.srt", "../film.srt"))
        val found = matchSidecars(
            videos = mapOf(1L to "/a/film.mp4", 2L to "/b/film.mp4", 3L to "/c/film.mp4"),
            subtitles = listOf("/b/film.srt", "/a/film.srt"),
            languages = emptyList(),
        )
        assertEquals(mapOf(1L to "/a/film.srt", 2L to "/b/film.srt"), found)
    }

    @Test
    fun `case is ignored`() {
        assertEquals("FILM.BN.SRT", match("Film.mp4", "film.en.srt", "FILM.BN.SRT"))
    }

    @Test
    fun `Bangla names match however they are encoded`() {
        // The letter yya, as one character and as two.
        assertEquals("\u09AE\u09DF\u09A8\u09BE.srt", match("\u09AE\u09AF\u09BC\u09A8\u09BE.mp4", "\u09AE\u09DF\u09A8\u09BE.srt"))
    }

    @Test
    fun `a video without a path matches nothing`() {
        assertEquals(emptyMap<Long, String>(), matchSidecars(mapOf(1L to ""), listOf("$folder/film.srt"), emptyList()))
    }
}
