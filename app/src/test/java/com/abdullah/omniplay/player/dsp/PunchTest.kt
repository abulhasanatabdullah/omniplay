package com.abdullah.omniplay.player.dsp

import kotlin.math.abs
import kotlin.math.log10
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

private const val PUNCH_RATE = 48000

class PunchTest {

    private fun punch(amount: Float = 1f, channels: Int = 1) = Punch().apply {
        setAmount(amount)
        configure(PUNCH_RATE, channels)
    }

    /** What the stage puts out for two seconds of one sine; the second second is settled. */
    private fun tone(frequency: Double, amplitude: Float, amount: Float = 1f) =
        punch(amount).run(sine(frequency, PUNCH_RATE, PUNCH_RATE * 2, 1, amplitude), 1)

    private fun level(signal: FloatArray, frequency: Double) = amplitudeAt(signal, frequency, PUNCH_RATE, PUNCH_RATE)

    @Test
    fun amountZeroLeavesEverySampleAlone() {
        for (amount in listOf(0f, -1f, Float.NaN)) {
            val input = noise(PUNCH_RATE, 2, 0.9f)
            assertArrayEquals(input, punch(amount, 2).run(input, 2), 0f)
        }
    }

    @Test
    fun aBassNoteGainsItsSecondAndThirdHarmonic() {
        val output = tone(60.0, 0.4f)
        assertEquals(0.4, level(output, 60.0), 0.04)
        assertTrue("2nd ${level(output, 120.0)}", level(output, 120.0) in 0.14..0.26)
        assertTrue("3rd ${level(output, 180.0)}", level(output, 180.0) in 0.09..0.18)
    }

    @Test
    fun harmonicsGrowWithTheAmountAndFollowTheBass() {
        val full = level(tone(60.0, 0.4f), 120.0)
        assertEquals(full / 2, level(tone(60.0, 0.4f, 0.5f), 120.0), full * 0.02)
        assertEquals(full / 10, level(tone(60.0, 0.04f), 120.0), full * 0.01)
    }

    @Test
    fun voicesAndTrebleAreLeftAlone() {
        for (frequency in listOf(1000.0, 5000.0)) {
            val input = sine(frequency, PUNCH_RATE, PUNCH_RATE, 1, 0.5f)
            val output = punch().run(input, 1)
            for (i in PUNCH_RATE / 2 until PUNCH_RATE) assertEquals("$frequency Hz", input[i], output[i], 0.002f)
        }
    }

    @Test
    fun aLowVoiceIsNotColoured() {
        // Harmonics against the tone itself, in dB.
        fun added(frequency: Double, times: Int): Double {
            val output = tone(frequency, 0.4f)
            return 20 * log10(level(output, frequency * times) / 0.4)
        }
        for (times in 2..3) {
            assertTrue("130 Hz x$times ${added(130.0, times)}", added(130.0, times) < -22)
            for (frequency in listOf(150.0, 200.0)) {
                assertTrue("$frequency Hz x$times ${added(frequency, times)}", added(frequency, times) < -30)
            }
        }
        for (frequency in listOf(40.0, 60.0, 90.0)) {
            assertTrue("$frequency Hz ${added(frequency, 2)}", added(frequency, 2) > -10)
        }
    }

    @Test
    fun peaksStayWithinTwiceTheInput() {
        for (frequency in listOf(30.0, 50.0, 90.0, 120.0)) {
            assertTrue("$frequency Hz", peakOf(tone(frequency, 0.5f)) < 1f)
        }
        assertTrue(peakOf(punch().run(noise(PUNCH_RATE, 1, 0.5f), 1)) < 1f)
    }

    @Test
    fun noOffsetIsAddedAndSilenceReturns() {
        val output = tone(50.0, 0.5f)
        var sum = 0.0
        for (i in PUNCH_RATE until output.size) sum += output[i]
        assertEquals(0.0, sum / PUNCH_RATE, 0.001)
        val stage = punch()
        stage.run(sine(50.0, PUNCH_RATE, PUNCH_RATE, 1, 0.5f), 1)
        val after = stage.run(FloatArray(PUNCH_RATE * 2), 1)
        assertTrue(after.copyOfRange(PUNCH_RATE, PUNCH_RATE * 2).all { abs(it) < 1e-5f })
    }

    @Test
    fun switchingOnAndOffDoesNotClick() {
        val input = sine(60.0, PUNCH_RATE, PUNCH_RATE, 1, 0.4f)
        val stage = punch(0f)
        val parts = listOf(0f, 1f, 0f).mapIndexed { n, amount ->
            stage.setAmount(amount)
            stage.run(input.copyOfRange(n * PUNCH_RATE / 3, (n + 1) * PUNCH_RATE / 3), 1)
        }
        val output = parts.reduce { all, part -> all + part }
        // Three harmonics of 60 Hz step further than the fundamental, but nowhere near a jump.
        assertTrue(largestStep(output) < 0.015f)
        for (i in PUNCH_RATE * 5 / 6 until PUNCH_RATE) assertEquals(input[i], output[i], 0f)
    }

    @Test
    fun eachChannelHasItsOwnBass() {
        val left = sine(60.0, PUNCH_RATE, PUNCH_RATE, 1, 0.4f)
        val input = FloatArray(PUNCH_RATE * 2) { if (it % 2 == 0) left[it / 2] else 0f }
        val output = punch(channels = 2).run(input, 2)
        for (i in 1 until output.size step 2) assertEquals(0f, output[i], 0f)
    }

    @Test
    fun veryLoudHighBassWithPunchKeepsTheVoice() {
        val low = sine(90.0, PUNCH_RATE, PUNCH_RATE * 2, 1, 0.9f)
        val voice = sine(1000.0, PUNCH_RATE, PUNCH_RATE * 2, 1, 0.05f)
        val input = FloatArray(low.size) { low[it] + voice[it] }
        for (amount in listOf(0f, 1f)) {
            val chain = SoundChain().apply {
                punch.setAmount(amount)
                configure(PUNCH_RATE, 1)
            }
            val change = 20 * log10(level(chain.run(input, 1), 1000.0) / 0.05)
            assertTrue("$change dB", abs(change) < 0.5)
        }
    }

    /** Loud bass with all the punch: the chain gives way in the low end, not in the voice. */
    @Test
    fun loudBassWithPunchDoesNotPumpTheVoice() {
        val chain = SoundChain().apply {
            punch.setAmount(1f)
            configure(PUNCH_RATE, 1)
        }
        val low = sine(60.0, PUNCH_RATE, PUNCH_RATE * 2, 1, 0.7f)
        val voice = sine(1000.0, PUNCH_RATE, PUNCH_RATE * 2, 1, 0.05f)
        val output = chain.run(FloatArray(low.size) { low[it] + voice[it] }, 1)
        assertEquals(0.05, level(output, 1000.0), 0.0025)
        assertTrue(peakOf(output) <= dbToGain(Limiter.CEILING_DB).toFloat() + 1e-4f)
    }
}
