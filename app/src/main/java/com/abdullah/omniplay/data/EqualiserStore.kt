package com.abdullah.omniplay.data

import android.content.Context
import androidx.core.content.edit
import kotlin.math.ln
import kotlin.math.roundToInt
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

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

data class EqualiserChoice(
    val on: Boolean = false,
    val preset: EqualiserPreset = EqualiserPreset.FLAT,
    val custom: List<CurvePoint> = emptyList(),
) {
    val curve: List<CurvePoint> get() = if (preset == EqualiserPreset.CUSTOM) custom else preset.curve

    /** One band moved by hand: the others stay where they were, and it is now the user's own sound. */
    fun withBand(bands: EqualiserBands, index: Int, millibels: Int): EqualiserChoice {
        val levels = levelsFor(curve, bands).toMutableList()
        if (index !in levels.indices) return this
        levels[index] = millibels.coerceIn(bands.minMb, bands.maxMb)
        return copy(preset = EqualiserPreset.CUSTOM, custom = bands.centresHz.zip(levels, ::CurvePoint))
    }
}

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

/** Remembers the equaliser. A flow, so the sound follows a change at once. Main thread only. */
object EqualiserStore {

    private const val PREFS = "equaliser"
    private const val KEY_ON = "on"
    private const val KEY_PRESET = "preset"
    private const val KEY_CUSTOM = "custom"

    private var flow: MutableStateFlow<EqualiserChoice>? = null

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun mutable(context: Context): MutableStateFlow<EqualiserChoice> = flow ?: run {
        val p = prefs(context)
        MutableStateFlow(
            EqualiserChoice(
                on = p.getBoolean(KEY_ON, false),
                preset = EqualiserPreset.from(p.getString(KEY_PRESET, null)),
                custom = decodeCurve(p.getString(KEY_CUSTOM, null)),
            ),
        ).also { flow = it }
    }

    fun state(context: Context): StateFlow<EqualiserChoice> = mutable(context).asStateFlow()

    fun save(context: Context, choice: EqualiserChoice) {
        prefs(context).edit {
            putBoolean(KEY_ON, choice.on)
            putString(KEY_PRESET, choice.preset.name)
            putString(KEY_CUSTOM, encodeCurve(choice.custom))
        }
        mutable(context).value = choice
    }
}
