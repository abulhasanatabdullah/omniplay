package com.abdullah.omniplay.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessingPipeline
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.util.UnstableApi
import com.google.common.collect.ImmutableList
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.junit.Assert.assertArrayEquals
import org.junit.Test

/** The processor as Media3's pipeline drives it, end of stream and all. */
@OptIn(UnstableApi::class)
class SoundProcessorTest {

    private fun drainInto(pipeline: AudioProcessingPipeline, out: ArrayList<Short>) {
        val output = pipeline.output
        while (output.hasRemaining()) out.add(output.short)
    }

    private fun play(pipeline: AudioProcessingPipeline, input: ShortArray): ShortArray {
        val out = ArrayList<Short>()
        val bytes = ByteBuffer.allocateDirect(input.size * 2).order(ByteOrder.nativeOrder())
        bytes.asShortBuffer().put(input)
        while (bytes.hasRemaining()) {
            pipeline.queueInput(bytes)
            drainInto(pipeline, out)
        }
        pipeline.queueEndOfStream()
        var rounds = 0
        while (!pipeline.isEnded) {
            drainInto(pipeline, out)
            check(++rounds < 100) { "the stream never ends" }
        }
        return out.toShortArray()
    }

    @Test
    fun `every frame comes out, after a seek too, and the stream ends`() {
        val pipeline = AudioProcessingPipeline(ImmutableList.of<AudioProcessor>(SoundProcessor()))
        pipeline.configure(AudioProcessor.AudioFormat(44_100, 2, C.ENCODING_PCM_16BIT))
        for (seed in 1..2) {
            pipeline.flush(AudioProcessor.StreamMetadata.DEFAULT)
            val input = ShortArray(2 * 4_000) { (it * 31 * seed).toShort() }
            assertArrayEquals(input, play(pipeline, input))
        }
    }

    /** With another processor in front, the end of stream is queued again on every round. */
    @Test
    fun `the tail comes out once when the end is queued repeatedly`() {
        val pipeline = AudioProcessingPipeline(
            ImmutableList.of<AudioProcessor>(SoundProcessor(), SoundProcessor()),
        )
        pipeline.configure(AudioProcessor.AudioFormat(48_000, 1, C.ENCODING_PCM_16BIT))
        pipeline.flush(AudioProcessor.StreamMetadata.DEFAULT)
        val input = ShortArray(3_000) { (it * 17).toShort() }
        assertArrayEquals(input, play(pipeline, input))
    }
}
