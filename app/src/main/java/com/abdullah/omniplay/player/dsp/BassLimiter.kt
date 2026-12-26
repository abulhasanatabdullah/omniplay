package com.abdullah.omniplay.player.dsp

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log10

/**
 * Turns down only the low end when it gets too big, with a low shelf whose cut follows the level
 * below [SPLIT_HZ]. Voices and everything else above it keep their loudness, which a limiter over
 * the whole signal cannot do. What little is still over the ceiling is left to the [Limiter].
 */
internal class BassLimiter {
    /** False leaves the sound alone (after letting go of any cut). Audio thread only. */
    var active = false

    /** The gain still to come in the chain; the threshold is applied to the level after it. */
    var gainAhead = 1.0

    private val detector = Biquad()
    private val shelf = Biquad()
    private var sampleRate = 0
    private var channels = 0
    private var cutDb = 0.0
    private var holdLeft = 0

    fun configure(sampleRate: Int, channels: Int) {
        this.sampleRate = sampleRate
        this.channels = channels
        detector.setLowPass(sampleRate, SPLIT_HZ)
        reset()
    }

    fun reset() {
        detector.clear()
        shelf.clear()
        cutDb = 0.0
        holdLeft = 0
    }

    fun process(buffer: FloatArray, frames: Int) {
        if (channels == 0) return
        var start = 0
        while (start < frames) {
            val count = minOf(CONTROL_FRAMES, frames - start)
            follow(lowPeak(buffer, start, count), count)
            if (cutDb == 0.0 && shelf.isQuiet(channels)) {
                shelf.clear()
            } else {
                shelf.setLowShelf(sampleRate, SPLIT_HZ, cutDb)
                var i = start * channels
                repeat(count) {
                    for (c in 0 until channels) {
                        buffer[i] = shelf.process(c, buffer[i].toDouble()).toFloat()
                        i++
                    }
                }
                shelf.flush(channels)
            }
            start += count
        }
    }

    private fun lowPeak(buffer: FloatArray, start: Int, count: Int): Double {
        var peak = 0.0
        var i = start * channels
        repeat(count) {
            for (c in 0 until channels) peak = maxOf(peak, abs(detector.process(c, buffer[i++].toDouble())))
        }
        detector.flush(channels)
        return peak
    }

    private fun follow(peak: Double, count: Int) {
        val level = peak * gainAhead
        val wanted = if (active && level > THRESHOLD) {
            maxOf(-MAX_CUT_DB, 20 * log10(THRESHOLD / level))
        } else {
            0.0
        }
        val seconds = count.toDouble() / sampleRate
        if (wanted < cutDb) {
            cutDb += (wanted - cutDb) * (1 - exp(-seconds / ATTACK_SECONDS))
            holdLeft = (HOLD_SECONDS * sampleRate).toInt()
        } else if (wanted < cutDb + SAME_PEAK_DB && wanted < 0) {
            holdLeft = (HOLD_SECONDS * sampleRate).toInt()
        } else if (holdLeft > 0) {
            holdLeft -= count
        } else {
            cutDb += (wanted - cutDb) * (1 - exp(-seconds / RELEASE_SECONDS))
            if (cutDb > -SETTLED_DB) cutDb = 0.0
        }
    }

    companion object {
        const val SPLIT_HZ = 200.0
        private val THRESHOLD = dbToGain(-3.0)
        private const val MAX_CUT_DB = 18.0
        private const val ATTACK_SECONDS = 0.005
        private const val HOLD_SECONDS = 0.06
        private const val RELEASE_SECONDS = 0.25
        private const val SAME_PEAK_DB = 0.3
        private const val SETTLED_DB = 0.01
    }
}
