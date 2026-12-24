package com.abdullah.omniplay.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.abdullah.omniplay.R

/**
 * A screen with nothing to list: what happened, one line on what to do, and the buttons for it.
 * Scrolls, so the buttons stay reachable in landscape and with large text.
 */
@Composable
fun StateScreen(
    icon: ImageVector?,
    title: String,
    body: String,
    actions: @Composable ColumnScope.() -> Unit,
) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                // Without the icon the screen is short of room: the keyboard is up.
                .padding(if (icon != null) 32.dp else 16.dp),
        ) {
            if (icon != null) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(72.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, CircleShape),
                ) {
                    Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(32.dp))
                }
            }
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
                modifier = Modifier.semantics { heading() },
            )
            Text(
                body,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            actions()
        }
    }
}

/** Nothing to show. When that is because folders are hidden, say where to bring them back. */
@Composable
internal fun EmptyLibrary(hasHiddenFolders: Boolean, onScanAgain: () -> Unit, onManageHidden: () -> Unit) {
    if (hasHiddenFolders) {
        StateScreen(Icons.Rounded.FolderOff, stringResource(R.string.empty_hidden_title), stringResource(R.string.empty_all_hidden)) {
            Button(onClick = onManageHidden) { Text(stringResource(R.string.empty_manage_hidden)) }
        }
    } else {
        StateScreen(Icons.Rounded.Movie, stringResource(R.string.empty_title), stringResource(R.string.empty_videos)) {
            OutlinedButton(onClick = onScanAgain) { Text(stringResource(R.string.empty_scan_again)) }
        }
    }
}

/** Android 14+ "Select videos": say that the list is only part of the phone, and how to widen it. */
@Composable
internal fun PartialAccessBanner(videoCount: Int, onChooseMore: () -> Unit, onAllowAll: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 4.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(14.dp))
            .padding(start = 16.dp, end = 8.dp, top = 12.dp),
    ) {
        Text(
            pluralStringResource(R.plurals.partial_access_shared, videoCount, videoCount),
            style = MaterialTheme.typography.bodyMedium,
        )
        Row {
            TextButton(onClick = onChooseMore) { Text(stringResource(R.string.partial_access_choose)) }
            TextButton(onClick = onAllowAll) { Text(stringResource(R.string.partial_access_all)) }
        }
    }
}

/** The first scan, before there is a cache: the shape of the library that is coming. */
@Composable
internal fun LoadingLibrary() {
    val block = MaterialTheme.colorScheme.surfaceVariant
    val label = stringResource(R.string.library_loading)
    val large = isLargeScreen()
    Column(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
    ) {
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Box(
            Modifier
                .then(if (large) Modifier.widthIn(max = 480.dp) else Modifier)
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .background(block, RoundedCornerShape(22.dp)),
        )
        repeat(3) {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                repeat(if (large) 4 else 2) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(Modifier.fillMaxWidth().aspectRatio(16f / 9f).background(block, RoundedCornerShape(14.dp)))
                        Box(Modifier.fillMaxWidth().height(12.dp).background(block, RoundedCornerShape(6.dp)))
                    }
                }
            }
        }
    }
}

@Composable
internal fun Centered(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { content() }
}
