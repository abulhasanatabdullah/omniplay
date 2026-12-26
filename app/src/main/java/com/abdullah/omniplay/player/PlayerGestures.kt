package com.abdullah.omniplay.player

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.abdullah.omniplay.data.DragLevel
import com.abdullah.omniplay.data.GestureStore
import kotlinx.coroutines.delay

/**
 * What the gestures have done so far, and what the HUD says about it. It belongs to the whole
 * player screen, not to [PlayerGestures]: the gesture layer is gone while in PiP, and the levels
 * have to be there when it comes back.
 */
@Stable
internal class PlayerGestureState(initialBrightness: Float) {
    var hud by mutableStateOf(Hud.NONE)
    var hudValue by mutableFloatStateOf(0f)
    var seekPreviewMs by mutableLongStateOf(0L)
    var dragSeekTarget by mutableLongStateOf(-1L)
    var brightness by mutableFloatStateOf(initialBrightness)
    var boosting by mutableStateOf(false)
    var speedBeforeBoost by mutableFloatStateOf(1f)
    var volume by mutableFloatStateOf(-1f)
    var volumeWritten by mutableFloatStateOf(-1f)
}

@Composable
internal fun rememberPlayerGestureState(context: Context, resizeMode: ResizeMode): PlayerGestureState {
    val gestures = remember { PlayerGestureState(currentBrightness(context)) }

    // The transient HUD fades on its own so no gesture has to remember to clear it.
    LaunchedEffect(gestures.hud, gestures.hudValue, gestures.seekPreviewMs, resizeMode) {
        if (gestures.hud != Hud.NONE && gestures.hud != Hud.BOOST) {
            delay(700)
            gestures.hud = Hud.NONE
        }
    }
    return gestures
}

/**
 * Connects [GestureLayer] to the engine, the window brightness and the system volume.
 *
 * The detectors keep the callbacks they were started with, so a callback must read what can change
 * (playback state, levels, settings) when it runs, never from a plain value captured in composition.
 */
@Composable
internal fun PlayerGestures(
    engine: PlaybackEngine,
    gestures: PlayerGestureState,
    locked: Boolean,
    zoom: ZoomState,
    onToggleControls: () -> Unit,
) {
    val context = LocalContext.current
    val settings = GestureStore.state(context)
    GestureLayer(
        locked = locked,
        zoom = zoom,
        canZoom = { settings.value.pinchZoom },
        onToggleControls = onToggleControls,
        onDoubleTapSeek = { forward ->
            val step = settings.value.doubleTapSeekMs(forward)
            if (step != 0L) {
                engine.seekBy(step)
                gestures.seekPreviewMs = step
                gestures.hud = Hud.SEEK
            }
        },
        onLevelDrag = { leftHalf, delta ->
            val current = settings.value
            val scaled = delta * current.sensitivity.factor
            when (current.levelAt(leftHalf)) {
                DragLevel.BRIGHTNESS -> changeBrightness(context, gestures, scaled)
                DragLevel.VOLUME -> changeVolume(context, engine, gestures, scaled)
                null -> Unit
            }
        },
        onSeekDrag = { fractionDelta ->
            val state = engine.state.value
            val duration = state.durationMs
            val current = settings.value
            if (duration > 0 && current.dragSeek) {
                val base = if (gestures.dragSeekTarget >= 0) gestures.dragSeekTarget else state.positionMs
                val target = (base + (fractionDelta * current.sensitivity.factor * duration)).toLong().coerceIn(0L, duration)
                gestures.dragSeekTarget = target
                gestures.seekPreviewMs = target - state.positionMs
                gestures.hud = Hud.SEEK
            }
        },
        onSeekDragEnd = {
            if (gestures.dragSeekTarget >= 0) engine.seekTo(gestures.dragSeekTarget)
            gestures.dragSeekTarget = -1L
        },
        onBoostStart = {
            if (settings.value.longPress) {
                // Remember the speed to return to when the press is released.
                gestures.speedBeforeBoost = engine.state.value.speed
                engine.setSpeed(2f)
                gestures.hud = Hud.BOOST
                gestures.boosting = true
            }
        },
        onBoostEnd = {
            if (gestures.boosting) {
                engine.setSpeed(gestures.speedBeforeBoost)
                gestures.hud = Hud.NONE
                gestures.boosting = false
            }
        },
    )
}

private fun changeBrightness(context: Context, gestures: PlayerGestureState, delta: Float) {
    gestures.brightness = (gestures.brightness + delta).coerceIn(0.01f, 1f)
    setWindowBrightness(context, gestures.brightness)
    gestures.hudValue = gestures.brightness
    gestures.hud = Hud.BRIGHTNESS
}

private fun changeVolume(context: Context, engine: PlaybackEngine, gestures: PlayerGestureState, delta: Float) {
    // The system volume only has ~15 integer steps, so a small drag delta added
    // to it and truncated would never move it up and would drop it a step on
    // every event going down. Accumulate in our own float and write the
    // rounded step. If the system value is not the one we last wrote, the user
    // used the hardware buttons: start again from where it really is.
    // The scale runs 0..2: up to 1 it is the system volume, past 1 the system
    // volume stays at its maximum and the rest is added as gain (the Boost
    // stage of the sound engine, or libmpv's own).
    if (gestures.volume < 0f || context.volumeFraction() != gestures.volumeWritten) {
        val system = context.volumeFraction()
        gestures.volume = if (system >= 1f) 1f + engine.state.value.loudnessBoost else system
    }
    gestures.volume = (gestures.volume + delta).coerceIn(0f, 2f)
    context.setVolumeFraction(gestures.volume.coerceAtMost(1f))
    engine.setLoudnessBoost((gestures.volume - 1f).coerceAtLeast(0f))
    gestures.volumeWritten = context.volumeFraction()
    gestures.hudValue = gestures.volume
    gestures.hud = Hud.VOLUME
}
