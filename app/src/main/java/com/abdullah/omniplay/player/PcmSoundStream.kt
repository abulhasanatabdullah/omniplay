package com.abdullah.omniplay.player

import com.abdullah.omniplay.data.EqualiserBands
import com.abdullah.omniplay.data.EqualiserChoice
import com.abdullah.omniplay.data.EqualiserReverb
import com.abdullah.omniplay.data.levelsFor
import com.abdullah.omniplay.player.dsp.BassCorner
import com.abdullah.omniplay.player.dsp.Equaliser
import com.abdullah.omniplay.player.dsp.MAX_CHANNELS
import com.abdullah.omniplay.player.dsp.Reverb
import com.abdullah.omniplay.player.dsp.SoundChain
import com.abdullah.omniplay.player.dsp.StereoImage
import java.nio.ByteBuffer
import kotlin.math.roundToInt

/** What the sound engine is set to. Every default changes nothing. Never changed once made. */
internal class SoundSettings(
    /** In dB, one for each of [Equaliser.FREQUENCIES]. */
    val bandsDb: FloatArray = FloatArray(Equaliser.FREQUENCIES.size),
    val bassDb: Float = 0f,
    val bassCorner: BassCorner = BassCorner.MEDIUM,
    val punch: Float = 0f,
    val trebleDb: Float = 0f,
    val reverb: Reverb.Preset = Reverb.Preset.OFF,
    val reverbAmount: Float = 0f,
    val width: Float = 1f,
    val balance: Float = 0f,
)

/** The bands of the app's own engine, for [soundSettings] and for the sliders while Media3 plays. */
internal val ENGINE_BANDS = EqualiserBands(
    centresHz = Equaliser.FREQUENCIES.map { it.roundToInt() },
    minMb = (-Equaliser.MAX_GAIN_DB * 100).toInt(),
    maxMb = (Equaliser.MAX_GAIN_DB * 100).toInt(),
)

/** [choice] as the engine takes it: nothing at all while the equaliser is off. */
internal fun soundSettings(choice: EqualiserChoice): SoundSettings {
    if (!choice.on) return SoundSettings()
    val levels = levelsFor(choice.curve, ENGINE_BANDS)
    return SoundSettings(
        bandsDb = FloatArray(levels.size) { levels[it] / 100f },
        bassDb = choice.bassDb,
        bassCorner = BassCorner.entries.firstOrNull { it.frequency.toInt() == choice.bassHz } ?: BassCorner.MEDIUM,
        punch = choice.punch,
        trebleDb = choice.trebleDb,
        reverb = when (choice.reverb) {
            EqualiserReverb.OFF -> Reverb.Preset.OFF
            EqualiserReverb.ROOM -> Reverb.Preset.ROOM
            EqualiserReverb.HALL -> Reverb.Preset.HALL
        },
        reverbAmount = choice.reverbAmount,
        width = choice.width,
        balance = choice.balance,
    )
}

/**
 * 16-bit PCM through a [SoundChain], with as many frames out as in. The chain's limiter runs
 * [SoundChain.latencyFrames] late, so that many frames are left out at the start and fetched with
 * silence by [drain] at the end: frame n out is frame n in, and positions stay exact.
 *
 * More channels than the engine takes are copied as they are. Everything here, and so every
 * setter of the chain, belongs to the audio thread.
 */
internal class PcmSoundStream {
    private val reverb = Reverb()
    private val image = StereoImage()
    private val chain = SoundChain(listOf(reverb, image))
    private var sampleRate = 0
    private var channels = 0
    private var latency = 0
    private var toDrop = 0
    private var work = FloatArray(0)
    private var settings: SoundSettings? = null
    private var boost = 0f

    /** [boost] is 0..1, of [com.abdullah.omniplay.player.dsp.Boost.MAX_GAIN_DB]. */
    fun set(settings: SoundSettings, boost: Float) {
        if (boost != this.boost) {
            this.boost = boost
            chain.boost.setGain(boost * com.abdullah.omniplay.player.dsp.Boost.MAX_GAIN_DB)
        }
        if (settings === this.settings) return
        this.settings = settings
        settings.bandsDb.forEachIndexed { band, gain -> chain.equaliser.setBandGain(band, gain) }
        chain.bass.setGain(settings.bassDb)
        chain.bass.setCorner(settings.bassCorner)
        chain.punch.setAmount(settings.punch)
        chain.treble.setGain(settings.trebleDb)
        reverb.preset = settings.reverb
        reverb.amount = settings.reverbAmount
        image.width = settings.width
        image.balance = settings.balance
    }

    /** Forgets what is held back, and takes on the format of what comes next. */
    fun flush(sampleRate: Int, channels: Int) {
        val changed = sampleRate != this.sampleRate || channels != this.channels
        this.sampleRate = sampleRate
        this.channels = channels
        if (channels !in 1..MAX_CHANNELS) {
            latency = 0
        } else {
            if (changed) {
                chain.configure(sampleRate, channels)
                work = FloatArray(BLOCK_FRAMES * channels)
            }
            chain.reset()
            latency = chain.latencyFrames
        }
        toDrop = latency
    }

    /** How many bytes [process] will write for [inputBytes]. */
    fun outputBytes(inputBytes: Int): Int = inputBytes - minOf(toDrop * bytesPerFrame, inputBytes)

    /** How many bytes [drain] will write. */
    fun tailBytes(): Int = (latency - toDrop) * bytesPerFrame

    private val bytesPerFrame: Int get() = channels * Short.SIZE_BYTES

    /** Takes all of [input], whole frames. Both buffers are in the machine's byte order. */
    fun process(input: ByteBuffer, output: ByteBuffer) {
        if (latency == 0) {
            output.put(input)
            return
        }
        while (input.remaining() >= bytesPerFrame) {
            val frames = minOf(BLOCK_FRAMES, input.remaining() / bytesPerFrame)
            for (i in 0 until frames * channels) work[i] = input.short / FULL_SCALE
            chain.process(work, frames)
            write(frames, output)
        }
    }

    /** The frames still held back. Only [flush] may follow. */
    fun drain(output: ByteBuffer) {
        var left = latency
        while (left > 0) {
            val frames = minOf(BLOCK_FRAMES, left)
            work.fill(0f, 0, frames * channels)
            chain.process(work, frames)
            write(frames, output)
            left -= frames
        }
        // Nothing is held any more, so a second call writes nothing.
        toDrop = latency
    }

    private fun write(frames: Int, output: ByteBuffer) {
        val dropped = minOf(toDrop, frames)
        toDrop -= dropped
        for (i in dropped * channels until frames * channels) {
            val sample = (work[i] * FULL_SCALE).roundToInt()
            output.putShort(sample.coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort())
        }
    }

    private companion object {
        const val BLOCK_FRAMES = 256
        const val FULL_SCALE = 32768f
    }
}
