package com.abdullah.omniplay.ui

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.abdullah.omniplay.R
import com.abdullah.omniplay.data.Favourites
import com.abdullah.omniplay.data.Song
import com.abdullah.omniplay.media.ThumbnailCache
import com.abdullah.omniplay.player.PlaybackController
import com.abdullah.omniplay.player.PlaybackState
import com.abdullah.omniplay.player.RepeatMode
import com.abdullah.omniplay.player.SeekBar
import com.abdullah.omniplay.player.SleepChoices

/** On a large screen: the widest the cover and the controls under it get. */
private val COLUMN_MAX = 560.dp

/** The height kept for everything but the cover. */
private val CONTROLS_ROOM = 380.dp

/** The song playing, full screen. Closes itself once no song is loaded. */
@Composable
fun NowPlayingScreen(songs: List<Song>, onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val engine = rememberSongEngine(onClose) ?: return

    val context = LocalContext.current
    val state by engine.state.collectAsState()
    val shuffled by PlaybackController.shuffled.collectAsState()
    val song = songs.find { it.id == state.currentId }
    var sleepSheet by rememberSaveable { mutableStateOf(false) }
    var showQueue by rememberSaveable { mutableStateOf(false) }
    var showLyrics by rememberSaveable { mutableStateOf(false) }
    var showEqualiser by rememberSaveable { mutableStateOf(false) }
    val favourites = remember { Favourites.get(context) }
    val favouriteIds by favourites.ids.collectAsState()

    Surface(
        // Behind another screen it is out of sight, so out of a screen reader's way too.
        Modifier.fillMaxSize().then(
            if (showQueue || showLyrics || showEqualiser) Modifier.clearAndSetSemantics {} else Modifier,
        ),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(Modifier.systemBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                }
                Text(
                    stringResource(R.string.now_playing),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 8.dp).semantics { heading() },
                )
            }
            BoxWithConstraints(Modifier.fillMaxSize()) {
                val landscape = maxWidth > maxHeight
                val art: @Composable (Modifier) -> Unit = { LargeArt(song, it) }
                val controls: @Composable (Modifier) -> Unit = { modifier ->
                    Column(modifier) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    song?.title ?: state.currentTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    listOfNotNull(song?.artist ?: stringResource(R.string.unknown), song?.album)
                                        .joinToString(" · "),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            if (song != null) {
                                val favourite = song.id in favouriteIds
                                IconButton(onClick = { favourites.toggle(song) }) {
                                    Icon(
                                        if (favourite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        stringResource(
                                            if (favourite) R.string.favourite_remove else R.string.favourite_add,
                                        ),
                                        tint = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                        if (state.error != null) {
                            Text(
                                stringResource(R.string.player_error_unknown),
                                color = MaterialTheme.colorScheme.error,
                                modifier = Modifier.padding(top = 8.dp),
                            )
                        }
                        Position(state, onSeek = engine::seekTo)
                        Transport(
                            state = state,
                            shuffled = shuffled,
                            onShuffle = PlaybackController::toggleShuffle,
                            onPrevious = engine::previous,
                            onPlayPause = engine::togglePlay,
                            onNext = engine::next,
                            onRepeat = {
                                engine.setRepeat(RepeatMode.entries[(state.repeat.ordinal + 1) % RepeatMode.entries.size])
                            },
                        )
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                            IconButton(onClick = { showQueue = true }) {
                                Icon(
                                    Icons.AutoMirrored.Rounded.QueueMusic,
                                    contentDescription = stringResource(R.string.queue_open),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { showLyrics = true }) {
                                Icon(
                                    Icons.Rounded.Lyrics,
                                    contentDescription = stringResource(R.string.lyrics_title),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            EqualiserButton(onOpen = { showEqualiser = true })
                            IconButton(onClick = { sleepSheet = true }) {
                                Icon(
                                    Icons.Rounded.Bedtime,
                                    contentDescription = stringResource(R.string.player_sleep_timer),
                                    tint = if (state.sleepTimer.active) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
                if (landscape) {
                    Row(Modifier.fillMaxSize().padding(24.dp), verticalAlignment = Alignment.CenterVertically) {
                        art(Modifier.weight(1f, fill = false).aspectRatio(1f, matchHeightConstraintsFirst = true))
                        controls(Modifier.weight(1.4f).padding(start = 24.dp).verticalScroll(rememberScrollState()))
                    }
                } else {
                    // A large screen is nearly square when it is a foldable's: a full-width cover
                    // would push the buttons out of sight.
                    val large = isLargeScreen()
                    val artMax = if (large) (maxHeight - CONTROLS_ROOM).coerceIn(160.dp, COLUMN_MAX) else maxWidth
                    val columnMax = if (large) COLUMN_MAX else maxWidth
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        art(Modifier.padding(vertical = 24.dp).widthIn(max = artMax).fillMaxWidth().aspectRatio(1f))
                        controls(Modifier.widthIn(max = columnMax).fillMaxWidth().padding(bottom = 24.dp))
                    }
                }
            }
        }
    }

    if (showQueue) QueueScreen(songs, onClose = { showQueue = false })
    if (showLyrics) {
        LyricsScreen(engine, titleOf = { id -> songs.find { it.id == id }?.title }, onClose = { showLyrics = false })
    }
    if (showEqualiser) EqualiserScreen(onClose = { showEqualiser = false })

    if (sleepSheet) {
        @OptIn(ExperimentalMaterial3Api::class)
        ModalBottomSheet(onDismissRequest = { sleepSheet = false }) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp)) {
                Text(
                    stringResource(R.string.player_sleep_timer),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp).semantics { heading() },
                )
                SleepChoices(
                    state.sleepTimer,
                    onSleepTimer = { engine.setSleepTimer(it); sleepSheet = false },
                    onSleepAtEnd = { engine.setSleepAtEndOfFile(); sleepSheet = false },
                )
            }
        }
    }
}

@Composable
private fun LargeArt(song: Song?, modifier: Modifier) {
    val context = LocalContext.current
    val bitmap by produceState<Bitmap?>(null, song?.id) {
        value = song?.let { ThumbnailCache.loadLargeArt(context, it.uri) }
    }
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        val bmp = bitmap
        if (bmp != null) {
            Image(bmp.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Icon(
                Icons.Rounded.MusicNote,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(72.dp),
            )
        }
    }
}

@Composable
private fun Position(state: PlaybackState, onSeek: (Long) -> Unit) {
    // While a finger is on the slider it shows the finger, and seeks once on release.
    var scrub by remember(state.currentId) { mutableStateOf<Float?>(null) }
    val fraction = scrub
        ?: if (state.durationMs > 0) state.positionMs.toFloat() / state.durationMs else 0f
    Box(Modifier.padding(top = 16.dp)) {
        SeekBar(
            fraction = fraction,
            buffered = 0f,
            marks = emptyList(),
            onScrub = { scrub = it },
            onScrubEnd = {
                scrub?.let { onSeek((it * state.durationMs).toLong()) }
                scrub = null
            },
            base = MaterialTheme.colorScheme.onSurface,
        )
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(formatDuration((fraction * state.durationMs).toLong()), style = MaterialTheme.typography.labelMedium)
        Text(formatDuration(state.durationMs), style = MaterialTheme.typography.labelMedium)
    }
}

@Composable
private fun Transport(
    state: PlaybackState,
    shuffled: Boolean,
    onShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onRepeat: () -> Unit,
) {
    val on = MaterialTheme.colorScheme.primary
    val off = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().padding(top = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconToggleButton(checked = shuffled, onCheckedChange = { onShuffle() }) {
            Icon(Icons.Rounded.Shuffle, stringResource(R.string.player_shuffle), tint = if (shuffled) on else off)
        }
        IconButton(onClick = onPrevious) {
            Icon(Icons.Rounded.SkipPrevious, stringResource(R.string.player_previous), Modifier.size(36.dp))
        }
        FilledIconButton(onClick = onPlayPause, modifier = Modifier.size(72.dp)) {
            Icon(
                if (state.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                stringResource(R.string.player_play_pause),
                Modifier.size(36.dp),
            )
        }
        IconButton(onClick = onNext, enabled = state.hasNext) {
            Icon(Icons.Rounded.SkipNext, stringResource(R.string.player_next), Modifier.size(36.dp))
        }
        IconButton(onClick = onRepeat) {
            Icon(
                if (state.repeat == RepeatMode.ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                stringResource(
                    when (state.repeat) {
                        RepeatMode.OFF -> R.string.repeat_off
                        RepeatMode.ALL -> R.string.repeat_all
                        RepeatMode.ONE -> R.string.repeat_one
                    },
                ),
                tint = if (state.repeat == RepeatMode.OFF) off else on,
            )
        }
    }
}
