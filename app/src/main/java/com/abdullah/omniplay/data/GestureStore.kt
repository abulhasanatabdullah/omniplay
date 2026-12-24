package com.abdullah.omniplay.data

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** How far a drag moves brightness, volume or the position, compared with normal. */
enum class GestureSensitivity(val factor: Float) {
    LOW(0.5f), NORMAL(1f), HIGH(2f);

    companion object {
        /** Normal for anything not recognised, including a fresh install. */
        fun from(name: String?): GestureSensitivity = entries.firstOrNull { it.name == name } ?: NORMAL
    }
}

/** What a vertical drag changes. */
enum class DragLevel { BRIGHTNESS, VOLUME }

/** What the player's gestures do. The defaults are how they worked before they could be changed. */
data class GestureSettings(
    val brightness: Boolean = true,
    val volume: Boolean = true,
    val dragSeek: Boolean = true,
    val doubleTap: Boolean = true,
    val longPress: Boolean = true,
    val pinchZoom: Boolean = true,
    val doubleTapSeconds: Int = DEFAULT_STEP_SECONDS,
    val swapSides: Boolean = false,
    val sensitivity: GestureSensitivity = GestureSensitivity.NORMAL,
) {
    /** What a vertical drag on this half of the screen changes, or null if that is switched off. */
    fun levelAt(leftHalf: Boolean): DragLevel? =
        if (leftHalf != swapSides) DragLevel.BRIGHTNESS.takeIf { brightness } else DragLevel.VOLUME.takeIf { volume }

    /** How far a double tap jumps; negative for back, 0 when it is switched off. */
    fun doubleTapSeekMs(forward: Boolean): Long = when {
        !doubleTap -> 0L
        forward -> doubleTapSeconds * 1000L
        else -> -doubleTapSeconds * 1000L
    }

    companion object {
        const val DEFAULT_STEP_SECONDS = 10
        val STEP_SECONDS = listOf(5, 10, 15, 30)

        fun stepFrom(seconds: Int): Int = if (seconds in STEP_SECONDS) seconds else DEFAULT_STEP_SECONDS
    }
}

/** Remembers the gesture settings. The gestures read [state] when they run. */
object GestureStore {

    private const val PREFS = "gestures"
    private const val KEY_BRIGHTNESS = "brightness"
    private const val KEY_VOLUME = "volume"
    private const val KEY_DRAG_SEEK = "drag_seek"
    private const val KEY_DOUBLE_TAP = "double_tap"
    private const val KEY_LONG_PRESS = "long_press"
    private const val KEY_PINCH_ZOOM = "pinch_zoom"
    private const val KEY_STEP = "double_tap_seconds"
    private const val KEY_SWAP = "swap_sides"
    private const val KEY_SENSITIVITY = "sensitivity"

    private var flow: MutableStateFlow<GestureSettings>? = null

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun mutable(context: Context): MutableStateFlow<GestureSettings> =
        flow ?: MutableStateFlow(read(prefs(context))).also { flow = it }

    private fun read(p: SharedPreferences): GestureSettings {
        val default = GestureSettings()
        return GestureSettings(
            brightness = p.getBoolean(KEY_BRIGHTNESS, default.brightness),
            volume = p.getBoolean(KEY_VOLUME, default.volume),
            dragSeek = p.getBoolean(KEY_DRAG_SEEK, default.dragSeek),
            doubleTap = p.getBoolean(KEY_DOUBLE_TAP, default.doubleTap),
            longPress = p.getBoolean(KEY_LONG_PRESS, default.longPress),
            pinchZoom = p.getBoolean(KEY_PINCH_ZOOM, default.pinchZoom),
            doubleTapSeconds = GestureSettings.stepFrom(p.getInt(KEY_STEP, default.doubleTapSeconds)),
            swapSides = p.getBoolean(KEY_SWAP, default.swapSides),
            sensitivity = GestureSensitivity.from(p.getString(KEY_SENSITIVITY, null)),
        )
    }

    fun state(context: Context): StateFlow<GestureSettings> = mutable(context).asStateFlow()

    fun save(context: Context, settings: GestureSettings) {
        prefs(context).edit {
            putBoolean(KEY_BRIGHTNESS, settings.brightness)
            putBoolean(KEY_VOLUME, settings.volume)
            putBoolean(KEY_DRAG_SEEK, settings.dragSeek)
            putBoolean(KEY_DOUBLE_TAP, settings.doubleTap)
            putBoolean(KEY_LONG_PRESS, settings.longPress)
            putBoolean(KEY_PINCH_ZOOM, settings.pinchZoom)
            putInt(KEY_STEP, settings.doubleTapSeconds)
            putBoolean(KEY_SWAP, settings.swapSides)
            putString(KEY_SENSITIVITY, settings.sensitivity.name)
        }
        mutable(context).value = settings
    }
}
