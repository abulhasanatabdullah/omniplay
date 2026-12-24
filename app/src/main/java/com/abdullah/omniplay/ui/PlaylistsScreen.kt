package com.abdullah.omniplay.ui

import android.content.Intent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.abdullah.omniplay.R
import com.abdullah.omniplay.SettingsActivity
import com.abdullah.omniplay.data.Favourites
import com.abdullah.omniplay.data.History
import com.abdullah.omniplay.data.HistoryEntry
import com.abdullah.omniplay.data.MediaFile
import com.abdullah.omniplay.data.MediaRef
import com.abdullah.omniplay.data.Playlist
import com.abdullah.omniplay.data.PlaylistEntry
import com.abdullah.omniplay.data.Playlists
import com.abdullah.omniplay.data.ResumeStore
import com.abdullah.omniplay.data.Song
import com.abdullah.omniplay.data.VideoItem
import com.abdullah.omniplay.data.dayOf
import com.abdullah.omniplay.data.moved
import com.abdullah.omniplay.player.PlaybackController
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

private const val ROOT = 0L
private const val FAVOURITES = -1L
private const val HISTORY = -2L
private const val FAVOURITE_SONGS = -3L
private val ROW_HEIGHT = 76.dp

/**
 * The Playlists tab: favourites and the user's playlists. [videos] and [songs] are the library as
 * shown, so [hiddenKeys] is only needed to tell a hidden file from one that is gone.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PlaylistsScreen(
    videos: List<VideoItem>,
    songs: List<Song>,
    hiddenKeys: Set<String>,
    modifier: Modifier = Modifier,
    onPlay: (VideoItem, List<VideoItem>) -> Unit,
) {
    val context = LocalContext.current
    val store = remember { Playlists.get(context) }
    val favourites = remember { Favourites.get(context) }
    val playlists by store.all.collectAsState()
    val favouriteIds by favourites.ids.collectAsState()
    val history = remember { History.get(context) }
    val historyEntries by history.entries.collectAsState()
    val historyOn by history.enabled.collectAsState()
    var clearing by rememberSaveable { mutableStateOf(false) }

    var open by rememberSaveable { mutableLongStateOf(ROOT) }
    var creating by rememberSaveable { mutableStateOf(false) }
    var renaming by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }

    val playlist = playlists.firstOrNull { it.id == open }
    // A deleted playlist has nothing left to show.
    val fixed = open == FAVOURITES || open == FAVOURITE_SONGS || open == HISTORY
    val showing = if (fixed || playlist != null) open else ROOT
    LibraryBackHandler(enabled = showing != ROOT) { open = ROOT }

    fun shown(list: Playlist) = list.entries.filter {
        it.video?.folderKey !in hiddenKeys && it.song?.folderKey !in hiddenKeys
    }
    // Videos go to the player screen; songs play without one.
    val play: (MediaFile, List<MediaFile>) -> Unit = { file, queue ->
        when (file) {
            is VideoItem -> onPlay(file, queue.filterIsInstance<VideoItem>())
            is Song -> queue.filterIsInstance<Song>().let {
                PlaybackController.playSongs(context, it, it.indexOf(file))
            }
        }
    }
    val favouriteSongs = remember(songs, favouriteIds) { songs.filter { it.id in favouriteIds } }
    val favouriteVideos = remember(videos, favouriteIds) { videos.filter { it.id in favouriteIds } }
    val watched = remember(historyEntries, hiddenKeys) {
        historyEntries.filter { it.video?.folderKey !in hiddenKeys }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        when (showing) {
                            ROOT -> stringResource(R.string.tab_playlists)
                            FAVOURITES -> stringResource(R.string.filter_favourites)
                            FAVOURITE_SONGS -> stringResource(R.string.favourite_songs)
                            HISTORY -> stringResource(R.string.history_title)
                            else -> playlist?.name.orEmpty()
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    if (showing != ROOT) {
                        IconButton(onClick = { open = ROOT }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, stringResource(R.string.player_back))
                        }
                    }
                },
                actions = {
                    if (showing == ROOT) {
                        IconButton(onClick = { context.startActivity(Intent(context, SettingsActivity::class.java)) }) {
                            Icon(Icons.Rounded.Settings, stringResource(R.string.settings_open))
                        }
                    } else if (showing == HISTORY) {
                        if (watched.isNotEmpty()) {
                            IconButton(onClick = { clearing = true }) {
                                Icon(Icons.Rounded.Delete, stringResource(R.string.history_clear))
                            }
                        }
                    } else if (playlist != null) {
                        Box {
                            IconButton(onClick = { menu = true }) {
                                Icon(Icons.Rounded.MoreVert, stringResource(R.string.playlist_options))
                            }
                            DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.rename_confirm)) },
                                    onClick = { menu = false; renaming = true },
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.video_delete)) },
                                    onClick = { menu = false; deleting = true },
                                )
                            }
                        }
                    }
                },
            )
        },
        modifier = modifier,
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize()) {
            when {
                showing == ROOT -> LazyColumn(contentPadding = listPadding()) {
                    item {
                        RootRow(
                            Icons.Rounded.Favorite,
                            stringResource(R.string.filter_favourites),
                            count(favouriteVideos.size),
                        ) { open = FAVOURITES }
                    }
                    item {
                        RootRow(
                            Icons.Rounded.MusicNote,
                            stringResource(R.string.favourite_songs),
                            count(favouriteSongs.size, MediaRef.AUDIO),
                        ) { open = FAVOURITE_SONGS }
                    }
                    item {
                        RootRow(
                            Icons.Rounded.History,
                            stringResource(R.string.history_title),
                            stringResource(if (historyOn) R.string.history_period else R.string.history_off),
                        ) { open = HISTORY }
                    }
                    item { RootRow(Icons.Rounded.Add, stringResource(R.string.playlist_new), null) { creating = true } }
                    itemsIndexed(playlists, key = { _, it -> it.id }) { _, list ->
                        RootRow(Icons.AutoMirrored.Rounded.PlaylistPlay, list.name, count(shown(list).size, list.kind)) {
                            open = list.id
                        }
                    }
                }
                showing == FAVOURITES -> if (favouriteVideos.isEmpty()) {
                    EmptyText(R.string.favourites_empty)
                } else {
                    PlayButtons(favouriteVideos, play)
                    LazyColumn(contentPadding = listPadding()) {
                        itemsIndexed(favouriteVideos, key = { _, it -> it.id }) { _, video ->
                            EntryRow(
                                name = video.title,
                                file = video,
                                onOpen = { play(video, favouriteVideos) },
                                menu = listOf(R.string.favourite_remove to { favourites.toggle(video) }),
                            )
                        }
                    }
                }
                showing == FAVOURITE_SONGS -> if (favouriteSongs.isEmpty()) {
                    EmptyText(R.string.favourite_songs_empty)
                } else {
                    PlayButtons(favouriteSongs, play)
                    LazyColumn(contentPadding = listPadding()) {
                        itemsIndexed(favouriteSongs, key = { _, it -> it.id }) { _, song ->
                            EntryRow(
                                name = song.title,
                                file = song,
                                onOpen = { play(song, favouriteSongs) },
                                menu = listOf(R.string.favourite_remove to { favourites.toggle(song) }),
                            )
                        }
                    }
                }
                showing == HISTORY -> if (watched.isEmpty()) {
                    EmptyText(if (historyOn) R.string.history_empty else R.string.history_off_body)
                } else {
                    HistoryList(
                        entries = watched,
                        onPlay = { video -> onPlay(video, videos.filter { it.folderKey == video.folderKey }) },
                        onRemove = { history.remove(it.rowId) },
                    )
                }
                playlist != null -> {
                    val entries = shown(playlist)
                    if (entries.isEmpty()) {
                        EmptyText(R.string.playlist_empty)
                    } else {
                        PlayButtons(entries.mapNotNull { it.file }, play)
                        Entries(
                            entries = entries,
                            onPlay = play,
                            onRemove = { store.remove(it.rowId) },
                            onMove = { rowId, target -> store.move(playlist.id, rowId, target) },
                        )
                    }
                }
            }
        }
    }

    if (clearing) {
        ClearHistoryDialog(onDismiss = { clearing = false }, onClear = { clearing = false; history.clear() })
    }
    if (creating) {
        PlaylistNameDialog(
            title = stringResource(R.string.playlist_new),
            confirm = stringResource(R.string.playlist_create),
            onDismiss = { creating = false },
            onName = { creating = false; store.create(it) },
        )
    }
    if (renaming && playlist != null) {
        PlaylistNameDialog(
            title = stringResource(R.string.playlist_rename),
            confirm = stringResource(R.string.rename_confirm),
            initial = playlist.name,
            onDismiss = { renaming = false },
            onName = { renaming = false; store.rename(playlist.id, it) },
        )
    }
    if (deleting && playlist != null) {
        AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(stringResource(R.string.playlist_delete_title)) },
            text = { Text(stringResource(R.string.playlist_delete_body, playlist.name)) },
            confirmButton = {
                TextButton(onClick = {
                    deleting = false
                    open = ROOT
                    store.delete(playlist.id)
                }) { Text(stringResource(R.string.video_delete)) }
            },
            dismissButton = {
                TextButton(onClick = { deleting = false }) { Text(stringResource(R.string.action_cancel)) }
            },
        )
    }
}

@Composable
internal fun ClearHistoryDialog(onDismiss: () -> Unit, onClear: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.history_clear_title)) },
        text = { Text(stringResource(R.string.history_clear_body)) },
        confirmButton = { TextButton(onClick = onClear) { Text(stringResource(R.string.history_clear)) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** History under day headings, each video with how far it was watched. */
