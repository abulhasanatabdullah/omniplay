package com.abdullah.omniplay.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NowPlayingRulesTest {

    @Test
    fun aSongStaysAfterItStoppedOrFailed() = assertTrue(showsNowPlaying(isSong = true, alive = false))

    @Test
    fun aVideoGoesAfterItStoppedOrFailed() = assertFalse(showsNowPlaying(isSong = false, alive = false))

    @Test
    fun aVideoPlayingOnIsShown() = assertTrue(showsNowPlaying(isSong = false, alive = true))
}
