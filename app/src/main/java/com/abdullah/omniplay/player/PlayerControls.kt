package com.abdullah.omniplay.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.abdullah.omniplay.R
import com.abdullah.omniplay.ui.formatDuration
import com.abdullah.omniplay.ui.theme.Amber

@Composable
internal fun Controls(
    title: String,
    state: PlaybackState,
    scrubFraction: Float,
    onOpenPanel: (Panel) -> Unit,
    onCycleLoop: () -> Unit,
    onTogglePlay: () -> Unit,
    onScrub: (Float) -> Unit,
    onScrubEnd: () -> Unit,
    onBack: () -> Unit,
    showScreenshot: Boolean,
    onScreenshot: () -> Unit,
    onLock: () -> Unit,
    onPip: () -> Unit,
    onRotate: () -> Unit,
    showRotate: Boolean,
    onResize: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    /** How tall the time and the buttons under the seek bar are, which grows as they wrap. */
    onButtonsHeight: (Int) -> Unit,
) {
    val duration = state.durationMs.coerceAtLeast(1L)
    val fraction = if (scrubFraction >= 0f) scrubFraction else state.positionMs.toFloat() / duration
    val shownPosition = if (scrubFraction >= 0f) (scrubFraction * duration).toLong() else state.positionMs

    Box(
        Modifier
            .fillMaxSize()
            // Scrim only where the chrome sits, so the middle of the frame stays untinted.
            .background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.70f),
                    0.22f to Color.Transparent,
                    0.72f to Color.Transparent,
                    1f to Color.Black.copy(alpha = 0.80f),
                )
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(horizontal = 6.dp),
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.player_back), tint = Color.White)
            }
            Text(
                text = title,
                color = Color.White,
                style = MaterialTheme.typography.titleSmall,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(horizontal = 4.dp),
            )
            if (showRotate) {
                IconButton(onClick = onRotate) {
                    Icon(Icons.Rounded.ScreenRotation, contentDescription = stringResource(R.string.player_rotate), tint = Color.White)
                }
            }
            // Up here because the row below is full on a phone held upright.
            if (showScreenshot) {
                // Nothing to save until there is a picture: a file still opening, or sound only.
                val ready = state.videoWidth > 0
                IconButton(onClick = onScreenshot, enabled = ready) {
                    Icon(
                        Icons.Rounded.PhotoCamera,
                        contentDescription = stringResource(R.string.player_screenshot),
                        tint = if (ready) Color.White else Color.White.copy(alpha = 0.35f),
                    )
                }
            }
            IconButton(onClick = onPip) {
                Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = stringResource(R.string.player_pip), tint = Color.White)
            }
            IconButton(onClick = onLock) {
                Icon(Icons.Rounded.LockOpen, contentDescription = stringResource(R.string.player_lock), tint = Color.White)
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(28.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.align(Alignment.Center),
        ) {
            IconButton(onClick = onPrevious) {
                Icon(
                    Icons.Rounded.SkipPrevious,
                    contentDescription = stringResource(R.string.player_previous),
                    tint = Color.White,
                    modifier = Modifier.size(38.dp),
                )
            }
            IconButton(
                onClick = onTogglePlay,
                modifier = Modifier
                    .size(72.dp)
                    .background(Color.White.copy(alpha = 0.16f), CircleShape),
            ) {
                Icon(
                    if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.player_play_pause),
                    tint = Color.White,
                    modifier = Modifier.size(40.dp),
                )
            }
            IconButton(onClick = onNext, enabled = state.hasNext) {
                Icon(
                    Icons.Rounded.SkipNext,
                    contentDescription = stringResource(R.string.player_next),
                    tint = if (state.hasNext) Color.White else Color.White.copy(alpha = 0.35f),
                    modifier = Modifier.size(38.dp),
                )
            }
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .safeDrawingPadding()
                .padding(horizontal = 10.dp, vertical = 6.dp),
        ) {
            SeekBar(
                fraction = fraction,
                buffered = state.bufferedMs.toFloat() / duration,
                marks = listOf(state.loopStartMs, state.loopEndMs).filter { it >= 0 }.map { it.toFloat() / duration },
                onScrub = onScrub,
                onScrubEnd = onScrubEnd,
            )
            // The time and the buttons share a line where they fit; on a narrow screen the buttons
            // move under the time, and onto a second line of their own rather than being squeezed.
            FlowRow(
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth().onSizeChanged { onButtonsHeight(it.height) },
            ) {
                Text(
                    "${formatDuration(shownPosition)} / ${formatDuration(state.durationMs)}",
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                    modifier = Modifier.align(Alignment.CenterVertically),
                )
                FlowRow {
                    // Only worth a button when there is something to choose between.
                    if (state.audioTracks.size > 1) {
                        IconButton(onClick = { onOpenPanel(Panel.AUDIO) }) {
                            Icon(Icons.Rounded.Audiotrack, contentDescription = stringResource(R.string.player_audio_track), tint = Color.White)
                        }
                    }
                    if (state.hasNext || state.hasPrevious) {
                        IconButton(onClick = { onOpenPanel(Panel.QUEUE) }) {
                            Icon(
                                Icons.AutoMirrored.Rounded.PlaylistPlay,
                                contentDescription = stringResource(R.string.player_up_next),
                                tint = Color.White,
                            )
                        }
                    }
                    // Always there: it is also how a subtitle file gets added to a video that has none.
                    IconButton(onClick = { onOpenPanel(Panel.SUBTITLES) }) {
                        Icon(Icons.Rounded.Subtitles, contentDescription = stringResource(R.string.player_subtitles), tint = Color.White)
                    }
                    // The A / A-B label sits on the icon rather than beside it, so the buttons to its
                    // right do not shift when it appears (a second tap would miss).
                    Box {
                        IconButton(onClick = onCycleLoop) {
                            Icon(
                                Icons.Rounded.Repeat,
                                contentDescription = stringResource(R.string.player_ab_repeat),
                                tint = if (state.loopStartMs >= 0) Amber else Color.White,
                            )
                        }
                        if (state.loopStartMs >= 0) {
                            Text(
                                if (state.loopEndMs >= 0) "A-B" else "A",
                                color = Amber,
                                fontSize = 10.sp,
                                modifier = Modifier.align(Alignment.BottomEnd).padding(end = 4.dp, bottom = 2.dp),
                            )
                        }
                    }
                    IconButton(onClick = { onOpenPanel(Panel.SLEEP) }) {
                        Icon(
                            Icons.Rounded.Bedtime,
                            contentDescription = stringResource(R.string.player_sleep_timer),
                            tint = if (state.sleepTimer.active) Amber else Color.White,
                        )
                    }
                    IconButton(onClick = { onOpenPanel(Panel.SPEED) }) {
                        Icon(Icons.Rounded.Speed, contentDescription = stringResource(R.string.player_speed), tint = Color.White)
                    }
                    IconButton(onClick = onResize) {
                        Icon(Icons.Rounded.AspectRatio, contentDescription = stringResource(R.string.player_resize), tint = Color.White)
                    }
                }
            }
        }
    }
}
