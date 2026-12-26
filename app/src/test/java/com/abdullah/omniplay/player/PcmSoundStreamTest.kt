package com.abdullah.omniplay.player

import com.abdullah.omniplay.data.EqualiserChoice
import com.abdullah.omniplay.data.EqualiserPreset
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class PcmSoundStreamTest {

    /** Loud noise, full scale included: what a lazy conversion or a limiter would change. */
    private fun noise(samples: Int, seed: Int = 1): ShortArray {
        val random = java.util.Random(seed.toLong())
        return ShortArray(samples) {
            when (it % 97) {
                0 -> Short.MIN_VALUE
                1 -> Short.MAX_VALUE
                else -> (random.nextInt(65_536) - 32_768).toShort()
            }
        }
    }

    private fun buffer(bytes: Int): ByteBuffer = ByteBuffer.allocate(bytes).order(ByteOrder.nativeOrder())

    private fun bytes(samples: ShortArray): ByteBuffer = buffer(samples.size * 2).also {
        it.asShortBuffer().put(samples)
    }

    private fun shorts(buffer: ByteBuffer): ShortArray {
        buffer.flip()
        return ShortArray(buffer.remaining() / 2) { buffer.short }
    }

    /** Feeds [input] in pieces of [chunk] frames and then ends the stream. */
    private fun PcmSoundStream.run(input: ShortArray, channels: Int, chunk: Int): ShortArray {
        val out = ArrayList<Short>()
        var at = 0
        while (at < input.size) {
            val piece = input.copyOfRange(at, minOf(at + chunk * channels, input.size))
            val expected = outputBytes(piece.size * 2)
            val output = buffer(expected)
            process(bytes(piece), output)
            assertEquals(expected, output.position())
            out.addAll(shorts(output).asList())
            at += piece.size
        }
        val tail = buffer(tailBytes())
        drain(tail)
        assertFalse(tail.hasRemaining())
        out.addAll(shorts(tail).asList())
        assertEquals(0, tailBytes())
        return out.toShortArray()
    }

    private fun stream(channels: Int = 2, settings: SoundSettings = SoundSettings()) = PcmSoundStream().apply {
        set(settings, 0f)
        flush(44_100, channels)
    }

    @Test
    fun `with nothing set every frame comes out as it went in`() {
        val input = noise(2 * 5_000)
        for (chunk in listOf(1, 7, 132, 133, 1_000, 5_000)) {
            assertArrayEquals("chunk $chunk", input, stream().run(input, 2, chunk))
        }
    }

    @Test
    fun `a stream shorter than the latency keeps its length`() {
        for (frames in listOf(1, 50, 132)) {
            val input = noise(2 * frames)
            assertArrayEquals(input, stream().run(input, 2, 10))
        }
    }

    @Test
    fun `flush throws away what was held back`() {
        val stream = stream()
        val first = bytes(noise(2 * 1_000, seed = 2))
        stream.process(first, buffer(stream.outputBytes(first.remaining())))
        stream.flush(44_100, 2)
        val input = noise(2 * 1_000, seed = 3)
        assertArrayEquals(input, stream.run(input, 2, 256))
    }

    @Test
    fun `a new format is taken on at a flush`() {
        val stream = stream()
        stream.run(noise(2 * 500), 2, 100)
        stream.flush(48_000, 6)
        val input = noise(6 * 1_000)
        assertArrayEquals(input, stream.run(input, 6, 100))
    }

    @Test
    fun `more than eight channels pass untouched and unheld`() {
        val stream = stream(channels = 10, settings = SoundSettings(bassDb = 12f))
        val input = noise(10 * 100)
        assertEquals(input.size * 2, stream.outputBytes(input.size * 2))
        assertEquals(0, stream.tailBytes())
        assertArrayEquals(input, stream.run(input, 10, 30))
    }

    @Test
    fun `a setting changes the sound but not the number of frames`() {
        val input = noise(2 * 5_000)
        val output = stream(settings = SoundSettings(bassDb = 9f)).run(input, 2, 300)
        assertEquals(input.size, output.size)
        assertFalse(input.contentEquals(output))
    }

    @Test
    fun `volume boost changes the sound but not the number of frames`() {
        val input = ShortArray(2 * 2_000) { 1_000 }
        val stream = PcmSoundStream().apply {
            set(SoundSettings(), 1f)
            flush(44_100, 2)
        }
        val output = stream.run(input, 2, 300)
        assertEquals(input.size, output.size)
        // +6 dB is all but twice.
        assertEquals(1_995, output[2_000].toInt())
    }

    @Test
    fun `switched off the equaliser sets nothing`() {
        val choice = EqualiserChoice(on = false, preset = EqualiserPreset.BASS, bassDb = 12f, punch = 1f, width = 2f)
        val input = noise(2 * 3_000)
        assertArrayEquals(input, stream(settings = soundSettings(choice)).run(input, 2, 500))
    }

    @Test
    fun `switched on the saved curve is read at the engine's ten frequencies`() {
        val settings = soundSettings(EqualiserChoice(on = true, preset = EqualiserPreset.BASS, bassHz = 120, punch = 0.5f))
        assertEquals(10, settings.bandsDb.size)
        assertEquals(6f, settings.bandsDb[0], 0f)
        assertEquals(0f, settings.bandsDb[9], 0f)
        assertEquals(120.0, settings.bassCorner.frequency, 0.0)
        assertEquals(0.5f, settings.punch, 0f)
    }
}
