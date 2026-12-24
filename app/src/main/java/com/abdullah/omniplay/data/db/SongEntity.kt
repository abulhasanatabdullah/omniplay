package com.abdullah.omniplay.data.db

import android.net.Uri
import androidx.room.Entity
import androidx.room.PrimaryKey
import com.abdullah.omniplay.data.Song

@Entity(tableName = "songs")
data class SongEntity(
    @PrimaryKey val id: Long,
    val uriString: String,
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
) {
    fun toSong(): Song = Song(
        id, Uri.parse(uriString), title, artist, album, albumId, track, year,
        durationMs, sizeBytes, dateAddedSec, folderKey, folderName,
    )

    companion object {
        fun from(song: Song): SongEntity = with(song) {
            SongEntity(
                id, uri.toString(), title, artist, album, albumId, track, year,
                durationMs, sizeBytes, dateAddedSec, folderKey, folderName,
            )
        }
    }
}
