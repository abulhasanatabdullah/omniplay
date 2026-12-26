package com.abdullah.omniplay.player.dsp

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.log10

private val CEILING = dbToGain(Limiter.CEILING_DB).toFloat()

class HeadroomAndLimiterTest {
    @Test
    fun limiterNeverLetsASampleOverTheCeiling() {
        for (rate in listOf(22050, 48000, 192000)) {
            for (channels in 1..8) {
                val limiter = Limiter().apply { configure(rate, channels) }
                val input = noise(rate / 4, channels, 8f, seed = channels)
                // Quiet stretches and lone spikes between the loud ones.
                for (i in input.indices) if (i / 5000 % 2 == 1) input[i] *= 0.01f
                input[input.size / 3] = 100f
                assertTrue("$rate $channels", peakOf(limiter.run(input, channels)) <= CEILING)
            }
        }
    }

    @Test
    fun limiterOnlyDelaysWhatIsUnderTheCeiling() {
        val limiter = Limiter().apply { configure(48000, 2) }
        val input = noise(48000, 2, 0.85f)
        val output = limiter.run(input, 2)
        val delay = limiter.latencyFrames * 2
        assertArrayEquals(
            input.copyOfRange(0, input.size - delay),
            output.copyOfRange(delay, output.size),
            0f,
        )
    }

    @Test
    fun limiterTurnsAllChannelsDownTogether() {
        val limiter = Limiter().apply { configure(48000, 2) }
        val input = FloatArray(9600) { if (it % 2 == 0) 2f else 0.5f }
        val output = limiter.run(input, 2)
        assertEquals(CEILING, output[output.size - 2], 1e-4f)
        assertEquals(CEILING / 4, output[output.size - 1], 1e-4f)
    }

    @Test
    fun limiterHoldsStillOnALowNoteAndRecoversAfterwards() {
        val rate = 48000
        val limiter = Limiter().apply { configure(rate, 1) }
        val loud = limiter.run(sine(30.0, rate, rate, 1, 2f), 1)
        // A steady gain keeps the sine a sine: the same step as the input, scaled.
        assertTrue(largestStep(loud.copyOfRange(rate / 2, rate)) < CEILING * 0.004f)
        assertEquals(CEILING, peakOf(loud.copyOfRange(rate / 2, rate)), 1e-3f)
        val quiet = limiter.run(sine(1000.0, rate, rate * 2, 1, 0.5f), 1)
        assertEquals(0.5f, peakOf(quiet.copyOfRange(rate, rate * 2)), 1e-4f)
    }

    @Test
    fun headroomLeavesPeaksTheLimiterCanTake() {
        val headroom = Headroom()
        headroom.configure(48000, 1)
        val input = sine(100.0, 48000, 48000, 1, 1f)
        assertArrayEquals(input, headroom.run(input, 1), 0f)
    }

    @Test
    fun headroomTurnsDownOnlyByWhatIsBeyondTheLimitersShare() {
        val headroom = Headroom()
        headroom.configure(48000, 1)
        val output = headroom.run(sine(100.0, 48000, 96000, 1, 1.5f), 1)
        val wanted = dbToGain(Limiter.CEILING_DB + Headroom.LIMITER_SHARE_DB).toFloat()
        assertEquals(wanted, peakOf(output.copyOfRange(48000, 96000)), 0.01f)
    }

    @Test
    fun headroomNeverTakesMoreThanItsCap() {
        val headroom = Headroom()
        headroom.configure(48000, 1)
        val output = headroom.run(sine(100.0, 48000, 96000, 1, 6f), 1)
        val lowest = 6f * dbToGain(-Headroom.MAX_REDUCTION_DB).toFloat()
        assertEquals(lowest, peakOf(output.copyOfRange(48000, 96000)), 0.01f)
    }

