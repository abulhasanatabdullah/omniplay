package com.abdullah.omniplay.player

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import android.widget.Toast
import com.abdullah.omniplay.data.SubtitleStore
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.abdullah.omniplay.R
import kotlinx.coroutines.delay

private const val DOUBLE_TAP_SEEK_MS = 10_000L

private const val CONTROLS_TIMEOUT_MS = 3_500L

@Composable
fun PlayerScreen(
    engine: PlaybackEngine,
    inPip: Boolean,
    onBack: () -> Unit,
    onEnterPip: () -> Unit,
    onRotate: () -> Unit,
    resumed: Resumed? = null,
    onResumedDismiss: () -> Unit = {},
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
    var panel by remember { mutableStateOf<Panel?>(null) }
    // Counts queue edits made here, so the list is read again.
    var queueEdits by remember { mutableIntStateOf(0) }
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

    // Auto-hide the chrome while something is actually playing.
    LaunchedEffect(controlsVisible, state.playing, locked, panel) {
        // An open panel keeps the controls up; closing it restarts the timer from that moment.
        if (controlsVisible && state.playing && !locked && panel == null) {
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
        when {
            panel != null -> panel = null
            locked -> locked = false
            else -> onBack()
        }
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

            BufferingIndicator(state)

            AnimatedVisibility(
                visible = controlsVisible && !locked && state.error == null,
                enter = fadeIn(),
                exit = fadeOut(),
            ) {
                Controls(
                    title = state.currentTitle,
                    state = state,
                    scrubFraction = scrubFraction,
                    onOpenPanel = { panel = it },
                    onCycleLoop = { engine.cycleLoop() },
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

            if (!locked) {
                ResumedNotice(
                    resumed = resumed,
                    state = state,
                    onStartOver = { engine.seekTo(0L) },
                    onDismiss = onResumedDismiss,
                )
            }

            panel?.takeIf { state.error == null }?.let { open ->
                PlayerPanel(
                    panel = open,
                    state = state,
                    onDismiss = { panel = null },
                    onSpeed = { engine.setSpeed(it); panel = null },
                    onAudioTrack = { engine.selectAudioTrack(it); panel = null },
                    onTextTrack = { engine.selectTextTrack(it); panel = null },
                    onSubtitleDelay = { engine.setSubtitleDelay(it) },
                    onPickSubtitle = {
                        panel = null
                        // Subtitle files have no reliable MIME type, so let the picker show everything.
                        pickSubtitle.launch(arrayOf("*/*"))
                    },
                    onSleepTimer = { engine.setSleepTimer(it); panel = null },
                    onSleepAtEnd = { engine.setSleepAtEndOfFile(); panel = null },
                    queue = remember(open, state.currentId, queueEdits) {
                        if (open == Panel.QUEUE) engine.queue() else emptyList()
                    },
                    queueIndex = remember(open, state.currentId, queueEdits) { engine.queueIndex() },
                    onPlayAt = { engine.playAt(it); panel = null },
                    onQueueMove = { from, to -> engine.moveInQueue(from, to); queueEdits++ },
                    onQueueRemove = { engine.removeFromQueue(it); queueEdits++ },
                )
            }

            state.error?.let { error ->
                ErrorOverlay(
                    error = error,
                    title = state.currentTitle,
                    detail = state.errorDetail,
                    hasNext = state.hasNext,
                    onRetry = { engine.retry() },
                    onNext = { engine.next() },
                    onBack = onBack,
                )
            }
        }
    }
}
