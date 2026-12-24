package com.abdullah.omniplay.ui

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

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.tab_music)) },
                actions = {
                    IconButton(onClick = { context.startActivity(Intent(context, SettingsActivity::class.java)) }) {
                        Icon(Icons.Rounded.SettingsIcon, contentDescription = stringResource(R.string.settings_open))
                    }
                },
            )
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
                else -> SongList(songs)
            }
        }
    }
}

@Composable
private fun SongList(songs: List<Song>) {
    val context = LocalContext.current
    val now by rememberNowPlaying()

    LazyColumn(Modifier.fillMaxSize()) {
        item {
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
