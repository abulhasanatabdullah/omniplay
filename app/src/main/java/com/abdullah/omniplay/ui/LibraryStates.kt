package com.abdullah.omniplay.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.abdullah.omniplay.R

/** Nothing to show. When that is because folders are hidden, say where to bring them back. */
@Composable
internal fun EmptyLibrary(hasHiddenFolders: Boolean) {
    Centered {
        Text(
            stringResource(if (hasHiddenFolders) R.string.empty_all_hidden else R.string.empty_videos),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 32.dp),
        )
    }
}

@Composable
internal fun Centered(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}
