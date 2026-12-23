package com.abdullah.omniplay.ui

import com.abdullah.omniplay.data.VideoItem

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
