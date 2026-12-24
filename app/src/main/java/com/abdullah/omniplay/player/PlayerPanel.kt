package com.abdullah.omniplay.player

import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.IconButton
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.LazyColumn
import android.os.SystemClock
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.abdullah.omniplay.R
import com.abdullah.omniplay.ui.formatDuration
import kotlinx.coroutines.delay

private val SLEEP_MINUTES = listOf(15, 30, 60)

private val SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)

/** The choices the player offers beside the picture. */
internal enum class Panel { AUDIO, SUBTITLES, SLEEP, SPEED, QUEUE }

/**
 * A side panel in landscape and a bottom panel in portrait, so the video stays in sight while
 * choosing. A tap outside closes it.
 */
@Composable
internal fun PlayerPanel(
    panel: Panel,
    state: PlaybackState,
    onDismiss: () -> Unit,
    onSpeed: (Float) -> Unit,
    onSkipSilence: (Boolean) -> Unit,
    onAudioTrack: (String) -> Unit,
    onAudioDelay: (Long) -> Unit,
    onTextTrack: (String?) -> Unit,
    onSubtitleDelay: (Long) -> Unit,
    onPickSubtitle: () -> Unit,
    onSleepTimer: (Int?) -> Unit,
    onSleepAtEnd: () -> Unit,
    queue: List<MediaEntry>,
    queueIndex: Int,
    onPlayAt: (Int) -> Unit,
    onQueueMove: (Int, Int) -> Unit,
    onQueueRemove: (Int) -> Unit,
) {
    BoxWithConstraints(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) { detectTapGestures { onDismiss() } },
    ) {
        val landscape = maxWidth > maxHeight
        val surface = MaterialTheme.colorScheme.surfaceContainer
        val placement = if (landscape) {
            Modifier
                .align(Alignment.CenterEnd)
                .width(320.dp)
                .fillMaxHeight()
                .background(surface)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Vertical + WindowInsetsSides.End))
        } else {
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .heightIn(max = maxHeight * 0.6f)
                .background(surface, RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))
        }
        Column(
            placement
                // Taps on the panel itself must not reach the dismiss handler behind it.
                .pointerInput(Unit) { detectTapGestures {} }
                // The queue brings its own lazy list: it can hold a whole folder.
                .then(if (panel == Panel.QUEUE) Modifier else Modifier.verticalScroll(rememberScrollState()))
                .padding(vertical = 8.dp),
        ) {
            Text(
                stringResource(
                    when (panel) {
                        Panel.AUDIO -> R.string.player_audio_track
                        Panel.SUBTITLES -> R.string.player_subtitles
                        Panel.SLEEP -> R.string.player_sleep_timer
                        Panel.SPEED -> R.string.player_speed
                        Panel.QUEUE -> R.string.player_up_next
                    },
                ),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier
                    .padding(horizontal = 20.dp, vertical = 8.dp)
                    .semantics { heading() },
            )
            when (panel) {
                Panel.QUEUE -> QueueList(queue, queueIndex, onPlayAt, onQueueMove, onQueueRemove)
                Panel.AUDIO -> {
                    state.audioTracks.forEachIndexed { index, track ->
                        Choice(trackName(track, index), track.selected) { onAudioTrack(track.id) }
                    }
                    DelayRow(R.string.audio_delay, state.audioDelayMs, AUDIO_DELAY_STEP_MS, onAudioDelay)
                }
                Panel.SPEED -> {
                    // First, or it would be below the edge in landscape.
                    state.skipSilence?.let { SwitchRow(R.string.skip_silence, it, onSkipSilence) }
                    SPEEDS.forEach { speed ->
                        val label = if (speed == 1f) stringResource(R.string.speed_normal)
                        else "${speed.toString().removeSuffix(".0")}×"
                        Choice(label, state.speed == speed) { onSpeed(speed) }
                    }
                }
                Panel.SUBTITLES -> {
                    val anySelected = state.textTracks.any { it.selected }
                    Choice(stringResource(R.string.menu_off), !anySelected) { onTextTrack(null) }
                    state.textTracks.forEachIndexed { index, track ->
                        Choice(trackName(track, index), track.selected) { onTextTrack(track.id) }
                    }
                    if (anySelected) DelayRow(R.string.subtitle_delay, state.subtitleDelayMs, SUBTITLE_DELAY_STEP_MS, onSubtitleDelay)
                    Choice(
                        stringResource(R.string.menu_load_from_file),
                        selected = false,
                        opensScreen = true,
                        onClick = onPickSubtitle,
                    )
                }
                Panel.SLEEP -> SleepChoices(state.sleepTimer, onSleepTimer, onSleepAtEnd)
            }
        }
    }
}

