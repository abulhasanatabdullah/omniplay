package com.abdullah.omniplay.player.dsp

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReverbTest {

    private fun reverb(
        preset: Reverb.Preset,
        amount: Float,
        channels: Int = 2,
        rate: Int = RATE,
    ) = Reverb().also {
        it.preset = preset
        it.amount = amount
        it.configure(rate, channels)
    }

    private fun impulse(frames: Int, channels: Int = 2) =
        FloatArray(frames * channels).also {
            for (channel in 0 until minOf(channels, 2)) it[channel] = 1f
        }

    private fun energy(buffer: FloatArray, fromFrame: Int, toFrame: Int, channels: Int = 2): Float {
        var sum = 0f
        for (i in fromFrame * channels until toFrame * channels) sum += buffer[i] * buffer[i]
        return sum
    }

    @Test
    fun offAndAmountZeroAreBitIdentical() {
        for (stage in listOf(reverb(Reverb.Preset.OFF, 1f), reverb(Reverb.Preset.HALL, 0f))) {
            val buffer = noise(2_000, 2)
            val original = buffer.copyOf()
            stage.process(buffer, 2_000)
            assertEquals(original.bits(), buffer.bits())
        }
    }

    @Test
    fun turningOffFadesAndThenIsBitIdentical() {
        val stage = reverb(Reverb.Preset.HALL, 1f)
        stage.process(noise(RATE, 2), RATE)

        stage.preset = Reverb.Preset.OFF
        stage.process(noise(RATE / 10, 2), RATE / 10)

        val buffer = noise(2_000, 2, seed = 7)
        val original = buffer.copyOf()
        stage.process(buffer, 2_000)
        assertEquals(original.bits(), buffer.bits())
    }

    @Test
    fun anOldTailDoesNotComeBack() {
        val stage = reverb(Reverb.Preset.HALL, 1f)
        stage.process(noise(RATE, 2), RATE)
        stage.amount = 0f
        stage.process(FloatArray(RATE), RATE / 2)

        stage.amount = 1f
        val silence = FloatArray(RATE)
        stage.process(silence, RATE / 2)
        assertEquals(0f, silence.peak(), 0f)
    }

    @Test
    fun resetDropsTheTail() {
        val stage = reverb(Reverb.Preset.HALL, 1f)
        stage.process(noise(RATE, 2), RATE)
        stage.reset()
        val silence = FloatArray(RATE)
        stage.process(silence, RATE / 2)
        assertEquals(0f, silence.peak(), 0f)
    }

    @Test
    fun hallRingsLongerThanRoomAndBothDieAway() {
        val frames = RATE * 4
        val room = impulse(frames).also { reverb(Reverb.Preset.ROOM, 1f).process(it, frames) }
        val hall = impulse(frames).also { reverb(Reverb.Preset.HALL, 1f).process(it, frames) }

        val roomLate = energy(room, RATE / 2, RATE)
        val hallLate = energy(hall, RATE / 2, RATE)
        assertTrue(hallLate > roomLate * 10)
        assertTrue(energy(room, RATE / 20, RATE / 4) > 0f)
        assertTrue(energy(hall, frames - RATE / 2, frames) < hallLate / 1_000)
    }

    @Test
    fun theTwoSidesOfTheTailDiffer() {
        val buffer = impulse(RATE).also { reverb(Reverb.Preset.ROOM, 1f).process(it, RATE) }
        assertTrue((1 until RATE).any { buffer[it * 2] != buffer[it * 2 + 1] })
    }

    @Test
    fun monoGetsATail() {
        val buffer = impulse(RATE, channels = 1)
        reverb(Reverb.Preset.ROOM, 1f, channels = 1).process(buffer, RATE)
        assertTrue(energy(buffer, RATE / 20, RATE, channels = 1) > 0f)
    }

    @Test
    fun onlyTheFrontPairOfSurroundIsChanged() {
        val buffer = noise(RATE / 2, 6)
        val original = buffer.copyOf()
        reverb(Reverb.Preset.HALL, 1f, channels = 6).process(buffer, RATE / 2)
        for (channel in 0 until 6) {
            val changed = (0 until RATE / 2).any { buffer[it * 6 + channel] != original[it * 6 + channel] }
            assertEquals("channel $channel", channel < 2, changed)
        }
    }

    @Test
    fun outputStaysInRangeOnLoudInput() {
        val buffer = FloatArray(RATE * 4) { 1f }
        reverb(Reverb.Preset.HALL, 1f).process(buffer, RATE * 2)
        assertTrue(buffer.peak() <= 1f)
    }

    @Test
    fun blockSizeDoesNotMatter() {
        val whole = noise(4_000, 2)
        reverb(Reverb.Preset.ROOM, 0.5f).process(whole, 4_000)

        val pieces = noise(4_000, 2)
        val stage = reverb(Reverb.Preset.ROOM, 0.5f)
        for (start in 0 until 4_000 step 160) {
            val block = pieces.copyOfRange(start * 2, (start + 160) * 2)
            stage.process(block, 160)
            block.copyInto(pieces, start * 2)
        }
        assertArrayEquals(whole, pieces, 0f)
    }

    @Test
    fun switchingOnDoesNotJump() {
        val stage = reverb(Reverb.Preset.ROOM, 0f)
        stage.amount = 1f
        // Shorter than the first echo (about 1200 frames), so what is measured is the ramp alone.
        val buffer = FloatArray(2_400) { 0.8f }
        stage.process(buffer, 1_200)
        // A jump would be the dry cut arriving at once: 0.8 * 0.3 = 0.24.
        assertTrue(buffer[0] > 0.79f)
        assertTrue(buffer.largestStep(0, 2) < 0.02f)
    }

    @Test
    fun parametersAreClampedAndNanIgnored() {
        val stage = Reverb()
        stage.amount = 3f
        assertEquals(1f, stage.amount, 0f)
        stage.amount = Float.NaN
        assertEquals(1f, stage.amount, 0f)
        stage.amount = -1f
        assertEquals(0f, stage.amount, 0f)
    }

    @Test
    fun aBadSampleDoesNotStayInTheLoop() {
        val stage = reverb(Reverb.Preset.ROOM, 1f)
        val bad = FloatArray(200).also { it[0] = Float.NaN }
        stage.process(bad, 100)
        val after = noise(RATE, 2)
        stage.process(after, RATE)
        assertTrue(after.all { it.isFinite() })
    }

    @Test
    fun runsAtOtherSampleRates() {
        for (rate in intArrayOf(8_000, 44_100, 192_000)) {
            val buffer = impulse(rate)
            reverb(Reverb.Preset.HALL, 1f, rate = rate).process(buffer, rate)
            assertTrue(energy(buffer, rate / 10, rate) > 0f)
        }
    }
}
