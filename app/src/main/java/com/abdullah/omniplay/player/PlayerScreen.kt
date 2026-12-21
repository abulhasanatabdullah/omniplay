package com.abdullah.omniplay.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.waitForUpOrCancellation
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.os.SystemClock
import android.widget.Toast
import com.abdullah.omniplay.data.SubtitleStore
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AspectRatio
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ScreenRotation
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Button
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.material3.TextButton
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.abdullah.omniplay.R
import com.abdullah.omniplay.ui.formatDuration
import com.abdullah.omniplay.ui.formatOffset
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs
import kotlin.math.roundToInt

private const val DOUBLE_TAP_SEEK_MS = 10_000L
private const val CONTROLS_TIMEOUT_MS = 3_500L
private val SLEEP_MINUTES = listOf(15, 30, 60)
private val SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 1.75f, 2f)

/** What the transient centre HUD is currently reporting. */
private enum class Hud { NONE, SEEK, BRIGHTNESS, VOLUME, BOOST, RESIZE }

@Composable
fun PlayerScreen(
    engine: PlaybackEngine,
    inPip: Boolean,
    onBack: () -> Unit,
    onEnterPip: () -> Unit,
    onRotate: () -> Unit,
) {
    val context = LocalContext.current
    val state by engine.state.collectAsStateWithLifecycle()

    var controlsVisible by remember { mutableStateOf(true) }
    var locked by remember { mutableStateOf(false) }
    val zoom = remember { ZoomState() }
    // Zoom belongs to the picture in front of you; a different file starts unzoomed.
    LaunchedEffect(state.currentId) { zoom.reset() }
    var resizeMode by remember { mutableStateOf(ResizeMode.FIT) }
    val resizeLabel = stringResource(
        when (resizeMode) {
            ResizeMode.FIT -> R.string.resize_fit
            ResizeMode.CROP -> R.string.resize_crop
            ResizeMode.STRETCH -> R.string.resize_stretch
        }
    )
    var speedMenuOpen by remember { mutableStateOf(false) }
    var audioMenuOpen by remember { mutableStateOf(false) }
    var textMenuOpen by remember { mutableStateOf(false) }
    var sleepMenuOpen by remember { mutableStateOf(false) }
    val notSubtitleMessage = stringResource(R.string.subtitle_not_supported, SubtitleStore.EXTENSIONS)
    val pickSubtitle = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val subtitle = SubtitleStore.describe(context, uri)
        if (subtitle == null) {
            Toast.makeText(context, notSubtitleMessage, Toast.LENGTH_LONG).show()
        } else {
            SubtitleStore.save(context, state.currentId, uri)
            engine.addSubtitle(subtitle)
        }
    }

    var scrubFraction by remember { mutableFloatStateOf(-1f) }
    var hud by remember { mutableStateOf(Hud.NONE) }
    var hudValue by remember { mutableFloatStateOf(0f) }
    var seekPreviewMs by remember { mutableLongStateOf(0L) }
    var dragSeekTarget by remember { mutableLongStateOf(-1L) }
    var brightness by remember { mutableFloatStateOf(currentBrightness(context)) }
    var speedBeforeBoost by remember { mutableFloatStateOf(1f) }
    var volume by remember { mutableFloatStateOf(-1f) }
    var volumeWritten by remember { mutableFloatStateOf(-1f) }

    // Any popup menu being open keeps the controls on screen: the menus live inside the controls,
    // so hiding them would pull a menu away from under the user's finger. Closing the last menu
    // flips this flag, which restarts the hide timer below from that moment.
    val anyMenuOpen = speedMenuOpen || audioMenuOpen || textMenuOpen || sleepMenuOpen

    // Auto-hide the chrome while something is actually playing.
    LaunchedEffect(controlsVisible, state.playing, locked, anyMenuOpen) {
        if (controlsVisible && state.playing && !locked && !anyMenuOpen) {
            delay(CONTROLS_TIMEOUT_MS)
            controlsVisible = false
        }
    }

    // The transient HUD fades on its own so no gesture has to remember to clear it.
    LaunchedEffect(hud, hudValue, seekPreviewMs, resizeMode) {
        if (hud != Hud.NONE && hud != Hud.BOOST) {
            delay(700)
            hud = Hud.NONE
        }
    }

    // Auto-advance is the player's own queue behaviour now, not something the UI drives.

    // System Back must do exactly what the on-screen back arrow does, or playback survives an
    // exit the user believes closed it. While locked, Back only unlocks.
    BackHandler {
        if (locked) locked = false else onBack()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        AndroidView(
            factory = { ctx -> engine.createView(ctx) },
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = zoom.scale
                    scaleY = zoom.scale
                    translationX = zoom.translationX
                    translationY = zoom.translationY
                },
        )

        if (!inPip) {
            GestureLayer(
                locked = locked,
                zoom = zoom,
                onToggleControls = { controlsVisible = !controlsVisible },
                onDoubleTapSeek = { forward ->
                    engine.seekBy(if (forward) DOUBLE_TAP_SEEK_MS else -DOUBLE_TAP_SEEK_MS)
                    seekPreviewMs = if (forward) DOUBLE_TAP_SEEK_MS else -DOUBLE_TAP_SEEK_MS
                    hud = Hud.SEEK
                },
                onBrightness = { delta ->
                    brightness = (brightness + delta).coerceIn(0.01f, 1f)
                    setWindowBrightness(context, brightness)
                    hudValue = brightness
                    hud = Hud.BRIGHTNESS
                },
                onVolume = { delta ->
                    // The system volume only has ~15 integer steps, so a small drag delta added
                    // to it and truncated would never move it up and would drop it a step on
                    // every event going down. Accumulate in our own float and write the
                    // rounded step. If the system value is not the one we last wrote, the user
                    // used the hardware buttons: start again from where it really is.
                    // The scale runs 0..2: up to 1 it is the system volume, past 1 the system
                    // volume stays at its maximum and the rest is added as gain (see
                    // LoudnessBooster).
                    if (volume < 0f || context.volumeFraction() != volumeWritten) {
                        val system = context.volumeFraction()
                        volume = if (system >= 1f) 1f + engine.state.value.loudnessBoost else system
                    }
                    volume = (volume + delta).coerceIn(0f, 2f)
                    context.setVolumeFraction(volume.coerceAtMost(1f))
                    engine.setLoudnessBoost((volume - 1f).coerceAtLeast(0f))
                    volumeWritten = context.volumeFraction()
                    hudValue = volume
                    hud = Hud.VOLUME
                },
                onSeekDrag = { fractionDelta ->
                    val duration = state.durationMs
                    if (duration > 0) {
                        val base = if (dragSeekTarget >= 0) dragSeekTarget else state.positionMs
                        val target = (base + (fractionDelta * duration)).toLong().coerceIn(0L, duration)
                        dragSeekTarget = target
                        seekPreviewMs = target - state.positionMs
                        hud = Hud.SEEK
                    }
                },
                onSeekDragEnd = {
                    if (dragSeekTarget >= 0) engine.seekTo(dragSeekTarget)
                    dragSeekTarget = -1L
                },
                onBoostStart = {
                    // Remember the speed to return to when the press is released.
                    speedBeforeBoost = engine.state.value.speed
                    engine.setSpeed(2f)
                    hud = Hud.BOOST
                },
                onBoostEnd = {
                    engine.setSpeed(speedBeforeBoost)
                    hud = Hud.NONE
                },
            )

            Hud(hud = hud, value = hudValue, seekMs = seekPreviewMs, absoluteMs = dragSeekTarget, label = resizeLabel)

            if (locked) {
                IconButton(
                    onClick = { locked = false },
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .safeDrawingPadding()
                        .padding(16.dp),
                ) {
                    Icon(Icons.Rounded.Lock, contentDescription = stringResource(R.string.player_unlock), tint = Color.White)
                }
            }

            AnimatedVisibility(
                visible = controlsVisible && !locked && state.error == null,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Controls(
                    title = state.currentTitle,
                    state = state,
                    scrubFraction = scrubFraction,
                    speedMenuOpen = speedMenuOpen,
                    onSpeedMenu = { speedMenuOpen = it },
                    onSpeed = { engine.setSpeed(it); speedMenuOpen = false },
                    audioMenuOpen = audioMenuOpen,
                    onAudioMenu = { audioMenuOpen = it },
                    onAudioTrack = { engine.selectAudioTrack(it); audioMenuOpen = false },
                    onCycleLoop = { engine.cycleLoop() },
                    sleepMenuOpen = sleepMenuOpen,
                    onSleepMenu = { sleepMenuOpen = it },
                    onSleepTimer = { engine.setSleepTimer(it); sleepMenuOpen = false },
                    onSleepAtEnd = { engine.setSleepAtEndOfFile(); sleepMenuOpen = false },
                    textMenuOpen = textMenuOpen,
                    onTextMenu = { textMenuOpen = it },
                    onTextTrack = { engine.selectTextTrack(it); textMenuOpen = false },
                    subtitleDelayMs = state.subtitleDelayMs,
                    onSubtitleDelay = { engine.setSubtitleDelay(it) },
                    onPickSubtitle = {
                        textMenuOpen = false
                        // Subtitle files have no reliable MIME type, so let the picker show everything.
                        pickSubtitle.launch(arrayOf("*/*"))
                    },
                    onTogglePlay = { engine.togglePlay() },
                    onScrub = { scrubFraction = it },
                    onScrubEnd = {
                        if (scrubFraction >= 0f && state.durationMs > 0) {
                            engine.seekTo((scrubFraction * state.durationMs).toLong())
                        }
                        scrubFraction = -1f
                    },
                    onBack = onBack,
                    onLock = { locked = true; controlsVisible = false },
                    onPip = onEnterPip,
                    onRotate = onRotate,
                    onResize = {
                        resizeMode = ResizeMode.entries[(resizeMode.ordinal + 1) % ResizeMode.entries.size]
                        engine.setResizeMode(resizeMode)
                        zoom.reset()
                        hud = Hud.RESIZE
                    },
                    onPrevious = { engine.previous() },
                    onNext = { engine.next() },
                )
            }

            state.error?.let { error ->
                ErrorOverlay(
                    error = error,
                    hasNext = state.hasNext,
                    onRetry = { engine.retry() },
                    onNext = { engine.next() },
                    onBack = onBack,
                )
            }
        }
    }
}