    @Test
    fun aLoneSpikeIsLeftToTheLimiter() {
        val headroom = Headroom()
        headroom.configure(48000, 1)
        val input = sine(1000.0, 48000, 96000, 1, 0.5f)
        for (i in 24000 until 24100) input[i] = 6f
        assertArrayEquals(input, headroom.run(input, 1), 0f)
    }

    @Test
    fun loudBoostedBassBarelyTurnsTheRestDown() {
        for (corner in BassCorner.entries) {
            val chain = SoundChain().apply {
                bass.setCorner(corner)
                bass.setGain(12f)
                configure(48000, 1)
            }
            val low = sine(60.0, 48000, 144000, 1, 0.7f)
            val voice = sine(1000.0, 48000, 144000, 1, 0.1f)
            val output = chain.run(FloatArray(low.size) { low[it] + voice[it] }, 1)
            val lost = -20 * log10(amplitudeAt(output, 1000.0, 48000, 96000) / 0.1)
            println("$corner: 1 kHz turned down by %.2f dB, 60 Hz at %.2f".format(lost, amplitudeAt(output, 60.0, 48000, 96000)))
            assertTrue("$corner $lost", lost < 1.5)
            assertTrue(corner.name, amplitudeAt(output, 60.0, 48000, 96000) > 0.68)
        }
    }

    @Test
    fun sustainedBassIsNotDistorted() {
        for (frequency in listOf(30.0, 40.0, 60.0)) {
            val chain = SoundChain().apply {
                bass.setGain(12f)
                configure(48000, 1)
            }
            val output = chain.run(sine(frequency, 48000, 144000, 1, 0.9f), 1)
            val whole = distortion(output, frequency, 48000, 96000)
            // And the last limiter on its own, driven 6 dB over.
            val limiter = Limiter().apply { configure(48000, 1) }
            val alone = distortion(limiter.run(sine(frequency, 48000, 144000, 1, 1.8f), 1), frequency, 48000, 96000)
            println("$frequency Hz: chain %.3f %%, limiter %.3f %%".format(whole * 100, alone * 100))
            assertTrue("$frequency chain $whole", whole < 0.02)
            assertTrue("$frequency limiter $alone", alone < 0.01)
        }
    }

    @Test
    fun aBadEffectDoesNotBreakTheHeadroom() {
        var bad = true
        val effect = object : DspStage {
            override fun configure(sampleRate: Int, channels: Int) = Unit
            override fun reset() = Unit
            override fun process(buffer: FloatArray, frames: Int) {
                if (bad) buffer[0] = Float.NaN
            }
        }
        val chain = SoundChain(listOf(effect)).apply { configure(48000, 1) }
        chain.run(noise(4800, 1, 0.5f), 1)
        bad = false
        chain.headroom.setPreamp(-6f)
        val output = chain.run(sine(1000.0, 48000, 48000, 1, 0.5f), 1)
        assertEquals(0.25f, peakOf(output.copyOfRange(24000, 48000)), 0.01f)
    }

    @Test
    fun preampChangesTheLevel() {
        val headroom = Headroom().apply { setPreamp(-6f) }
        assertEquals(-6.0, headroom.gainDbAt(1000.0), 0.01)
        headroom.setPreamp(6f)
        assertEquals(6.0, headroom.gainDbAt(1000.0), 0.01)
    }

    @Test
    fun quietMusicKeepsItsLoudnessUnderABassBoost() {
        val chain = SoundChain().apply { bass.setGain(12f) }
        assertEquals(0.0, chain.gainDbAt(1000.0), 0.1)
    }

    @Test
    fun aFullBoostOfEverythingStaysUnderTheCeiling() {
        for (rate in listOf(22050, 44100, 48000, 96000, 192000)) {
            val chain = boosted()
            chain.configure(rate, 2)
            assertTrue("$rate", peakOf(chain.run(noise(rate, 2, 1f), 2)) <= CEILING)
            val bass = chain.run(sine(50.0, rate, rate, 2, 1f), 2)
            assertTrue("$rate", peakOf(bass) <= CEILING)
        }
    }

