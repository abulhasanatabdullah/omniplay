package com.abdullah.omniplay.player

import com.abdullah.omniplay.player.dsp.BassBoost
import com.abdullah.omniplay.player.dsp.BassLimiter
import com.abdullah.omniplay.player.dsp.Boost
import com.abdullah.omniplay.player.dsp.Equaliser
import com.abdullah.omniplay.player.dsp.Headroom
import com.abdullah.omniplay.player.dsp.Limiter
import com.abdullah.omniplay.player.dsp.Punch
import com.abdullah.omniplay.player.dsp.Reverb
import com.abdullah.omniplay.player.dsp.TrebleShelf
import com.abdullah.omniplay.player.dsp.dbToGain
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.tan
import kotlin.math.roundToInt
import kotlin.math.sqrt

/**
 * The app's sound engine (`player/dsp`) written as an FFmpeg filter graph, for libmpv's `af`.
 * Pure: only text and numbers. Every filter named here has to be in the libmpv build
 * (see docs/libmpv.md).
 */

/** The rate the graph works at, so that nothing in it depends on the file's own. */
internal const val MPV_FILTER_RATE = 48_000

/** Volume boost moves in steps this size (of 0..1): each new value rebuilds the graph. */
private const val BOOST_STEP = 0.05f

/** The room to convolve with, or null when the settings ask for no echo or it cannot be had. */
internal fun mpvReverbPreset(settings: SoundSettings, channels: Int): Reverb.Preset? =
    settings.reverb.takeIf { it != Reverb.Preset.OFF && settings.reverbAmount > 0f && channels in 1..2 }

/**
 * The graph for [settings] and the volume [boost] (0..1) on audio of [channels] channels, or an
 * empty string when nothing changes the sound. [impulse] is the file of [reverbImpulse] for
 * [mpvReverbPreset]; without it there is no echo.
 */
internal fun mpvFilterGraph(settings: SoundSettings, boost: Float, channels: Int, impulse: String?): String {
    val graph = Graph()
    settings.bandsDb.forEachIndexed { band, gain ->
        if (gain != 0f) graph.add("equalizer=f=${num(Equaliser.FREQUENCIES[band])}:t=q:w=1.414:g=${num(gain)}")
    }
    if (settings.bassDb > 0f) {
        graph.add(highPass(BassBoost.SUBSONIC_HZ))
        graph.add("lowshelf=f=${num(settings.bassCorner.frequency)}:t=s:w=1:g=${num(settings.bassDb)}")
    }
    if (settings.punch > 0f) graph.punch(settings.punch)
    if (settings.trebleDb != 0f) {
        graph.add("highshelf=f=${num(TrebleShelf.CORNER_HZ)}:t=s:w=1:g=${num(settings.trebleDb)}")
    }
    if (impulse != null && mpvReverbPreset(settings, channels) != null) {
        graph.reverb(settings.reverbAmount, channels, impulse)
    }
    if (channels == 2 && (settings.width != 1f || settings.balance != 0f)) {
        graph.image(settings.width, settings.balance)
    }

    val shaped = !graph.isEmpty
    val boostDb = (boost.coerceIn(0f, 1f) / BOOST_STEP).roundToInt() * BOOST_STEP * Boost.MAX_GAIN_DB
    if (!shaped && boostDb == 0f) return ""

    val gainAhead = dbToGain(boostDb.toDouble())
    graph.add(bassLimiter(channels, gainAhead))
    // Untouched audio never reaches full scale by itself, so a boost alone needs none.
    if (shaped) graph.add(headroom(channels))
    if (boostDb != 0f) graph.add("volume=${num(gainAhead)}:precision=double")
    // A longer release than the engine's limiter, which holds for a while first; this one cannot.
    graph.add(
        "alimiter=limit=${num(dbToGain(Limiter.CEILING_DB))}:attack=3:release=300:level=false:latency=1",
    )
    return "aformat=sample_fmts=dblp:sample_rates=$MPV_FILTER_RATE," + graph.text()
}

/** What `af` is set to for [graph]. The `%n%` form keeps mpv from reading anything inside it. */
internal fun mpvAudioFilter(graph: String): String =
    if (graph.isEmpty()) "" else "lavfi=graph=%${graph.toByteArray().size}%$graph"

/** A chain of filters that can split in two and join again. */
private class Graph {
    private val out = StringBuilder()
    var isEmpty = true
        private set

    fun add(filter: String) {
        if (!isEmpty) out.append(',')
        out.append(filter)
        isEmpty = false
    }

    /** Puts [text] in as it is, labels and all. It has to begin and end inside the main chain. */
    private fun branch(text: String) = add(text)

    /** The harmonics of [Punch], added on top. */
    fun punch(amount: Float) {
        val low = PUNCH_Q.joinToString(",") { "lowpass=f=${num(Punch.SPLIT_HZ)}:t=q:w=$it" }
        branch(
            "asplit=2[pd][pw];[pw]$low,aeval=exprs='$HARMONICS':c=same," +
                "${highPass(PUNCH_FLOOR_HZ)},lowpass=f=${num(PUNCH_CEILING_HZ)}:t=q:w=$BUTTERWORTH," +
                "volume=${num(amount)}:precision=double[ph];[pd][ph]amix=inputs=2:normalize=0",
        )
    }

