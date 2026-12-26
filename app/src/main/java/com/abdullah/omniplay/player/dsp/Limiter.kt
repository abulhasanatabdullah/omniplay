package com.abdullah.omniplay.player.dsp

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt

/**
 * A look-ahead peak limiter with one gain for all channels, so the stereo picture does not move.
 * The sound is delayed by [latencyFrames]; in that time the gain slides down to what the coming
 * peak needs, stays there long enough not to follow the waveform of a low note, then recovers
 * smoothly. No sample leaves above the ceiling.
 */
class Limiter : DspStage {
    /**
     * False lets the full range through (ceiling 0 dB), so that untouched audio stays
     * bit for bit what it was. Audio thread only.
     */
    internal var processed = true

    /** The delay in frames, known after [configure]. */
    var latencyFrames = 0
        private set

    private var channels = 0
    private var delay = FloatArray(0)

    // The smallest gain needed by any frame of the last latencyFrames + 1, kept as a queue of
    // rising values: only a later, smaller value can ever replace an earlier one.
    private var minValues = DoubleArray(0)
    private var minTimes = LongArray(0)
    private var minHead = 0
    private var minSize = 0

    // The last latencyFrames gains; their average is what is applied, which makes the slide down.
    private var smooth = DoubleArray(0)
    private var smoothSum = 0.0
    private var reduced = 0

    private var time = 0L
    private var delayAt = 0
    private var held = 1.0
    private var holdLeft = 0
    private var holdFrames = 0
    private var release = 1.0

    override fun configure(sampleRate: Int, channels: Int) {
        requireFormat(sampleRate, channels)
        this.channels = channels
        latencyFrames = maxOf(1, (LOOK_AHEAD_SECONDS * sampleRate).roundToInt())
        delay = FloatArray(latencyFrames * channels)
        minValues = DoubleArray(latencyFrames + 1)
        minTimes = LongArray(latencyFrames + 1)
        smooth = DoubleArray(latencyFrames)
        holdFrames = (HOLD_SECONDS * sampleRate).toInt()
        release = 1 - exp(-1 / (RELEASE_SECONDS * sampleRate))
        reset()
    }

    override fun reset() {
        delay.fill(0f)
        smooth.fill(1.0)
        smoothSum = smooth.size.toDouble()
        reduced = 0
        minHead = 0
        minSize = 0
        time = 0
        delayAt = 0
        held = 1.0
        holdLeft = 0
    }

    override fun process(buffer: FloatArray, frames: Int) {
        if (channels == 0) return
        val ceiling = if (processed) CEILING else 1f
        var i = 0
        repeat(frames) {
            var peak = 0f
            for (c in 0 until channels) peak = maxOf(peak, abs(buffer[i + c]))
            val needed = if (peak > ceiling) ceiling.toDouble() / peak else 1.0
            val target = follow(smallest(needed))

            val slot = delayAt
            if (smooth[slot] < 1.0) reduced--
            if (target < 1.0) reduced++
            smoothSum += target - smooth[slot]
            smooth[slot] = target
            // Exactly one when nothing is being limited, whatever rounding the sum has picked up.
            val gain = if (reduced == 0) {
                smoothSum = latencyFrames.toDouble()
                1f
            } else {
                (smoothSum / latencyFrames).toFloat()
            }

            val base = slot * channels
            for (c in 0 until channels) {
                val out = delay[base + c]
                delay[base + c] = buffer[i + c]
                // The clamp only catches rounding, and the few frames buffered when the ceiling drops.
                buffer[i + c] = if (gain == 1f) out else (out * gain).coerceIn(-ceiling, ceiling)
            }
            delayAt = if (slot + 1 == latencyFrames) 0 else slot + 1
            time++
            i += channels
        }
    }

    private fun smallest(value: Double): Double {
        val capacity = minValues.size
        if (minSize > 0 && minTimes[minHead] < time - latencyFrames) {
            minHead = (minHead + 1) % capacity
            minSize--
        }
        while (minSize > 0 && minValues[(minHead + minSize - 1) % capacity] >= value) minSize--
        val tail = (minHead + minSize) % capacity
        minValues[tail] = value
        minTimes[tail] = time
        minSize++
        return minValues[minHead]
    }

    /** Down at once, then hold, then recover; never above [needed]. */
    private fun follow(needed: Double): Double {
        if (needed < 1.0 && needed <= held) {
            held = needed
            holdLeft = holdFrames
        } else if (holdLeft > 0) {
            holdLeft--
        } else {
            held = minOf(needed, held + (1 - held) * release)
            if (held > SETTLED) held = minOf(needed, 1.0)
        }
        return held
    }

    companion object {
        const val CEILING_DB = -1.0
        private val CEILING = dbToGain(CEILING_DB).toFloat()
        private const val LOOK_AHEAD_SECONDS = 0.003
        private const val HOLD_SECONDS = 0.03
        private const val RELEASE_SECONDS = 0.15
        private const val SETTLED = 0.999999
    }
}