    @Test
    fun flatChainIsBitTransparentAtFullScale() {
        for (channels in 1..8) {
            val chain = SoundChain().apply { configure(44100, channels) }
            val input = noise(20000, channels, 1f, seed = channels)
            input[0] = 1f
            input[input.size / 2] = -1f
            assertDelayed(input, chain.run(input, channels), chain.latencyFrames * channels)
        }
    }

    @Test
    fun chainIsBitTransparentAgainAfterSettingsReturnToZero() {
        val chain = boosted().apply { configure(48000, 2) }
        chain.run(noise(48000, 2, 1f), 2)
        for (band in Equaliser.FREQUENCIES.indices) chain.equaliser.setBandGain(band, 0f)
        chain.bass.setGain(0f)
        chain.treble.setGain(0f)
        chain.headroom.setPreamp(0f)
        chain.run(noise(48000 * 4, 2, 0.5f, seed = 2), 2)
        val input = noise(48000, 2, 0.8f, seed = 3)
        val output = chain.run(input, 2)
        val delay = chain.latencyFrames * 2
        assertDelayed(input, output, delay)
    }

    @Test
    fun effectsSitBeforeTheLimiter() {
        val double = object : DspStage {
            override fun configure(sampleRate: Int, channels: Int) = Unit
            override fun reset() = Unit
            override fun process(buffer: FloatArray, frames: Int) {
                for (i in 0 until frames) buffer[i] *= 2f
            }
        }
        val chain = SoundChain(listOf(double)).apply { configure(48000, 1) }
        assertTrue(peakOf(chain.run(noise(48000, 1, 1f), 1)) <= CEILING)
    }

    @Test
    fun badSamplesDoNotStick() {
        val chain = boosted().apply { configure(48000, 1) }
        val input = sine(200.0, 48000, 48000, 1, 0.1f)
        input[100] = Float.NaN
        input[200] = Float.POSITIVE_INFINITY
        val output = chain.run(input, 1)
        assertTrue(output.all { abs(it) <= CEILING })
        assertTrue(peakOf(output.copyOfRange(24000, 48000)) > 0.05f)
    }

    @Test
    fun filtersSettleToSilence() {
        for (rate in listOf(22050, 192000)) {
            val chain = boosted().apply { configure(rate, 2) }
            chain.run(noise(rate, 2, 1f), 2)
            val tail = chain.run(FloatArray(rate * 4), 2)
            assertTrue("$rate", peakOf(tail.copyOfRange(tail.size / 2, tail.size)) < 1e-6f)
        }
    }

    @Test
    fun settingsChangedFromAnotherThreadStayInBounds() {
        val chain = SoundChain().apply { configure(48000, 2) }
        val writer = Thread {
            repeat(20000) { n ->
                chain.equaliser.setBandGain(n % 10, (n % 25 - 12).toFloat())
                chain.bass.setGain((n % 13).toFloat())
                chain.bass.setCorner(BassCorner.entries[n % 3])
                chain.treble.setGain((n % 25 - 12).toFloat())
                chain.headroom.setPreamp((n % 25 - 12).toFloat())
            }
        }
        writer.start()
        var peak = 0f
        repeat(100) { peak = maxOf(peak, peakOf(chain.run(noise(1024, 2, 1f, seed = it), 2))) }
        writer.join()
        assertTrue(peak <= 1f)
    }

    private fun boosted() = SoundChain().apply {
        for (band in Equaliser.FREQUENCIES.indices) equaliser.setBandGain(band, 12f)
        bass.setGain(12f)
        treble.setGain(12f)
        headroom.setPreamp(12f)
    }

    private fun assertDelayed(input: FloatArray, output: FloatArray, delay: Int) =
        assertArrayEquals(
            input.copyOfRange(0, input.size - delay),
            output.copyOfRange(delay, output.size),
            0f,
        )
}