    /** [Reverb]: the input's channels added up, convolved with the room, beside the quieter input. */
    fun reverb(amount: Float, channels: Int, impulse: String) {
        // Mono goes in as it is: its impulse was made with both of the reverb's inputs.
        val sum = if (channels == 2) "pan=stereo|c0=c0+c1|c1=c0+c1" else "anull"
        branch(
            "asplit=2[rd][rw];amovie=$impulse[ir];[rw]$sum[rs];" +
                "[rs][ir]afir=irnorm=-1:irgain=1,volume=${num(amount)}:precision=double[rv];" +
                "[rd]volume=${num(1 - REVERB_DRY_CUT * amount)}:precision=double[rq];" +
                "[rq][rv]amix=inputs=2:normalize=0",
        )
    }

    /** [com.abdullah.omniplay.player.dsp.StereoImage]. */
    fun image(width: Float, balance: Float) {
        val own = 0.5 + 0.5 * width
        val other = 0.5 - 0.5 * width
        val left = 1.0 - maxOf(balance, 0f)
        val right = 1.0 + minOf(balance, 0f)
        add(
            "pan=stereo|c0=${num(left * own)}*c0${term(left * other)}*c1" +
                "|c1=${num(right * other)}*c0${term(right * own)}*c1",
        )
        // [com.abdullah.omniplay.player.dsp.StereoImage]'s clamp, so that wide loud sound is as loud.
        add("aeval=exprs='clip(val(ch),-1,1)':c=same")
    }

    fun text() = out.toString()
}

/**
 * [BassLimiter], sample by sample: a low-pass near [BassLimiter.SPLIT_HZ] on each channel listens,
 * and what it says turns down the low end of all of them. The shelf that does it is of the first
 * order (`aeval` has ten variables only), where the engine's is of the second.
 *
 * Variables: 0-3 the listening filters, 4 how much of the low end is taken away (0 none), 5 samples
 * left to hold, 6 the shelf's low-pass, 7-9 scratch.
 */
private fun bassLimiter(channels: Int, gainAhead: Double): String {
    // The same Butterworth low-pass as the engine's detector.
    val w = 2 * PI * BassLimiter.SPLIT_HZ / MPV_FILTER_RATE
    val alpha = sin(w) / sqrt(2.0)
    val a0 = 1 + alpha
    val b0 = num((1 - cos(w)) / 2 / a0)
    val b1 = num((1 - cos(w)) / a0)
    val a1 = num(-2 * cos(w) / a0)
    val a2 = num((1 - alpha) / a0)
    fun listen(channel: Int): String {
        val z1 = channel * 2
        val z2 = z1 + 1
        val x = "val($channel)"
        return "st(7,$b0*$x+ld($z1));st($z1,$b1*$x-($a1)*ld(7)+ld($z2));st($z2,$b0*$x-($a2)*ld(7));" +
            "st(8,max(ld(8),abs(ld(7))));"
    }
    val detector = (0 until channels.coerceIn(1, 2)).joinToString("") { listen(it) }

    val threshold = num(dbToGain(BASS_CEILING_DB) / gainAhead)
    val most = num(1 - dbToGain(-BASS_MAX_CUT_DB))
    val attack = num(1 - exp(-1 / (BASS_ATTACK_SECONDS * MPV_FILTER_RATE)))
    val release = num(1 - exp(-1 / (BASS_RELEASE_SECONDS * MPV_FILTER_RATE)))
    val hold = (BASS_HOLD_SECONDS * MPV_FILTER_RATE).toInt()
    val samePeak = num(dbToGain(BASS_SAME_PEAK_DB))
    // The first order low-pass of the shelf.
    val k = tan(PI * BassLimiter.SPLIT_HZ / MPV_FILTER_RATE)
    val g = num(k / (1 + k))
    val a = num((k - 1) / (k + 1))

    val expression = "st(8,0);$detector" +
        // What is wanted, in 7.
        "st(7,if(gt(ld(8),$threshold),min($most,1-$threshold/ld(8)),0));" +
        "if(gt(ld(7),ld(4)),st(4,ld(4)+(ld(7)-ld(4))*$attack);st(5,$hold)," +
        "if(gt(ld(7),0)*lt(1-ld(7),(1-ld(4))*$samePeak),st(5,$hold)," +
        "if(gt(ld(5),0),st(5,ld(5)-1),st(4,ld(4)+(ld(7)-ld(4))*$release))));" +
        "st(9,$g*val(ch)+ld(6));st(6,$g*val(ch)-($a)*ld(9));" +
        "val(ch)-ld(4)*ld(9)"
    return "aeval=exprs='$expression':c=same"
}

