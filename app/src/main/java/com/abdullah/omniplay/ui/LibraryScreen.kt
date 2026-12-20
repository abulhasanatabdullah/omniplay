package com.abdullah.omniplay.ui

import android.content.Intent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.abdullah.omniplay.R
import com.abdullah.omniplay.SettingsActivity
import com.abdullah.omniplay.data.LibraryState
import com.abdullah.omniplay.data.ResumeStore
import com.abdullah.omniplay.data.VideoFolder
import com.abdullah.omniplay.data.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

enum class LibraryNavTab {
    VIDEOS,
    MUSIC,
    FOLDERS,
}

enum class VideoSortOrder {
    DATE_ADDED,
    SIZE,
    NAME,
    DURATION,
}

/**
 * The library screen. Supports Videos, Music, and Folders tabs, animated search filtering,
 * sort order selection, Grid/List view toggling, and video info details bottom sheet.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun LibraryScreen(
    state: LibraryState,
    currentTab: LibraryNavTab,
    modifier: Modifier = Modifier,
    hasHiddenFolders: Boolean = false,
    onHideFolder: (VideoFolder) -> Unit = {},
    onOpen: (VideoItem, List<VideoItem>) -> Unit,
) {
    val context = LocalContext.current
    var openFolderKey by rememberSaveable { mutableStateOf<String?>(null) }
    val openFolder = remember(state.folders, openFolderKey) {
        state.folders.find { it.key == openFolderKey }
    }

    var isSearchActive by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var sortOrder by rememberSaveable { mutableStateOf(VideoSortOrder.DATE_ADDED) }
    var isGridView by rememberSaveable { mutableStateOf(true) }
    var selectedVideoForInfo by remember { mutableStateOf<VideoItem?>(null) }
    var showSortMenu by remember { mutableStateOf(false) }

    // Saved positions, re-read only when ResumeStore ticks (e.g. on return from the player).
    val resumeTick by ResumeStore.changes.collectAsState()
    val resumePositions = remember(resumeTick) { ResumeStore.positions(context) }
    val progressOf: (VideoItem) -> Float? = remember(resumePositions) {
        { video -> resumePositions[video.id]?.let { watchProgress(video, it) } }
    }

    // The one way search is closed: hiding the box always drops the query with it, so a filter
    // can never stay applied while the box is out of sight.
    fun closeSearch() {
        isSearchActive = false
        searchQuery = ""
    }

    // Search belongs to the list it was opened on. Switching tab, or opening or leaving a folder,
    // closes it. The last scope is saved, so rotation (same scope) keeps an open search.
    val searchScope = "${currentTab.name}/${openFolder?.key.orEmpty()}"
    var lastSearchScope by rememberSaveable { mutableStateOf(searchScope) }
    LaunchedEffect(searchScope) {
        if (lastSearchScope != searchScope) {
            lastSearchScope = searchScope
            closeSearch()
        }
    }

    BackHandler(enabled = isSearchActive) { closeSearch() }

    BackHandler(enabled = !isSearchActive && currentTab == LibraryNavTab.FOLDERS && openFolder != null) {
        openFolderKey = null
    }

    Scaffold(
        topBar = {
            Column {
                TopAppBar(
                    title = {
                        Text(
                            text = when {
                                currentTab == LibraryNavTab.FOLDERS && openFolder != null -> openFolder.name
                                currentTab == LibraryNavTab.FOLDERS -> stringResource(R.string.tab_folders)
                                currentTab == LibraryNavTab.MUSIC -> stringResource(R.string.music_title)
                                else -> stringResource(R.string.app_name)
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    navigationIcon = {
                        if (currentTab == LibraryNavTab.FOLDERS && openFolder != null) {
                            IconButton(onClick = { openFolderKey = null }) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                            }
                        }
                    },
                    actions = {
                        IconButton(onClick = { context.startActivity(Intent(context, SettingsActivity::class.java)) }) {
                            Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.settings_open))
                        }
                        if (currentTab == LibraryNavTab.VIDEOS || (currentTab == LibraryNavTab.FOLDERS && openFolder != null)) {
                            IconButton(onClick = { if (isSearchActive) closeSearch() else isSearchActive = true }) {
                                Icon(
                                    if (isSearchActive) Icons.Rounded.Close else Icons.Rounded.Search,
                                    contentDescription = "Search",
                                )
                            }
                            IconButton(onClick = { isGridView = !isGridView }) {
                                Icon(
                                    if (isGridView) Icons.AutoMirrored.Rounded.ViewList else Icons.Rounded.GridView,
                                    contentDescription = if (isGridView) stringResource(R.string.view_list) else stringResource(R.string.view_grid),
                                )
                            }
                            Box {
                                IconButton(onClick = { showSortMenu = true }) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.Sort,
                                        contentDescription = stringResource(R.string.sort_by),
                                    )
                                }
                                DropdownMenu(
                                    expanded = showSortMenu,
                                    onDismissRequest = { showSortMenu = false },
                                ) {
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(stringResource(R.string.sort_date_added))
                                                if (sortOrder == VideoSortOrder.DATE_ADDED) {
                                                    Spacer(Modifier.width(8.dp))
                                                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        },
                                        onClick = {
                                            sortOrder = VideoSortOrder.DATE_ADDED
                                            showSortMenu = false
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(stringResource(R.string.sort_size))
                                                if (sortOrder == VideoSortOrder.SIZE) {
                                                    Spacer(Modifier.width(8.dp))
                                                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        },
                                        onClick = {
                                            sortOrder = VideoSortOrder.SIZE
                                            showSortMenu = false
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(stringResource(R.string.sort_name))
                                                if (sortOrder == VideoSortOrder.NAME) {
                                                    Spacer(Modifier.width(8.dp))
                                                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        },
                                        onClick = {
                                            sortOrder = VideoSortOrder.NAME
                                            showSortMenu = false
                                        },
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Text(stringResource(R.string.sort_duration))
                                                if (sortOrder == VideoSortOrder.DURATION) {
                                                    Spacer(Modifier.width(8.dp))
                                                    Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                                }
                                            }
                                        },
                                        onClick = {
                                            sortOrder = VideoSortOrder.DURATION
                                            showSortMenu = false
                                        },
                                    )
                                }
                            }
                        }
                    },
                )
                AnimatedVisibility(
                    visible = isSearchActive,
                    enter = expandVertically() + fadeIn(),
                    exit = shrinkVertically() + fadeOut(),
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(stringResource(R.string.search_hint)) },
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Clear")
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                    )
                }
            }
        },
        modifier = modifier,
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
        ) {
            when {
                state.loading && state.videos.isEmpty() -> Centered { CircularProgressIndicator() }
                currentTab == LibraryNavTab.MUSIC -> MusicPlaceholder()
                currentTab == LibraryNavTab.FOLDERS && openFolder == null -> {
                    if (state.folders.isEmpty()) {
                        EmptyLibrary(hasHiddenFolders)
                    } else {
                        FolderList(
                            folders = state.folders,
                            onOpen = { openFolderKey = it.key },
                            onHide = { folder ->
                                if (openFolderKey == folder.key) openFolderKey = null
                                onHideFolder(folder)
                            },
                        )
                    }
                }
                currentTab == LibraryNavTab.FOLDERS && openFolder != null -> {
                    val rawFolderVideos = remember(state.videos, openFolder.key) {
                        state.videos.filter { it.folderKey == openFolder.key }
                    }
                    val displayed = remember(rawFolderVideos, searchQuery, sortOrder) {
                        sortAndFilterVideos(rawFolderVideos, searchQuery, sortOrder)
                    }
                    when {
                        displayed.isEmpty() && searchQuery.isNotBlank() -> Centered { Text(stringResource(R.string.search_empty)) }
                        displayed.isEmpty() -> Centered { Text(stringResource(R.string.empty_videos)) }
                        isGridView -> VideoGrid(
                            items = displayed,
                            progressOf = progressOf,
                            onOpen = { onOpen(it, displayed) },
                            onInfo = { selectedVideoForInfo = it },
                        )
                        else -> VideoList(
                            items = displayed,
                            progressOf = progressOf,
                            onOpen = { onOpen(it, displayed) },
                            onInfo = { selectedVideoForInfo = it },
                        )
                    }
                }
                state.videos.isEmpty() -> EmptyLibrary(hasHiddenFolders)
                else -> {
                    val displayed = remember(state.videos, searchQuery, sortOrder) {
                        sortAndFilterVideos(state.videos, searchQuery, sortOrder)
                    }
                    val continueItems = remember(state.videos, resumeTick) {
                        continueWatching(context, state.videos)
                    }
                    // Only on the plain Videos list: not while searching, and not as a fixture of
                    // a folder, where it would show videos from other folders.
                    val header: (@Composable () -> Unit)? =
                        if (searchQuery.isBlank() && continueItems.isNotEmpty()) {
                            { ContinueRow(continueItems) { onOpen(it, displayed) } }
                        } else {
                            null
                        }
                    when {
                        displayed.isEmpty() && searchQuery.isNotBlank() -> Centered { Text(stringResource(R.string.search_empty)) }
                        displayed.isEmpty() -> Centered { Text(stringResource(R.string.empty_videos)) }
                        isGridView -> VideoGrid(
                            items = displayed,
                            onOpen = { onOpen(it, displayed) },
                            onInfo = { selectedVideoForInfo = it },
                            header = header,
                            progressOf = progressOf,
                        )
                        else -> VideoList(
                            items = displayed,
                            onOpen = { onOpen(it, displayed) },
                            onInfo = { selectedVideoForInfo = it },
                            header = header,
                            progressOf = progressOf,
                        )
                    }
                }
            }
        }
    }

    selectedVideoForInfo?.let { video ->
        VideoInfoSheet(
            item = video,
            onDismiss = { selectedVideoForInfo = null },
            onPlay = {
                val currentVideos = if (currentTab == LibraryNavTab.FOLDERS && openFolder != null) {
                    state.videos.filter { it.folderKey == openFolder.key }
                } else {
                    state.videos
                }
                selectedVideoForInfo = null
                onOpen(video, currentVideos)
            },
        )
    }
}

private fun sortAndFilterVideos(
    videos: List<VideoItem>,
    query: String,
    sortOrder: VideoSortOrder,
): List<VideoItem> {
    val filtered = if (query.isNotBlank()) {
        videos.filter { it.title.contains(query.trim(), ignoreCase = true) }
    } else {
        videos
    }
    return when (sortOrder) {
        VideoSortOrder.DATE_ADDED -> filtered.sortedByDescending { it.dateAddedSec }
        VideoSortOrder.SIZE -> filtered.sortedByDescending { it.sizeBytes }
        VideoSortOrder.NAME -> filtered.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
        VideoSortOrder.DURATION -> filtered.sortedByDescending { it.durationMs }
    }
}

/** Nothing to show. When that is because folders are hidden, say where to bring them back. */
@Composable
private fun EmptyLibrary(hasHiddenFolders: Boolean) {
    Centered {
        Text(
            stringResource(if (hasHiddenFolders) R.string.empty_all_hidden else R.string.empty_videos),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 32.dp),
        )
    }
}

