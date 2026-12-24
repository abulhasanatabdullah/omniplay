package com.abdullah.omniplay.data

import android.net.Uri

/** One music file. [artist] and [album] are null where the file's tags say nothing. */
data class Song(
    override val id: Long,
    val uri: Uri,
    override val title: String,
    val artist: String?,
    val album: String?,
    val albumId: Long,
    val track: Int,
    val year: Int,
    override val durationMs: Long,
    override val sizeBytes: Long,
    val dateAddedSec: Long,
    val folderKey: String,
    val folderName: String,
) : MediaFile