@Composable
private fun HistoryList(
    entries: List<HistoryEntry>,
    onPlay: (VideoItem) -> Unit,
    onRemove: (HistoryEntry) -> Unit,
) {
    val context = LocalContext.current
    val tick by ResumeStore.changes.collectAsState()
    val positions = remember(tick) { ResumeStore.positions(context) }
    val finished = remember(tick) { ResumeStore.watched(context) }
    val zone = remember { ZoneId.systemDefault() }
    val today = LocalDate.now(zone)
    val days = remember(entries, zone) { entries.groupBy { dayOf(it.playedAtMs, zone) } }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding()) {
        days.forEach { (day, ofDay) ->
            item(key = day.toEpochDay().unaryMinus() - 1) {
                Text(
                    when (day) {
                        today -> stringResource(R.string.history_today)
                        today.minusDays(1) -> stringResource(R.string.history_yesterday)
                        else -> day.format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM))
                    },
                    style = MaterialTheme.typography.titleSmall,
                    modifier = Modifier.padding(start = 16.dp, top = 12.dp, bottom = 4.dp).semantics { heading() },
                )
            }
            itemsIndexed(ofDay, key = { _, it -> it.rowId }) { _, entry ->
                val video = entry.video
                val progress = video?.let { v -> positions[v.id]?.let { watchProgress(v, it) } }
                EntryRow(
                    name = entry.name,
                    file = video,
                    detail = when {
                        progress != null -> stringResource(R.string.history_percent, (progress * 100).toInt())
                        video != null && video.id in finished -> stringResource(R.string.history_finished)
                        else -> null
                    },
                    onOpen = video?.let { { onPlay(it) } },
                    menu = listOf(R.string.history_remove to { onRemove(entry) }),
                )
            }
        }
    }
}

