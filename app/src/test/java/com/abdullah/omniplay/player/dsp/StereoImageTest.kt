package com.abdullah.omniplay.player.dsp

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StereoImageTest {

    private fun image(width: Float = 1f, balance: Float = 0f, channels: Int = 2) = StereoImage().also {
        it.width = width
        it.balance = balance
        it.configure(RATE, channels)
    }

    private fun run(stage: StereoImage, vararg samples: Float): FloatArray =
        samples.also { stage.process(it, it.size / 2) }

    @Test
    fun neutralIsBitIdentical() {
        val buffer = noise(2_000, 2)
        val original = buffer.copyOf()
        image().process(buffer, 2_000)
        assertEquals(original.bits(), buffer.bits())
    }

    @Test
    fun returningToNeutralIsBitIdenticalAfterTheRamp() {
        val stage = image(width = 2f, balance = -1f)
        stage.width = 1f
        stage.balance = 0f
        stage.process(noise(RATE / 10, 2), RATE / 10)

        val buffer = noise(2_000, 2, seed = 7)
        val original = buffer.copyOf()
        stage.process(buffer, 2_000)
        assertEquals(original.bits(), buffer.bits())
    }

    @Test
    fun widthZeroIsMono() {
        assertArrayEquals(floatArrayOf(0.4f, 0.4f), run(image(width = 0f), 0.6f, 0.2f), 1e-6f)
    }

    @Test
    fun widthTwoDoublesTheSide() {
        assertArrayEquals(floatArrayOf(0.8f, 0f), run(image(width = 2f), 0.6f, 0.2f), 1e-6f)
    }

    @Test
    fun widthTwoStaysInRange() {
        assertArrayEquals(floatArrayOf(1f, -1f), run(image(width = 2f), 0.9f, -0.9f), 0f)
    }

    @Test
    fun balanceTurnsDownTheFarSideOnly() {
        assertArrayEquals(floatArrayOf(0.3f, 0.2f), run(image(balance = 0.5f), 0.6f, 0.2f), 1e-6f)
        assertArrayEquals(floatArrayOf(0.6f, 0f), run(image(balance = -1f), 0.6f, 0.2f), 0f)
    }

    @Test
    fun otherChannelCountsPassThrough() {
        for (channels in intArrayOf(1, 6)) {
            val buffer = noise(1_000, channels)
            val original = buffer.copyOf()
            image(width = 0f, balance = 1f, channels = channels).process(buffer, 1_000)
            assertEquals(original.bits(), buffer.bits())
        }
    }

    @Test
    fun changesRamp() {
        val stage = image()
        stage.balance = 1f
        stage.width = 0f
        val buffer = FloatArray(4_000) { if (it % 2 == 0) 0.8f else -0.8f }
        stage.process(buffer, 2_000)
        assertTrue(buffer.largestStep(0, 2) < 0.01f)
        assertTrue(buffer.largestStep(1, 2) < 0.01f)
        assertEquals(0f, buffer[3_998], 0f)
    }

    @Test
    fun parametersAreClampedAndNanIgnored() {
        val stage = StereoImage()
        stage.width = 5f
        stage.balance = -5f
        stage.width = Float.NaN
        stage.balance = Float.NaN
        assertEquals(2f, stage.width, 0f)
        assertEquals(-1f, stage.balance, 0f)
    }
}
