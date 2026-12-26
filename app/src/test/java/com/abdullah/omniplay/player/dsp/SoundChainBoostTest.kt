package com.abdullah.omniplay.player.dsp

import org.junit.Assert.assertEquals
import org.junit.Test

class SoundChainBoostTest {

    /** Lifted bass with the volume boost on top: the low end gives way, the voice does not. */
    @Test
    fun boostedBassDoesNotPullTheVoiceDown() {
        val rate = 48000
        val chain = SoundChain().apply {
            bass.setGain(12f)
            boost.setGain(Boost.MAX_GAIN_DB)
            configure(rate, 1)
        }
        val low = sine(60.0, rate, rate * 2, 1, 0.5f)
        val voice = sine(1000.0, rate, rate * 2, 1, 0.05f)
        val output = chain.run(FloatArray(low.size) { low[it] + voice[it] }, 1)
        val wanted = 0.05 * dbToGain(Boost.MAX_GAIN_DB.toDouble())
        assertEquals(wanted, amplitudeAt(output, 1000.0, rate, rate), wanted * 0.05)
    }
}
