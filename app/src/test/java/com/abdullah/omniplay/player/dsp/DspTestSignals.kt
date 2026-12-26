package com.abdullah.omniplay.player.dsp

import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.random.Random

internal fun sine(frequency: Double, rate: Int, frames: Int, channels: Int, amplitude: Float) =
    FloatArray(frames * channels) { i ->
        (amplitude * sin(2 * PI * frequency * (i / channels) / rate)).toFloat()
    }

internal fun noise(frames: Int, channels: Int, amplitude: Float, seed: Int = 1): FloatArray {
    val random = Random(seed)
    return FloatArray(frames * channels) { (random.nextFloat() * 2 - 1) * amplitude }
}

/** Runs [signal] through in blocks of uneven size, as a player would. */
internal fun DspStage.run(signal: FloatArray, channels: Int): FloatArray {
    val out = signal.copyOf()
    val sizes = intArrayOf(1, 511, 37, 4096, 256)
    var done = 0
    var turn = 0
    while (done < signal.size / channels) {
        val frames = minOf(sizes[turn++ % sizes.size], signal.size / channels - done)
        val block = out.copyOfRange(done * channels, (done + frames) * channels)
        process(block, frames)
        block.copyInto(out, done * channels)
        done += frames
    }
    return out
}

private fun rms(signal: FloatArray, from: Int): Double {
    var sum = 0.0
    for (i in from until signal.size) sum += signal[i].toDouble() * signal[i]
    return sqrt(sum / (signal.size - from))
}

/** Gain in dB at [frequency], measured over the second half of two seconds of a quiet sine. */
internal fun DspStage.gainDbAt(frequency: Double, rate: Int = 48000): Double {
    configure(rate, 1)
    val input = sine(frequency, rate, rate * 2, 1, 0.05f)
    val output = run(input, 1)
    return 20 * log10(rms(output, rate) / rms(input, rate))
}

internal fun peakOf(signal: FloatArray): Float = signal.maxOf { abs(it) }

/** The largest step between neighbouring samples of one channel. */
internal fun largestStep(signal: FloatArray): Float {
    var step = 0f
    for (i in 1 until signal.size) step = maxOf(step, abs(signal[i] - signal[i - 1]))
    return step
}

/** The strength of one frequency in mono samples [from] on, over a whole number of its cycles. */
internal fun amplitudeAt(signal: FloatArray, frequency: Double, rate: Int, from: Int): Double {
    val (s, c) = components(signal, frequency, rate, from)
    return sqrt(s * s + c * c)
}

/** Everything that is not [frequency], as a share of what is. */
internal fun distortion(signal: FloatArray, frequency: Double, rate: Int, from: Int): Double {
    val (s, c) = components(signal, frequency, rate, from)
    var rest = 0.0
    for (i in from until signal.size) {
        val w = 2 * PI * frequency * i / rate
        val d = signal[i] - s * sin(w) - c * cos(w)
        rest += d * d
    }
    return sqrt(rest / (signal.size - from)) / (sqrt(s * s + c * c) / sqrt(2.0))
}

private fun components(signal: FloatArray, frequency: Double, rate: Int, from: Int): Pair<Double, Double> {
    var s = 0.0
    var c = 0.0
    for (i in from until signal.size) {
        val w = 2 * PI * frequency * i / rate
        s += signal[i] * sin(w)
        c += signal[i] * cos(w)
    }
    val count = signal.size - from
    return Pair(2 * s / count, 2 * c / count)
}
