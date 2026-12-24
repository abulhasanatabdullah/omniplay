package com.abdullah.omniplay.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.abdullah.omniplay.R
import com.abdullah.omniplay.data.VideoFolder
import com.abdullah.omniplay.data.VideoItem

@Composable
internal fun VideoGrid(
    items: List<VideoItem>,
    onOpen: (VideoItem) -> Unit,
    onInfo: (VideoItem) -> Unit,
    header: (@Composable () -> Unit)? = null,
    progressOf: (VideoItem) -> Float? = { null },
    selection: Set<Long> = emptySet(),
    onSelect: (VideoItem) -> Unit = {},
) {
    val selecting = selection.isNotEmpty()
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = if (isLargeScreen()) 180.dp else 150.dp),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (header != null) {
            item(key = "continue-header", span = { GridItemSpan(maxLineSpan) }) { header() }
        }
        items(items, key = { it.id }) { item ->
            val isSelected = item.id in selection
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .background(if (isSelected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                    .combinedClickable(
                        onClick = { if (selecting) onSelect(item) else onOpen(item) },
                        onLongClick = { onSelect(item) },
                    )
                    .semantics { if (selecting) selected = isSelected }
            ) {
                // Clipped here too, so the progress line follows the thumb's rounded corners.
                Box(Modifier.clip(RoundedCornerShape(14.dp))) {
                    VideoThumb(
                        item = item,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(14.dp)),
                    )
                    DurationBadge(item.durationMs)
                    progressOf(item)?.let { WatchProgressBar(it) }
                    if (isSelected) SelectedMark(Modifier.align(Alignment.TopEnd).padding(6.dp))
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        // Clear of the card's rounded corner, which otherwise cuts the size text.
                        .padding(start = 2.dp, top = 4.dp, bottom = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = item.title,
                            style = MaterialTheme.typography.bodyMedium,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = metaLine(item),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!selecting) {
                        IconButton(
                            onClick = { onInfo(item) },
                            modifier = Modifier.size(28.dp),
                        ) {
                            Icon(
                                Icons.Rounded.MoreVert,
                                contentDescription = stringResource(R.string.video_details),
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun VideoList(
    items: List<VideoItem>,
    onOpen: (VideoItem) -> Unit,
    onInfo: (VideoItem) -> Unit,
    header: (@Composable () -> Unit)? = null,
    progressOf: (VideoItem) -> Float? = { null },
    selection: Set<Long> = emptySet(),
    onSelect: (VideoItem) -> Unit = {},
) {
    val selecting = selection.isNotEmpty()
    LazyColumn(
        contentPadding = listPadding(vertical = 8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (header != null) item(key = "continue-header") { header() }
        items(items, key = { it.id }) { item ->
            VideoRow(
                item,
                progressOf(item),
                onOpen = { if (selecting) onSelect(item) else onOpen(item) },
                onInfo = { onInfo(item) },
                onLongPress = { onSelect(item) },
                selected = if (selecting) item.id in selection else null,
            )
        }
    }
}

@Composable
internal fun VideoRow(
    item: VideoItem,
    progress: Float?,
    onOpen: () -> Unit,
    onInfo: () -> Unit,
    onLongPress: (() -> Unit)? = null,
    /** Null outside multi-select. */
    selected: Boolean? = null,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .background(if (selected == true) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
            .combinedClickable(onClick = onOpen, onLongClick = onLongPress)
            .semantics { if (selected != null) this.selected = selected }
            .padding(start = 16.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
    ) {
        Box(
            modifier = Modifier
                .size(width = 108.dp, height = 61.dp)
                .clip(RoundedCornerShape(8.dp)),
        ) {
            VideoThumb(
                item = item,
                modifier = Modifier.fillMaxSize(),
            )
            DurationBadge(item.durationMs)
            progress?.let { WatchProgressBar(it) }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 12.dp),
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.bodyMedium,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = metaLine(item),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (selected == null) {
            IconButton(onClick = onInfo) {
                Icon(
                    Icons.Rounded.MoreVert,
                    contentDescription = stringResource(R.string.video_details),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        } else {
            // Holds the button's place so that titles do not re-wrap when selection starts.
            Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
                if (selected) SelectedMark()
            }
        }
    }
}

@Composable
private fun SelectedMark(modifier: Modifier = Modifier) {
    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = modifier, tint = MaterialTheme.colorScheme.primary)
}

/** "1.4 GB · 1080p", leaving out whichever is unknown. */
private fun metaLine(item: VideoItem): String =
    listOfNotNull(formatSize(item.sizeBytes).ifEmpty { null }, qualityLabel(item.width, item.height))
        .joinToString(" · ")

@Composable
internal fun FolderList(
    folders: List<VideoFolder>,
    onOpen: (VideoFolder) -> Unit,
    onHide: (VideoFolder) -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding()) {
        items(folders, key = { it.key }) { folder ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpen(folder) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
            ) {
                val cover = folder.cover
                if (cover != null) {
                    VideoThumb(
                        item = cover,
                        modifier = Modifier
                            .size(width = 72.dp, height = 48.dp)
                            .clip(RoundedCornerShape(8.dp)),
                    )
                } else {
                    Icon(
                        Icons.Rounded.Folder,
                        contentDescription = null,
                        modifier = Modifier.size(48.dp),
                    )
                }
                Column(
                    Modifier
                        .weight(1f)
                        .padding(start = 14.dp),
                ) {
                    Text(
                        folder.name,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        pluralStringResource(R.plurals.folder_video_count, folder.count, folder.count),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Box {
                    var menuOpen by remember { mutableStateOf(false) }
                    IconButton(onClick = { menuOpen = true }) {
                        Icon(
                            Icons.Rounded.MoreVert,
                            contentDescription = stringResource(R.string.folder_options),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.folder_hide)) },
                            onClick = {
                                menuOpen = false
                                onHide(folder)
                            },
                        )
                    }
                }
            }
        }
    }
}