@Composable
private fun Centered(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}

@Composable
private fun MusicPlaceholder() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(
            Icons.Rounded.MusicNote,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.primary,
        )
        Text(
            stringResource(R.string.music_coming_soon),
            style = MaterialTheme.typography.titleMedium,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 16.dp),
        )
        Text(
            stringResource(R.string.music_coming_soon_desc),
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 8.dp),
        )
    }
}

/** A video with a saved position, and how far through it that is (0..1). */
private data class ContinueItem(val video: VideoItem, val progress: Float)

/** Unfinished videos, most recently watched first. Ones no longer in the library are skipped. */
private fun continueWatching(context: android.content.Context, videos: List<VideoItem>): List<ContinueItem> {
    val byId = videos.associateBy { it.id }
    return ResumeStore.inProgress(context).mapNotNull { (id, position) ->
        val video = byId[id] ?: return@mapNotNull null
        ContinueItem(video, watchProgress(video, position) ?: 0f)
    }.take(MAX_CONTINUE)
}

private const val MAX_CONTINUE = 10

/** How far through [video] a saved [positionMs] is (0..1), or null when the duration is unknown. */
private fun watchProgress(video: VideoItem, positionMs: Long): Float? =
    if (video.durationMs > 0) (positionMs.toFloat() / video.durationMs).coerceIn(0f, 1f) else null

