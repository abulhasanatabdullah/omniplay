package com.abdullah.omniplay.data

import android.content.Context
import androidx.core.content.edit
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine

/** How much louder or softer, in millibels (100 to a decibel), a frequency in Hz should be. */
data class CurvePoint(val hz: Int, val millibels: Int)

/** The bands this phone's equaliser has: the middle of each in Hz, and how far each can move. */
data class EqualiserBands(val centresHz: List<Int>, val minMb: Int, val maxMb: Int) {
    /** Some phones answer with nothing to move, or with a range that is none. */
    val usable: Boolean get() = centresHz.isNotEmpty() && minMb < maxMb && 0 in minMb..maxMb
}

/**
 * Ready-made sounds. They are curves, not a level per band, because the number of bands and where
 * they sit differ from phone to phone; [levelsFor] reads the curve off at the bands there are.
 */
enum class EqualiserPreset(val curve: List<CurvePoint>) {
    FLAT(emptyList()),
    BASS(listOf(CurvePoint(60, 600), CurvePoint(230, 300), CurvePoint(910, 0))),
    TREBLE(listOf(CurvePoint(910, 0), CurvePoint(3_600, 300), CurvePoint(14_000, 600))),
    VOICE(
        listOf(
            CurvePoint(60, -400), CurvePoint(230, 0), CurvePoint(910, 300),
            CurvePoint(3_600, 400), CurvePoint(14_000, -100),
        ),
    ),
    ROCK(
        listOf(
            CurvePoint(60, 500), CurvePoint(230, 200), CurvePoint(910, -200),
            CurvePoint(3_600, 200), CurvePoint(14_000, 500),
        ),
    ),

    /** What the user set by hand; the curve is in [EqualiserChoice.custom]. */
    CUSTOM(emptyList());

    companion object {
        /** Flat for anything not recognised, including a fresh install. */
        fun from(name: String?): EqualiserPreset = entries.firstOrNull { it.name == name } ?: FLAT
    }
}

/** The kind of room the reverb imitates. */
enum class EqualiserReverb { OFF, ROOM, HALL }

/** A curve the user kept under a name of their own. */
data class UserPreset(val name: String, val curve: List<CurvePoint>)

/**
 * Everything the user has set; every default changes nothing. Media3 plays it through the app's own
 * sound engine, and libmpv through the same engine written as FFmpeg filters.
 */
data class EqualiserChoice(
    val on: Boolean = false,
    val preset: EqualiserPreset = EqualiserPreset.FLAT,
    val custom: List<CurvePoint> = emptyList(),
    /** How much the bass is lifted, in dB. */
    val bassDb: Float = 0f,
    /** Where the bass lift ends, in Hz: one of [BASS_CORNERS_HZ]. */
    val bassHz: Int = DEFAULT_BASS_HZ,
    /** How many harmonics of the low end are added, so that bass is felt: 0 is none. */
    val punch: Float = 0f,
    val trebleDb: Float = 0f,
    val reverb: EqualiserReverb = EqualiserReverb.OFF,
    val reverbAmount: Float = 0f,
    /** Stereo width: 0 is mono, 1 as recorded, 2 twice as wide. */
    val width: Float = 1f,
    /** -1 is the left speaker only, 1 the right only. */
    val balance: Float = 0f,
    /** In the order they were first saved; no two share a name. */
    val userPresets: List<UserPreset> = emptyList(),
) {
    val curve: List<CurvePoint> get() = if (preset == EqualiserPreset.CUSTOM) custom else preset.curve

    /** One band moved by hand: the others stay where they were, and it is now the user's own sound. */
    fun withBand(bands: EqualiserBands, index: Int, millibels: Int): EqualiserChoice {
        val levels = levelsFor(curve, bands).toMutableList()
        if (index !in levels.indices) return this
        levels[index] = millibels.coerceIn(bands.minMb, bands.maxMb)
        return copy(preset = EqualiserPreset.CUSTOM, custom = bands.centresHz.zip(levels, ::CurvePoint))
    }

    /** Keeps the curve now in use under [name], replacing one of that name. A blank name is ignored. */
    fun savePreset(name: String): EqualiserChoice {
        val kept = UserPreset(presetNameOf(name), curve)
        if (kept.name.isEmpty()) return this
        val at = userPresets.indexOfFirst { it.name == kept.name }
        val presets = if (at < 0) {
            userPresets + kept
        } else {
            userPresets.toMutableList().also { it[at] = kept }
        }
        return copy(userPresets = presets)
    }

    /** The sound being heard stays; only the name is forgotten. */
    fun deletePreset(name: String): EqualiserChoice =
        copy(userPresets = userPresets.filterNot { it.name == presetNameOf(name) })

    /** The saved preset [name]'s curve put in use, switched on. Everything else stays. */
    fun usePreset(name: String): EqualiserChoice {
        val kept = userPresets.firstOrNull { it.name == presetNameOf(name) } ?: return this
        return copy(on = true, preset = EqualiserPreset.CUSTOM, custom = kept.curve)
    }

    /** Every sound setting back to how it starts. The switch and the saved presets stay. */
    fun reset(): EqualiserChoice = EqualiserChoice(on = on, userPresets = userPresets)

    /** What is heard while comparing with the original: still on, but changing nothing. */
    fun asOriginal(): EqualiserChoice = EqualiserChoice(on = on)

    companion object {
        val BASS_DB = 0f..12f
        val BASS_CORNERS_HZ = listOf(50, 80, 120)
        const val DEFAULT_BASS_HZ = 80
        val PUNCH = 0f..1f
        val TREBLE_DB = -12f..12f
        val REVERB_AMOUNT = 0f..1f
        val WIDTH = 0f..2f
        val BALANCE = -1f..1f
    }
}

