package com.abdullah.omniplay.player.dsp

import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.pow

/**
 * The preamp, and automatic headroom. It goes by the peaks that actually arrive, not by how much
 * the filters could boost, so a bass boost on quiet or bass-light music costs no loudness. Short
 * peaks up to [LIMITER_SHARE_DB] over the ceiling are left to the [Limiter]; only what is beyond
 * that turns the level down, slowly enough not to be heard as distortion. A change of setting
 * makes it listen afresh, so that taking a boost away gives the loudness back at once.
 */
class Headroom : DspStage {
    private val preamp = Ramp(0.0, GAIN_DB_PER_SECOND)

    /** May be called from any thread. */
    @Volatile var automatic: Boolean = true

    private var sampleRate = 0
    private var channels = 0
    private var preampGain = 1.0
    private var peak = 0.0
    private var holdLeft = 0
    private var holdFrames = 0
    private var peakDecay = 1.0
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
        holdFrames = (HOLD_SECONDS * sampleRate).toInt()
        peakDecay = dbToGain(-PEAK_FALL_DB_PER_SECOND / sampleRate)
        attack = 1 - exp(-1 / (ATTACK_SECONDS * sampleRate))
        release = 1 - exp(-1 / (RELEASE_SECONDS * sampleRate))
        forgetAfter = (SETTLE_SECONDS * sampleRate).toInt()
        reset()
    }

    override fun reset() {
        preamp.snap()
        preampGain = dbToGain(preamp.value)
        peak = 0.0
        holdLeft = 0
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
            if (forgetLeft > 0 && --forgetLeft == 0) {
                peak = 0.0
                holdLeft = 0
            }
            if (preamp.advance(1.0 / sampleRate)) preampGain = dbToGain(preamp.value)
            var framePeak = 0f
            for (c in 0 until channels) framePeak = maxOf(framePeak, abs(buffer[i + c]))
            val level = framePeak * preampGain
            if (level >= peak) {
                peak = level
                holdLeft = holdFrames
            } else if (holdLeft > 0) {
                holdLeft--
            } else {
                peak = maxOf(level, peak * peakDecay)
            }
            val wanted = if (automatic && peak > THRESHOLD) THRESHOLD / peak else 1.0
            reduction += (wanted - reduction) * if (wanted < reduction) attack else release
            if (wanted == 1.0 && reduction > SETTLED) reduction = 1.0
            val gain = (preampGain * reduction).toFloat()
            if (gain != 1f) for (c in 0 until channels) buffer[i + c] *= gain
            i += channels
        }
    }

    companion object {
        const val MIN_PREAMP_DB = -12f
        const val MAX_PREAMP_DB = 12f

        /** How far over the ceiling peaks may go before the whole level is turned down. */
        const val LIMITER_SHARE_DB = 3.0

        private val THRESHOLD = dbToGain(Limiter.CEILING_DB + LIMITER_SHARE_DB)
        private const val HOLD_SECONDS = 1.0
        private const val PEAK_FALL_DB_PER_SECOND = 3.0
        private const val ATTACK_SECONDS = 0.05
        private const val RELEASE_SECONDS = 0.2
        private const val SETTLE_SECONDS = 0.1
        private const val SETTLED = 0.999999
    }
}

internal fun dbToGain(db: Double): Double = 10.0.pow(db / 20)
