package com.abdullah.omniplay.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MatroskaProbeTest {
    private fun el(id: Long, body: ByteArray): ByteArray {
        val idBytes = generateSequence(id) { it shr 8 }.takeWhile { it > 0 }.map { (it and 0xFF).toByte() }.toList().reversed()
        require(body.size < 127)
        return idBytes.toByteArray() + byteArrayOf((0x80 or body.size).toByte()) + body
    }

    private fun bigEl(id: Long, body: ByteArray): ByteArray {
        val idBytes = generateSequence(id) { it shr 8 }.takeWhile { it > 0 }.map { (it and 0xFF).toByte() }.toList().reversed()
        return idBytes.toByteArray() + byteArrayOf((0x40 or (body.size shr 8)).toByte(), (body.size and 0xFF).toByte()) + body
    }

    private fun track(type: Int) = el(0xAE, el(0xD7, byteArrayOf(1)) + el(0x83, byteArrayOf(type.toByte())))

    private fun file(vararg types: Int, tracksFirst: Boolean = true): ByteArray {
        val ebml = el(0x1A45DFA3, el(0x4282, "matroska".toByteArray()))
        val tracks = bigEl(0x1654AE6B, types.map { track(it) }.fold(ByteArray(0)) { a, b -> a + b })
        val info = el(0x1549A966, byteArrayOf(1, 2, 3))
        val body = if (tracksFirst) tracks + info else info + tracks
        return ebml + bigEl(0x18538067, body)
    }

    @Test fun countsVideoTracks() = assertEquals(1, matroskaVideoTrackCount(file(1, 2, 17)))
    @Test fun audioOnlyHasNone() = assertEquals(0, matroskaVideoTrackCount(file(2, 17)))
    @Test fun twoVideoTracks() = assertEquals(2, matroskaVideoTrackCount(file(1, 1, 2)))
    @Test fun skipsOtherElementsBeforeTracks() = assertEquals(1, matroskaVideoTrackCount(file(2, 1, tracksFirst = false)))
    @Test fun notMatroskaIsNull() = assertNull(matroskaVideoTrackCount("not a matroska file at all".toByteArray()))
    @Test fun emptyIsNull() = assertNull(matroskaVideoTrackCount(ByteArray(0)))
    @Test fun truncatedTrackListIsNull() {
        val f = file(1, 2, tracksFirst = false)
        assertNull(matroskaVideoTrackCount(f.copyOf(f.size - 4)))
    }

    @Test fun probeDecisionNeedsReadyNoMediaVideoAndNotProbed() {
        assertTrue(shouldProbeForDroppedVideo(tracksFinal = true, mediaVideoTracks = 0, alreadyProbed = false))
        assertFalse(shouldProbeForDroppedVideo(tracksFinal = false, mediaVideoTracks = 0, alreadyProbed = false))
        assertFalse(shouldProbeForDroppedVideo(tracksFinal = true, mediaVideoTracks = 1, alreadyProbed = false))
        assertFalse(shouldProbeForDroppedVideo(tracksFinal = true, mediaVideoTracks = 0, alreadyProbed = true))
    }

    @Test fun failoverOnlyWhenHeaderShowsVideo() {
        assertTrue(shouldFailOverForDroppedVideo(1))
        assertFalse(shouldFailOverForDroppedVideo(0))
        assertFalse(shouldFailOverForDroppedVideo(null))
    }
}
