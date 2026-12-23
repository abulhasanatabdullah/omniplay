package com.abdullah.omniplay.player

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.abdullah.omniplay.R

/**
 * Shown instead of the controls when the current file cannot be played. Says what went wrong in
 * plain words and offers the only things that can help: try again, skip to the next file in the
 * queue, or leave. The engine's own wording is behind "Show details".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ErrorOverlay(
    error: PlaybackError,
    title: String,
    detail: String?,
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
    val unavailable = error == PlaybackError.SourceUnavailable
    var showDetails by remember(error, title) { mutableStateOf(false) }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.85f))
            .safeDrawingPadding(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(32.dp),
        ) {
            Icon(
                if (unavailable) Icons.Rounded.Folder else Icons.Rounded.Warning,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier
                    .padding(bottom = 12.dp)
                    .size(32.dp),
            )
            Text(
                stringResource(if (unavailable) R.string.player_error_title_unavailable else R.string.player_error_title),
                color = Color.White,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
            Text(
                message,
                color = Color.White.copy(alpha = 0.8f),
                style = MaterialTheme.typography.bodyMedium,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp, bottom = 20.dp),
            )
            FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
                Button(onClick = onRetry) { Text(stringResource(R.string.player_error_retry)) }
                if (hasNext) {
                    OutlinedButton(onClick = onNext) {
                        Text(stringResource(R.string.player_error_next), color = Color.White)
                    }
                }
                OutlinedButton(onClick = onBack) { Text(stringResource(R.string.player_error_back), color = Color.White) }
            }
            TextButton(onClick = { showDetails = !showDetails }, modifier = Modifier.padding(top = 8.dp)) {
                Text(stringResource(if (showDetails) R.string.player_error_hide_details else R.string.player_error_details))
            }
            if (showDetails) {
                Text(
                    listOfNotNull(title.ifBlank { null }, detail ?: error.name).joinToString("\n"),
                    color = Color.White.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.labelMedium,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
