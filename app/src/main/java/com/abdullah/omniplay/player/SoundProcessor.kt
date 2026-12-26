package com.abdullah.omniplay.player

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import java.nio.ByteBuffer

/**
 * The app's own sound engine in Media3's sink. It is in the way whether the equaliser is on or not,
 * because Media3 looks again only on a flush; with nothing set the samples come out bit for bit.
 *
 * [settings] and [boost] are written on the main thread and taken up by the playback thread, which
 * alone touches the engine. A change is heard once the sound already on its way has played.
 */
@OptIn(UnstableApi::class)
internal class SoundProcessor : BaseAudioProcessor() {

    @Volatile var settings = SoundSettings()

    /** The volume above the phone's maximum, 0..1. */
    @Volatile var boost = 0f

    private val stream = PcmSoundStream()
    private var endQueued = false
    private var tailPending = false

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat =
        if (inputAudioFormat.encoding == C.ENCODING_PCM_16BIT) inputAudioFormat else AudioProcessor.AudioFormat.NOT_SET

    // A new format is taken on here and not in onConfigure: the old one is still draining then.
    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        endQueued = false
        tailPending = false
        stream.set(settings, boost)
        stream.flush(inputAudioFormat.sampleRate, inputAudioFormat.channelCount)
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        if (!inputBuffer.hasRemaining()) return
        stream.set(settings, boost)
        val size = stream.outputBytes(inputBuffer.remaining())
        // Nothing comes out of the first few frames, which are held back.
        val output = if (size == 0) AudioProcessor.EMPTY_BUFFER else replaceOutputBuffer(size)
        stream.process(inputBuffer, output)
        output.flip()
    }

    // Asked again and again once the processor before this one has ended.
    override fun onQueueEndOfStream() {
        if (endQueued) return
        endQueued = true
        tailPending = true
    }

    // The tail is made here, when the output before it has been taken: the sink may still be
    // reading that buffer when the end of the stream is queued.
    override fun getOutput(): ByteBuffer {
        if (tailPending && !hasPendingOutput()) {
            tailPending = false
            val size = stream.tailBytes()
            if (size > 0) {
                val output = replaceOutputBuffer(size)
                stream.drain(output)
                output.flip()
            }
        }
        return super.getOutput()
    }

    override fun isEnded(): Boolean = !tailPending && super.isEnded()
}
