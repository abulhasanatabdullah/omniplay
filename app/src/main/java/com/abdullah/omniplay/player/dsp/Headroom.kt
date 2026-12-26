package com.abdullah.omniplay.player.dsp

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow

/**
 * The preamp, and a little automatic headroom. It goes by the peaks that actually arrive, and only
 * by those that keep arriving: a lone spike is the [Limiter]'s business. It never takes more than
 * [MAX_REDUCTION_DB], so that loud bass cannot drag the whole mix far down. A change of setting
 * makes it listen afresh, so that taking a boost away gives the loudness back at once.
 */
class Headroom : DspStage {
    private val preamp = Ramp(0.0, GAIN_DB_PER_SECOND)

    /** May be called from any thread. */
    @Volatile var automatic: Boolean = true

    private var sampleRate = 0
    private var channels = 0
    private var preampGain = 1.0
    // The peak of each of the last few short windows.
    private val history = FloatArray(HISTORY)
    private val sorted = FloatArray(HISTORY)
    private var historyAt = 0
    private var windowPeak = 0f
    private var windowLeft = 0
    private var windowFrames = 1
    private var wanted = 1.0
    private var attack = 1.0
    private var release = 1.0
    private var reduction = 1.0
    private var forgetAfter = 0
    private var forgetLeft = 0

    @Volatile private var changed = false

    /** The settings ahead of this stage changed: peaks heard until now no longer say anything. */
    internal fun settingsChanged() {
        changed = true
    }

    /** The preamp as a factor, where it is heading. */
    internal val preampTarget: Double get() = dbToGain(preamp.target)

    /** May be called from any thread. */
    fun setPreamp(gainDb: Float) {
        val gain = cleanDb(gainDb, MIN_PREAMP_DB..MAX_PREAMP_DB)
        if (gain == preamp.target) return
        preamp.target = gain
        settingsChanged()
    }

    override fun configure(sampleRate: Int, channels: Int) {
        requireFormat(sampleRate, channels)
        this.sampleRate = sampleRate
        this.channels = channels
        windowFrames = maxOf(1, (WINDOW_SECONDS * sampleRate).toInt())
        attack = 1 - exp(-1 / (ATTACK_SECONDS * sampleRate))
        release = 1 - exp(-1 / (RELEASE_SECONDS * sampleRate))
        forgetAfter = (SETTLE_SECONDS * sampleRate).toInt()
        reset()
    }

    override fun reset() {
        preamp.snap()
        preampGain = dbToGain(preamp.value)
        forget()
        reduction = 1.0
        forgetLeft = 0
        changed = false
    }

    override fun process(buffer: FloatArray, frames: Int) {
        if (channels == 0) return
        if (changed) {
            changed = false
            // Not until the ramps have arrived, or the old setting would be heard again.
            forgetLeft = forgetAfter
        }
        var i = 0
        repeat(frames) {
            if (preamp.advance(1.0 / sampleRate)) preampGain = dbToGain(preamp.value)
            if (forgetLeft > 0 && --forgetLeft == 0) forget()
            for (c in 0 until channels) windowPeak = maxOf(windowPeak, abs(buffer[i + c]))
            if (--windowLeft <= 0) endWindow()
            val goal = if (automatic) wanted else 1.0
            reduction += (goal - reduction) * if (goal < reduction) attack else release
            if (goal == 1.0 && reduction > SETTLED) reduction = 1.0
            val gain = (preampGain * reduction).toFloat()
            if (gain != 1f) for (c in 0 until channels) buffer[i + c] *= gain
            i += channels
        }
    }

    private fun forget() {
        history.fill(0f)
        windowPeak = 0f
        windowLeft = windowFrames
        wanted = 1.0
    }

    private fun endWindow() {
        history[historyAt] = windowPeak
        historyAt = (historyAt + 1) % HISTORY
        windowPeak = 0f
        windowLeft = windowFrames
        history.copyInto(sorted)
        sorted.sort()
        val level = sorted[HISTORY - SUSTAINED_WINDOWS] * preampGain
        wanted = if (level > THRESHOLD) maxOf(LOWEST, THRESHOLD / level) else 1.0
    }

    companion object {
        const val MIN_PREAMP_DB = -12f
        const val MAX_PREAMP_DB = 12f

        /** How far over the ceiling peaks may go before the whole level is turned down. */
        const val LIMITER_SHARE_DB = 3.0

        private val THRESHOLD = dbToGain(Limiter.CEILING_DB + LIMITER_SHARE_DB)
        /** The most that is ever taken off automatically. */
        const val MAX_REDUCTION_DB = 3.5

        private val LOWEST = dbToGain(-MAX_REDUCTION_DB)
        private const val WINDOW_SECONDS = 0.05
        private const val HISTORY = 20
        private const val SUSTAINED_WINDOWS = 4
        private const val ATTACK_SECONDS = 0.05
        private const val RELEASE_SECONDS = 0.4
        private const val SETTLE_SECONDS = 0.1
        private const val SETTLED = 0.9999
    }
}

internal fun dbToGain(db: Double): Double = 10.0.pow(db / 20)
