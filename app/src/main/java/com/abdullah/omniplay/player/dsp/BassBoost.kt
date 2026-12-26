package com.abdullah.omniplay.player.dsp

/** Where the bass boost reaches half of its gain. */
enum class BassCorner(val frequency: Double) { LOW(50.0), MEDIUM(80.0), HIGH(120.0) }

/**
 * A low shelf, with a high-pass near 25 Hz while it is in use so that the boost is not spent on
 * movement nobody hears but which a speaker still has to make.
 */
class BassBoost : DspStage {
    private val shelf = FilterBand(BassCorner.MEDIUM.frequency) { filter, rate, frequency, gain ->
        filter.setLowShelf(rate, frequency, gain)
    }
    private val highPass = Biquad()
    private val highPassMix = Ramp(0.0, MIX_PER_SECOND)
    private var sampleRate = 0
    private var channels = 0

    /** Counts the changes of setting, for [Headroom]. */
    @Volatile internal var revision = 0
        private set

    /** 0 to [MAX_GAIN_DB]. May be called from any thread. */
    fun setGain(gainDb: Float) {
        val gain = cleanDb(gainDb, 0f..MAX_GAIN_DB)
        if (gain == shelf.gain.target) return
        shelf.gain.target = gain
        highPassMix.target = if (gain > 0) 1.0 else 0.0
        revision++
    }

    /** May be called from any thread. */
    fun setCorner(corner: BassCorner) {
        if (corner.frequency == shelf.frequency.target) return
        shelf.frequency.target = corner.frequency
        revision++
    }

    override fun configure(sampleRate: Int, channels: Int) {
        requireFormat(sampleRate, channels)
        this.sampleRate = sampleRate
        this.channels = channels
        shelf.configure(sampleRate, channels)
        highPass.setHighPass(sampleRate, SUBSONIC_HZ)
        reset()
    }

    override fun reset() {
        shelf.reset()
        highPassMix.snap()
        highPass.clear()
    }

    override fun process(buffer: FloatArray, frames: Int) {
        if (channels == 0) return
        var i = 0
        repeat(frames) {
            highPassMix.advance(1.0 / sampleRate)
            val mix = highPassMix.value
            if (mix > 0) {
                for (c in 0 until channels) {
                    val x = buffer[i + c].toDouble()
                    buffer[i + c] = (x + mix * (highPass.process(c, x) - x)).toFloat()
                }
            } else {
                highPass.clear()
            }
            i += channels
        }
        highPass.flush(channels)
        shelf.process(buffer, frames)
    }

    companion object {
        const val MAX_GAIN_DB = 12f
        const val SUBSONIC_HZ = 25.0
        private const val MIX_PER_SECOND = 20.0
    }
}
