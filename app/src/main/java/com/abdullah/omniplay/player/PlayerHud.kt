package com.abdullah.omniplay.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.abdullah.omniplay.ui.theme.Amber
import com.abdullah.omniplay.ui.formatDuration
import com.abdullah.omniplay.ui.formatOffset
import kotlin.math.roundToInt

/** What the transient centre HUD is currently reporting. */
internal enum class Hud { NONE, SEEK, BRIGHTNESS, VOLUME, BOOST, RESIZE }

@Composable
internal fun Hud(hud: Hud, value: Float, seekMs: Long, absoluteMs: Long, label: String) {
    if (hud == Hud.NONE) return
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .clip(RoundedCornerShape(12.dp))
                .background(Color.Black.copy(alpha = 0.6f))
                .padding(horizontal = 20.dp, vertical = 14.dp),
        ) {
            when (hud) {
                Hud.SEEK -> {
                    Text(formatOffset(seekMs), color = Color.White, style = MaterialTheme.typography.titleMedium)
                    if (absoluteMs >= 0) {
                        Text(
                            formatDuration(absoluteMs),
                            color = Color.White.copy(alpha = 0.7f),
                            style = MaterialTheme.typography.labelMedium,
                        )
                    }
                }
                Hud.BRIGHTNESS, Hud.VOLUME -> {
                    val scale = if (hud == Hud.VOLUME) 2f else 1f
                    Icon(
                        if (hud == Hud.BRIGHTNESS) Icons.Rounded.Brightness6 else Icons.AutoMirrored.Rounded.VolumeUp,
                        contentDescription = null,
                        tint = Color.White,
                    )
                    LinearProgressIndicator(
                        progress = { value / scale },
                        color = if (value > 1f) Amber else Color.White,
                        trackColor = Color.White.copy(alpha = 0.3f),
                        modifier = Modifier
                            .padding(top = 10.dp)
                            .size(width = 120.dp, height = 4.dp),
                    )
                    if (hud == Hud.VOLUME) {
                        Text(
                            "${(value * 100).roundToInt()}%",
                            color = Color.White,
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.padding(top = 6.dp),
                        )
                    }
                }
                Hud.BOOST -> Text("2x", color = Color.White, style = MaterialTheme.typography.titleMedium)
                Hud.RESIZE -> Text(label, color = Color.White, style = MaterialTheme.typography.titleMedium)
                Hud.NONE -> Unit
            }
        }
    }
}