/**
 * Stands in for [Headroom]: the level that keeps arriving turns the whole signal down, by
 * [Headroom.MAX_REDUCTION_DB] at most. One gain for all channels, from the loudest of them.
 */
private fun headroom(channels: Int): String {
    val peak = (0 until channels.coerceIn(1, 2)).map { "abs(val($it))" }
        .reduce { a, b -> "max($a,$b)" }
    val threshold = num(dbToGain(Limiter.CEILING_DB + Headroom.LIMITER_SHARE_DB))
    val lowest = num(dbToGain(-Headroom.MAX_REDUCTION_DB))
    val expression = "st(1,$peak);" +
        "st(0,if(gt(ld(1),ld(0)),ld(0)+(ld(1)-ld(0))*(1-exp(-1/(0.01*s))),ld(0)*exp(-1/(0.5*s))));" +
        "st(3,if(gt(ld(0),$threshold),max($lowest,$threshold/ld(0)),1));" +
        "st(2,if(eq(n,0),1,ld(2)+(ld(3)-ld(2))*(1-exp(-1/(s*if(lt(ld(3),ld(2)),0.05,0.4))))));" +
        "val(ch)*ld(2)"
    return "aeval=exprs='$expression':c=same"
}

/** [Punch]'s shaping: the second and third Chebyshev harmonic of the sample against its envelope. */
private const val HARMONICS =
    "st(0,max(abs(val(ch)),ld(0)*exp(-1/(0.1*s))));" +
        "if(lt(ld(0),0.000000001),st(0,0)," +
        "st(1,val(ch)/ld(0));" +
        "min(ld(0),max(0,1.2-ld(0)))*(0.6*(2*ld(1)*ld(1)-1)+0.4*(4*ld(1)*ld(1)-3)*ld(1)))"

private val PUNCH_Q = listOf("0.5098", "0.6013", "0.9", "2.5629")
private const val PUNCH_FLOOR_HZ = 70.0
private const val PUNCH_CEILING_HZ = 600.0
private const val REVERB_DRY_CUT = 0.4
private const val BASS_CEILING_DB = -3.0
private const val BASS_MAX_CUT_DB = 18.0
private const val BASS_ATTACK_SECONDS = 0.005
private const val BASS_HOLD_SECONDS = 0.06
private const val BASS_RELEASE_SECONDS = 0.25
private const val BASS_SAME_PEAK_DB = 0.3
private val BUTTERWORTH = num(sqrt(0.5))

private fun highPass(frequency: Double) = "highpass=f=${num(frequency)}:t=q:w=$BUTTERWORTH"

/** A plain decimal whatever the phone's language, without needless zeros. */
private fun num(value: Double): String =
    String.format(Locale.US, "%.7f", value).trimEnd('0').trimEnd('.').let { if (it == "-0") "0" else it }

private fun num(value: Float): String = num(value.toDouble())

/** A following term of a `pan` sum, which needs its sign in front. */
private fun term(value: Double): String = num(value).let { if (it.startsWith("-")) it else "+$it" }

/**
 * What [Reverb] does with one impulse, at full amount and without the dry part, for the graph to
 * convolve with. Interleaved, [channels] wide (1 or 2), at [MPV_FILTER_RATE].
 */
internal fun reverbImpulse(preset: Reverb.Preset, channels: Int): FloatArray {
    val reverb = Reverb()
    reverb.preset = preset
    reverb.amount = 1f
    reverb.configure(MPV_FILTER_RATE, channels)
    val seconds = if (preset == Reverb.Preset.HALL) HALL_SECONDS else ROOM_SECONDS
    val samples = FloatArray((seconds * MPV_FILTER_RATE).toInt() * channels)
    // One side only, so that the sum of the sides the reverb is fed is one.
    samples[0] = 1f
    reverb.process(samples, samples.size / channels)
    samples[0] -= (1 - REVERB_DRY_CUT).toFloat()
    return samples
}

private const val ROOM_SECONDS = 1.2
private const val HALL_SECONDS = 2.5

/** [samples] as a 32-bit float WAV file at [MPV_FILTER_RATE]. */
internal fun floatWav(samples: FloatArray, channels: Int): ByteArray {
    val data = samples.size * Float.SIZE_BYTES
    val buffer = ByteBuffer.allocate(WAV_HEADER + data).order(ByteOrder.LITTLE_ENDIAN)
    buffer.put("RIFF".toByteArray()).putInt(WAV_HEADER - 8 + data).put("WAVE".toByteArray())
    buffer.put("fmt ".toByteArray()).putInt(16).putShort(3).putShort(channels.toShort())
    buffer.putInt(MPV_FILTER_RATE).putInt(MPV_FILTER_RATE * channels * Float.SIZE_BYTES)
    buffer.putShort((channels * Float.SIZE_BYTES).toShort()).putShort(32)
    buffer.put("data".toByteArray()).putInt(data)
    buffer.asFloatBuffer().put(samples)
    return buffer.array()
}

private const val WAV_HEADER = 44
