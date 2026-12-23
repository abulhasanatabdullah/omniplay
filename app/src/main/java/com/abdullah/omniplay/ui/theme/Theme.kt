package com.abdullah.omniplay.ui.theme

import android.app.Activity
import android.graphics.drawable.ColorDrawable
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.abdullah.omniplay.data.ThemeStore

// The "Cinematic Dark" tokens of docs/design/design-system.md.

/** The one warm colour: what is on, what to press, how far you have watched. */
val Amber = Color(0xFFF2B35A)

private val DarkScheme = darkColorScheme(
    primary = Amber,
    onPrimary = Color(0xFF231500),
    primaryContainer = Color(0xFF4A3312),
    onPrimaryContainer = Color(0xFFFFDDB0),
    inversePrimary = Color(0xFF855000),
    // Material paints the selected tab label with this, so it is the accent too.
    secondary = Amber,
    onSecondary = Color(0xFF231500),
    secondaryContainer = Color(0xFF3A2D18),
    onSecondaryContainer = Color(0xFFFFDDB0),
    tertiary = Color(0xFF86C9A2),
    onTertiary = Color(0xFF062414),
    background = Color(0xFF0B0D12),
    onBackground = Color(0xFFF2EFE9),
    surface = Color(0xFF0B0D12),
    onSurface = Color(0xFFF2EFE9),
    surfaceVariant = Color(0xFF1C202B),
    onSurfaceVariant = Color(0xFFA6AAB8),
    surfaceTint = Amber,
    surfaceContainerLowest = Color(0xFF08090D),
    surfaceContainerLow = Color(0xFF13161E),
    surfaceContainer = Color(0xFF13161E),
    surfaceContainerHigh = Color(0xFF1C202B),
    surfaceContainerHighest = Color(0xFF252A37),
    outline = Color(0xFFA6AAB8),
    outlineVariant = Color(0xFF2B3040),
    error = Color(0xFFF28B82),
    onError = Color(0xFF3B0A06),
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF855000),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFFFDDB0),
    onPrimaryContainer = Color(0xFF2A1800),
    inversePrimary = Amber,
    secondary = Color(0xFF855000),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFF6E3C6),
    onSecondaryContainer = Color(0xFF2A1800),
    tertiary = Color(0xFF21663F),
    onTertiary = Color.White,
    background = Color(0xFFF7F5F1),
    onBackground = Color(0xFF191B22),
    surface = Color(0xFFF7F5F1),
    onSurface = Color(0xFF191B22),
    surfaceVariant = Color(0xFFEEEAE3),
    onSurfaceVariant = Color(0xFF575B68),
    surfaceTint = Color(0xFF855000),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color.White,
    surfaceContainer = Color.White,
    surfaceContainerHigh = Color(0xFFEEEAE3),
    surfaceContainerHighest = Color(0xFFE6E1D8),
    outline = Color(0xFF575B68),
    outlineVariant = Color(0xFFD8D3C9),
    error = Color(0xFFB3261E),
    onError = Color.White,
)

/**
 * The app theme, as chosen in Settings. [forceDark] is for the player, which is always dark and
 * never takes wallpaper colours.
 */
@Composable
fun OmniPlayTheme(
    forceDark: Boolean = false,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val choice by remember(context) { ThemeStore.state(context) }.collectAsState()
    val dark = forceDark || choice.mode.isDark(isSystemInDarkTheme())
    val scheme = when {
        !forceDark && choice.wallpaperColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        dark -> DarkScheme
        else -> LightScheme
    }

    // The app's theme can differ from the system's, so the bar icons and the window behind the
    // content have to follow the app.
    val view = LocalView.current
    if (!forceDark && !view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            window.setBackgroundDrawable(ColorDrawable(scheme.background.toArgb()))
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }

    MaterialTheme(colorScheme = scheme, typography = OmniPlayTypography, content = content)
}
