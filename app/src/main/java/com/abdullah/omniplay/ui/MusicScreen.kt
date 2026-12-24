package com.abdullah.omniplay.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import com.abdullah.omniplay.data.SongSort
import com.abdullah.omniplay.data.albumsOf
import com.abdullah.omniplay.data.artistsOf
import com.abdullah.omniplay.data.searchSongs
import com.abdullah.omniplay.data.songFoldersOf
import com.abdullah.omniplay.data.sortSongs
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Settings as SettingsIcon
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.abdullah.omniplay.R
import com.abdullah.omniplay.SettingsActivity
import com.abdullah.omniplay.data.AudioAccess
import com.abdullah.omniplay.data.Song
import com.abdullah.omniplay.data.SongLibrary
import com.abdullah.omniplay.data.SongRepository
import com.abdullah.omniplay.media.ThumbnailCache
import com.abdullah.omniplay.player.PlaybackController

private const val PREFS = "music"
private const val KEY_ASKED = "asked_for_access"
private const val KEY_SORT = "sort"

/** The lists the Music tab is split into. */
private enum class MusicSection(val label: Int, val detailTitle: Int) {
    SONGS(R.string.music_songs, R.string.music_songs),
    ALBUMS(R.string.music_albums, R.string.music_album),
    ARTISTS(R.string.music_artists, R.string.music_artist),
    FOLDERS(R.string.music_folders, R.string.music_folder),
}

