package com.abdullah.omniplay.player.dsp

import kotlin.math.abs
import kotlin.math.exp

/**
 * Psychoacoustic bass: adds the second and third harmonics of the low end, from which the ear
 * infers a bass note a small speaker cannot play, and which give a big one more weight. The
 * recording itself stays; the harmonics go on top.
 *
 * Only what is below [SPLIT_HZ] drives it, so voices neither set its level nor are distorted by it.
 * The harmonics follow the level of the bass, quiet or loud. Peaks grow, which is left to the
 * stages after it in [SoundChain]. At amount 0 the samples are not touched.
 */
class Punch : DspStage {
    private val amount = Ramp(0.0, AMOUNT_PER_SECOND)
    // Two in a row, for a split steep enough to keep voices out.
    private val split = Biquad()
    private val splitAgain = Biquad()
    // Takes away the offset the shaping makes and what is left of the fundamental.
    private val floor = Biquad()
    private val ceiling = Biquad()
    private val envelope = DoubleArray(MAX_CHANNELS)
    private var sampleRate = 0
    private var channels = 0
    private var release = 0.0

    /** Counts the changes of setting, for [Headroom]. */
    @Volatile internal var revision = 0
        private set

    /** 0 (off) to 1. May be called from any thread. */
    fun setAmount(value: Float) {
        val clean = cleanDb(value, 0f..1f)
        if (clean == amount.target) return
        amount.target = clean
        revision++
    }

    override fun configure(sampleRate: Int, channels: Int) {
        requireFormat(sampleRate, channels)
        this.sampleRate = sampleRate
        this.channels = channels
        split.setLowPass(sampleRate, SPLIT_HZ)
        splitAgain.setLowPass(sampleRate, SPLIT_HZ)
        floor.setHighPass(sampleRate, FLOOR_HZ)
        ceiling.setLowPass(sampleRate, CEILING_HZ)
        release = exp(-1 / (RELEASE_SECONDS * sampleRate))
        reset()
    }

    override fun reset() {
        amount.snap()
        forget()
    }

    private fun forget() {
        split.clear()
        splitAgain.clear()
        floor.clear()
        ceiling.clear()
        envelope.fill(0.0)
    }

    override fun process(buffer: FloatArray, frames: Int) {
        if (channels == 0) return
        if (amount.value == 0.0 && amount.target == 0.0) {
            forget()
            return
        }
        var i = 0
        repeat(frames) {
            amount.advance(1.0 / sampleRate)
            val mix = amount.value
            for (c in 0 until channels) {
                val low = splitAgain.process(c, split.process(c, buffer[i].toDouble()))
                val harmonics = ceiling.process(c, floor.process(c, shape(c, low)))
                buffer[i] = (buffer[i] + mix * harmonics).toFloat()
                i++
            }
        }
        split.flush(channels)
        splitAgain.flush(channels)
        floor.flush(channels)
        ceiling.flush(channels)
    }

    /**
     * Chebyshev polynomials of the sample measured against its envelope: a steady sine comes out
     * as exactly its second and third harmonic, at its own level times their weights.
     */
    private fun shape(channel: Int, x: Double): Double {
        var level = maxOf(abs(x), envelope[channel] * release)
        if (level < SILENT) level = 0.0
        envelope[channel] = level
        if (level == 0.0) return 0.0
        val u = x / level
        return level * (SECOND * (2 * u * u - 1) + THIRD * (4 * u * u - 3) * u)
    }

    companion object {
        const val SPLIT_HZ = 120.0
        private const val FLOOR_HZ = 70.0
        private const val CEILING_HZ = 600.0
        private const val SECOND = 0.6
        private const val THIRD = 0.4
        private const val RELEASE_SECONDS = 0.1
        private const val AMOUNT_PER_SECOND = 20.0
        private const val SILENT = 1e-9
    }
}
