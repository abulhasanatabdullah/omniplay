package com.abdullah.omniplay.ui

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.roundToInt

/** From here up a window is a tablet's or an unfolded foldable's. */
private const val LARGE_DP = 600

/** The widest a list gets, so that a row's text and its button stay near each other. */
internal const val LIST_MAX_DP = 720

/** The width the navigation rail takes. */
private const val RAIL_WIDTH_DP = 80

/**
 * Whether a window of this size gets the navigation rail and the wider lists. The smaller side
 * counts as well: a phone on its side is often wider than 600dp, but has no height to spare.
 */
internal fun isLargeWindow(widthDp: Int, heightDp: Int): Boolean =
    widthDp >= LARGE_DP && heightDp >= LARGE_DP

/** What is left of [availableDp] once a list has its widest. */
internal fun spaceBesideList(availableDp: Int): Int = (availableDp - LIST_MAX_DP).coerceAtLeast(0)

@Composable
private fun windowWidthDp(): Int =
    with(LocalDensity.current) { LocalWindowInfo.current.containerSize.width.toDp().value.roundToInt() }

/** Follows the window, so it also changes in split screen and when a foldable is opened. */
@Composable
internal fun isLargeScreen(): Boolean {
    val height = with(LocalDensity.current) {
        LocalWindowInfo.current.containerSize.height.toDp().value.roundToInt()
    }
    return isLargeWindow(windowWidthDp(), height)
}

/**
 * Content padding that keeps a list from growing too wide on a large screen; only [vertical] on a
 * phone. It is padding, not a narrower list, so that the list still scrolls under a thumb at the
 * edge of the screen. The list lines up with the title above it, next to the rail.
 */
@Composable
internal fun listPadding(vertical: Dp = 0.dp): PaddingValues {
    val spare = if (isLargeScreen()) spaceBesideList(windowWidthDp() - RAIL_WIDTH_DP) else 0
    return PaddingValues(top = vertical, end = spare.dp, bottom = vertical)
}

/** As [listPadding], for a list on a screen that covers the rail: this one sits in the middle. */
@Composable
internal fun centredListSpace(): Dp =
    if (isLargeScreen()) (spaceBesideList(windowWidthDp()) / 2).dp else 0.dp

/** No wider than a list on a large screen, and lined up with one; the full width on a phone. */
@Composable
internal fun Modifier.limitToListWidth(): Modifier = if (isLargeScreen()) widthIn(max = LIST_MAX_DP.dp) else this
