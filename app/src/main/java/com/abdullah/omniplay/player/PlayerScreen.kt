package com.abdullah.omniplay.player

import android.view.View
import android.widget.Toast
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
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.abdullah.omniplay.R
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val CONTROLS_TIMEOUT_MS = 3_500L

@Composable
fun PlayerScreen(
    engine: PlaybackEngine,
    inPip: Boolean,
    onBack: () -> Unit,
    onEnterPip: () -> Unit,
    onRotate: () -> Unit,
    showRotate: Boolean = true,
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
    val pickSubtitle = rememberSubtitlePicker(engine, state.currentId)

    var scrubFraction by remember { mutableFloatStateOf(-1f) }
    val gestures = rememberPlayerGestureState(context, resizeMode)

    val scope = rememberCoroutineScope()
    var videoView by remember { mutableStateOf<View?>(null) }
    var buttonsHeight by remember { mutableIntStateOf(0) }
    var savingFrame by remember { mutableStateOf(false) }

    // Auto-hide the chrome while something is actually playing.
    LaunchedEffect(controlsVisible, state.playing, locked, panel) {
        // An open panel keeps the controls up; closing it restarts the timer from that moment.
        if (controlsVisible && state.playing && !locked && panel == null) {
            delay(CONTROLS_TIMEOUT_MS)
            controlsVisible = false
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
            factory = { ctx -> engine.createView(ctx).also { videoView = it } },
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
            PlayerGestures(
                engine = engine,
                gestures = gestures,
                locked = locked,
                zoom = zoom,
                onToggleControls = { controlsVisible = !controlsVisible },
            )

            Hud(
                hud = gestures.hud,
                value = gestures.hudValue,
                seekMs = gestures.seekPreviewMs,
                absoluteMs = gestures.dragSeekTarget,
                label = resizeLabel,
            )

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
                    showScreenshot = canSaveFrames,
                    onScreenshot = {
                        val view = videoView
                        if (canSaveFrames && view != null && !savingFrame) {
                            savingFrame = true
                            scope.launch {
                                // Leaving the player straight after the tap still saves the picture.
                                withContext(NonCancellable) {
                                    val result = saveFrame(context, view, engine.state.value, resizeMode, zoom)
                                    savingFrame = false
                                    Toast.makeText(context.applicationContext, result.message, Toast.LENGTH_SHORT).show()
                                }
                            }
                        }
                    },
                    onLock = { locked = true; controlsVisible = false },
                    onPip = onEnterPip,
                    onRotate = onRotate,
                    showRotate = showRotate,
                    onResize = {
                        resizeMode = ResizeMode.entries[(resizeMode.ordinal + 1) % ResizeMode.entries.size]
                        engine.setResizeMode(resizeMode)
                        zoom.reset()
                        gestures.hud = Hud.RESIZE
                    },
                    onPrevious = { engine.previous() },
                    onNext = { engine.next() },
                    onButtonsHeight = { buttonsHeight = it },
                )
            }

            if (!locked) {
                // The notice allows for one line of buttons below it; on a narrow screen there are more.
                val extra = with(LocalDensity.current) { buttonsHeight.toDp() - 48.dp }.coerceAtLeast(0.dp)
                Box(Modifier.padding(bottom = extra)) {
                    ResumedNotice(
                        resumed = resumed,
                        state = state,
                        onStartOver = { engine.seekTo(0L) },
                        onDismiss = onResumedDismiss,
                    )
                }
            }

            panel?.takeIf { state.error == null }?.let { open ->
                PlayerPanelHost(
                    panel = open,
                    engine = engine,
                    state = state,
                    onClose = { panel = null },
                    onPickSubtitle = pickSubtitle,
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

private val FrameResult.message: Int
    get() = when (this) {
        FrameResult.SAVED -> R.string.screenshot_saved
        FrameResult.PROTECTED -> R.string.screenshot_protected
        FrameResult.NO_SPACE -> R.string.screenshot_no_space
        FrameResult.FAILED -> R.string.screenshot_failed
    }
