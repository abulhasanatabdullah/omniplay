package com.abdullah.omniplay.player.dsp

/** Ten peaking filters an octave apart. Bands too high for the sample rate do nothing. */
class Equaliser : DspStage {
    private val bands = Array(FREQUENCIES.size) { index ->
        FilterBand(FREQUENCIES[index]) { filter, rate, frequency, gain ->
            filter.setPeaking(rate, frequency, Q, gain)
        }
    }

    /** Counts the changes of setting, for [Headroom]. */
    @Volatile internal var revision = 0
        private set

    /** [band] indexes [FREQUENCIES]. May be called from any thread. */
    fun setBandGain(band: Int, gainDb: Float) {
        val gain = cleanDb(gainDb, -MAX_GAIN_DB..MAX_GAIN_DB)
        if (gain == bands[band].gain.target) return
        bands[band].gain.target = gain
        revision++
    }

    override fun configure(sampleRate: Int, channels: Int) {
        requireFormat(sampleRate, channels)
        for (band in bands) band.configure(sampleRate, channels)
    }

    override fun reset() {
        for (band in bands) band.reset()
    }

    override fun process(buffer: FloatArray, frames: Int) {
        for (band in bands) band.process(buffer, frames)
    }

    companion object {
        /** Centre frequencies in Hz. */
        val FREQUENCIES: List<Double> =
            listOf(31.25, 62.5, 125.0, 250.0, 500.0, 1000.0, 2000.0, 4000.0, 8000.0, 16000.0)
        const val MAX_GAIN_DB = 12f
        private const val Q = 1.414
    }
}
