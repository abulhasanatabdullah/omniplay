package com.abdullah.omniplay.player.dsp

import kotlin.math.abs
import kotlin.random.Random

internal const val RATE = 48_000

/** Interleaved noise at half scale, the same on every run, with a negative zero thrown in. */
internal fun noise(frames: Int, channels: Int, seed: Int = 1): FloatArray {
    val random = Random(seed)
    return FloatArray(frames * channels) { random.nextFloat() - 0.5f }.also { it[0] = -0f }
}

internal fun FloatArray.bits(): List<Int> = map { it.toRawBits() }

internal fun FloatArray.peak(): Float = maxOf { abs(it) }

/** The largest jump between neighbouring frames of one channel. */
internal fun FloatArray.largestStep(channel: Int, channels: Int): Float =
    (1 until size / channels).maxOf {
        abs(this[it * channels + channel] - this[(it - 1) * channels + channel])
    }
