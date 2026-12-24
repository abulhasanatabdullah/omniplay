package com.abdullah.omniplay.data

/** An album, an artist or a folder of songs. */
data class SongGroup(
    val key: String,
    /** Null where the tags say nothing. */
    val name: String?,
    /** For an album, its artist; null where there are several or none is named. */
    val artist: String?,
    /** For an album, its year, or 0. */
    val year: Int,
    val songs: List<Song>,
)

/** The order of the Songs list. */
enum class SongSort { TITLE, ARTIST, DATE_ADDED, DURATION }