/**
 * Shown instead of the controls when the current file cannot be played. Says what went wrong in
 * plain words and offers the only things that can help: try again, skip to the next file in the
 * queue, or leave.
 */
@Composable
private fun ErrorOverlay(
    error: PlaybackError,
    hasNext: Boolean,
    onRetry: () -> Unit,
    onNext: () -> Unit,
    onBack: () -> Unit,
) {
    val message = stringResource(
        when (error) {
            PlaybackError.UnsupportedFormat -> R.string.player_error_unsupported
            PlaybackError.SourceUnavailable -> R.string.player_error_unavailable
            PlaybackError.DecoderFailed -> R.string.player_error_decoder
            PlaybackError.Unknown -> R.string.player_error_unknown
        }
    )
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.85f))
            .safeDrawingPadding()
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                stringResource(R.string.player_error_title),
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Text(
                message,
                color = Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp, bottom = 24.dp),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = onRetry) { Text(stringResource(R.string.player_error_retry)) }
                if (hasNext) {
                    Button(onClick = onNext) { Text(stringResource(R.string.player_error_next)) }
                }
            }
            OutlinedButton(onClick = onBack, modifier = Modifier.padding(top = 12.dp)) {
                Text(stringResource(R.string.player_error_back), color = Color.White)
            }
        }
    }
}

