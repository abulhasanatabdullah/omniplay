package com.abdullah.omniplay.player.dsp

import kotlin.math.abs

/**
 * A Schroeder/Moorer reverb in the Freeverb arrangement: per side, eight parallel combs with a
 * low-pass in the feedback path, followed by four all-pass filters. The right side's delays are a
 * little longer than the left's, which is what makes the tail wide.
 *
 * It works on mono, or on the first two channels (front left and right) of anything wider; the
 * other channels are not touched.
 *
 * The output is not clamped. Ordinary loud input stays under full scale, but a signal that sits on
 * a resonance or is already at full scale can pass it, which is for the headroom and limiter that
 * follow this stage to deal with.
 *
 * [preset] and [amount] may be set from any thread. [configure],
 * [reset] and [process] belong to the audio thread.
 *
 * Both rooms use the same delay lines and differ only in decay and damping, so changing between
 * them while audio plays is a ramp and not a jump.
 */
class Reverb : DspStage {

    enum class Preset(internal val feedback: Float, internal val damping: Float) {
        OFF(0f, 0f),
        ROOM(feedback = 0.72f, damping = 0.4f),
        HALL(feedback = 0.87f, damping = 0.25f),
    }

    @Volatile
    var preset: Preset = Preset.OFF

    /** How much reverb, 0..1. Values outside are clamped; NaN is ignored. */
    @Volatile
    var amount: Float = 0f
        set(value) {
            if (!value.isNaN()) field = value.coerceIn(0f, 1f)
        }

    private var channels = 0
    private var step = 0f
    private var left: Side? = null
    private var right: Side? = null

    // Where the ramps are now.
    private var level = 0f
    private var feedback = 0f
    private var damping = 0f

    /** Whether the delay lines hold anything that has to be cleared. */
    private var ringing = false

    override fun configure(sampleRate: Int, channels: Int) {
        require(sampleRate > 0 && channels > 0) { "bad format: $sampleRate Hz, $channels channels" }
        this.channels = channels
        step = 1f / (sampleRate * RAMP_SECONDS)
        left = Side(sampleRate, 0)
        right = if (channels >= 2) Side(sampleRate, STEREO_SPREAD) else null
        ringing = false
        reset()
    }

    /** Drops the tail, for a seek or a new file, and applies the parameters without a ramp. */
    override fun reset() {
        clear()
        val preset = preset
        level = if (preset == Preset.OFF) 0f else amount
        feedback = preset.feedback
        damping = preset.damping
    }

    override fun process(buffer: FloatArray, frames: Int) {
        val left = left ?: return
        val right = right
        val preset = preset
        val target = if (preset == Preset.OFF) 0f else amount

        if (level == 0f) {
            if (target == 0f) {
                // Silent: leave the audio alone, and do not keep a tail to replay later.
                clear()
                return
            }
            feedback = preset.feedback
            damping = preset.damping
        }
        ringing = true

        // While fading out to OFF the room keeps its own decay.
        val targetFeedback = if (preset == Preset.OFF) feedback else preset.feedback
        val targetDamping = if (preset == Preset.OFF) damping else preset.damping
        val stride = channels

        var index = 0
        repeat(frames) {
            level = approach(level, target, step)
            feedback = approach(feedback, targetFeedback, step)
            damping = approach(damping, targetDamping, step)
            val dry = 1f - DRY_CUT * level
            val wet = WET_GAIN * level

            val l = finiteOrZero(buffer[index])
            val r = if (right != null) finiteOrZero(buffer[index + 1]) else l
            val input = finiteOrZero((l + r) * INPUT_GAIN)

            buffer[index] = l * dry + left.next(input, feedback, damping) * wet
            if (right != null) {
                buffer[index + 1] = r * dry + right.next(input, feedback, damping) * wet
            }
            index += stride
        }
        // A fade-out that ended in this block: drop the tail now, before the level can rise again.
        if (level == 0f && target == 0f) clear()
    }

    private fun clear() {
        if (!ringing) return
        left?.clear()
        right?.clear()
        ringing = false
    }

    /** The filters of one output channel. */
    private class Side(sampleRate: Int, spread: Int) {
        private val combs = Array(COMB_DELAYS.size) { Comb(scaled(COMB_DELAYS[it] + spread, sampleRate)) }
        private val allPasses =
            Array(ALL_PASS_DELAYS.size) { AllPass(scaled(ALL_PASS_DELAYS[it] + spread, sampleRate)) }

        fun next(input: Float, feedback: Float, damping: Float): Float {
            var out = 0f
            for (comb in combs) out += comb.next(input, feedback, damping)
            for (allPass in allPasses) out = allPass.next(out)
            return out
        }

        fun clear() {
            for (comb in combs) comb.clear()
            for (allPass in allPasses) allPass.clear()
        }
    }

    private class Comb(length: Int) {
        private val line = FloatArray(length)
        private var position = 0
        private var lowPass = 0f

        fun next(input: Float, feedback: Float, damping: Float): Float {
            val out = line[position]
            lowPass = flush(out + (lowPass - out) * damping)
            line[position] = input + lowPass * feedback
            if (++position == line.size) position = 0
            return out
        }

        fun clear() {
            line.fill(0f)
            lowPass = 0f
            position = 0
        }
    }

    private class AllPass(length: Int) {
        private val line = FloatArray(length)
        private var position = 0

        fun next(input: Float): Float {
            val delayed = line[position]
            val stored = flush(input + delayed * ALL_PASS_FEEDBACK)
            line[position] = stored
            if (++position == line.size) position = 0
            // Unity gain at every frequency: it smears the echoes without boosting any of them.
            return delayed - stored * ALL_PASS_FEEDBACK
        }

        fun clear() {
            line.fill(0f)
            position = 0
        }
    }

    private companion object {
        /** Delays in samples at [REFERENCE_RATE], chosen apart from each other so echoes do not pile up. */
        val COMB_DELAYS = intArrayOf(1117, 1187, 1277, 1361, 1423, 1493, 1559, 1613)
        val ALL_PASS_DELAYS = intArrayOf(557, 443, 337, 227)
        const val REFERENCE_RATE = 44_100
        const val STEREO_SPREAD = 23
        const val ALL_PASS_FEEDBACK = 0.5f

        /** Eight resonating combs add up to a lot of gain, so they are fed quietly. */
        const val INPUT_GAIN = 0.015f
        const val WET_GAIN = 1.8f

        /** The dry signal gives way a little as the reverb rises, to leave it headroom. */
        const val DRY_CUT = 0.4f

        fun scaled(delay: Int, sampleRate: Int): Int =
            (delay.toLong() * sampleRate / REFERENCE_RATE).toInt().coerceAtLeast(1)

        /** A tail decaying towards zero would otherwise end in denormals, which are slow. */
        fun flush(value: Float): Float = if (abs(value) < 1e-15f) 0f else value

        /** One NaN or infinity in a feedback loop would stay there until the next [reset]. */
        fun finiteOrZero(value: Float): Float = if (value.isFinite()) value else 0f
    }
}
