package com.abdullah.omniplay.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.abdullah.omniplay.R
import com.abdullah.omniplay.data.VideoFolder
import com.abdullah.omniplay.data.VideoItem

/** Which kinds of result the search shows. */
internal enum class SearchKind { ALL, VIDEOS, FOLDERS }

/** Takes the place of the title bar while searching. */
@Composable
internal fun SearchBar(
    query: String,
    onQuery: (String) -> Unit,
    onClose: () -> Unit,
    hint: Int = R.string.search_hint,
) {
    val focus = remember { FocusRequester() }
    // Not on coming back to a search with something typed: the results are what is wanted then.
    LaunchedEffect(Unit) { if (query.isEmpty()) focus.requestFocus() }
    TextField(
        value = query,
        onValueChange = onQuery,
        placeholder = { Text(stringResource(hint)) },
        leadingIcon = {
            IconButton(onClick = onClose) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.search_close))
            }
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQuery("") }) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_clear))
                }
            }
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        shape = CircleShape,
        colors = TextFieldDefaults.colors(
            focusedIndicatorColor = Color.Transparent,
            unfocusedIndicatorColor = Color.Transparent,
        ),
        modifier = Modifier
            .limitToListWidth()
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .focusRequester(focus),
    )
}

/** A row of choices of which exactly one is on. */
@Composable
internal fun <T> ChoiceChips(
    options: List<Pair<T, String>>,
    selected: T,
    onSelect: (T) -> Unit,
    horizontalPadding: Dp = 16.dp,
    /** Every choice in sight, on as many lines as it takes; otherwise one line that scrolls. */
    wrap: Boolean = false,
    enabled: Boolean = true,
) {
    val chips: @Composable () -> Unit = {
        options.forEach { (value, label) ->
            FilterChip(
                selected = value == selected,
                onClick = { onSelect(value) },
                enabled = enabled,
                label = { Text(label) },
                shape = CircleShape,
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                ),
            )
        }
    }
    val spacing = Arrangement.spacedBy(8.dp)
    val padding = Modifier.padding(horizontal = horizontalPadding)
    if (wrap) {
        FlowRow(padding, horizontalArrangement = spacing) { chips() }
    } else {
        // Scrolls: five chips do not fit a narrow screen or a large font.
        Row(Modifier.horizontalScroll(rememberScrollState()).then(padding), spacing) { chips() }
    }
}

/**
 * Matching videos and, when [folders] is offered, matching folders. With nothing typed it lists
 * every video in the scope being searched.
 */
@Composable
internal fun SearchResults(
    query: String,
    kind: SearchKind,
    onKind: (SearchKind) -> Unit,
    videos: List<VideoItem>,
    folders: List<VideoFolder>?,
    progressOf: (VideoItem) -> Float?,
    onOpen: (VideoItem) -> Unit,
    onInfo: (VideoItem) -> Unit,
    onOpenFolder: (VideoFolder) -> Unit,
    onClear: () -> Unit,
    selection: Set<Long>,
    onSelect: (VideoItem) -> Unit,
) {
    val selecting = selection.isNotEmpty()
    val trimmed = query.trim()
    val matchingFolders = if (folders == null || trimmed.isEmpty()) {
        emptyList()
    } else {
        folders.filter { it.name.contains(trimmed, ignoreCase = true) }
    }
    val shownKind = if (folders == null) SearchKind.VIDEOS else kind
    val shownVideos = if (shownKind == SearchKind.FOLDERS) emptyList() else videos
    val shownFolders = if (shownKind == SearchKind.VIDEOS) emptyList() else matchingFolders

    // The keyboard is usually up here and must not cover "Clear search" or the last results.
    Column(Modifier.fillMaxSize().imePadding()) {
        if (folders != null) {
            ChoiceChips(
                listOf(
                    SearchKind.ALL to stringResource(R.string.filter_all),
                    SearchKind.VIDEOS to stringResource(R.string.tab_videos),
                    SearchKind.FOLDERS to stringResource(R.string.tab_folders),
                ),
                selected = kind,
                onSelect = onKind,
            )
        }
        if (shownVideos.isEmpty() && shownFolders.isEmpty()) {
            if (trimmed.isEmpty()) return@Column
            // No room for the picture above the keyboard: "Clear search" matters more.
            val keyboardUp = WindowInsets.ime.getBottom(LocalDensity.current) > 0
            StateScreen(
                Icons.Rounded.Search.takeUnless { keyboardUp },
                stringResource(R.string.search_nothing, trimmed),
                stringResource(R.string.search_nothing_hint),
            ) {
                OutlinedButton(onClick = onClear) { Text(stringResource(R.string.search_clear)) }
            }
            return@Column
        }
        LazyColumn(contentPadding = listPadding(vertical = 8.dp), modifier = Modifier.fillMaxSize()) {
            if (shownVideos.isNotEmpty()) {
                if (shownFolders.isNotEmpty()) item(key = "videos-title") { SectionTitle(R.string.tab_videos) }
                items(shownVideos, key = { it.id }) { video ->
                    VideoRow(
                        video,
                        progressOf(video),
                        onOpen = { if (selecting) onSelect(video) else onOpen(video) },
                        onInfo = { onInfo(video) },
                        onLongPress = { onSelect(video) },
                        selected = if (selecting) video.id in selection else null,
                    )
                }
            }
            if (shownFolders.isNotEmpty()) {
                item(key = "folders-title") { SectionTitle(R.string.tab_folders) }
                items(shownFolders, key = { "folder:" + it.key }) { folder -> FolderResult(folder) { onOpenFolder(folder) } }
            }
        }
    }
}

@Composable
private fun SectionTitle(title: Int) {
    Text(
        stringResource(title),
        style = MaterialTheme.typography.titleSmall,
        modifier = Modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .semantics { heading() },
    )
}

@Composable
private fun FolderResult(folder: VideoFolder, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        Icon(Icons.Rounded.Folder, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 16.dp),
        ) {
            Text(folder.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                pluralStringResource(R.plurals.folder_video_count, folder.count, folder.count),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