@Composable
internal fun SleepChoices(sleep: SleepTimerState, onSleepTimer: (Int?) -> Unit, onSleepAtEnd: () -> Unit) {
    // Counts down on screen only while the panel is open; the timer itself runs in the player's
    // service.
    val now by produceState(SystemClock.elapsedRealtime(), sleep.endsAtMs) {
        while (true) {
            value = SystemClock.elapsedRealtime()
            delay(1000)
        }
    }
    val off = when {
        sleep.endsAtMs >= 0 -> stringResource(
            R.string.sleep_off_remaining,
            formatDuration((sleep.endsAtMs - now).coerceAtLeast(0L)),
        )
        sleep.atEndOfFile -> stringResource(R.string.sleep_off_at_end)
        else -> stringResource(R.string.menu_off)
    }
    Choice(off, !sleep.active) { onSleepTimer(null) }
    SLEEP_MINUTES.forEach { minutes ->
        Choice(pluralStringResource(R.plurals.sleep_minutes, minutes, minutes), false) { onSleepTimer(minutes) }
    }
    Choice(stringResource(R.string.sleep_end_of_file), false, onClick = onSleepAtEnd)
}

@Composable
private fun Choice(label: String, selected: Boolean, opensScreen: Boolean = false, onClick: () -> Unit) {
    val choosing = if (opensScreen) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier.selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
    }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .then(choosing)
            .heightIn(min = 48.dp)
            .padding(horizontal = 20.dp, vertical = 8.dp),
    ) {
        Text(
            label,
            style = MaterialTheme.typography.bodyMedium,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        }
        if (opensScreen) {
            Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun SwitchRow(@StringRes label: Int, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .heightIn(min = 48.dp)
            .padding(horizontal = 20.dp, vertical = 4.dp),
    ) {
        Text(
            stringResource(label),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = checked, onCheckedChange = null)
    }
}

/** Stays open while stepping, so the delay can be tuned against the picture. Tap the value to reset. */
@Composable
private fun DelayRow(@StringRes label: Int, delayMs: Long, stepMs: Long, onDelay: (Long) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp),
    ) {
        Box(
            contentAlignment = Alignment.CenterStart,
            modifier = Modifier
                .weight(1f)
                .clickable { onDelay(0L) }
                .heightIn(min = 48.dp),
        ) {
            Text(
                stringResource(label, delayMs / 1000f),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
        TextButton(onClick = { onDelay(delayMs - stepMs) }) { Text("−") }
        TextButton(onClick = { onDelay(delayMs + stepMs) }) { Text("+") }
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

/** The files queued, the one playing marked. Its menu moves or drops the others. */
@Composable
private fun QueueList(
    queue: List<MediaEntry>,
    current: Int,
    onPlayAt: (Int) -> Unit,
    onMove: (Int, Int) -> Unit,
    onRemove: (Int) -> Unit,
) {
    val list = rememberLazyListState(initialFirstVisibleItemIndex = current.coerceAtLeast(0))
    LazyColumn(state = list) {
        itemsIndexed(queue) { index, entry ->
            val playing = index == current
            var menu by remember { mutableStateOf(false) }
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .selectable(selected = playing) { onPlayAt(index) }
                    .heightIn(min = 52.dp)
                    .padding(start = 20.dp, end = 4.dp),
            ) {
                Column(Modifier.weight(1f).padding(vertical = 6.dp)) {
                    Text(
                        entry.title,
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (playing) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (playing) {
                        Text(
                            stringResource(R.string.queue_now_playing),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Box {
                    IconButton(onClick = { menu = true }) {
                        Icon(Icons.Rounded.MoreVert, stringResource(R.string.playlist_item_options, entry.title))
                    }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        @Composable
                        fun item(label: Int, action: () -> Unit) = DropdownMenuItem(
                            text = { Text(stringResource(label)) },
                            onClick = { menu = false; action() },
                        )
                        if (index > 0) item(R.string.playlist_move_up) { onMove(index, index - 1) }
                        if (index < queue.lastIndex) item(R.string.playlist_move_down) { onMove(index, index + 1) }
                        if (!playing) item(R.string.queue_remove) { onRemove(index) }
                    }
                }
            }
        }
    }
}
