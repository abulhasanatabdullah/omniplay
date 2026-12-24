package com.abdullah.omniplay.data

import android.net.Uri

/** One music file. [artist] and [album] are null where the file's tags say nothing. */
data class Song(
    val id: Long,
    val uri: Uri,
    val title: String,
    val artist: String?,
    val album: String?,
    val albumId: Long,
    val track: Int,
    val year: Int,
    val durationMs: Long,
    val sizeBytes: Long,
    val dateAddedSec: Long,
    val folderKey: String,
    val folderName: String,
)
