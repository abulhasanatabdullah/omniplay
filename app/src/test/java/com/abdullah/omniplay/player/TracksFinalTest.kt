package com.abdullah.omniplay.player

import androidx.media3.common.Player
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TracksFinalTest {

    @Test
    fun `a file that is still opening has no final track list`() {
        assertFalse(areTracksFinal(Player.STATE_IDLE))
        assertFalse(areTracksFinal(Player.STATE_BUFFERING))
    }

    @Test
    fun `a ready or finished file has a final track list`() {
        assertTrue(areTracksFinal(Player.STATE_READY))
        assertTrue(areTracksFinal(Player.STATE_ENDED))
    }
}
