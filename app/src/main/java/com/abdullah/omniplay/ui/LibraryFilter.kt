package com.abdullah.omniplay.ui

import com.abdullah.omniplay.data.VideoItem

/** The quick filters above the video list. */
enum class VideoFilter { ALL, UNWATCHED, FAVOURITES, LONG, HD }

private const val LONG_VIDEO_MS = 20 * 60_000L

/** [startedIds] are the videos with a saved position or played to the end. */
internal fun filterVideos(
    videos: List<VideoItem>,
    filter: VideoFilter,
    startedIds: Set<Long>,
    favouriteIds: Set<Long> = emptySet(),
): List<VideoItem> =
    when (filter) {
        VideoFilter.ALL -> videos
        VideoFilter.UNWATCHED -> videos.filterNot { it.id in startedIds }
        VideoFilter.FAVOURITES -> videos.filter { it.id in favouriteIds }
        VideoFilter.LONG -> videos.filter { it.durationMs >= LONG_VIDEO_MS }
        VideoFilter.HD -> videos.filter { minOf(it.width, it.height) >= 720 || maxOf(it.width, it.height) >= 1280 }
    }

internal fun sortAndFilterVideos(
    videos: List<VideoItem>,
    query: String,
    sortOrder: VideoSortOrder,
): List<VideoItem> {
    val filtered = if (query.isNotBlank()) {
        videos.filter { it.title.contains(query.trim(), ignoreCase = true) }
    } else {
        videos
    }
    return when (sortOrder) {
        VideoSortOrder.DATE_ADDED -> filtered.sortedByDescending { it.dateAddedSec }
        VideoSortOrder.SIZE -> filtered.sortedByDescending { it.sizeBytes }
        VideoSortOrder.NAME -> filtered.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
        VideoSortOrder.DURATION -> filtered.sortedByDescending { it.durationMs }
    }
}
