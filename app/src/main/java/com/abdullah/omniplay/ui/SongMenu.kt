package com.abdullah.omniplay.ui

import android.widget.Toast
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.abdullah.omniplay.R
import com.abdullah.omniplay.data.Favourites
import com.abdullah.omniplay.data.Playlists
import com.abdullah.omniplay.data.Song
import com.abdullah.omniplay.player.PlaybackController

/** The ⋮ button of a song in a list, with its menu and the playlist dialogs it opens. */
@Composable
internal fun SongMenuButton(song: Song, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    var menu by remember(song.id) { mutableStateOf(false) }
    var addingToPlaylist by rememberSaveable(song.id) { mutableStateOf(false) }
    var naming by rememberSaveable(song.id) { mutableStateOf(false) }

    fun toast(message: Int) = Toast.makeText(context, message, Toast.LENGTH_SHORT).show()

    Box(modifier) {
        IconButton(onClick = { menu = true }) {
            Icon(Icons.Rounded.MoreVert, contentDescription = stringResource(R.string.playlist_item_options, song.title))
        }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
            // Collected here, so that a long list does not watch it once for every row.
            val favourites = remember { Favourites.get(context) }
            val favouriteIds by favourites.ids.collectAsState()
            val isFavourite = song.id in favouriteIds

            @Composable
            fun item(label: Int, action: () -> Unit) = DropdownMenuItem(
                text = { Text(stringResource(label)) },
                onClick = { menu = false; action() },
            )

            // The song playing is already where these would put it.
            if (PlaybackController.currentSongId() != song.id) {
                item(R.string.video_play_next) {
                    if (PlaybackController.playNext(context, song)) toast(R.string.video_play_next_done)
                }
                item(R.string.song_menu_add_to_queue) {
                    if (PlaybackController.addToQueue(context, song)) toast(R.string.song_menu_added_to_queue)
                }
            }
            item(if (isFavourite) R.string.favourite_remove else R.string.favourite_add) {
                favourites.toggle(song)
                toast(if (isFavourite) R.string.favourites_removed else R.string.favourites_added)
            }
            item(R.string.playlist_add_to) { addingToPlaylist = true }
        }
    }

    if (addingToPlaylist) {
        val store = remember { Playlists.get(context) }
        val playlists by store.all.collectAsState()
        AddToPlaylistSheet(
            files = listOf(song),
            playlists = playlists,
            onSet = { playlist, included -> store.setAll(playlist.id, listOf(song), included) },
            onNew = {
                addingToPlaylist = false
                naming = true
            },
            onDismiss = { addingToPlaylist = false },
        )
    }

    if (naming) {
        PlaylistNameDialog(
            title = stringResource(R.string.playlist_new),
            confirm = stringResource(R.string.playlist_create),
            onDismiss = { naming = false },
            onName = { name ->
                naming = false
                Playlists.get(context).create(name, listOf(song))
                toast(R.string.playlist_added)
            },
        )
    }
}
