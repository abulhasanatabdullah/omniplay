package com.abdullah.omniplay.data

import java.text.Collator
import java.util.Locale

/** The key of the group of songs whose tags say nothing. The other keys never equal it. */
private const val UNKNOWN_KEY = "unknown"

/** One group per album id, tracks in disc and track order. Songs without an album come last, together. */
internal fun albumsOf(songs: List<Song>): List<SongGroup> {
    val collator = Collator.getInstance()
    val (tagged, untagged) = songs.partition { it.album != null }
    val albums = tagged.groupBy { it.albumId }.map { (id, tracks) ->
        albumGroup("album:$id", tracks.first().album, tracks, collator)
    }
    val sorted = sortedByTitle(albums, collator) { it.name.orEmpty() }
    return if (untagged.isEmpty()) sorted else sorted + albumGroup(UNKNOWN_KEY, null, untagged, collator)
}

private fun albumGroup(key: String, name: String?, songs: List<Song>, collator: Collator): SongGroup {
    val artist = songs.first().artist?.takeIf { first -> songs.all { first.equals(it.artist, ignoreCase = true) } }
    val tracks = songs.sortedWith { a, b ->
        // 0 means the file has no track number.
        val byTrack = compareValues(
            if (a.track == 0) Int.MAX_VALUE else a.track,
            if (b.track == 0) Int.MAX_VALUE else b.track,
        )
        if (byTrack != 0) byTrack else collator.compare(a.title, b.title)
    }
    return SongGroup(key, name, artist, songs.maxOf { it.year }, tracks)
}

/** One group per artist, whatever the capitals. Songs without an artist come last, together. */
internal fun artistsOf(songs: List<Song>): List<SongGroup> {
    val collator = Collator.getInstance()
    val (tagged, untagged) = songs.partition { it.artist != null }
    val artists = tagged.groupBy { it.artist.orEmpty().lowercase(Locale.ROOT) }.map { (lower, own) ->
        plainGroup("artist:$lower", own.first().artist, own, collator)
    }
    val sorted = sortedByTitle(artists, collator) { it.name.orEmpty() }
    return if (untagged.isEmpty()) sorted else sorted + plainGroup(UNKNOWN_KEY, null, untagged, collator)
}

/** One group per folder. */
internal fun songFoldersOf(songs: List<Song>): List<SongGroup> {
    val collator = Collator.getInstance()
    val folders = songs.groupBy { it.folderKey }.map { (key, own) ->
        plainGroup(key, own.first().folderName, own, collator)
    }
    return sortedByTitle(folders, collator) { it.name.orEmpty() }
}

private fun plainGroup(key: String, name: String?, songs: List<Song>, collator: Collator): SongGroup =
    SongGroup(key, name, artist = null, year = 0, songs = sortedByTitle(songs, collator) { it.title })

/** Ties are broken by title. */
internal fun sortSongs(songs: List<Song>, sort: SongSort): List<Song> {
    val collator = Collator.getInstance()
    val byTitle = Comparator<Song> { a, b -> collator.compare(a.title, b.title) }
    val order: Comparator<Song> = when (sort) {
        SongSort.TITLE -> byTitle
        SongSort.ARTIST -> Comparator<Song> { a, b ->
            val x = a.artist
            val y = b.artist
            when {
                x != null && y != null -> collator.compare(x, y)
                // The unknown artist goes last.
                else -> compareValues(x == null, y == null)
            }
        }.then(byTitle)
        SongSort.DATE_ADDED -> compareByDescending<Song> { it.dateAddedSec }.then(byTitle)
        SongSort.DURATION -> compareByDescending<Song> { it.durationMs }.then(byTitle)
    }
    return songs.sortedWith(order)
}

/** The songs whose title, artist or album holds [query], whatever the capitals. */
internal fun searchSongs(songs: List<Song>, query: String): List<Song> {
    val wanted = query.trim()
    if (wanted.isEmpty()) return songs
    return songs.filter { song ->
        song.title.contains(wanted, ignoreCase = true) ||
            song.artist?.contains(wanted, ignoreCase = true) == true ||
            song.album?.contains(wanted, ignoreCase = true) == true
    }
}
