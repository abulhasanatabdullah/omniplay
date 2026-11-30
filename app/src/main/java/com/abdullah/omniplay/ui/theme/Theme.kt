package com.abdullah.omniplay.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val Accent = Color(0xFF38BDF8)
private val AccentDark = Color(0xFF7DD3FC)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF0369A1),
    secondary = Color(0xFF0891B2),
    tertiary = Color(0xFF7C3AED),
)

private val DarkScheme = darkColorScheme(
    primary = AccentDark,
    secondary = Accent,
    tertiary = Color(0xFFC4B5FD),
    background = Color(0xFF101418),
    surface = Color(0xFF101418),
)

@Composable
fun OmniPlayTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val scheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S ->
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        darkTheme -> DarkScheme
        else -> LightScheme
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
