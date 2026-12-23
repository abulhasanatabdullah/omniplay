package com.abdullah.omniplay.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.abdullah.omniplay.R
import com.abdullah.omniplay.data.ResumeStore
import com.abdullah.omniplay.data.VideoItem

/** A video with a saved position, and how far through it that is (0..1). */
internal data class ContinueItem(val video: VideoItem, val progress: Float, val positionMs: Long)

/** Unfinished videos, most recently watched first. Ones no longer in the library are skipped. */
internal fun continueWatching(context: android.content.Context, videos: List<VideoItem>): List<ContinueItem> {
    val byId = videos.associateBy { it.id }
    return ResumeStore.inProgress(context).mapNotNull { (id, position) ->
        val video = byId[id] ?: return@mapNotNull null
        ContinueItem(video, watchProgress(video, position) ?: 0f, position)
    }.take(MAX_CONTINUE)
}

private const val MAX_CONTINUE = 10

/** How far through [video] a saved [positionMs] is (0..1), or null when the duration is unknown. */
internal fun watchProgress(video: VideoItem, positionMs: Long): Float? =
    if (video.durationMs > 0) (positionMs.toFloat() / video.durationMs).coerceIn(0f, 1f) else null

/** The thin watch-progress line along the bottom of a thumbnail. Place it inside the thumb's Box. */
@Composable
internal fun BoxScope.WatchProgressBar(progress: Float) {
    LinearProgressIndicator(
        progress = { progress },
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(3.dp),
    )
}

@Composable
private fun RemainingLine(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
internal fun ContinueRow(items: List<ContinueItem>, onOpen: (VideoItem) -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.35f))
            .padding(vertical = 10.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
        ) {
            Icon(
                Icons.Rounded.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Text(
                text = stringResource(R.string.continue_watching),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(horizontal = 12.dp),
        ) {
            items(items, key = { it.video.id }) { entry ->
                Column(
                    modifier = Modifier
                        .width(270.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { onOpen(entry.video) },
                ) {
                    Box {
                        VideoThumb(
                            item = entry.video,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(10.dp)),
                        )
                        // Only this row has a play button, so it never reads as a copy of the list.
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(48.dp)
                                .background(Color.Black.copy(alpha = 0.55f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(32.dp),
                            )
                        }
                        WatchProgressBar(entry.progress)
                    }
                    Text(
                        text = entry.video.title,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                    when (val left = remainingText(entry.video.durationMs, entry.positionMs)) {
                        RemainingText.None -> Unit
                        RemainingText.LessThanMinute -> RemainingLine(stringResource(R.string.continue_less_than_minute))
                        is RemainingText.Minutes -> RemainingLine(stringResource(R.string.continue_minutes_left, left.minutes))
                    }
                }
            }
        }
    }
}
