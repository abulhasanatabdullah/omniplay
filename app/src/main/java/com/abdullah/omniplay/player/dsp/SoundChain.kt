package com.abdullah.omniplay.player.dsp

/**
 * The whole sound engine: equaliser, bass, treble, any [effects], preamp with headroom, limiter.
 *
 * With every setting at zero, and effects that leave the samples alone, the output is the input
 * bit for bit, [latencyFrames] later. As soon as anything changes the sound, peaks are held
 * under [Limiter.CEILING_DB].
 */
class SoundChain(effects: List<DspStage> = emptyList()) : DspStage {
    val equaliser = Equaliser()
    val bass = BassBoost()
    val treble = TrebleShelf()
    val headroom = Headroom()
    private val limiter = Limiter()

    private val shaping: Array<DspStage> =
        (listOf(equaliser, bass, treble) + effects + headroom).toTypedArray()
    private var channels = 0
    private var revision = 0
    private var work = FloatArray(0)

    val latencyFrames: Int get() = limiter.latencyFrames

    override fun configure(sampleRate: Int, channels: Int) {
        requireFormat(sampleRate, channels)
        this.channels = channels
        work = FloatArray(BLOCK_FRAMES * channels)
        for (stage in shaping) stage.configure(sampleRate, channels)
        limiter.configure(sampleRate, channels)
    }

    override fun reset() {
        for (stage in shaping) stage.reset()
        limiter.reset()
    }

    override fun process(buffer: FloatArray, frames: Int) {
        if (channels == 0) return
        val now = equaliser.revision + bass.revision + treble.revision
        if (now != revision) {
            revision = now
            headroom.settingsChanged()
        }
        var start = 0
        while (start < frames) {
            val count = minOf(BLOCK_FRAMES, frames - start)
            val offset = start * channels
            val size = count * channels
            for (i in 0 until size) {
                // One bad sample would stay in a filter's memory for ever.
                val x = buffer[offset + i]
                if (!(x - x == 0f)) buffer[offset + i] = 0f
                work[i] = buffer[offset + i]
            }
            for (stage in shaping) stage.process(work, count)
            var changed = false
            for (i in 0 until size) if (work[i] != buffer[offset + i]) {
                changed = true
                break
            }
            limiter.processed = changed
            limiter.process(work, count)
            work.copyInto(buffer, offset, 0, size)
            start += count
        }
    }

    private companion object {
        const val BLOCK_FRAMES = 256
    }
}
