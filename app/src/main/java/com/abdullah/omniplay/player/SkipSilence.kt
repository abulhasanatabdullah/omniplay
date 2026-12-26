package com.abdullah.omniplay.player

import androidx.annotation.OptIn
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.AudioProcessorChain
import androidx.media3.common.audio.SonicAudioProcessor
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.SilenceSkippingAudioProcessor
import java.nio.ByteBuffer

/**
 * Remembers where in the shortened sound silence was left out, so that a skip can be counted when
 * it is heard. All figures are in frames since the last [clear].
 */
internal class SkipLedger {
    private class Piece(val end: Long, val skipped: Long)

    private val pieces = ArrayDeque<Piece>()
    private var written = 0L
    private var passed = Piece(0L, 0L)

    fun clear() {
        pieces.clear()
        written = 0L
        passed = Piece(0L, 0L)
    }

    /** [frames] more go out, with [skipped] left out in all by the end of them. */
    fun add(frames: Int, skipped: Long) {
        written += frames
        val last = pieces.lastOrNull() ?: passed
        // Sound with nothing left out needs no piece of its own.
        if (skipped == last.skipped && pieces.isNotEmpty() && isPlain()) pieces.removeLast()
        pieces.addLast(Piece(written, skipped))
    }

    private fun isPlain(): Boolean =
        pieces.last().skipped == (pieces.getOrNull(pieces.lastIndex - 1) ?: passed).skipped

    /** How much has been left out by the time [heard] frames were played. Only ever asked forwards. */
    fun skippedAt(heard: Long): Long {
        while (pieces.isNotEmpty() && pieces.first().end <= heard) passed = pieces.removeFirst()
        val next = pieces.firstOrNull() ?: return passed.skipped
        val into = (heard - passed.end).coerceAtLeast(0L)
        return passed.skipped + (next.skipped - passed.skipped) * into / (next.end - passed.end)
    }
}

/**
 * Media3's own chain (silence skipping, then speed), then [sound], with one difference. Media3 counts skipped
 * silence as soon as it is processed, which is up to a buffer before it is heard, so the picture
 * runs off while the words before a pause are still playing. Here it counts when it is heard.
 *
 * With skipping off nothing is ever left out, and this is the same as Media3's.
 */
@OptIn(UnstableApi::class)
internal class HeardSilenceChain(sound: SoundProcessor) : AudioProcessorChain {
    private val silence = SilenceSkippingAudioProcessor()
    private val speed = SonicAudioProcessor()
    private val ledger = SkipLedger()
    private var sampleRate = 0
    private var skippedHeard = 0L

    // The sound engine last: silence is judged on the sound as recorded, and it moves no frame.
    private val processors = arrayOf(LedgerProcessor(), speed, sound)

    override fun getAudioProcessors(): Array<AudioProcessor> = processors

    override fun applyPlaybackParameters(playbackParameters: PlaybackParameters): PlaybackParameters {
        speed.setSpeed(playbackParameters.speed)
        speed.setPitch(playbackParameters.pitch)
        return playbackParameters
    }

    override fun applySkipSilenceEnabled(skipSilenceEnabled: Boolean): Boolean {
        silence.setEnabled(skipSilenceEnabled)
        return skipSilenceEnabled
    }

    /**
     * The sink asks this first and [getSkippedOutputFrameCount] right after. It does not ask while
     * sound from before a change of speed or skipping still plays; the last count holds until then.
     */
    override fun getMediaDuration(playoutDuration: Long): Long {
        val duration = if (speed.isActive) speed.getMediaDuration(playoutDuration) else playoutDuration
        skippedHeard = if (silence.isActive) ledger.skippedAt(duration * sampleRate / 1_000_000L) else 0L
        return duration
    }

    override fun getSkippedOutputFrameCount(): Long = skippedHeard

    /** The silence skipper, with what it lets through written down. */
    private inner class LedgerProcessor : AudioProcessor {
        private var bytesPerFrame = 1

        override fun configure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
            sampleRate = inputAudioFormat.sampleRate
            bytesPerFrame = inputAudioFormat.bytesPerFrame
            return silence.configure(inputAudioFormat)
        }

        override fun getOutput(): ByteBuffer = silence.output.also {
            if (it.hasRemaining()) ledger.add(it.remaining() / bytesPerFrame, silence.skippedFrames)
        }

        override fun flush(streamMetadata: AudioProcessor.StreamMetadata) {
            silence.flush(streamMetadata)
            ledger.clear()
        }

        override fun getDurationAfterProcessorApplied(durationUs: Long): Long =
            silence.getDurationAfterProcessorApplied(durationUs)

        override fun isActive(): Boolean = silence.isActive
        override fun queueInput(inputBuffer: ByteBuffer) = silence.queueInput(inputBuffer)
        override fun queueEndOfStream() = silence.queueEndOfStream()
        override fun isEnded(): Boolean = silence.isEnded
        override fun reset() = silence.reset()
    }
}
