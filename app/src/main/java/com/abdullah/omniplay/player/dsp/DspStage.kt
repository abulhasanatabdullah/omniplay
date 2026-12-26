package com.abdullah.omniplay.player.dsp

/**
 * One step of the app's own sound processing. Samples are interleaved floats, nominally in -1..1,
 * changed in place, with as many frames out as in.
 *
 * [configure] may allocate and must be called before [process]; [process] and [reset] belong to
 * the audio thread, and [process] does not allocate.
 */
interface DspStage {
    fun configure(sampleRate: Int, channels: Int)

    /** Forgets past audio (a seek, a new file). Settings stay. */
    fun reset()

    fun process(buffer: FloatArray, frames: Int)
}

internal const val MAX_CHANNELS = 8

internal fun requireFormat(sampleRate: Int, channels: Int) {
    require(sampleRate > 0) { "sample rate $sampleRate" }
    require(channels in 1..MAX_CHANNELS) { "channel count $channels" }
}