/** A name fits on one line, which is how it is stored. */
private fun presetNameOf(name: String): String = name.replace('\n', ' ').replace('\r', ' ').trim()

/**
 * The level of each of the phone's bands, in millibels, within what the phone allows. Between two
 * points of the curve it is a straight line over the octaves, as the ear hears pitch; past either
 * end the last point holds.
 */
internal fun levelsFor(curve: List<CurvePoint>, bands: EqualiserBands): List<Int> {
    val points = curve.sortedBy { it.hz }
    return bands.centresHz.map { hz ->
        val above = points.indexOfFirst { it.hz >= hz }
        val level = when {
            points.isEmpty() -> 0
            above == -1 -> points.last().millibels
            above == 0 || points[above].hz == hz -> points[above].millibels
            else -> {
                val from = points[above - 1]
                val to = points[above]
                val part = octaves(from.hz, hz) / octaves(from.hz, to.hz)
                (from.millibels + part * (to.millibels - from.millibels)).roundToInt()
            }
        }
        level.coerceIn(bands.minMb, bands.maxMb)
    }
}

private fun octaves(from: Int, to: Int): Double = ln(to.coerceAtLeast(1) / from.coerceAtLeast(1).toDouble())

/** "60:300,230:0", for the preferences. */
internal fun encodeCurve(curve: List<CurvePoint>): String = curve.joinToString(",") { "${it.hz}:${it.millibels}" }

/** Leaves out whatever it cannot read. */
internal fun decodeCurve(text: String?): List<CurvePoint> = text.orEmpty().split(',').mapNotNull { part ->
    val numbers = part.split(':').map { it.trim().toIntOrNull() }
    val hz = numbers.getOrNull(0)
    val level = numbers.getOrNull(1)
    if (numbers.size == 2 && hz != null && hz > 0 && level != null) CurvePoint(hz, level) else null
}

/** One preset to a line, "60:300,230:0|name". The curve cannot hold a '|', so the name may. */
internal fun encodeUserPresets(presets: List<UserPreset>): String =
    presets.joinToString("\n") { "${encodeCurve(it.curve)}|${it.name}" }

/** Leaves out whatever it cannot read. */
internal fun decodeUserPresets(text: String?): List<UserPreset> = text.orEmpty().split('\n').mapNotNull { line ->
    val bar = line.indexOf('|')
    val name = presetNameOf(line.substring(bar + 1))
    if (bar < 0 || name.isEmpty()) null else UserPreset(name, decodeCurve(line.substring(0, bar)))
}.distinctBy { it.name }

