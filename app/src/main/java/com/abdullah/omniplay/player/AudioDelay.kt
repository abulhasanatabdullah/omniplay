package com.abdullah.omniplay.player

import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink

/** The most the sound can be moved, either way. */
const val MAX_AUDIO_DELAY_MS = 5_000L

/** Size of one step of the delay buttons. */
const val AUDIO_DELAY_STEP_MS = 50L

/** [delayMs] kept within what can be set. */
internal fun limitAudioDelay(delayMs: Long): Long = delayMs.coerceIn(-MAX_AUDIO_DELAY_MS, MAX_AUDIO_DELAY_MS)

/**
 * How much later (positive) or earlier (negative) Media3 plays the sound, in ms. Written on the
 * main thread, read on the playback thread.
 *
 * Media3 has no such setting. Its picture follows the sound's clock, though, and that clock is the
 * position [DelayedAudioSink] reports: told a position further on, the picture runs ahead of the
 * sound, which is the same as the sound being late.
 */
object AudioDelay {
    @Volatile
    var ms: Long = 0L
}

@OptIn(UnstableApi::class)
internal class DelayedAudioSink(sink: AudioSink) : ForwardingAudioSink(sink) {
    override fun getCurrentPositionUs(sourceEnded: Boolean): Long {
        val position = super.getCurrentPositionUs(sourceEnded)
        return if (position == AudioSink.CURRENT_POSITION_NOT_SET) position else position + AudioDelay.ms * 1000L
    }
}
