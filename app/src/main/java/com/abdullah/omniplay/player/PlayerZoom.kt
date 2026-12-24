package com.abdullah.omniplay.player

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntSize
import kotlin.math.abs
import kotlin.math.max

private const val MAX_ZOOM = 5f

/**
 * How far the picture is magnified and moved. It never goes below 1x: the resize mode already
 * decides how the video fits, and zoom only enlarges that.
 */
@Stable
class ZoomState {
    var scale by mutableFloatStateOf(1f)
        private set
    var translationX by mutableFloatStateOf(0f)
        private set
    var translationY by mutableFloatStateOf(0f)
        private set

    /**
     * True from the moment a second finger lands, or a zoomed picture starts being dragged, until
     * every finger is lifted. The tap, drag and long-press handlers check it so a pinch is never
     * also a seek, a volume change or a speed boost.
     */
    var gestureActive by mutableStateOf(false)
        internal set

    val isZoomed: Boolean get() = scale > 1f

    fun reset() {
        scale = 1f
        translationX = 0f
        translationY = 0f
    }

    /** Pinch by [zoom] around [centroid] and drag by [pan], inside a view of [size]. */
    internal fun transform(centroid: Offset, pan: Offset, zoom: Float, size: IntSize) {
        val newScale = (scale * zoom).coerceIn(1f, MAX_ZOOM)
        val ratio = newScale / scale
        val cx = centroid.x - size.width / 2f
        val cy = centroid.y - size.height / 2f
        // Keep the point under the fingers where it is, then follow the fingers' own movement.
        translationX = cx - ratio * (cx - translationX) + pan.x
        translationY = cy - ratio * (cy - translationY) + pan.y
        scale = newScale
        clamp(size)
    }

    private fun clamp(size: IntSize) {
        if (scale <= 1f) {
            reset()
            return
        }
        val maxX = (scale - 1f) * size.width / 2f
        val maxY = (scale - 1f) * size.height / 2f
        translationX = translationX.coerceIn(-maxX, maxX)
        translationY = translationY.coerceIn(-maxY, maxY)
    }
}

/**
 * Pinch to zoom, drag to move. This is its own pointer handler on purpose, separate from the tap,
 * drag and long-press ones: it watches in the initial pass and consumes nothing, and tells the
 * others to stand down through [ZoomState.gestureActive]. Consuming would make the long-press
 * handler read the cancelled touch as a held press and start the 2x boost.
 *
 * One finger only moves the picture once it is zoomed in; at 1x a single finger keeps its usual
 * jobs (seek, brightness, volume).
 *
 * [canZoom] is asked on every move. When it says no, two fingers still make the others stand down,
 * and a picture that is already zoomed can still be moved and brought back to 1x.
 */
internal fun Modifier.zoomGestures(
    state: ZoomState,
    enabled: Boolean,
    canZoom: () -> Boolean,
): Modifier = pointerInput(enabled) {
    if (!enabled) return@pointerInput
    awaitEachGesture {
        awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        state.gestureActive = false
        var dragged = Offset.Zero
        var pastSlop = false
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val down = event.changes.count { it.pressed }
            if (down >= 2) {
                state.gestureActive = true
                if (canZoom() || state.isZoomed) {
                    state.transform(event.calculateCentroid(useCurrent = false), event.calculatePan(), event.calculateZoom(), size)
                }
            } else if (down == 1 && state.isZoomed) {
                val pan = event.calculatePan()
                if (!state.gestureActive) {
                    dragged += pan
                    if (max(abs(dragged.x), abs(dragged.y)) > viewConfiguration.touchSlop) pastSlop = true
                }
                if (pastSlop || state.gestureActive) {
                    state.gestureActive = true
                    state.transform(event.calculateCentroid(useCurrent = false), pan, 1f, size)
                }
            }
        } while (event.changes.any { it.pressed })
    }
}