private const val KEY_ON = "on"
private const val KEY_PRESET = "preset"
private const val KEY_CUSTOM = "custom"
private const val KEY_BASS_DB = "bass_db"
private const val KEY_BASS_HZ = "bass_hz"
private const val KEY_PUNCH = "punch"
private const val KEY_TREBLE_DB = "treble_db"
private const val KEY_REVERB = "reverb"
private const val KEY_REVERB_AMOUNT = "reverb_amount"
private const val KEY_WIDTH = "width"
private const val KEY_BALANCE = "balance"
private const val KEY_USER_PRESETS = "user_presets"

/** The choice as the preferences hold it. A value that is missing, unreadable or out of range is the default. */
internal fun choiceFrom(stored: Map<String, *>): EqualiserChoice {
    val fresh = EqualiserChoice()
    fun number(key: String, range: ClosedFloatingPointRange<Float>, default: Float): Float =
        (stored[key] as? Float)?.takeIf { it in range } ?: default
    return EqualiserChoice(
        on = stored[KEY_ON] as? Boolean ?: fresh.on,
        preset = EqualiserPreset.from(stored[KEY_PRESET] as? String),
        custom = decodeCurve(stored[KEY_CUSTOM] as? String),
        bassDb = number(KEY_BASS_DB, EqualiserChoice.BASS_DB, fresh.bassDb),
        bassHz = (stored[KEY_BASS_HZ] as? Int)?.takeIf { it in EqualiserChoice.BASS_CORNERS_HZ } ?: fresh.bassHz,
        punch = number(KEY_PUNCH, EqualiserChoice.PUNCH, fresh.punch),
        trebleDb = number(KEY_TREBLE_DB, EqualiserChoice.TREBLE_DB, fresh.trebleDb),
        reverb = EqualiserReverb.entries.firstOrNull { it.name == stored[KEY_REVERB] } ?: fresh.reverb,
        reverbAmount = number(KEY_REVERB_AMOUNT, EqualiserChoice.REVERB_AMOUNT, fresh.reverbAmount),
        width = number(KEY_WIDTH, EqualiserChoice.WIDTH, fresh.width),
        balance = number(KEY_BALANCE, EqualiserChoice.BALANCE, fresh.balance),
        userPresets = decodeUserPresets(stored[KEY_USER_PRESETS] as? String),
    )
}

/** What to put in the preferences: only booleans, ints, floats and strings. */
internal fun storedForm(choice: EqualiserChoice): Map<String, Any> = mapOf(
    KEY_ON to choice.on,
    KEY_PRESET to choice.preset.name,
    KEY_CUSTOM to encodeCurve(choice.custom),
    KEY_BASS_DB to choice.bassDb,
    KEY_BASS_HZ to choice.bassHz,
    KEY_PUNCH to choice.punch,
    KEY_TREBLE_DB to choice.trebleDb,
    KEY_REVERB to choice.reverb.name,
    KEY_REVERB_AMOUNT to choice.reverbAmount,
    KEY_WIDTH to choice.width,
    KEY_BALANCE to choice.balance,
    KEY_USER_PRESETS to encodeUserPresets(choice.userPresets),
)

/** Remembers the equaliser. A flow, so the sound follows a change at once. Main thread only. */
object EqualiserStore {

    private const val PREFS = "equaliser"

    private var flow: MutableStateFlow<EqualiserChoice>? = null

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun mutable(context: Context): MutableStateFlow<EqualiserChoice> =
        flow ?: MutableStateFlow(choiceFrom(prefs(context).all)).also { flow = it }

    fun state(context: Context): StateFlow<EqualiserChoice> = mutable(context).asStateFlow()

    /** Set while the screen's compare button is held. Never stored. */
    val comparing = MutableStateFlow(false)

    /** What the sound should follow: [state], or the original while [comparing]. */
    fun heard(context: Context): Flow<EqualiserChoice> =
        combine(mutable(context), comparing) { choice, original -> if (original) choice.asOriginal() else choice }

    fun save(context: Context, choice: EqualiserChoice) {
        prefs(context).edit {
            storedForm(choice).forEach { (key, value) ->
                when (value) {
                    is Boolean -> putBoolean(key, value)
                    is Int -> putInt(key, value)
                    is Float -> putFloat(key, value)
                    else -> putString(key, value.toString())
                }
            }
        }
        mutable(context).value = choice
    }
}
