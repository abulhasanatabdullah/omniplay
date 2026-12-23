package com.abdullah.omniplay.ui

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.abdullah.omniplay.R
import com.abdullah.omniplay.data.VideoItem
import com.abdullah.omniplay.media.VideoFileActions

/** Name field prefilled without the extension, which is always kept as it was. */
@Composable
internal fun RenameDialog(video: VideoItem, onDismiss: () -> Unit, onRename: (String) -> Unit) {
    val context = LocalContext.current
    val (base, extension) = remember(video.id) { VideoFileActions.splitName(video.title) }
    var input by rememberSaveable(video.id) { mutableStateOf(base) }
    var error by remember { mutableStateOf<Int?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.rename_title)) },
        text = {
            OutlinedTextField(
                value = input,
                onValueChange = {
                    input = it
                    error = null
                },
                label = { Text(stringResource(R.string.rename_label)) },
                suffix = if (extension.isNotEmpty()) ({ Text(extension) }) else null,
                singleLine = true,
                isError = error != null,
                supportingText = error?.let { { Text(stringResource(it)) } },
            )
        },
        confirmButton = {
            TextButton(onClick = {
                when (val check = VideoFileActions.checkName(input, extension)) {
                    is VideoFileActions.NameCheck.Empty -> error = R.string.rename_error_empty
                    is VideoFileActions.NameCheck.BadChars -> error = R.string.rename_error_chars
                    is VideoFileActions.NameCheck.Ok -> when {
                        check.fullName == video.title -> onDismiss()
                        VideoFileActions.nameTaken(context, video.id, check.fullName) -> error = R.string.rename_error_exists
                        else -> onRename(check.fullName)
                    }
                }
            }) { Text(stringResource(R.string.rename_confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        },
    )
}