@Composable
private fun count(files: Int, kind: String? = null) = pluralStringResource(
    if (kind == MediaRef.AUDIO) R.plurals.song_count else R.plurals.folder_video_count,
    files,
    files,
)

@Composable
private fun EmptyText(text: Int) {
    Centered {
        Text(stringResource(text), textAlign = TextAlign.Center, modifier = Modifier.padding(horizontal = 32.dp))
    }
}

@Composable
private fun RootRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    summary: String?,
    onClick: () -> Unit,
) {
    ListItem(
        headlineContent = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        supportingContent = summary?.let { { Text(it) } },
        leadingContent = {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier.size(48.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                }
            }
        },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

@Composable
private fun PlayButtons(files: List<MediaFile>, onPlay: (MediaFile, List<MediaFile>) -> Unit) {
    val context = LocalContext.current
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(16.dp, 8.dp)) {
        Button(onClick = { onPlay(files.first(), files) }, enabled = files.isNotEmpty()) {
            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.video_play_short))
        }
        OutlinedButton(
            onClick = {
                val songs = files.filterIsInstance<Song>()
                // For songs the player keeps the list's own order, so shuffle can be turned off.
                if (songs.isNotEmpty()) {
                    PlaybackController.playSongs(context, songs, songs.indices.random(), shuffle = true)
                } else {
                    files.shuffled().let { onPlay(it.first(), it) }
                }
            },
            enabled = files.size > 1,
        ) {
            Icon(Icons.Rounded.Shuffle, contentDescription = null)
            Spacer(Modifier.width(6.dp))
            Text(stringResource(R.string.playlist_shuffle))
        }
    }
}

