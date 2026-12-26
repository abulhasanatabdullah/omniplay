package com.abdullah.omniplay.player

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs

/**
 * All touch handling for the video surface.
 *
 * Tap, drag and long-press live in three separate pointer handlers rather than one hand-rolled
 * gesture loop: each detector already implements its own slop and timeout correctly, and the
 * long-press observer deliberately does not consume events so it can coexist with the others.
 */
@Composable
internal fun GestureLayer(
    locked: Boolean,
    zoom: ZoomState,
    canZoom: () -> Boolean,
    onToggleControls: () -> Unit,
    onDoubleTapSeek: (forward: Boolean) -> Unit,
    onLevelDrag: (leftHalf: Boolean, delta: Float) -> Unit,
    onSeekDrag: (fractionDelta: Float) -> Unit,
    onSeekDragEnd: () -> Unit,
    onBoostStart: () -> Unit,
    onBoostEnd: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            // First, so it sees every touch before the handlers below; see zoomGestures.
            .zoomGestures(zoom, enabled = !locked, canZoom = canZoom)
            .pointerInput(locked) {
                if (locked) return@pointerInput
                detectTapGestures(
                    onTap = { if (!zoom.gestureActive) onToggleControls() },
                    onDoubleTap = { offset ->
                        if (!zoom.gestureActive) onDoubleTapSeek(offset.x > size.width / 2f)
                    },
                )
            }
            .pointerInput(locked) {
                if (locked) return@pointerInput
                var axis = 0 // 0 undecided, 1 horizontal seek, 2 vertical
                var startX = 0f
                detectDragGestures(
                    onDragStart = { offset ->
                        axis = 0
                        startX = offset.x
                    },
                    onDragEnd = {
                        if (axis == 1) onSeekDragEnd()
                        axis = 0
                    },
                    onDragCancel = {
                        if (axis == 1) onSeekDragEnd()
                        axis = 0
                    },
                ) { change, drag ->
                    // A pinch, or dragging a zoomed picture, is not a seek or a level change.
                    if (zoom.gestureActive) return@detectDragGestures
                    if (axis == 0) {
                        axis = if (abs(drag.x) > abs(drag.y)) 1 else 2
                    }
                    when (axis) {
                        1 -> onSeekDrag(drag.x / size.width)
                        2 -> {
                            // A full screen height is one whole unit of brightness or volume.
                            val delta = -drag.y / size.height
                            onLevelDrag(startX < size.width / 2f, delta)
                        }
                    }
                    change.consume()
                }
            }
            .pointerInput(locked) {
                if (locked) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    // Only a timeout is a long press. A touch that is cancelled (a system panel or
                    // the Home gesture takes it) or becomes a drag also gives null inside, and
                    // no release follows it: the speed would stay at 2x.
                    val ended = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        waitForUpOrCancellation()
                        true
                    }
                    if (ended == null && !zoom.gestureActive) {
                        onBoostStart()
                        try {
                            waitForUpOrCancellation()
                        } finally {
                            onBoostEnd()
                        }
                    }
                }
            }
    )
}