/** The thin watch-progress line along the bottom of a thumbnail. Place it inside the thumb's Box. */
@Composable
private fun BoxScope.WatchProgressBar(progress: Float) {
    LinearProgressIndicator(
        progress = { progress },
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(3.dp),
    )
}

@Composable
private fun ContinueRow(items: List<ContinueItem>, onOpen: (VideoItem) -> Unit) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 8.dp)) {
        Text(
            text = stringResource(R.string.continue_watching),
            style = MaterialTheme.typography.titleSmall,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(horizontal = 6.dp),
        ) {
            items(items, key = { it.video.id }) { entry ->
                Column(
                    modifier = Modifier
                        .width(160.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpen(entry.video) },
                ) {
                    Box {
                        VideoThumb(
                            item = entry.video,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(10.dp)),
                        )
                        WatchProgressBar(entry.progress)
                    }
                    Text(
                        text = entry.video.title,
                        style = MaterialTheme.typography.bodySmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoGrid(
    items: List<VideoItem>,
    onOpen: (VideoItem) -> Unit,
    onInfo: (VideoItem) -> Unit,
    header: (@Composable () -> Unit)? = null,
    progressOf: (VideoItem) -> Float? = { null },
) {
    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 150.dp),
        contentPadding = PaddingValues(10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (header != null) {
            item(key = "continue-header", span = { GridItemSpan(maxLineSpan) }) { header() }
        }
        items(items, key = { it.id }) { item ->
            Column(
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onOpen(item) }
            ) {
                // Clipped here too, so the progress line follows the thumb's rounded corners.
                Box(Modifier.clip(RoundedCornerShape(12.dp))) {
                    VideoThumb(
                        item = item,
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(12.dp)),
                    )
                    Text(
                        text = formatDuration(item.durationMs),
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(6.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.Black.copy(alpha = 0.65f))
                            .padding(horizontal = 5.dp, vertical = 2.dp),
                    )
                    progressOf(item)?.let { WatchProgressBar(it) }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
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
                            text = formatSize(item.sizeBytes),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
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

@Composable
private fun VideoList(
    items: List<VideoItem>,
    onOpen: (VideoItem) -> Unit,
    onInfo: (VideoItem) -> Unit,
    header: (@Composable () -> Unit)? = null,
    progressOf: (VideoItem) -> Float? = { null },
) {
    LazyColumn(
        contentPadding = PaddingValues(vertical = 8.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        if (header != null) item(key = "continue-header") { header() }
        items(items, key = { it.id }) { item ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpen(item) }
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 110.dp, height = 68.dp)
                        .clip(RoundedCornerShape(8.dp)),
                ) {
                    VideoThumb(
                        item = item,
                        modifier = Modifier.fillMaxSize(),
                    )
                    Text(
                        text = formatDuration(item.durationMs),
                        color = Color.White,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .clip(RoundedCornerShape(4.dp))
                            .background(Color.Black.copy(alpha = 0.65f))
                            .padding(horizontal = 4.dp, vertical = 1.dp),
                    )
                    progressOf(item)?.let { WatchProgressBar(it) }
                }
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.bodyLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val resText = if (item.width > 0 && item.height > 0) "${item.width}x${item.height}" else ""
                    val metaText = listOfNotNull(
                        formatSize(item.sizeBytes).ifEmpty { null },
                        resText.ifEmpty { null },
                    ).joinToString(" • ")
                    if (metaText.isNotEmpty()) {
                        Text(
                            text = metaText,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(onClick = { onInfo(item) }) {
                    Icon(
                        Icons.Rounded.MoreVert,
                        contentDescription = stringResource(R.string.video_details),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderList(
    folders: List<VideoFolder>,
    onOpen: (VideoFolder) -> Unit,
    onHide: (VideoFolder) -> Unit,
) {
    LazyColumn(Modifier.fillMaxSize()) {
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
                        "${folder.count} videos",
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VideoInfoSheet(
    item: VideoItem,
    onDismiss: () -> Unit,
    onPlay: () -> Unit,
) {
    val context = LocalContext.current
    val codecName by produceState(initialValue = formatMimeToCodecName(item.mimeType), item.id) {
        value = withContext(Dispatchers.IO) {
            extractVideoCodec(context, item.uri, item.mimeType)
        }
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
                .padding(bottom = 32.dp),
        ) {
            Text(
                text = stringResource(R.string.video_details),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(bottom = 12.dp),
            )

            DetailRow(
                label = stringResource(R.string.details_title),
                value = item.title,
            )
            DetailRow(
                label = stringResource(R.string.details_path),
                value = item.path.ifEmpty { item.uri.toString() },
            )
            DetailRow(
                label = stringResource(R.string.details_resolution),
                value = if (item.width > 0 && item.height > 0) "${item.width} × ${item.height}" else "Unknown",
            )
            DetailRow(
                label = stringResource(R.string.details_codec),
                value = codecName,
            )
            DetailRow(
                label = stringResource(R.string.details_duration),
                value = formatDuration(item.durationMs),
            )
            DetailRow(
                label = stringResource(R.string.details_size),
                value = formatSize(item.sizeBytes),
            )
            if (item.dateAddedSec > 0) {
                val formattedDate = remember(item.dateAddedSec) {
                    val sdf = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                    sdf.format(Date(item.dateAddedSec * 1000L))
                }
                DetailRow(
                    label = stringResource(R.string.details_date),
                    value = formattedDate,
                )
            }

            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onPlay,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Play Video")
            }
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
