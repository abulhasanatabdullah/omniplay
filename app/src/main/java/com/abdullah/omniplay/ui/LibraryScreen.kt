package com.abdullah.omniplay.ui

import android.app.Activity
import android.content.Intent
import android.content.IntentSender
import android.os.Build
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.automirrored.rounded.ViewList
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.abdullah.omniplay.R
import com.abdullah.omniplay.SettingsActivity
import com.abdullah.omniplay.data.LibraryState
import com.abdullah.omniplay.data.MediaRepository
import com.abdullah.omniplay.data.ResumeStore
import com.abdullah.omniplay.data.VideoFolder
import com.abdullah.omniplay.data.VideoItem
import com.abdullah.omniplay.media.VideoFileActions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

enum class LibraryNavTab {
    VIDEOS,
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

    // File actions (rename / delete). The pending operation is kept as plain saveable values so a
    // rotation while the system prompt is up does not lose it.
    val scope = rememberCoroutineScope()
    val shareTitle = stringResource(R.string.video_share_title)
    var renameTargetId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deleteConfirmId by rememberSaveable { mutableStateOf<Long?>(null) }
    var pendingKind by rememberSaveable { mutableStateOf("") }
    var pendingId by rememberSaveable { mutableLongStateOf(0L) }
    var pendingName by rememberSaveable { mutableStateOf("") }

    fun toast(res: Int) = Toast.makeText(context, res, Toast.LENGTH_SHORT).show()

    fun afterChange(deletedId: Long? = null) {
        if (deletedId != null) ResumeStore.clear(context, deletedId)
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
                launchGrant(VideoFileActions.deleteRequest(context, id), KIND_DELETE_SYSTEM, id)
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
                                    contentDescription = stringResource(R.string.action_search),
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
                                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.action_clear))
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
                    val listTitle = stringResource(
                        if (sortOrder == VideoSortOrder.DATE_ADDED) R.string.recently_added
                        else R.string.all_videos,
                    )
                    // The grid already insets its items; the list does not.
                    val headerPadding = if (isGridView) 0.dp else 16.dp
                    val header: (@Composable () -> Unit)? =
                        if (searchQuery.isBlank()) {
                            {
                                LibraryHeader(continueItems, listTitle, displayed.size, headerPadding) {
                                    onOpen(it, displayed)
                                }
                            }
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
