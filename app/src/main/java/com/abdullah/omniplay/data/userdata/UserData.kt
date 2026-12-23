package com.abdullah.omniplay.data.userdata

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.abdullah.omniplay.data.MediaRef

/*
 * What the user made: unlike omniplay.db this cannot be rebuilt from the phone. All tables of
 * the first release of these features are here, so adding the screens needs no migration.
 * Rows have their own keys because the media id in [MediaRef] can change.
 */

@Entity(tableName = "favourites")
data class FavouriteEntity(
    @PrimaryKey(autoGenerate = true) val rowId: Long = 0,
    @Embedded val media: MediaRef,
    val addedAtMs: Long,
)

@Entity(tableName = "playlists")
data class PlaylistEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val createdAtMs: Long,
)

@Entity(
    tableName = "playlist_items",
    foreignKeys = [
        ForeignKey(
            entity = PlaylistEntity::class,
            parentColumns = ["id"],
            childColumns = ["playlistId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("playlistId")],
)
data class PlaylistItemEntity(
    @PrimaryKey(autoGenerate = true) val rowId: Long = 0,
    val playlistId: Long,
    val position: Int,
    @Embedded val media: MediaRef,
)

@Entity(tableName = "history")
data class HistoryEntity(
    @PrimaryKey(autoGenerate = true) val rowId: Long = 0,
    @Embedded val media: MediaRef,
    val playedAtMs: Long,
)
