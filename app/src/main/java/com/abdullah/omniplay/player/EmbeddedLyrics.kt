package com.abdullah.omniplay.player

import androidx.annotation.OptIn
import androidx.media3.common.Metadata
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import androidx.media3.extractor.metadata.id3.BinaryFrame
import androidx.media3.extractor.metadata.id3.TextInformationFrame
import androidx.media3.extractor.metadata.vorbis.VorbisComment
import com.abdullah.omniplay.data.decodeUslt

private val VORBIS_KEYS = setOf("SYNCEDLYRICS", "LYRICS", "UNSYNCEDLYRICS")

/** The lyrics in the tags of the file these tracks came from, as the player already read them. */
@OptIn(UnstableApi::class)
internal fun embeddedLyrics(tracks: Tracks): String? =
    tracks.groups.asSequence()
        .flatMap { group -> (0 until group.length).asSequence().map { group.getTrackFormat(it).metadata } }
        .filterNotNull()
        .flatMap { metadata -> (0 until metadata.length()).asSequence().map { metadata.get(it) } }
        .firstNotNullOfOrNull { lyricsIn(it) }

@OptIn(UnstableApi::class)
private fun lyricsIn(entry: Metadata.Entry): String? = when {
    entry is BinaryFrame && entry.id == "USLT" -> decodeUslt(entry.data)
    // How Media3 reports the lyrics of an MP4 file.
    entry is TextInformationFrame && entry.id == "USLT" -> entry.values.firstOrNull()
    entry is VorbisComment && entry.key.uppercase() in VORBIS_KEYS -> entry.value
    else -> null
}?.takeIf { it.isNotBlank() }
