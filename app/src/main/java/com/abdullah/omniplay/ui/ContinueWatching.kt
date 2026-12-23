package com.abdullah.omniplay.ui

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.abdullah.omniplay.R
import com.abdullah.omniplay.data.ResumeStore
import com.abdullah.omniplay.data.VideoItem
import com.abdullah.omniplay.media.ThumbnailCache
import com.abdullah.omniplay.ui.theme.Amber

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
    Box(
        modifier = Modifier
            .align(Alignment.BottomCenter)
            .fillMaxWidth()
            .height(3.dp)
            .background(Color.White.copy(alpha = 0.3f))
            .semantics { progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f) },
    ) {
        Box(
            Modifier
                .fillMaxWidth(progress)
                .fillMaxHeight()
                .background(MaterialTheme.colorScheme.primary),
        )
    }
}

/** "12 min left", or null when the duration is unknown. */
@Composable
private fun remainingLabel(entry: ContinueItem): String? =
    when (val left = remainingText(entry.video.durationMs, entry.positionMs)) {
        RemainingText.None -> null
        RemainingText.LessThanMinute -> stringResource(R.string.continue_less_than_minute)
        is RemainingText.Minutes ->
            if (left.minutes < 60) stringResource(R.string.continue_minutes_left, left.minutes)
            else stringResource(R.string.continue_hours_left, left.minutes / 60, left.minutes % 60)
    }

/**
 * The top of the Videos tab: the video watched last as one large card, the other unfinished ones
 * in a row under it, then the title of the list below. [items] may be empty.
 */
@Composable
internal fun LibraryHeader(
    items: List<ContinueItem>,
    listTitle: String,
    videoCount: Int,
    horizontalPadding: Dp,
    onOpen: (VideoItem) -> Unit,
) {
    Column(Modifier.fillMaxWidth()) {
        items.firstOrNull()?.let { ContinueHero(it, horizontalPadding, onOpen) }
        if (items.size > 1) {
            SectionTitle(stringResource(R.string.also_in_progress), horizontalPadding)
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(horizontal = horizontalPadding),
            ) {
                items(items.drop(1), key = { it.video.id }) { SmallContinueCard(it, onOpen) }
            }
        }
        SectionTitle(
            listTitle,
            horizontalPadding,
            trailing = pluralStringResource(R.plurals.folder_video_count, videoCount, videoCount),
        )
    }
}

@Composable
private fun SectionTitle(text: String, horizontalPadding: Dp, trailing: String? = null) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = horizontalPadding, end = horizontalPadding, top = 16.dp, bottom = 8.dp),
    ) {
        Text(text, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        if (trailing != null) {
            Text(
                trailing,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun ContinueHero(entry: ContinueItem, horizontalPadding: Dp, onOpen: (VideoItem) -> Unit) {
    val glow = thumbColor(entry.video)
    val resume = stringResource(R.string.continue_resume)
    val left = remainingLabel(entry)
    Box(
        modifier = Modifier
            .padding(start = horizontalPadding, end = horizontalPadding, top = 8.dp)
            // The only decoration in the library: light in the picture's colour around the card.
            .drawBehind {
                if (glow != null) {
                    scale(scaleX = 1f, scaleY = size.height / size.width) {
                        drawCircle(
                            Brush.radialGradient(
                                0.6f to glow.copy(alpha = 0.45f),
                                1f to Color.Transparent,
                                radius = size.width * 0.66f,
                            ),
                            radius = size.width * 0.66f,
                        )
                    }
                }
            }
            .widthIn(max = 480.dp)
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clip(RoundedCornerShape(22.dp))
            .clickable(onClickLabel = resume) { onOpen(entry.video) },
    ) {
        VideoThumb(item = entry.video, modifier = Modifier.fillMaxSize())
        Box(
            Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.8f))),
        )
        Row(
            verticalAlignment = Alignment.Bottom,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(start = 16.dp, end = 14.dp, bottom = 14.dp),
        ) {
            Column(Modifier.weight(1f).padding(end = 10.dp)) {
                Text(
                    text = entry.video.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = listOfNotNull(left, resume).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.85f),
                )
            }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(48.dp)
                    .background(Amber, CircleShape),
            ) {
                Icon(
                    Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = Color(0xFF231500),
                    modifier = Modifier.size(30.dp),
                )
            }
        }
        WatchProgressBar(entry.progress)
    }
}

@Composable
private fun SmallContinueCard(entry: ContinueItem, onOpen: (VideoItem) -> Unit) {
    Column(
        modifier = Modifier
            .width(132.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable { onOpen(entry.video) },
    ) {
        Box(Modifier.clip(RoundedCornerShape(14.dp))) {
            VideoThumb(
                item = entry.video,
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f),
            )
            DurationBadge(entry.video.durationMs)
            WatchProgressBar(entry.progress)
        }
        Column(Modifier.padding(start = 2.dp, top = 4.dp, bottom = 4.dp)) {
            Text(
                text = entry.video.title,
                style = MaterialTheme.typography.bodySmall,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            remainingLabel(entry)?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

@Composable
internal fun BoxScope.DurationBadge(durationMs: Long) {
    Text(
        text = formatDuration(durationMs),
        color = Color.White,
        style = MaterialTheme.typography.labelSmall,
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(6.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(Color.Black.copy(alpha = 0.7f))
            .padding(horizontal = 5.dp, vertical = 1.dp),
    )
}

/** The average colour of the thumbnail, once it has loaded. */
@Composable
private fun thumbColor(video: VideoItem): Color? {
    val context = LocalContext.current
    val color by produceState<Color?>(initialValue = null, video.id) {
        value = ThumbnailCache.load(context, video)?.let {
            Color(Bitmap.createScaledBitmap(it, 1, 1, true).getPixel(0, 0))
        }
    }
    return color
}
