package com.abdullah.omniplay.player

import android.content.Context
import android.net.Uri

/*
 * Some containers leave a video track Media3 cannot decode out of its track list entirely, so the
 * file looks audio-only and plays as sound over a black screen (Matroska with MS-MPEG4v3 or WMV2
 * video does this). Android's own MediaExtractor drops the same track, so it cannot tell. The
 * Matroska header can: it lists every track with its type. This reads only that header.
 */

/** Only worth looking when Media3 is ready and lists no video track, and only once per file. */
internal fun shouldProbeForDroppedVideo(tracksFinal: Boolean, mediaVideoTracks: Int, alreadyProbed: Boolean): Boolean =
    tracksFinal && mediaVideoTracks == 0 && !alreadyProbed

/** [headerVideoTracks] is null when the header could not be read: then do nothing. */
internal fun shouldFailOverForDroppedVideo(headerVideoTracks: Int?): Boolean =
    headerVideoTracks != null && headerVideoTracks > 0

private const val HEADER_BYTES = 512 * 1024

/** The number of video tracks in [uri]'s Matroska/WebM header, or null if it is not one or cannot be read. */
internal fun probeMatroskaVideoTracks(context: Context, uri: Uri): Int? = try {
    context.contentResolver.openInputStream(uri)?.use { input ->
        val buffer = ByteArray(HEADER_BYTES)
        var read = 0
        while (read < buffer.size) {
            val n = input.read(buffer, read, buffer.size - read)
            if (n < 0) break
            read += n
        }
        matroskaVideoTrackCount(buffer.copyOf(read))
    }
} catch (e: Exception) {
    null
}

private const val ID_EBML = 0x1A45DFA3L
private const val ID_SEGMENT = 0x18538067L
private const val ID_TRACKS = 0x1654AE6BL
private const val ID_TRACK_ENTRY = 0xAEL
private const val ID_TRACK_TYPE = 0x83L
private const val TRACK_TYPE_VIDEO = 1L

/**
 * Counts the video tracks listed in a Matroska/WebM header held in [data] (the start of the file).
 * Returns null when [data] is not Matroska, or the track list is not completely inside it, so a
 * wrong answer is never invented.
 */
internal fun matroskaVideoTrackCount(data: ByteArray): Int? {
    if (data.size < 4) return null
    var pos = 0
    // EBML header first: must be there, and is skipped whole.
    val header = readElement(data, pos) ?: return null
    if (header.id != ID_EBML || header.size < 0) return null
    pos = header.dataStart + header.size.toInt()
    if (pos > data.size) return null
    val segment = readElement(data, pos) ?: return null
    if (segment.id != ID_SEGMENT) return null
    pos = segment.dataStart
    // Walk the Segment's children (its size may be "unknown", so just walk to the end of the data).
    while (pos < data.size) {
        val el = readElement(data, pos) ?: return null
        if (el.size < 0) return null
        val end = el.dataStart.toLong() + el.size
        if (el.id == ID_TRACKS) {
            if (end > data.size) return null
            return countVideoTracks(data, el.dataStart, end.toInt())
        }
        if (end > data.size) return null
        pos = end.toInt()
    }
    return null
}

private fun countVideoTracks(data: ByteArray, start: Int, end: Int): Int? {
    var count = 0
    var pos = start
    while (pos < end) {
        val entry = readElement(data, pos) ?: return null
        if (entry.size < 0) return null
        val entryEnd = entry.dataStart.toLong() + entry.size
        if (entryEnd > end) return null
        if (entry.id == ID_TRACK_ENTRY) {
            var p = entry.dataStart
            while (p < entryEnd) {
                val field = readElement(data, p) ?: return null
                if (field.size < 0) return null
                val fieldEnd = field.dataStart.toLong() + field.size
                if (fieldEnd > entryEnd) return null
                if (field.id == ID_TRACK_TYPE && field.size in 1..8) {
                    var v = 0L
                    for (i in 0 until field.size.toInt()) v = (v shl 8) or (data[field.dataStart + i].toLong() and 0xFF)
                    if (v == TRACK_TYPE_VIDEO) count++
                }
                p = fieldEnd.toInt()
            }
        }
        pos = entryEnd.toInt()
    }
    return count
}

private class Element(val id: Long, val size: Long, val dataStart: Int)

/** Reads an EBML element header at [pos]; size is -1 for "unknown". Null if it does not fit or is malformed. */
private fun readElement(data: ByteArray, pos: Int): Element? {
    if (pos >= data.size) return null
    val first = data[pos].toInt() and 0xFF
    val idLen = Integer.numberOfLeadingZeros(first) - 24 + 1
    if (first == 0 || idLen > 4 || pos + idLen > data.size) return null
    var id = 0L
    for (i in 0 until idLen) id = (id shl 8) or (data[pos + i].toLong() and 0xFF)
    val sizePos = pos + idLen
    if (sizePos >= data.size) return null
    val s0 = data[sizePos].toInt() and 0xFF
    val sizeLen = Integer.numberOfLeadingZeros(s0) - 24 + 1
    if (s0 == 0 || sizeLen > 8 || sizePos + sizeLen > data.size) return null
    var size = (s0 and (0xFF shr sizeLen)).toLong()
    var allOnes = size == (0xFF shr sizeLen).toLong()
    for (i in 1 until sizeLen) {
        val b = data[sizePos + i].toInt() and 0xFF
        size = (size shl 8) or b.toLong()
        if (b != 0xFF) allOnes = false
    }
    return Element(id, if (allOnes) -1L else size, sizePos + sizeLen)
}
