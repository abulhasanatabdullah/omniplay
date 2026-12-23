package com.abdullah.omniplay.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.abdullah.omniplay.R
import com.abdullah.omniplay.ui.formatDuration
import kotlinx.coroutines.delay

/** The file [id] was opened part-way through, at [positionMs]. */
data class Resumed(val id: Long, val positionMs: Long)

private const val SPINNER_DELAY_MS = 400L

private const val RESUMED_NOTICE_MS = 6_000L

/** A ring round the play button while the file opens or buffers, so it is not a black screen. */
@Composable
internal fun BufferingIndicator(state: PlaybackState) {
    val waiting = state.error == null && (!state.ready || state.buffering)
    var shown by remember { mutableStateOf(false) }
    // A short wait is not worth a flash of spinner.
    LaunchedEffect(waiting) {
        if (waiting) delay(SPINNER_DELAY_MS)
        shown = waiting
    }
    if (!shown) return
    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        CircularProgressIndicator(Modifier.align(Alignment.Center).size(72.dp))
        if (!state.ready) {
            Text(
                stringResource(R.string.player_opening),
                color = Color.White,
                style = MaterialTheme.typography.labelMedium,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 12.dp),
            )
        }
    }
}

/** "Resumed at 42:10 · Start over", for a few seconds after a file opens where it was left. */
@Composable
internal fun ResumedNotice(
    resumed: Resumed?,
    state: PlaybackState,
    onStartOver: () -> Unit,
    onDismiss: () -> Unit,
) {
    if (resumed == null) return
    val showing = resumed.id == state.currentId && state.ready && state.error == null
    LaunchedEffect(resumed, showing) {
        if (showing) {
            delay(RESUMED_NOTICE_MS)
            onDismiss()
        }
    }
    if (!showing) return
    Column(
        verticalArrangement = Arrangement.Bottom,
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxSize()
            .safeDrawingPadding()
            // Above the seek bar, which may be showing at the same time.
            .padding(bottom = 104.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .background(MaterialTheme.colorScheme.surfaceContainer, CircleShape)
                .padding(start = 18.dp, end = 6.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        ) {
            Text(
                stringResource(R.string.player_resumed_at, formatDuration(resumed.positionMs)),
                color = MaterialTheme.colorScheme.onSurface,
                style = MaterialTheme.typography.bodyMedium,
            )
            TextButton(
                onClick = {
                    onStartOver()
                    onDismiss()
                },
            ) { Text(stringResource(R.string.player_start_over)) }
        }
    }
}
