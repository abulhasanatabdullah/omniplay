package com.abdullah.omniplay.player.dsp

/** How a [FilterBand] turns its settings into coefficients. An interface, so nothing is boxed. */
internal fun interface FilterShape {
    fun apply(filter: Biquad, sampleRate: Int, frequency: Double, gainDb: Double)
}

/**
 * One filter whose gain (and optionally frequency) can change while audio runs. At 0 dB, once its
 * memory has died away, it leaves the samples untouched.
 */
internal class FilterBand(
    initialFrequency: Double,
    private val shape: FilterShape,
) {
    val gain = Ramp(0.0, GAIN_DB_PER_SECOND)
    val frequency = Ramp(initialFrequency, FREQUENCY_HZ_PER_SECOND)
    private val filter = Biquad()
    private var sampleRate = 0
    private var channels = 0

    fun configure(sampleRate: Int, channels: Int) {
        this.sampleRate = sampleRate
        this.channels = channels
        reset()
    }

    fun reset() {
        gain.snap()
        frequency.snap()
        filter.clear()
        if (sampleRate > 0) update()
    }

    private fun update() {
        // A band the sample rate cannot carry is held flat.
        val usable = frequency.value < sampleRate * HIGHEST_FRACTION
        shape.apply(
            filter,
            sampleRate,
            if (usable) frequency.value else sampleRate * HIGHEST_FRACTION,
            if (usable) gain.value else 0.0,
        )
    }

    fun process(buffer: FloatArray, frames: Int) {
        if (channels == 0) return
        var start = 0
        while (start < frames) {
            val count = minOf(CONTROL_FRAMES, frames - start)
            val seconds = count.toDouble() / sampleRate
            val gainMoved = gain.advance(seconds)
            val frequencyMoved = frequency.advance(seconds)
            if (gainMoved || frequencyMoved) update()
            if (gain.value == 0.0 && filter.isQuiet(channels)) {
                filter.clear()
            } else {
                var i = start * channels
                repeat(count) {
                    for (c in 0 until channels) {
                        buffer[i] = filter.process(c, buffer[i].toDouble()).toFloat()
                        i++
                    }
                }
            }
            filter.flush(channels)
            start += count
        }
    }

    private companion object {
        const val FREQUENCY_HZ_PER_SECOND = 1500.0
        const val HIGHEST_FRACTION = 0.45
    }
}