/**
 * All touch handling for the video surface.
 *
 * Tap, drag and long-press live in three separate pointer handlers rather than one hand-rolled
 * gesture loop: each detector already implements its own slop and timeout correctly, and the
 * long-press observer deliberately does not consume events so it can coexist with the others.
 */
@Composable
private fun GestureLayer(
    locked: Boolean,
    zoom: ZoomState,
    onToggleControls: () -> Unit,
    onDoubleTapSeek: (forward: Boolean) -> Unit,
    onBrightness: (delta: Float) -> Unit,
    onVolume: (delta: Float) -> Unit,
    onSeekDrag: (fractionDelta: Float) -> Unit,
    onSeekDragEnd: () -> Unit,
    onBoostStart: () -> Unit,
    onBoostEnd: () -> Unit,
) {
    Box(
        Modifier
            .fillMaxSize()
            // First, so it sees every touch before the handlers below; see zoomGestures.
            .zoomGestures(zoom, enabled = !locked)
            .pointerInput(locked) {
                if (locked) return@pointerInput
                detectTapGestures(
                    onTap = { if (!zoom.gestureActive) onToggleControls() },
                    onDoubleTap = { offset ->
                        if (!zoom.gestureActive) onDoubleTapSeek(offset.x > size.width / 2f)
                    },
                )
            }
            .pointerInput(locked) {
                if (locked) return@pointerInput
                var axis = 0 // 0 undecided, 1 horizontal seek, 2 vertical
                var startX = 0f
                detectDragGestures(
                    onDragStart = { offset ->
                        axis = 0
                        startX = offset.x
                    },
                    onDragEnd = {
                        if (axis == 1) onSeekDragEnd()
                        axis = 0
                    },
                    onDragCancel = {
                        if (axis == 1) onSeekDragEnd()
                        axis = 0
                    },
                ) { change, drag ->
                    // A pinch, or dragging a zoomed picture, is not a seek or a level change.
                    if (zoom.gestureActive) return@detectDragGestures
                    if (axis == 0) {
                        axis = if (abs(drag.x) > abs(drag.y)) 1 else 2
                    }
                    when (axis) {
                        1 -> onSeekDrag(drag.x / size.width)
                        2 -> {
                            // A full screen height is one whole unit of brightness or volume.
                            val delta = -drag.y / size.height
                            if (startX < size.width / 2f) onBrightness(delta) else onVolume(delta)
                        }
                    }
                    change.consume()
                }
            }
            .pointerInput(locked) {
                if (locked) return@pointerInput
                awaitEachGesture {
                    awaitFirstDown(requireUnconsumed = false)
                    val released = withTimeoutOrNull(viewConfiguration.longPressTimeoutMillis) {
                        waitForUpOrCancellation()
                    }
                    if (released == null && !zoom.gestureActive) {
                        onBoostStart()
                        waitForUpOrCancellation()
                        onBoostEnd()
                    }
                }
            }
    )
}

