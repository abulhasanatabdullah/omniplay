package com.abdullah.omniplay.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.abdullah.omniplay.data.VideoFolder
import com.abdullah.omniplay.data.VideoItem

@Entity(tableName = "folders")
data class FolderEntity(
    @PrimaryKey val key: String,
    val name: String,
    val count: Int,
    val newestDateSec: Long,
    val coverVideoId: Long?,
) {
    fun toVideoFolder(cover: VideoItem?): VideoFolder = VideoFolder(
        key = key,
        name = name,
        count = count,
        newestDateSec = newestDateSec,
        cover = cover,
    )

    companion object {
        fun fromVideoFolder(folder: VideoFolder): FolderEntity = FolderEntity(
            key = folder.key,
            name = folder.name,
            count = folder.count,
            newestDateSec = folder.newestDateSec,
            coverVideoId = folder.cover?.id,
        )
    }
}
