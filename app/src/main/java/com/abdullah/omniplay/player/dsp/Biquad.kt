package com.abdullah.omniplay.player.dsp

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * A second order filter from the RBJ Audio EQ Cookbook, with its own memory for each channel.
 * The setters only write fields, so they are safe to call while processing.
 */
internal class Biquad {
    private var b0 = 1.0
    private var b1 = 0.0
    private var b2 = 0.0
    private var a1 = 0.0
    private var a2 = 0.0
    private val z1 = DoubleArray(MAX_CHANNELS)
    private val z2 = DoubleArray(MAX_CHANNELS)

    fun setPeaking(sampleRate: Int, frequency: Double, q: Double, gainDb: Double) {
        val w = omega(sampleRate, frequency)
        val alpha = sin(w) / (2 * q)
        val a = 10.0.pow(gainDb / 40)
        val c = -2 * cos(w)
        set(1 + alpha * a, c, 1 - alpha * a, 1 + alpha / a, c, 1 - alpha / a)
    }

    /** Shelf slope 1. [frequency] is where the gain is half of [gainDb]. */
    fun setLowShelf(sampleRate: Int, frequency: Double, gainDb: Double) =
        setShelf(sampleRate, frequency, gainDb, 1.0)

    /** Shelf slope 1. [frequency] is where the gain is half of [gainDb]. */
    fun setHighShelf(sampleRate: Int, frequency: Double, gainDb: Double) =
        setShelf(sampleRate, frequency, gainDb, -1.0)

    // The two shelves are mirror images: the sign of every (A - 1) and odd term flips.
    private fun setShelf(sampleRate: Int, frequency: Double, gainDb: Double, side: Double) {
        val w = omega(sampleRate, frequency)
        val a = 10.0.pow(gainDb / 40)
        val cs = side * cos(w)
        val k = 2 * sqrt(a) * sin(w) / sqrt(2.0)
        set(
            a * ((a + 1) - (a - 1) * cs + k),
            side * 2 * a * ((a - 1) - (a + 1) * cs),
            a * ((a + 1) - (a - 1) * cs - k),
            (a + 1) + (a - 1) * cs + k,
            side * -2 * ((a - 1) + (a + 1) * cs),
            (a + 1) + (a - 1) * cs - k,
        )
    }

    /** Butterworth high-pass. */
    fun setHighPass(sampleRate: Int, frequency: Double) {
        val w = omega(sampleRate, frequency)
        val alpha = sin(w) / sqrt(2.0)
        val c = cos(w)
        set((1 + c) / 2, -(1 + c), (1 + c) / 2, 1 + alpha, -2 * c, 1 - alpha)
    }

    /** Butterworth low-pass, unless [q] says otherwise: a steeper one is several with their own. */
    fun setLowPass(sampleRate: Int, frequency: Double, q: Double = sqrt(0.5)) {
        val w = omega(sampleRate, frequency)
        val alpha = sin(w) / (2 * q)
        val c = cos(w)
        set((1 - c) / 2, 1 - c, (1 - c) / 2, 1 + alpha, -2 * c, 1 - alpha)
    }

    private fun omega(sampleRate: Int, frequency: Double) = 2 * PI * frequency / sampleRate

    private fun set(nb0: Double, nb1: Double, nb2: Double, na0: Double, na1: Double, na2: Double) {
        b0 = nb0 / na0
        b1 = nb1 / na0
        b2 = nb2 / na0
        a1 = na1 / na0
        a2 = na2 / na0
    }

    fun process(channel: Int, x: Double): Double {
        val y = b0 * x + z1[channel]
        z1[channel] = b1 * x - a1 * y + z2[channel]
        z2[channel] = b2 * x - a2 * y
        return y
    }

    /** True once the memory holds nothing audible. */
    fun isQuiet(channels: Int): Boolean {
        for (c in 0 until channels) if (abs(z1[c]) > QUIET || abs(z2[c]) > QUIET) return false
        return true
    }

    /** Zeroes a memory that has decayed so far that arithmetic on it would turn slow. */
    fun flush(channels: Int) {
        for (c in 0 until channels) {
            if (abs(z1[c]) < DENORMAL_GUARD) z1[c] = 0.0
            if (abs(z2[c]) < DENORMAL_GUARD) z2[c] = 0.0
        }
    }

    fun clear() {
        z1.fill(0.0)
        z2.fill(0.0)
    }

    private companion object {
        const val QUIET = 1e-9
        const val DENORMAL_GUARD = 1e-20
    }
}