@Composable
private fun Hud(hud: Hud, value: Float, seekMs: Long, absoluteMs: Long, label: String) {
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
                        color = if (value > 1f) Color(0xFFFFB74D) else Color.White,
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

@Composable
private fun Controls(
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
                            tint = if (state.loopStartMs >= 0) Color(0xFFFFB74D) else Color.White,
                        )
                    }
                    if (state.loopStartMs >= 0) {
                        Text(
                            if (state.loopEndMs >= 0) "A-B" else "A",
                            color = Color(0xFFFFB74D),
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
                            tint = if (sleep.active) Color(0xFFFFB74D) else Color.White,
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

/**
 * The brightness the screen is at right now, as 0..1, so the first swipe continues from it
 * instead of jumping. A window override wins; otherwise (`-1`, "follow the system") it is the
 * system setting, which is 0..255. Falls back to the middle if neither can be read.
 */
private fun currentBrightness(context: android.content.Context): Float {
    val window = (context as? android.app.Activity)?.window
    val override = window?.attributes?.screenBrightness ?: -1f
    if (override >= 0f) return override.coerceIn(0.01f, 1f)
    val system = runCatching {
        android.provider.Settings.System.getInt(
            context.contentResolver,
            android.provider.Settings.System.SCREEN_BRIGHTNESS,
        )
    }.getOrNull() ?: return 0.5f
    return (system / 255f).coerceIn(0.01f, 1f)
}

private fun setWindowBrightness(context: android.content.Context, value: Float) {
    val activity = context as? android.app.Activity ?: return
    val params = activity.window.attributes
    params.screenBrightness = value
    activity.window.attributes = params
}
