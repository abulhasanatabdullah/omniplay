package com.abdullah.omniplay.ui

import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.abdullah.omniplay.R
import com.abdullah.omniplay.data.Song
import com.abdullah.omniplay.data.VideoItem
import com.abdullah.omniplay.player.NowPlaying
import com.abdullah.omniplay.player.PlaybackController
import com.abdullah.omniplay.player.NowPlayingControl
import com.abdullah.omniplay.player.PlayerActivity
import kotlinx.coroutines.delay

private const val POLL_MS = 500L

/**
 * Controls for a video whose sound is playing on without the player screen. Takes no room when
 * there is none. Tapping it goes back to the player.
 */
@Composable
fun rememberNowPlaying(): State<NowPlaying?> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    // Looked at only while the library is in front; the players have no one listener to offer.
    return produceState(NowPlayingControl.read(), lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                value = NowPlayingControl.read()
                delay(POLL_MS)
            }
        }
    }
}

@Composable
fun MiniPlayer(videos: List<VideoItem>, songs: List<Song>, onOpenSong: () -> Unit) {
    val context = LocalContext.current
    val playing by rememberNowPlaying()
    val now = playing ?: return
    val isSong = PlaybackController.isSong(now.id)
    val video = videos.find { it.id == now.id }
    val song = if (isSong) songs.find { it.id == now.id } else null

    Surface(color = MaterialTheme.colorScheme.surfaceContainerHigh) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClickLabel = stringResource(R.string.mini_open)) {
                        if (isSong) onOpenSong()
                        else context.startActivity(Intent(context, PlayerActivity::class.java))
                    }
                    .padding(start = 12.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(width = if (isSong) 40.dp else 64.dp, height = 40.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant),
                ) {
                    if (isSong) {
                        if (song != null) {
                            key(song.id) { SongArt(song, Modifier.fillMaxSize()) }
                        } else {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null)
                        }
                    } else if (video != null) {
                        // Keyed: the bar stays put while the file in it changes.
                        key(video.id) { VideoThumb(video, Modifier.fillMaxSize()) }
                    } else {
                        Icon(Icons.Rounded.Movie, contentDescription = null)
                    }
                }
                Column(
                    Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                ) {
                    Text(now.title, color = MaterialTheme.colorScheme.onSurface, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        song?.let { listOfNotNull(it.artist, it.album).joinToString(" · ") }?.takeIf { it.isNotEmpty() }
                            ?: stringResource(if (now.playing) R.string.mini_playing else R.string.mini_paused),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = { NowPlayingControl.togglePlay(context) }) {
                    Icon(
                        if (now.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = stringResource(R.string.player_play_pause),
                    )
                }
                if (now.hasNext) {
                    IconButton(onClick = { NowPlayingControl.next(context) }) {
                        Icon(Icons.Rounded.SkipNext, contentDescription = stringResource(R.string.player_next))
                    }
                }
                IconButton(onClick = { NowPlayingControl.close(context) }) {
                    Icon(Icons.Rounded.Close, contentDescription = stringResource(R.string.mini_close))
                }
            }
            LinearProgressIndicator(
                progress = { if (now.durationMs > 0) now.positionMs.toFloat() / now.durationMs else 0f },
                drawStopIndicator = {},
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp),
            )
        }
    }
}
