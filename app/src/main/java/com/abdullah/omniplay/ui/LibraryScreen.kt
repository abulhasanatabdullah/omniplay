package com.abdullah.omniplay.ui

import android.app.Activity
import android.content.Intent
import android.content.IntentSender
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.abdullah.omniplay.R
import com.abdullah.omniplay.SettingsActivity
import com.abdullah.omniplay.SettingsPage
import com.abdullah.omniplay.data.Favourites
import com.abdullah.omniplay.data.History
import com.abdullah.omniplay.data.LibraryState
import com.abdullah.omniplay.data.LibraryViewStore
import com.abdullah.omniplay.data.MediaRepository
import com.abdullah.omniplay.data.Playlists
import com.abdullah.omniplay.data.ResumeStore
import com.abdullah.omniplay.data.SubtitleStore
import com.abdullah.omniplay.data.VideoFolder
import com.abdullah.omniplay.data.VideoItem
import com.abdullah.omniplay.media.VideoFileActions
import com.abdullah.omniplay.player.MediaEntry
import com.abdullah.omniplay.player.NowPlayingControl
import com.abdullah.omniplay.player.PlaybackController
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class LibraryNavTab {
    VIDEOS,
    MUSIC,
    PLAYLISTS,
    FOLDERS,
}

enum class VideoSortOrder {
    DATE_ADDED,
    SIZE,
    NAME,
    DURATION,
}