/** A playlist's videos or songs. The handle drags a row; the menu does the same for TalkBack. */
@Composable
private fun Entries(
    entries: List<PlaylistEntry>,
    onPlay: (MediaFile, List<MediaFile>) -> Unit,
    onRemove: (PlaylistEntry) -> Unit,
    onMove: (rowId: Long, targetRowId: Long) -> Unit,
) {
    // The order on screen while a drag is going on; saved when the finger lifts.
    val order = remember(entries) { entries.toMutableStateList() }
    var dragged by remember(entries) { mutableLongStateOf(0L) }
    var offset by remember(entries) { mutableFloatStateOf(0f) }
    val rowPx = with(LocalDensity.current) { ROW_HEIGHT.toPx() }

    fun finish() {
        val to = order.indexOfFirst { it.rowId == dragged }
        if (to >= 0 && entries[to].rowId != dragged) onMove(dragged, entries[to].rowId) else dragged = 0L
        offset = 0f
    }

    LazyColumn(Modifier.fillMaxSize(), contentPadding = listPadding()) {
        itemsIndexed(order, key = { _, it -> it.rowId }) { index, entry ->
            val moving = dragged == entry.rowId
            val menu = buildList {
                if (index > 0) add(R.string.playlist_move_up to { onMove(entry.rowId, order[index - 1].rowId) })
                if (index < order.lastIndex) {
                    add(R.string.playlist_move_down to { onMove(entry.rowId, order[index + 1].rowId) })
                }
                add(R.string.playlist_remove to { onRemove(entry) })
            }
            EntryRow(
                name = entry.name,
                file = entry.file,
                onOpen = entry.file?.let { file -> { onPlay(file, order.mapNotNull { it.file }) } },
                menu = menu,
                modifier = Modifier
                    .zIndex(if (moving) 1f else 0f)
                    .graphicsLayer { translationY = if (moving) offset else 0f },
                handle = {
                    Icon(
                        Icons.Rounded.DragHandle,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .size(40.dp)
                            .pointerInput(entry.rowId, order) {
                                detectVerticalDragGestures(
                                    onDragStart = { dragged = entry.rowId; offset = 0f },
                                    onDragEnd = ::finish,
                                    onDragCancel = ::finish,
                                ) { change, amount ->
                                    change.consume()
                                    offset += amount
                                    val at = order.indexOfFirst { it.rowId == entry.rowId }
                                    val step = if (offset > rowPx / 2) 1 else if (offset < -rowPx / 2) -1 else 0
                                    if (step != 0 && at + step in order.indices) {
                                        val next = order.toList().moved(at, at + step)
                                        order.clear()
                                        order.addAll(next)
                                        offset -= step * rowPx
                                    }
                                }
                            }
                            .padding(8.dp),
                    )
                },
            )
        }
    }
}

@Composable
private fun EntryRow(
    name: String,
    file: MediaFile?,
    onOpen: (() -> Unit)?,
    menu: List<Pair<Int, () -> Unit>>,
    modifier: Modifier = Modifier,
    handle: (@Composable () -> Unit)? = null,
    detail: String? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    Surface(color = MaterialTheme.colorScheme.background, modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .height(ROW_HEIGHT)
                .clickable(enabled = onOpen != null) { onOpen?.invoke() }
                .padding(start = 16.dp, end = 4.dp),
        ) {
            val thumb = Modifier.size(width = 96.dp, height = 54.dp).clip(RoundedCornerShape(8.dp))
            when (file) {
                is VideoItem -> androidx.compose.runtime.key(file.id) { VideoThumb(file, thumb) }
                is Song -> androidx.compose.runtime.key(file.id) {
                    SongArt(file, Modifier.size(54.dp).clip(RoundedCornerShape(8.dp)))
                }
                null -> Box(thumb, contentAlignment = Alignment.Center) {
                    Icon(Icons.Rounded.Movie, contentDescription = null)
                }
            }
            Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
                Text(name, style = MaterialTheme.typography.bodyMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(
                    if (file != null) detail ?: formatDuration(file.durationMs)
                    else stringResource(R.string.playlist_missing),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            handle?.invoke()
            Box {
                IconButton(onClick = { expanded = true }) {
                    Icon(Icons.Rounded.MoreVert, stringResource(R.string.playlist_item_options, name))
                }
                DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                    menu.forEach { (label, action) ->
                        DropdownMenuItem(
                            text = { Text(stringResource(label)) },
                            onClick = { expanded = false; action() },
                        )
                    }
                }
            }
        }
    }
}