/** The Music tab. It asks for audio access the first time it is opened, not at start-up. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MusicScreen(library: SongLibrary, songs: List<Song>, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var granted by remember { mutableStateOf(AudioAccess.granted(context)) }
    // Android stops showing its prompt after two refusals; only settings can help then.
    var blocked by rememberSaveable { mutableStateOf(false) }

    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { allowed ->
        granted = allowed
        if (allowed) {
            SongRepository.get(context).refresh(force = true)
        } else {
            blocked = (context as? Activity)?.shouldShowRequestPermissionRationale(AudioAccess.permission) == false
        }
    }
    LifecycleResumeEffect(Unit) {
        granted = AudioAccess.granted(context)
        onPauseOrDispose {}
    }
    LaunchedEffect(granted) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (granted) {
            SongRepository.get(context).refresh()
        } else if (!prefs.getBoolean(KEY_ASKED, false)) {
            prefs.edit { putBoolean(KEY_ASKED, true) }
            launcher.launch(AudioAccess.permission)
        }
    }

    var section by rememberSaveable { mutableStateOf(MusicSection.SONGS) }
    var openKey by rememberSaveable { mutableStateOf<String?>(null) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }
    var sorting by rememberSaveable { mutableStateOf(false) }
    var sort by remember {
        val saved = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_SORT, null)
        mutableStateOf(SongSort.entries.find { it.name == saved } ?: SongSort.TITLE)
    }
    val sorted = remember(songs, sort) { sortSongs(songs, sort) }
    val groups = remember(songs, section) {
        when (section) {
            MusicSection.SONGS -> emptyList()
            MusicSection.ALBUMS -> albumsOf(songs)
            MusicSection.ARTISTS -> artistsOf(songs)
            MusicSection.FOLDERS -> songFoldersOf(songs)
        }
    }
    val ready = granted && !library.loading && songs.isNotEmpty()

    // A group that is gone (folder hidden, files deleted) leaves the list it was opened from.
    val open = if (ready) groups.find { it.key == openKey } else null
    if (open != null) {
        GroupDetail(
            title = stringResource(section.detailTitle),
            group = open,
            album = section == MusicSection.ALBUMS,
            onBack = { openKey = null },
            modifier = modifier,
        )
        return
    }

    val closeSearch = {
        searching = false
        query = ""
    }
    BackHandler(enabled = searching, onBack = closeSearch)

    Scaffold(
        topBar = {
            if (searching) {
                SearchBar(query, onQuery = { query = it }, onClose = closeSearch, hint = R.string.music_search_hint)
            } else {
                TopAppBar(
                    title = { Text(stringResource(R.string.tab_music)) },
                    actions = {
                        if (ready) {
                            IconButton(onClick = { searching = true }) {
                                Icon(Icons.Rounded.Search, contentDescription = stringResource(R.string.action_search))
                            }
                            if (section == MusicSection.SONGS) {
                                IconButton(onClick = { sorting = true }) {
                                    Icon(
                                        Icons.AutoMirrored.Rounded.Sort,
                                        contentDescription = stringResource(R.string.sort_songs),
                                    )
                                }
                            }
                        }
                        IconButton(onClick = { context.startActivity(Intent(context, SettingsActivity::class.java)) }) {
                            Icon(Icons.Rounded.SettingsIcon, contentDescription = stringResource(R.string.settings_open))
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
                .consumeWindowInsets(padding)
                .fillMaxSize(),
        ) {
            when {
                !granted -> StateScreen(
                    Icons.Rounded.MusicNote,
                    stringResource(R.string.music_permission_title),
                    stringResource(R.string.music_permission_body),
                ) {
                    if (blocked) {
                        Button(onClick = {
                            context.startActivity(
                                Intent(
                                    Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                    Uri.fromParts("package", context.packageName, null),
                                ),
                            )
                        }) { Text(stringResource(R.string.permission_settings)) }
                    } else {
                        Button(onClick = { launcher.launch(AudioAccess.permission) }) {
                            Text(stringResource(R.string.music_permission_grant))
                        }
                    }
                }
                library.loading -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
                songs.isEmpty() -> StateScreen(
                    Icons.Rounded.MusicNote,
                    stringResource(R.string.music_empty_title),
                    stringResource(R.string.music_empty_body),
                ) {}
                searching -> {
                    val found = remember(sorted, query) { searchSongs(sorted, query) }
                    if (found.isEmpty()) {
                        StateScreen(
                            null,
                            stringResource(R.string.search_nothing, query.trim()),
                            stringResource(R.string.music_search_nothing_hint),
                        ) {
                            OutlinedButton(onClick = { query = "" }) { Text(stringResource(R.string.search_clear)) }
                        }
                    } else {
                        SongList(found, shuffleRow = false, Modifier.imePadding())
                    }
                }
                else -> {
                    ChoiceChips(
                        MusicSection.entries.map { it to stringResource(it.label) },
                        selected = section,
                        onSelect = {
                            section = it
                            openKey = null
                        },
                    )
                    when (section) {
                        MusicSection.SONGS -> SongList(sorted, shuffleRow = true)
                        MusicSection.ALBUMS -> AlbumsGrid(groups, onOpen = { openKey = it.key })
                        MusicSection.ARTISTS -> GroupList(groups, icon = null, onOpen = { openKey = it.key })
                        MusicSection.FOLDERS ->
                            GroupList(groups, icon = Icons.Rounded.Folder, onOpen = { openKey = it.key })
                    }
                }
            }
        }
    }

    if (sorting) {
        SongSortSheet(
            sort = sort,
            onSort = {
                sort = it
                context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putString(KEY_SORT, it.name) }
                sorting = false
            },
            onDismiss = { sorting = false },
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SongSortSheet(sort: SongSort, onSort: (SongSort) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(Modifier.selectableGroup().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Text(
                stringResource(R.string.sort_songs),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
            listOf(
                SongSort.TITLE to R.string.sort_name,
                SongSort.ARTIST to R.string.sort_artist,
                SongSort.DATE_ADDED to R.string.sort_date_added,
                SongSort.DURATION to R.string.sort_duration,
            ).forEach { (option, label) ->
                ListItem(
                    headlineContent = { Text(stringResource(label)) },
                    trailingContent = { RadioButton(selected = option == sort, onClick = null) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                    modifier = Modifier.selectable(selected = option == sort, role = Role.RadioButton) { onSort(option) },
                )
            }
        }
    }
}

@Composable
private fun SongList(songs: List<Song>, shuffleRow: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val now by rememberNowPlaying()

    LazyColumn(modifier.fillMaxSize()) {
        if (shuffleRow) item {
            ListItem(
                leadingContent = {
                    Box(
                        Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                    }
                },
                headlineContent = { Text(stringResource(R.string.music_shuffle_all)) },
                supportingContent = { Text(pluralStringResource(R.plurals.song_count, songs.size, songs.size)) },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
                modifier = Modifier.clickable { PlaybackController.playSongs(context, songs, songs.indices.random(), shuffle = true) },
            )
        }
        items(songs, key = { it.id }) { song ->
            val current = now?.id == song.id
            ListItem(
                leadingContent = {
                    SongArt(
                        song,
                        Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp)),
                    )
                },
                headlineContent = {
                    Text(
                        song.title,
                        color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                supportingContent = {
                    Text(
                        "${song.artist ?: stringResource(R.string.unknown)} · ${formatDuration(song.durationMs)}",
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.background),
                trailingContent = { SongMenuButton(song) },
                modifier = Modifier.clickable {
                    PlaybackController.playSongs(context, songs, songs.indexOf(song))
                },
            )
        }
    }
}

/** The file's cover, or a note where it has none. */
@Composable
fun SongArt(song: Song, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val bitmap by produceState(initialValue = ThumbnailCache.peek(song.id), song.id) {
        if (value == null) value = ThumbnailCache.loadArt(context, song.id, song.uri)
    }
    Box(
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceVariant),
        contentAlignment = Alignment.Center,
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
