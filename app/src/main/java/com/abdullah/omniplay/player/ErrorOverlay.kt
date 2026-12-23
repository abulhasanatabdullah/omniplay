package com.abdullah.omniplay.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.abdullah.omniplay.R

/**
 * Shown instead of the controls when the current file cannot be played. Says what went wrong in
 * plain words and offers the only things that can help: try again, skip to the next file in the
 * queue, or leave.
 */
@Composable
internal fun ErrorOverlay(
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
