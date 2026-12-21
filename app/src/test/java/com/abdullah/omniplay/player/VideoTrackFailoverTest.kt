package com.abdullah.omniplay.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VideoTrackFailoverTest {
    @Test fun unsupportedOnlyVideoTrackIsFlagged() =
        assertTrue(isVideoTrackUnplayable(listOf(false), ready = true))

    @Test fun allVideoTracksUnsupportedIsFlagged() =
        assertTrue(isVideoTrackUnplayable(listOf(false, false), ready = true))

    @Test fun anyPlayableVideoTrackIsNotFlagged() =
        assertFalse(isVideoTrackUnplayable(listOf(false, true), ready = true))

    @Test fun audioOnlyFileIsNotFlagged() =
        assertFalse(isVideoTrackUnplayable(emptyList(), ready = true))

    @Test fun notFlaggedBeforePlaybackIsReady() =
        assertFalse(isVideoTrackUnplayable(listOf(false), ready = false))
}
