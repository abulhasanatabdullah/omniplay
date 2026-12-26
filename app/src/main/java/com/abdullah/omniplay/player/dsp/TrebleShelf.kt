package com.abdullah.omniplay.player.dsp

/** A high shelf that is half way at [CORNER_HZ]. */
class TrebleShelf : DspStage {
    private val shelf = FilterBand(CORNER_HZ) { filter, rate, frequency, gain ->
        filter.setHighShelf(rate, frequency, gain)
    }

    /** Counts the changes of setting, for [Headroom]. */
    @Volatile internal var revision = 0
        private set

    /** May be called from any thread. */
    fun setGain(gainDb: Float) {
        val gain = cleanDb(gainDb, -MAX_GAIN_DB..MAX_GAIN_DB)
        if (gain == shelf.gain.target) return
        shelf.gain.target = gain
        revision++
    }

    override fun configure(sampleRate: Int, channels: Int) {
        requireFormat(sampleRate, channels)
        shelf.configure(sampleRate, channels)
    }

    override fun reset() = shelf.reset()

    override fun process(buffer: FloatArray, frames: Int) = shelf.process(buffer, frames)

    companion object {
        const val CORNER_HZ = 6000.0
        const val MAX_GAIN_DB = 12f
    }
}
