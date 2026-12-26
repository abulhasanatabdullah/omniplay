package com.abdullah.omniplay.player.dsp

/** How long a parameter takes to move by 1.0, so that a change made while audio plays does not click. */
internal const val RAMP_SECONDS = 0.02f

/** One linear step from [current] towards [target]; lands on [target] exactly. */
internal fun approach(current: Float, target: Float, step: Float): Float = when {
    current < target -> minOf(current + step, target)
    current > target -> maxOf(current - step, target)
    else -> target
}
