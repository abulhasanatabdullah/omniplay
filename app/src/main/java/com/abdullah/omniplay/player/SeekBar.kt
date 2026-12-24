package com.abdullah.omniplay.player

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Slider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.abdullah.omniplay.ui.theme.Amber

/**
 * A thin track with what is played, what is buffered and the A-B points, and a small thumb. The
 * dragging and the accessibility behaviour are Material's slider.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SeekBar(
    fraction: Float,
    buffered: Float,
    marks: List<Float>,
    onScrub: (Float) -> Unit,
    onScrubEnd: () -> Unit,
    /** The unplayed track; white suits the video, a screen that follows the theme passes its own. */
    base: Color = Color.White,
) {
    Slider(
        value = fraction.coerceIn(0f, 1f),
        onValueChange = onScrub,
        onValueChangeFinished = onScrubEnd,
        thumb = {
            Box(Modifier.size(width = 14.dp, height = 40.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(14.dp).background(Amber, CircleShape))
            }
        },
        track = {
            Canvas(Modifier.fillMaxWidth().height(12.dp)) {
                val thick = 3.dp.toPx()
                val top = (size.height - thick) / 2
                fun bar(to: Float, color: Color) = drawRoundRect(
                    color,
                    topLeft = Offset(0f, top),
                    size = Size(size.width * to.coerceIn(0f, 1f), thick),
                    cornerRadius = CornerRadius(thick / 2),
                )
                bar(1f, base.copy(alpha = 0.25f))
                bar(buffered, base.copy(alpha = 0.45f))
                bar(fraction, Amber)
                val mark = 2.dp.toPx()
                marks.forEach {
                    drawRect(
                        Color.White,
                        topLeft = Offset(size.width * it.coerceIn(0f, 1f) - mark / 2, 0f),
                        size = Size(mark, size.height),
                    )
                }
            }
        },
    )
}
