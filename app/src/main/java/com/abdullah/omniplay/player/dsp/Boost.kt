package com.abdullah.omniplay.player.dsp

/**
 * The volume above the phone's maximum. It comes after [Headroom], which would otherwise take back
 * part of what was asked for, and before the limiter, which keeps the peaks from clipping.
 */
class Boost : DspStage {
    private val gain = Ramp(0.0, GAIN_DB_PER_SECOND)
    private var factor = 1f
    private var sampleRate = 0
    private var channels = 0

    /** The boost as a factor, where it is heading. */
    internal val target: Double get() = dbToGain(gain.target)

    /** 0 to [MAX_GAIN_DB]. May be called from any thread. */
    fun setGain(gainDb: Float) {
        gain.target = cleanDb(gainDb, 0f..MAX_GAIN_DB)
    }

    override fun configure(sampleRate: Int, channels: Int) {
        requireFormat(sampleRate, channels)
        this.sampleRate = sampleRate
        this.channels = channels
        reset()
    }

    override fun reset() {
        gain.snap()
        factor = dbToGain(gain.value).toFloat()
    }

    override fun process(buffer: FloatArray, frames: Int) {
        if (channels == 0) return
        var i = 0
        repeat(frames) {
            if (gain.advance(1.0 / sampleRate)) factor = dbToGain(gain.value).toFloat()
            if (factor != 1f) for (c in 0 until channels) buffer[i + c] *= factor
            i += channels
        }
    }

    companion object {
        /** Twice the signal, which is what "200%" means. */
        const val MAX_GAIN_DB = 6f
    }
}
