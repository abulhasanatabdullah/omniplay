package com.abdullah.omniplay.data.db

import android.net.Uri
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.abdullah.omniplay.data.VideoItem

@Entity(tableName = "videos")
data class VideoEntity(
    @PrimaryKey val id: Long,
    val uriString: String,
    val title: String,
    val durationMs: Long,
    val sizeBytes: Long,
    val folderKey: String,
    val folderName: String,
    val dateAddedSec: Long,
    val width: Int,
    val height: Int,
    val mimeType: String,
    val path: String = "",
) {
    fun toVideoItem(): VideoItem = VideoItem(
        id = id,
        uri = Uri.parse(uriString),
        title = title,
        durationMs = durationMs,
        sizeBytes = sizeBytes,
        folderKey = folderKey,
        folderName = folderName,
        dateAddedSec = dateAddedSec,
        width = width,
        height = height,
        mimeType = mimeType,
        path = path,
    )

    companion object {
        fun fromVideoItem(item: VideoItem): VideoEntity = VideoEntity(
            id = item.id,
            uriString = item.uri.toString(),
            title = item.title,
            durationMs = item.durationMs,
            sizeBytes = item.sizeBytes,
            folderKey = item.folderKey,
            folderName = item.folderName,
            dateAddedSec = item.dateAddedSec,
            width = item.width,
            height = item.height,
            mimeType = item.mimeType,
            path = item.path,
        )
    }
}