/**
 * The library screen. Supports Videos and Folders tabs, animated search filtering,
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
    onShowFolders: () -> Unit = {},
    notice: (@Composable () -> Unit)? = null,
    emptyContent: (@Composable () -> Unit)? = null,
    onOpen: (VideoItem, List<VideoItem>) -> Unit,
) {
    val context = LocalContext.current
    var openFolderKey by rememberSaveable { mutableStateOf<String?>(null) }
    val openFolder = remember(state.folders, openFolderKey) {
        state.folders.find { it.key == openFolderKey }
    }

    var isSearchActive by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var searchKind by rememberSaveable { mutableStateOf(SearchKind.ALL) }
    var filter by rememberSaveable { mutableStateOf(VideoFilter.ALL) }
    var sortOrder by remember {
        val saved = LibraryViewStore.sort(context)
        mutableStateOf(VideoSortOrder.entries.firstOrNull { it.name == saved } ?: VideoSortOrder.DATE_ADDED)
    }
    var isGridView by remember { mutableStateOf(LibraryViewStore.isGrid(context)) }
    var selectedVideoForInfo by remember { mutableStateOf<VideoItem?>(null) }
    var showSortSheet by rememberSaveable { mutableStateOf(false) }

    // File actions (rename / delete). The pending operation is kept as plain saveable values so a
    // rotation while the system prompt is up does not lose it.
    val scope = rememberCoroutineScope()
    val shareTitle = stringResource(R.string.video_share_title)
    var renameTargetId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleteConfirmId by rememberSaveable { mutableStateOf<Long?>(null) }
    var pendingKind by rememberSaveable { mutableStateOf("") }
    var pendingId by rememberSaveable { mutableLongStateOf(0L) }
    var pendingName by rememberSaveable { mutableStateOf("") }

    // Multi-select. The ids are saveable, so a rotation keeps what was picked.
    var selection by rememberSaveable { mutableStateOf(longArrayOf()) }
    val selectedIds = remember(selection) { selection.toSet() }
    var addSelectionToPlaylist by rememberSaveable { mutableStateOf(false) }
    var newPlaylistForSelection by rememberSaveable { mutableStateOf(false) }
    var pendingDeleteIds by rememberSaveable { mutableStateOf(longArrayOf()) }
    val shareManyTitle = stringResource(R.string.video_share_many_title)
    fun clearSelection() {
        selection = longArrayOf()
    }
    // Reads `selection`, never `selectedIds`: `::toggleSelected` compares equal from one composition to the
    // next, so the grid and list go on calling the first one they were given, whose plain values are old.
    fun toggleSelected(video: VideoItem) {
        selection = if (video.id in selection) {
            selection.filter { it != video.id }.toLongArray()
        } else {
            selection + video.id
        }
    }

    fun toast(res: Int) = Toast.makeText(context, res, Toast.LENGTH_SHORT).show()

    fun afterChange(deletedId: Long? = null) {
        if (deletedId != null) {
            ResumeStore.clear(context, deletedId)
            Favourites.get(context).forget(deletedId)
            Playlists.get(context).forget(deletedId)
            History.get(context).forget(deletedId)
        }
        MediaRepository.get(context).refresh()
    }

    val grantLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        val kind = pendingKind
        val id = pendingId
        val name = pendingName
        pendingKind = ""
        if (result.resultCode != Activity.RESULT_OK) return@rememberLauncherForActivityResult
        when (kind) {
            KIND_RENAME -> scope.launch {
                val outcome = withContext(Dispatchers.IO) { VideoFileActions.rename(context, id, name) }
                if (outcome is VideoFileActions.Outcome.Done) afterChange() else toast(R.string.rename_failed)
            }
            // The system performed the delete itself; there is nothing left to do but refresh.
            KIND_DELETE_SYSTEM -> afterChange(deletedId = id)
            KIND_DELETE_MANY -> {
                pendingDeleteIds.forEach { afterChange(deletedId = it) }
                pendingDeleteIds = longArrayOf()
                clearSelection()
            }
            KIND_DELETE_DIRECT -> scope.launch {
                val outcome = withContext(Dispatchers.IO) { VideoFileActions.delete(context, id) }
                if (outcome is VideoFileActions.Outcome.Done) afterChange(deletedId = id) else toast(R.string.delete_failed)
            }
        }
    }

    fun launchGrant(sender: IntentSender, kind: String, id: Long, name: String = "") {
        pendingKind = kind
        pendingId = id
        pendingName = name
        grantLauncher.launch(IntentSenderRequest.Builder(sender).build())
    }

    fun startRename(id: Long, fullName: String) {
        scope.launch {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                launchGrant(VideoFileActions.writeRequest(context, id), KIND_RENAME, id, fullName)
                return@launch
            }
            when (val outcome = withContext(Dispatchers.IO) { VideoFileActions.rename(context, id, fullName) }) {
                is VideoFileActions.Outcome.Done -> afterChange()
                is VideoFileActions.Outcome.NeedsGrant -> launchGrant(outcome.sender, KIND_RENAME, id, fullName)
                is VideoFileActions.Outcome.Failed -> toast(R.string.rename_failed)
            }
        }
    }

    fun startDelete(id: Long) {
        if (VideoFileActions.systemConfirmsDelete) {
            // The system dialog is the confirmation, so there is no second one of ours.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                launchGrant(VideoFileActions.deleteRequest(context, listOf(id)), KIND_DELETE_SYSTEM, id)
            }
            return
        }
        scope.launch {
            when (val outcome = withContext(Dispatchers.IO) { VideoFileActions.delete(context, id) }) {
                is VideoFileActions.Outcome.Done -> afterChange(deletedId = id)
                is VideoFileActions.Outcome.NeedsGrant -> launchGrant(outcome.sender, KIND_DELETE_DIRECT, id)
                is VideoFileActions.Outcome.Failed -> toast(R.string.delete_failed)
            }
        }
    }

    fun startDeleteMany(ids: List<Long>) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return
        // Fails as a whole if one of the files has gone in the meantime.
        runCatching { VideoFileActions.deleteRequest(context, ids) }
            .onSuccess {
                pendingDeleteIds = ids.toLongArray()
                launchGrant(it, KIND_DELETE_MANY, 0L)
            }
            .onFailure { toast(R.string.delete_many_failed) }
    }

    fun scanAgain() = MediaRepository.get(context).refresh(force = true)
    fun openSettings() = context.startActivity(Intent(context, SettingsActivity::class.java))
    fun manageHidden() = context.startActivity(
        Intent(context, SettingsActivity::class.java).putExtra(SettingsActivity.EXTRA_PAGE, SettingsPage.LIBRARY.name),
    )

    // Saved positions, re-read only when ResumeStore ticks (e.g. on return from the player).
    val resumeTick by ResumeStore.changes.collectAsState()
    val resumePositions = remember(resumeTick) { ResumeStore.positions(context) }
    val progressOf: (VideoItem) -> Float? = remember(resumePositions) {
        { video -> resumePositions[video.id]?.let { watchProgress(video, it) } }
    }

    val favourites = remember { Favourites.get(context) }
    val favouriteIds by favourites.ids.collectAsState()
    val playlistStore = remember { Playlists.get(context) }
    val playlists by playlistStore.all.collectAsState()
    var playlistTargetId by rememberSaveable { mutableStateOf<Long?>(null) }
    var newPlaylistForId by rememberSaveable { mutableStateOf<Long?>(null) }

    // The one way search is closed: hiding the box always drops the query with it, so a filter
    // can never stay applied while the box is out of sight.
    fun closeSearch() {
        isSearchActive = false
        searchQuery = ""
        searchKind = SearchKind.ALL
    }

    // Search belongs to the list it was opened on. Switching tab, or opening or leaving a folder,
    // closes it. The last scope is saved, so rotation (same scope) keeps an open search.
    val searchScope = "${currentTab.name}/${openFolder?.key.orEmpty()}"
    var lastSearchScope by rememberSaveable { mutableStateOf(searchScope) }
    LaunchedEffect(searchScope) {
        if (lastSearchScope != searchScope) {
            lastSearchScope = searchScope
            closeSearch()
            clearSelection()
        }
    }

    LibraryBackHandler(enabled = isSearchActive) { closeSearch() }

    LibraryBackHandler(enabled = !isSearchActive && currentTab == LibraryNavTab.FOLDERS && openFolder != null) {
        openFolderKey = null
    }

    val selected = remember(state.videos, selectedIds) { state.videos.filter { it.id in selectedIds } }
    LibraryBackHandler(enabled = selected.isNotEmpty()) { clearSelection() }

    Scaffold(
        topBar = {
            if (selected.isNotEmpty()) {
                val allFavourite = selected.all { it.id in favouriteIds }
                SelectionBar(
                    count = selected.size,
                    allFavourite = allFavourite,
                    onClose = ::clearSelection,
                    onFavourite = {
                        favourites.setAll(selected, !allFavourite)
                        toast(if (allFavourite) R.string.favourites_removed else R.string.favourites_added)
                        clearSelection()
                    },
                    onAddToPlaylist = { addSelectionToPlaylist = true },
                    // Too many files for one intent throws rather than sharing a part of them.
                    onShare = {
                        runCatching { VideoFileActions.shareAll(context, selected, shareManyTitle) }
                            .onFailure { toast(R.string.share_failed) }
                    },
                    // Before API 30 each file would need its own prompt, so it stays one at a time.
                    onDelete = if (VideoFileActions.systemConfirmsDelete) {
                        { startDeleteMany(selected.map { it.id }) }
                    } else {
                        null
                    },
                )
            } else if (isSearchActive) {
                SearchBar(searchQuery, onQuery = { searchQuery = it }, onClose = ::closeSearch)
            } else {
                TopAppBar(
                    title = {
                        Text(
                            text = when {
                                currentTab == LibraryNavTab.FOLDERS && openFolder != null -> openFolder.name
                                currentTab == LibraryNavTab.FOLDERS -> stringResource(R.string.tab_folders)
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
                        if (currentTab == LibraryNavTab.VIDEOS || (currentTab == LibraryNavTab.FOLDERS && openFolder != null)) {
                            IconButton(onClick = { isSearchActive = true }) {
                                Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.action_search))
                            }
                            IconButton(onClick = { showSortSheet = true }) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.Sort,
                                    contentDescription = stringResource(R.string.sort_and_view),
                                )
                            }
                        }
                        IconButton(onClick = ::openSettings) {
                            Icon(Icons.Rounded.Settings, contentDescription = stringResource(R.string.settings_open))
                        }
                    },
                )
            }
        },
        modifier = modifier,
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                // So that the search results can keep clear of the keyboard without counting these twice.
                .consumeWindowInsets(padding)
                .fillMaxSize()
        ) {
            notice?.invoke()
            when {
                state.loading && state.videos.isEmpty() -> LoadingLibrary()
                state.videos.isEmpty() && emptyContent != null -> emptyContent()
                isSearchActive -> {
                    val scopeVideos = remember(state.videos, openFolder?.key, currentTab) {
                        if (currentTab == LibraryNavTab.FOLDERS && openFolder != null) {
                            state.videos.filter { it.folderKey == openFolder.key }
                        } else {
                            state.videos
                        }
                    }
                    val found = remember(scopeVideos, searchQuery, sortOrder) {
                        sortAndFilterVideos(scopeVideos, searchQuery, sortOrder)
                    }
                    SearchResults(
                        query = searchQuery,
                        kind = searchKind,
                        onKind = { searchKind = it },
                        videos = found,
                        folders = if (currentTab == LibraryNavTab.VIDEOS) state.folders else null,
                        progressOf = progressOf,
                        onOpen = { onOpen(it, found) },
                        onInfo = { selectedVideoForInfo = it },
                        onOpenFolder = {
                            closeSearch()
                            openFolderKey = it.key
                            onShowFolders()
                        },
                        onClear = { searchQuery = "" },
                        selection = selectedIds,
                        onSelect = ::toggleSelected,
                    )
                }
                currentTab == LibraryNavTab.FOLDERS && openFolder == null -> {
                    if (state.folders.isEmpty()) {
                        EmptyLibrary(hasHiddenFolders, ::scanAgain, ::manageHidden)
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
                    val displayed = remember(rawFolderVideos, sortOrder) {
                        sortAndFilterVideos(rawFolderVideos, "", sortOrder)
                    }
                    when {
                        displayed.isEmpty() -> Centered { Text(stringResource(R.string.empty_videos)) }
                        isGridView -> VideoGrid(
                            items = displayed,
                            progressOf = progressOf,
                            onOpen = { onOpen(it, displayed) },
                            onInfo = { selectedVideoForInfo = it },
                            selection = selectedIds,
                            onSelect = ::toggleSelected,
                        )
                        else -> VideoList(
                            items = displayed,
                            progressOf = progressOf,
                            onOpen = { onOpen(it, displayed) },
                            onInfo = { selectedVideoForInfo = it },
                            selection = selectedIds,
                            onSelect = ::toggleSelected,
                        )
                    }
                }
                state.videos.isEmpty() -> EmptyLibrary(hasHiddenFolders, ::scanAgain, ::manageHidden)
                else -> {
                    val startedIds = remember(resumeTick, resumePositions) {
                        resumePositions.keys + ResumeStore.watched(context)
                    }
                    val displayed = remember(state.videos, filter, startedIds, favouriteIds, sortOrder) {
                        sortAndFilterVideos(filterVideos(state.videos, filter, startedIds, favouriteIds), "", sortOrder)
                    }
                    val continueItems = remember(state.videos, resumeTick) {
                        continueWatching(context, state.videos)
                    }
                    ChoiceChips(
                        listOf(
                            VideoFilter.ALL to stringResource(R.string.filter_all),
                            VideoFilter.UNWATCHED to stringResource(R.string.filter_unwatched),
                            VideoFilter.FAVOURITES to stringResource(R.string.filter_favourites),
                            VideoFilter.LONG to stringResource(R.string.filter_long),
                            VideoFilter.HD to stringResource(R.string.filter_hd),
                        ),
                        selected = filter,
                        onSelect = {
                            filter = it
                            clearSelection()
                        },
                    )
                    // Only on the unfiltered Videos list: not as a fixture of a folder or a
                    // filter, where it would show videos that do not belong there.
                    val listTitle = stringResource(
                        if (sortOrder == VideoSortOrder.DATE_ADDED) R.string.recently_added
                        else R.string.all_videos,
                    )
                    // The grid already insets its items; the list does not.
                    val headerPadding = if (isGridView) 0.dp else 16.dp
                    val header: (@Composable () -> Unit)? =
                        if (filter == VideoFilter.ALL) {
                            {
                                LibraryHeader(continueItems, listTitle, displayed.size, headerPadding) {
                                    if (selectedIds.isEmpty()) onOpen(it, displayed)
                                }
                            }
                        } else {
                            null
                        }
                    when {
                        displayed.isEmpty() -> Centered {
                            Text(
                                stringResource(
                                    if (filter == VideoFilter.FAVOURITES) R.string.favourites_empty else R.string.filter_empty,
                                ),
                                textAlign = TextAlign.Center,
                                modifier = Modifier.padding(horizontal = 32.dp),
                            )
                        }
                        isGridView -> VideoGrid(
                            items = displayed,
                            onOpen = { onOpen(it, displayed) },
                            onInfo = { selectedVideoForInfo = it },
                            header = header,
                            progressOf = progressOf,
                            selection = selectedIds,
                            onSelect = ::toggleSelected,
                        )
                        else -> VideoList(
                            items = displayed,
                            onOpen = { onOpen(it, displayed) },
                            onInfo = { selectedVideoForInfo = it },
                            header = header,
                            progressOf = progressOf,
                            selection = selectedIds,
                            onSelect = ::toggleSelected,
                        )
                    }
                }
            }
        }
    }

    if (showSortSheet) {
        SortViewSheet(
            sortOrder = sortOrder,
            isGrid = isGridView,
            onSort = {
                sortOrder = it
                LibraryViewStore.save(context, it.name, isGridView)
            },
            onGrid = {
                isGridView = it
                LibraryViewStore.save(context, sortOrder.name, it)
            },
            onDismiss = { showSortSheet = false },
        )
    }

    selectedVideoForInfo?.let { video ->
        fun play() {
            val currentVideos = if (currentTab == LibraryNavTab.FOLDERS && openFolder != null) {
                state.videos.filter { it.folderKey == openFolder.key }
            } else {
                state.videos
            }
            selectedVideoForInfo = null
            onOpen(video, currentVideos)
        }
        // Only offered while another video is loaded for it to follow: in a song queue it would
        // play as sound alone, from the start, and lose its saved position.
        val nowPlayingId = remember(video.id) {
            NowPlayingControl.read()?.id?.takeUnless { PlaybackController.isSong(it) }
        }
        VideoInfoSheet(
            item = video,
            onDismiss = { selectedVideoForInfo = null },
            canResume = video.id in resumePositions,
            isFavourite = video.id in favouriteIds,
            onToggleFavourite = { favourites.toggle(video) },
            onPlayNext = if (nowPlayingId != null && nowPlayingId != video.id) {
                {
                    selectedVideoForInfo = null
                    val subtitle = SubtitleStore.get(context, video.id)
                    NowPlayingControl.playNext(MediaEntry(video.id, video.uri, video.title, subtitle))
                    toast(R.string.video_play_next_done)
                }
            } else {
                null
            },
            onAddToPlaylist = {
                selectedVideoForInfo = null
                playlistTargetId = video.id
            },
            onPlay = ::play,
            onPlayFromStart = {
                ResumeStore.clear(context, video.id)
                play()
            },
            onShare = {
                selectedVideoForInfo = null
                VideoFileActions.share(context, video, shareTitle)
            },
            onRename = if (VideoFileActions.canModify) {
                {
                    selectedVideoForInfo = null
                    renameTargetId = video.id
                }
            } else {
                null
            },
            onDelete = if (VideoFileActions.canModify) {
                {
                    selectedVideoForInfo = null
                    if (VideoFileActions.systemConfirmsDelete) startDelete(video.id) else deleteConfirmId = video.id
                }
            } else {
                null
            },
        )
    }

    playlistTargetId?.let { id ->
        val video = state.videos.find { it.id == id }
        if (video == null) {
            playlistTargetId = null
        } else {
            AddToPlaylistSheet(
                files = listOf(video),
                playlists = playlists,
                onSet = { playlist, included -> playlistStore.setAll(playlist.id, listOf(video), included) },
                onNew = {
                    playlistTargetId = null
                    newPlaylistForId = video.id
                },
                onDismiss = { playlistTargetId = null },
            )
        }
    }

    newPlaylistForId?.let { id ->
        PlaylistNameDialog(
            title = stringResource(R.string.playlist_new),
            confirm = stringResource(R.string.playlist_create),
            onDismiss = { newPlaylistForId = null },
            onName = { name ->
                newPlaylistForId = null
                playlistStore.create(name, listOfNotNull(state.videos.find { it.id == id }))
            },
        )
    }

    if (addSelectionToPlaylist && selected.isNotEmpty()) {
        AddToPlaylistSheet(
            files = selected,
            playlists = playlists,
            onSet = { playlist, included ->
                playlistStore.setAll(playlist.id, selected, included)
                toast(if (included) R.string.playlist_added else R.string.playlist_removed)
                addSelectionToPlaylist = false
                clearSelection()
            },
            onNew = {
                addSelectionToPlaylist = false
                newPlaylistForSelection = true
            },
            onDismiss = { addSelectionToPlaylist = false },
        )
    }

    if (newPlaylistForSelection) {
        PlaylistNameDialog(
            title = stringResource(R.string.playlist_new),
            confirm = stringResource(R.string.playlist_create),
            onDismiss = { newPlaylistForSelection = false },
            onName = { name ->
                newPlaylistForSelection = false
                playlistStore.create(name, selected)
                toast(R.string.playlist_added)
                clearSelection()
            },
        )
    }

    renameTargetId?.let { id ->
        val video = state.videos.find { it.id == id }
        if (video == null) {
            renameTargetId = null
        } else {
            RenameDialog(
                video = video,
                onDismiss = { renameTargetId = null },
                onRename = { fullName ->
                    renameTargetId = null
                    startRename(video.id, fullName)
                },
            )
        }
    }

    deleteConfirmId?.let { id ->
        val video = state.videos.find { it.id == id }
        if (video == null) {
            deleteConfirmId = null
        } else {
            AlertDialog(
                onDismissRequest = { deleteConfirmId = null },
                title = { Text(stringResource(R.string.delete_confirm_title)) },
                text = { Text(stringResource(R.string.delete_confirm_body, video.title)) },
                confirmButton = {
                    TextButton(onClick = {
                        deleteConfirmId = null
                        startDelete(video.id)
                    }) { Text(stringResource(R.string.video_delete)) }
                },
                dismissButton = {
                    TextButton(onClick = { deleteConfirmId = null }) { Text(stringResource(R.string.action_cancel)) }
                },
            )
        }
    }
}

private const val KIND_RENAME = "rename"

private const val KIND_DELETE_SYSTEM = "delete_system"

private const val KIND_DELETE_DIRECT = "delete_direct"

private const val KIND_DELETE_MANY = "delete_many"
