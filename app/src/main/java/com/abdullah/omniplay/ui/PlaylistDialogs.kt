package com.abdullah.omniplay.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.abdullah.omniplay.R
import com.abdullah.omniplay.data.MediaFile
import com.abdullah.omniplay.data.MediaRef
import com.abdullah.omniplay.data.Playlist

/** Asks for a playlist name, for a new one or a rename. */
@Composable
internal fun PlaylistNameDialog(
    title: String,
    confirm: String,
    initial: String = "",
    onDismiss: () -> Unit,
    onName: (String) -> Unit,
) {
    // The cursor starts after the old name; a plain String would put it in front.
    var name by rememberSaveable(stateSaver = TextFieldValue.Saver) {
        mutableStateOf(TextFieldValue(initial, TextRange(initial.length)))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text(stringResource(R.string.rename_label)) },
                singleLine = true,
            )
        },
        confirmButton = {
            TextButton(onClick = { onName(name.text.trim()) }, enabled = name.text.isNotBlank()) { Text(confirm) }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/**
 * A tap adds all of [files] to a playlist, or takes them out if every one is already there. Only
 * the playlists that can hold them are offered.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun AddToPlaylistSheet(
    files: List<MediaFile>,
    playlists: List<Playlist>,
    onSet: (Playlist, included: Boolean) -> Unit,
    onNew: () -> Unit,
    onDismiss: () -> Unit,
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
    ) {
        val colors = ListItemDefaults.colors(containerColor = Color.Transparent)
        Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            Text(
                stringResource(R.string.playlist_add_to),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.padding(horizontal = 24.dp, vertical = 8.dp),
            )
            ListItem(
                headlineContent = { Text(stringResource(R.string.playlist_new)) },
                leadingContent = { Icon(Icons.Rounded.Add, contentDescription = null) },
                colors = colors,
                modifier = Modifier.clickable(onClick = onNew),
            )
            playlists.filter { it.takes(files) }.forEach { playlist ->
                val inList = playlist.entries.mapNotNull { it.file?.id }.toSet()
                val there = files.all { it.id in inList }
                ListItem(
                    headlineContent = { Text(playlist.name) },
                    supportingContent = {
                        val count = playlist.entries.size
                        val unit = if (playlist.kind == MediaRef.AUDIO) R.plurals.song_count
                        else R.plurals.folder_video_count
                        Text(pluralStringResource(unit, count, count))
                    },
                    trailingContent = {
                        if (there) {
                            Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    },
                    colors = colors,
                    modifier = Modifier.toggleable(value = there, role = Role.Checkbox) { onSet(playlist, !there) },
                )
            }
        }
    }
}
