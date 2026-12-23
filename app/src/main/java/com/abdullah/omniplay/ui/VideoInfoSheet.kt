package com.abdullah.omniplay.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.abdullah.omniplay.R
import com.abdullah.omniplay.data.VideoItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun VideoInfoSheet(
    item: VideoItem,
    onDismiss: () -> Unit,
    canResume: Boolean,
    isFavourite: Boolean,
    onToggleFavourite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onPlayNext: (() -> Unit)?,
    onPlay: () -> Unit,
    onPlayFromStart: () -> Unit,
    onShare: () -> Unit,
    onRename: (() -> Unit)?,
    onDelete: (() -> Unit)?,
) {
    val context = LocalContext.current
    val codecName by produceState(initialValue = formatMimeToCodecName(item.mimeType), item.id) {
        value = withContext(Dispatchers.IO) {
            extractVideoCodec(context, item.uri, item.mimeType)
        }
    }

    var showDetails by rememberSaveable(item.id) { mutableStateOf(false) }
    val resolution = if (item.width > 0 && item.height > 0) "${item.width} × ${item.height}" else null

    // Opens fully expanded so every action is in view straight away. The content scrolls, so on a
    // short screen (landscape, small phone) they can all still be reached.
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleLarge,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(horizontal = 24.dp).padding(bottom = 8.dp),
            )

            if (canResume) {
                ActionRow(Icons.Rounded.PlayArrow, stringResource(R.string.continue_resume), onClick = onPlay)
                ActionRow(Icons.Rounded.Replay, stringResource(R.string.video_play_from_start), onClick = onPlayFromStart)
            } else {
                ActionRow(Icons.Rounded.PlayArrow, stringResource(R.string.video_play), onClick = onPlay)
            }
            if (onPlayNext != null) {
                ActionRow(Icons.AutoMirrored.Rounded.PlaylistPlay, stringResource(R.string.video_play_next), onClick = onPlayNext)
            }
            ActionRow(
                if (isFavourite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                stringResource(if (isFavourite) R.string.favourite_remove else R.string.favourite_add),
                onClick = onToggleFavourite,
            )
            ActionRow(
                Icons.AutoMirrored.Rounded.PlaylistAdd,
                stringResource(R.string.playlist_add_to),
                onClick = onAddToPlaylist,
            )
            ActionRow(Icons.Rounded.Share, stringResource(R.string.video_share), onClick = onShare)
            if (onRename != null) {
                ActionRow(Icons.Rounded.Edit, stringResource(R.string.video_rename), onClick = onRename)
            }
            if (onDelete != null) {
                ActionRow(Icons.Rounded.Delete, stringResource(R.string.video_delete), onClick = onDelete)
            }
            ActionRow(
                Icons.Rounded.Info,
                stringResource(R.string.video_details),
                summary = listOfNotNull(resolution, codecName, formatSize(item.sizeBytes).ifEmpty { null })
                    .joinToString(" · "),
                trailing = if (showDetails) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                onClick = { showDetails = !showDetails },
            )

            if (showDetails) {
                Column(Modifier.padding(horizontal = 24.dp)) {
                    DetailRow(stringResource(R.string.details_title), item.title)
                    DetailRow(stringResource(R.string.details_path), item.path.ifEmpty { item.uri.toString() })
                    DetailRow(stringResource(R.string.details_resolution), resolution ?: stringResource(R.string.unknown))
                    DetailRow(stringResource(R.string.details_codec), codecName)
                    DetailRow(stringResource(R.string.details_duration), formatDuration(item.durationMs))
                    DetailRow(stringResource(R.string.details_size), formatSize(item.sizeBytes))
                    if (item.dateAddedSec > 0) {
                        val formattedDate = remember(item.dateAddedSec) {
                            val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                            sdf.format(Date(item.dateAddedSec * 1000L))
                        }
                        DetailRow(stringResource(R.string.details_date), formattedDate)
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionRow(
    icon: ImageVector,
    label: String,
    summary: String? = null,
    trailing: ImageVector? = null,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .heightIn(min = 56.dp)
            .padding(horizontal = 24.dp, vertical = 8.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(12.dp)),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(22.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            if (summary != null) {
                Text(
                    summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (trailing != null) {
            Icon(trailing, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun DetailRow(label: String, value: String) {
    Column(modifier = Modifier.padding(vertical = 6.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}
