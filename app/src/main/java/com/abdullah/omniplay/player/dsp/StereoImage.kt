package com.abdullah.omniplay.player.dsp

/**
 * Stereo width (mid/side) and left/right balance. Only two-channel audio is changed; any other
 * channel count passes through. [width] and [balance] may be set from any thread. [configure],
 * [reset] and [process] belong to the audio thread.
 */
class StereoImage : DspStage {

    /** 0 is mono, 1 leaves the recording as it is, 2 doubles the side signal. NaN is ignored. */
    @Volatile
    var width: Float = 1f
        set(value) {
            if (!value.isNaN()) field = value.coerceIn(0f, 2f)
        }

    /** -1 is left only, 0 centre, 1 right only. The far side is turned down; nothing is boosted. */
    @Volatile
    var balance: Float = 0f
        set(value) {
            if (!value.isNaN()) field = value.coerceIn(-1f, 1f)
        }

    private var channels = 0
    private var step = 0f

    // Where the ramps are now.
    private var currentWidth = 1f
    private var currentBalance = 0f

    override fun configure(sampleRate: Int, channels: Int) {
        require(sampleRate > 0 && channels > 0) { "bad format: $sampleRate Hz, $channels channels" }
        this.channels = channels
        step = 1f / (sampleRate * RAMP_SECONDS)
        reset()
    }

    /** Applies the parameters without a ramp. */
    override fun reset() {
        currentWidth = width
        currentBalance = balance
    }

    override fun process(buffer: FloatArray, frames: Int) {
        if (channels != 2) return
        val targetWidth = width
        val targetBalance = balance
        if (currentWidth == 1f && targetWidth == 1f && currentBalance == 0f && targetBalance == 0f) return

        for (frame in 0 until frames) {
            currentWidth = approach(currentWidth, targetWidth, step)
            currentBalance = approach(currentBalance, targetBalance, step)
            val index = frame * 2
            val l = buffer[index]
            val r = buffer[index + 1]
            // mid + side * width, written as a change to the input so width 1 adds exactly nothing.
            val widen = (l - r) * 0.5f * (currentWidth - 1f)
            val leftGain = 1f - maxOf(currentBalance, 0f)
            val rightGain = 1f + minOf(currentBalance, 0f)
            buffer[index] = ((l + widen) * leftGain).coerceIn(-1f, 1f)
            buffer[index + 1] = ((r - widen) * rightGain).coerceIn(-1f, 1f)
        }
    }
}
