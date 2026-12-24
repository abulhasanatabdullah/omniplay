package com.abdullah.omniplay.ui

import kotlin.math.roundToInt

// The arithmetic of dragging a row in a list of equally tall rows. Pixels, tops measured from the
// top of the list's visible part.

/** Where a row is drawn while the finger wants its top at [held]: never outside the list. */
internal fun shownTop(held: Float, row: Float, viewport: Float): Float =
    held.coerceIn(0f, (viewport - row).coerceAtLeast(0f))

/** The place in the list nearest to a row whose top is at [top], with [scrolled] px above the visible part. */
internal fun dropIndex(top: Float, scrolled: Float, row: Float, lastIndex: Int): Int =
    ((top + scrolled) / row).roundToInt().coerceIn(0, lastIndex.coerceAtLeast(0))

/**
 * How fast to scroll while a row is held at [held]: from -1 (up) through 0 to 1 (down), growing
 * over the last row's height before an edge. [pulled] is how far the finger has moved since it
 * took the row: one picked up at an edge must not scroll until it is pulled that way.
 */
internal fun edgeScroll(held: Float, pulled: Float, row: Float, viewport: Float): Float {
    val top = shownTop(held, row, viewport)
    val below = viewport - row - top
    return when {
        pulled < 0f && top < row -> top / row - 1f
        pulled > 0f && below < row -> 1f - below.coerceAtLeast(0f) / row
        else -> 0f
    }
}
