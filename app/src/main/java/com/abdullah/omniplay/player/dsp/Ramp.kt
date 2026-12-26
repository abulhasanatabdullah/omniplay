package com.abdullah.omniplay.player.dsp

/**
 * A setting that moves towards its target at a fixed rate, so a change never clicks. [target] may
 * be written from any thread; everything else belongs to the audio thread.
 */
internal class Ramp(initial: Double, private val unitsPerSecond: Double) {
    @Volatile var target: Double = initial
    var value: Double = initial
        private set

    /** Moves on by [seconds]; true if [value] changed. */
    fun advance(seconds: Double): Boolean {
        val goal = target
        if (value == goal) return false
        val step = unitsPerSecond * seconds
        value = if (goal > value) minOf(goal, value + step) else maxOf(goal, value - step)
        return true
    }

    fun snap() {
        value = target
    }
}

/** Frames between two updates of filter coefficients while a setting is moving. */
internal const val CONTROL_FRAMES = 32

internal const val GAIN_DB_PER_SECOND = 400.0

/** [value] limited to [range]; anything that is not a number counts as zero. */
internal fun cleanDb(value: Float, range: ClosedFloatingPointRange<Float>): Double =
    (if (value.isNaN()) 0f else value).coerceIn(range).toDouble()
