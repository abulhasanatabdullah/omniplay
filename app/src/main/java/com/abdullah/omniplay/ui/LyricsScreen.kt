package com.abdullah.omniplay.ui

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.collectIsDraggedAsState
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FileOpen
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.abdullah.omniplay.R
import com.abdullah.omniplay.data.Lyrics
import com.abdullah.omniplay.data.LyricsStore
import com.abdullah.omniplay.data.parseLyrics
import com.abdullah.omniplay.player.FailoverEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** How long the words stay where a finger left them before following the song again. */
private const val FOLLOW_AGAIN_MS = 4_000L

/** [lyrics] is null when the song has none. */
private data class Found(val lyrics: Lyrics?, val picked: Boolean)

/** The words of the song playing, over Now playing. A picked file wins over the song's own tags. */
@Composable
fun LyricsScreen(engine: FailoverEngine, titleOf: (Long) -> String?, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val state by engine.state.collectAsState()
    val songId = state.currentId
    var changes by remember { mutableIntStateOf(0) }

    // Libmpv never reports the tags, so there is nothing to wait for there.
    val tagsRead = engine.usingMpv || state.tracksFinal || state.error != null
    // Null while still looking: the tags are known only once the file has been opened.
    val found by produceState<Found?>(null, engine, songId, tagsRead, changes) {
        value = null
        val picked = withContext(Dispatchers.IO) { LyricsStore.load(context, songId) }
        value = when {
            picked != null -> Found(picked, picked = true)
            tagsRead ->
                Found(engine.embeddedLyrics()?.let(::parseLyrics), picked = false)
            else -> null
        }
    }

    // The song the picker was opened for: another may be playing by the time it returns.
    var pickingFor by rememberSaveable { mutableLongStateOf(-1L) }
    val unreadable = stringResource(R.string.lyrics_unreadable)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        val target = pickingFor
        if (uri == null || target < 0) return@rememberLauncherForActivityResult
        scope.launch {
            val lyrics = withContext(Dispatchers.IO) { LyricsStore.import(context, target, uri) }
            if (lyrics == null) Toast.makeText(context, unreadable, Toast.LENGTH_LONG).show() else changes++
        }
    }
    // No type filter: phones do not agree on what an .lrc file is.
    val pick = {
        pickingFor = songId
        picker.launch(arrayOf("*/*"))
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.systemBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                }
                Column(Modifier.weight(1f).padding(start = 8.dp)) {
                    Text(
                        stringResource(R.string.lyrics_title),
                        style = MaterialTheme.typography.titleMedium,
                        modifier = Modifier.semantics { heading() },
                    )
                    Text(
                        titleOf(songId) ?: state.currentTitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (found?.picked == true) {
                    IconButton(
                        onClick = {
                            scope.launch {
                                withContext(Dispatchers.IO) { LyricsStore.remove(context, songId) }
                                changes++
                            }
                        },
                    ) { Icon(Icons.Rounded.Close, stringResource(R.string.lyrics_remove)) }
                }
                if (found?.lyrics != null) {
                    IconButton(onClick = pick) { Icon(Icons.Rounded.FileOpen, stringResource(R.string.lyrics_choose)) }
                }
            }
            val now = found
            when {
                now == null -> Unit
                now.lyrics == null -> StateScreen(
                    Icons.Rounded.Lyrics,
                    stringResource(R.string.lyrics_none_title),
                    stringResource(R.string.lyrics_none_body),
                ) { Button(onClick = pick) { Text(stringResource(R.string.lyrics_choose)) } }
                else -> Words(now.lyrics, state.positionMs, onSeek = engine::seekTo)
            }
        }
    }
}

@Composable
private fun Words(lyrics: Lyrics, positionMs: Long, onSeek: (Long) -> Unit) {
    val current = lyrics.lineAt(positionMs)
    val list = rememberLazyListState()
    val dragged by list.interactionSource.collectIsDraggedAsState()
    var held by remember { mutableStateOf(false) }
    LaunchedEffect(dragged) {
        if (dragged) {
            held = true
        } else if (held) {
            delay(FOLLOW_AGAIN_MS)
            held = false
        }
    }
    // The first line, too, should be able to sit where the eye is: a third of the way down.
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val third = maxHeight / 3
        val side = centredListSpace()
        LaunchedEffect(lyrics, current, held) {
            if (lyrics.timed && !held) list.animateScrollToItem(current.coerceAtLeast(0))
        }
        LazyColumn(
            state = list,
            contentPadding = if (lyrics.timed) PaddingValues(start = side, top = third, end = side, bottom = third * 2)
            else PaddingValues(horizontal = side, vertical = 24.dp),
            modifier = Modifier.fillMaxSize(),
        ) {
            itemsIndexed(lyrics.lines) { index, line ->
                Text(
                    line,
                    style = if (lyrics.timed) MaterialTheme.typography.titleLarge else MaterialTheme.typography.bodyLarge,
                    color = when {
                        !lyrics.timed -> MaterialTheme.colorScheme.onSurface
                        index == current -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .then(
                            if (lyrics.timed) Modifier.clickable { onSeek(lyrics.timesMs[index]) } else Modifier,
                        )
                        .padding(horizontal = 24.dp, vertical = if (lyrics.timed) 10.dp else 4.dp),
                )
            }
        }
    }
}
