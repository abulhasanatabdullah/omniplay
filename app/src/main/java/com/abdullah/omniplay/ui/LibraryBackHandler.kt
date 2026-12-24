package com.abdullah.omniplay.ui

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf

/** Whether the library is hidden behind the Now playing screen. */
val LocalLibraryCovered = compositionLocalOf { false }

/**
 * [BackHandler] for the screens inside the library, silent while Now playing covers them.
 *
 * The handler registered last wins. When the activity is recreated, a Scaffold's content is
 * composed after the screen drawn over it, so a plain handler in there would take its Back.
 */
@Composable
internal fun LibraryBackHandler(enabled: Boolean = true, onBack: () -> Unit) {
    BackHandler(enabled = enabled && !LocalLibraryCovered.current, onBack = onBack)
}
