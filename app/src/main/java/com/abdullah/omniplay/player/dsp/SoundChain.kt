package com.abdullah.omniplay.player.dsp

import kotlin.math.abs

/**
 * The whole sound engine: equaliser, bass, punch, treble, any [effects], a limiter for the low
 * end alone, preamp with headroom, volume boost, limiter.
 *
 * With every setting at zero, and effects that leave the samples alone, the output is the input
 * bit for bit, [latencyFrames] later. As soon as anything changes the sound, peaks are held
 * under [Limiter.CEILING_DB].
 */
class SoundChain(effects: List<DspStage> = emptyList()) : DspStage {
    val equaliser = Equaliser()
    val bass = BassBoost()
    val punch = Punch()
    val treble = TrebleShelf()
    val headroom = Headroom()
    val boost = Boost()
    private val limiter = Limiter()
    private val bassLimiter = BassLimiter()

    private val shaping: Array<DspStage> =
        (listOf(equaliser, bass, punch, treble) + effects).toTypedArray()
    private var channels = 0
    private var revision = 0
    private var work = FloatArray(0)

    val latencyFrames: Int get() = limiter.latencyFrames

    override fun configure(sampleRate: Int, channels: Int) {
        requireFormat(sampleRate, channels)
        this.channels = channels
        work = FloatArray(BLOCK_FRAMES * channels)
        for (stage in shaping) stage.configure(sampleRate, channels)
        bassLimiter.configure(sampleRate, channels)
        headroom.configure(sampleRate, channels)
        boost.configure(sampleRate, channels)
        limiter.configure(sampleRate, channels)
    }

    override fun reset() {
        for (stage in shaping) stage.reset()
        bassLimiter.reset()
        headroom.reset()
        boost.reset()
        limiter.reset()
    }

    override fun process(buffer: FloatArray, frames: Int) {
        if (channels == 0) return
        val now = equaliser.revision + bass.revision + punch.revision + treble.revision
        if (now != revision) {
            revision = now
            headroom.settingsChanged()
        }
        var start = 0
        while (start < frames) {
            val count = minOf(BLOCK_FRAMES, frames - start)
            val offset = start * channels
            val size = count * channels
            // One bad sample would stay in a filter's memory for ever.
            sanitise(buffer, offset, size)
            buffer.copyInto(work, 0, offset, offset + size)
            for (stage in shaping) stage.process(work, count)
            sanitise(work, 0, size)
            bassLimiter.gainAhead = headroom.preampTarget * boost.target
            bassLimiter.active = differs(buffer, offset, size) || bassLimiter.gainAhead != 1.0
            bassLimiter.process(work, count)
            headroom.process(work, count)
            boost.process(work, count)
            limiter.processed = differs(buffer, offset, size)
            limiter.process(work, count)
            work.copyInto(buffer, offset, 0, size)
            start += count
        }
    }

    private fun sanitise(samples: FloatArray, offset: Int, size: Int) {
        for (i in offset until offset + size) {
            // False for NaN too.
            if (!(abs(samples[i]) < ABSURD)) samples[i] = 0f
        }
    }

    private fun differs(buffer: FloatArray, offset: Int, size: Int): Boolean {
        for (i in 0 until size) if (work[i] != buffer[offset + i]) return true
        return false
    }

    private companion object {
        const val ABSURD = 1e6f
        const val BLOCK_FRAMES = 256
    }
}
