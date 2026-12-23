package com.abdullah.omniplay.player

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import android.os.SystemClock
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.abdullah.omniplay.ui.theme.Amber
import androidx.compose.ui.unit.sp
import com.abdullah.omniplay.R
import com.abdullah.omniplay.ui.formatDuration
import kotlinx.coroutines.delay

private val SLEEP_MINUTES = listOf(15, 30, 60)

private val SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)

@Composable
internal fun Controls(
    title: String,
    state: PlaybackState,
    scrubFraction: Float,
    speedMenuOpen: Boolean,
    onSpeedMenu: (Boolean) -> Unit,
    onSpeed: (Float) -> Unit,
    audioMenuOpen: Boolean,
    onAudioMenu: (Boolean) -> Unit,
    onAudioTrack: (String) -> Unit,
    onCycleLoop: () -> Unit,
    sleepMenuOpen: Boolean,
    onSleepMenu: (Boolean) -> Unit,
    onSleepTimer: (Int?) -> Unit,
    onSleepAtEnd: () -> Unit,
    textMenuOpen: Boolean,
    onTextMenu: (Boolean) -> Unit,
    onTextTrack: (String?) -> Unit,
    subtitleDelayMs: Long,
    onSubtitleDelay: (Long) -> Unit,
    onPickSubtitle: () -> Unit,
    onTogglePlay: () -> Unit,
    onScrub: (Float) -> Unit,
    onScrubEnd: () -> Unit,
    onBack: () -> Unit,
    onLock: () -> Unit,
    onPip: () -> Unit,
    onRotate: () -> Unit,
    onResize: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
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
            IconButton(onClick = onRotate) {
                Icon(Icons.Rounded.ScreenRotation, contentDescription = stringResource(R.string.player_rotate), tint = Color.White)
            }
            IconButton(onClick = onLock) {
                Icon(Icons.Rounded.LockOpen, contentDescription = stringResource(R.string.player_lock), tint = Color.White)
            }
            IconButton(onClick = onPip) {
                Icon(Icons.Rounded.PictureInPictureAlt, contentDescription = stringResource(R.string.player_pip), tint = Color.White)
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
            IconButton(onClick = onTogglePlay) {
                Icon(
                    if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = stringResource(R.string.player_play_pause),
                    tint = Color.White,
                    modifier = Modifier.size(58.dp),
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
            Slider(
                value = fraction.coerceIn(0f, 1f),
                onValueChange = onScrub,
                onValueChangeFinished = onScrubEnd,
                colors = SliderDefaults.colors(
                    thumbColor = Color.White,
                    activeTrackColor = Color.White,
                    inactiveTrackColor = Color.White.copy(alpha = 0.3f),
                ),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "${formatDuration(shownPosition)} / ${formatDuration(state.durationMs)}",
                    color = Color.White,
                    style = MaterialTheme.typography.labelMedium,
                )
                Box(Modifier.weight(1f))
                // Only worth a button when there is something to choose between.
                if (state.audioTracks.size > 1) {
                    Box {
                        IconButton(onClick = { onAudioMenu(true) }) {
                            Icon(Icons.Rounded.Audiotrack, contentDescription = stringResource(R.string.player_audio_track), tint = Color.White)
                        }
                        DropdownMenu(expanded = audioMenuOpen, onDismissRequest = { onAudioMenu(false) }) {
                            state.audioTracks.forEachIndexed { index, track ->
                                DropdownMenuItem(
                                    text = { Text(trackName(track, index)) },
                                    trailingIcon = {
                                        if (track.selected) Icon(Icons.Rounded.Check, contentDescription = stringResource(R.string.player_selected))
                                    },
                                    onClick = { onAudioTrack(track.id) },
                                )
                            }
                        }
                    }
                }
                // Always there: it is also how a subtitle file gets added to a video that has none.
                run {
                    Box {
                        IconButton(onClick = { onTextMenu(true) }) {
                            Icon(Icons.Rounded.Subtitles, contentDescription = stringResource(R.string.player_subtitles), tint = Color.White)
                        }
                        DropdownMenu(expanded = textMenuOpen, onDismissRequest = { onTextMenu(false) }) {
                            val anySelected = state.textTracks.any { it.selected }
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_off)) },
                                trailingIcon = {
                                    if (!anySelected) Icon(Icons.Rounded.Check, contentDescription = stringResource(R.string.player_selected))
                                },
                                onClick = { onTextTrack(null) },
                            )
                            state.textTracks.forEachIndexed { index, track ->
                                DropdownMenuItem(
                                    text = { Text(trackName(track, index)) },
                                    trailingIcon = {
                                        if (track.selected) Icon(Icons.Rounded.Check, contentDescription = stringResource(R.string.player_selected))
                                    },
                                    onClick = { onTextTrack(track.id) },
                                )
                            }
                            if (anySelected) {
                                // Stays open while stepping, so the delay can be tuned against the picture.
                                DropdownMenuItem(
                                    text = {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            TextButton(onClick = { onSubtitleDelay(subtitleDelayMs - SUBTITLE_DELAY_STEP_MS) }) { Text("−") }
                                            Text(
                                                stringResource(R.string.subtitle_delay, subtitleDelayMs / 1000f),
                                                modifier = Modifier.clickable { onSubtitleDelay(0L) },
                                            )
                                            TextButton(onClick = { onSubtitleDelay(subtitleDelayMs + SUBTITLE_DELAY_STEP_MS) }) { Text("+") }
                                        }
                                    },
                                    onClick = {},
                                )
                            }
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.menu_load_from_file)) },
                                onClick = onPickSubtitle,
                            )
                        }
                    }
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
                Box {
                    val sleep = state.sleepTimer
                    IconButton(onClick = { onSleepMenu(true) }) {
                        Icon(
                            Icons.Rounded.Bedtime,
                            contentDescription = stringResource(R.string.player_sleep_timer),
                            tint = if (sleep.active) Amber else Color.White,
                        )
                    }
                    DropdownMenu(expanded = sleepMenuOpen, onDismissRequest = { onSleepMenu(false) }) {
                        // Counts down on screen only while the menu is open; the timer itself runs
                        // in the player's service.
                        val now by produceState(SystemClock.elapsedRealtime(), sleep.endsAtMs) {
                            while (true) {
                                value = SystemClock.elapsedRealtime()
                                delay(1000)
                            }
                        }
                        DropdownMenuItem(
                            text = {
                                Text(
                                    when {
                                        sleep.endsAtMs >= 0 -> stringResource(
                                            R.string.sleep_off_remaining,
                                            formatDuration((sleep.endsAtMs - now).coerceAtLeast(0L)),
                                        )
                                        sleep.atEndOfFile -> stringResource(R.string.sleep_off_at_end)
                                        else -> stringResource(R.string.menu_off)
                                    },
                                )
                            },
                            trailingIcon = {
                                if (!sleep.active) Icon(Icons.Rounded.Check, contentDescription = stringResource(R.string.player_selected))
                            },
                            onClick = { onSleepTimer(null) },
                        )
                        SLEEP_MINUTES.forEach { minutes ->
                            DropdownMenuItem(
                                text = { Text(pluralStringResource(R.plurals.sleep_minutes, minutes, minutes)) },
                                onClick = { onSleepTimer(minutes) },
                            )
                        }
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.sleep_end_of_file)) },
                            onClick = onSleepAtEnd,
                        )
                    }
                }
                Box {
                    IconButton(onClick = { onSpeedMenu(true) }) {
                        Icon(Icons.Rounded.Speed, contentDescription = stringResource(R.string.player_speed), tint = Color.White)
                    }
                    DropdownMenu(expanded = speedMenuOpen, onDismissRequest = { onSpeedMenu(false) }) {
                        SPEEDS.forEach { speed ->
                            DropdownMenuItem(
                                text = { Text(if (speed == 1f) stringResource(R.string.speed_normal) else "${speed}x") },
                                onClick = { onSpeed(speed) },
                            )
                        }
                    }
                }
                IconButton(onClick = onResize) {
                    Icon(Icons.Rounded.AspectRatio, contentDescription = stringResource(R.string.player_resize), tint = Color.White)
                }
            }
        }
    }
}

/** "English · AC3 · 5.1", built from whatever the container told us; starts "Track 2" if no name. */
@Composable
private fun trackName(track: TrackInfo, index: Int): String {
    val language = track.language
        ?.let { java.util.Locale.forLanguageTag(it).displayLanguage.takeIf { name -> name.isNotBlank() } }
    val channels = when (track.channels) {
        0 -> null
        1 -> stringResource(R.string.track_mono)
        2 -> stringResource(R.string.track_stereo)
        6 -> "5.1"
        8 -> "7.1"
        else -> stringResource(R.string.track_channels, track.channels)
    }
    return listOfNotNull(track.label ?: language ?: stringResource(R.string.track_unnamed, index + 1), track.codec, channels)
        .joinToString(" · ")
}
