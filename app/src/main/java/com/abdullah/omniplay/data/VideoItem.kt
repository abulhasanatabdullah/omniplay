package com.abdullah.omniplay.data

import android.net.Uri

/** One playable video row as MediaStore knows it. */
data class VideoItem(
    override val id: Long,
    val uri: Uri,
    override val title: String,
    override val durationMs: Long,
    override val sizeBytes: Long,
    val folderKey: String,
    val folderName: String,
    val dateAddedSec: Long,
    val width: Int,
    val height: Int,
    val mimeType: String,
    val path: String = "",
) : MediaFile

/** A directory as the library presents it, with the newest item as its cover. */
data class VideoFolder(
    val key: String,
    val name: String,
    val count: Int,
    val newestDateSec: Long,
    val cover: VideoItem?,
)

/** Everything the library screen renders, in one immutable snapshot. */
data class LibraryState(
    val loading: Boolean = false,
    val videos: List<VideoItem> = emptyList(),
    val folders: List<VideoFolder> = emptyList(),
)
