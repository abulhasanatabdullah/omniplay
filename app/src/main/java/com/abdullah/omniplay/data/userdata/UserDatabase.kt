package com.abdullah.omniplay.data.userdata

import android.content.Context
import androidx.room.Dao
import androidx.room.Database
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FavouriteDao {

    @Query("SELECT * FROM favourites")
    fun observe(): Flow<List<FavouriteEntity>>

    @Query("SELECT * FROM favourites")
    suspend fun all(): List<FavouriteEntity>

    @Insert
    suspend fun insert(favourite: FavouriteEntity)

    @Update
    suspend fun update(favourites: List<FavouriteEntity>)

    @Delete
    suspend fun delete(favourites: List<FavouriteEntity>)
}

@Dao
interface PlaylistDao {

    @Query("SELECT * FROM playlists ORDER BY createdAtMs")
    fun observePlaylists(): Flow<List<PlaylistEntity>>

    @Query("SELECT * FROM playlist_items ORDER BY position, rowId")
    fun observeItems(): Flow<List<PlaylistItemEntity>>

    @Query("SELECT * FROM playlist_items ORDER BY position, rowId")
    suspend fun allItems(): List<PlaylistItemEntity>

    @Insert
    suspend fun insert(playlist: PlaylistEntity): Long

    @Query("UPDATE playlists SET name = :name WHERE id = :id")
    suspend fun rename(id: Long, name: String)

    /** Its items go with it (foreign key cascade). */
    @Query("DELETE FROM playlists WHERE id = :id")
    suspend fun delete(id: Long)

    @Insert
    suspend fun insert(item: PlaylistItemEntity)

    @Update
    suspend fun update(items: List<PlaylistItemEntity>)

    @Delete
    suspend fun deleteItems(items: List<PlaylistItemEntity>)
}

@Dao
interface HistoryDao {

    @Query("SELECT * FROM history ORDER BY playedAtMs DESC")
    fun observe(): Flow<List<HistoryEntity>>

    @Query("SELECT * FROM history")
    suspend fun all(): List<HistoryEntity>

    @Insert
    suspend fun insert(row: HistoryEntity)

    @Update
    suspend fun update(rows: List<HistoryEntity>)

    @Delete
    suspend fun delete(rows: List<HistoryEntity>)

    @Query("DELETE FROM history WHERE playedAtMs < :cutoffMs")
    suspend fun deleteBefore(cutoffMs: Long)

    @Query("DELETE FROM history")
    suspend fun clear()
}

/**
 * The user's own lists. No destructive fallback, ever: a schema change needs a version bump and
 * a real migration (the exported schemas are in app/schemas).
 */
@Database(
    entities = [FavouriteEntity::class, PlaylistEntity::class, PlaylistItemEntity::class, HistoryEntity::class],
    version = 1,
    exportSchema = true,
)
abstract class UserDatabase : RoomDatabase() {

    abstract fun favourites(): FavouriteDao

    abstract fun playlists(): PlaylistDao

    abstract fun history(): HistoryDao

    companion object {
        @Volatile
        private var instance: UserDatabase? = null

        fun get(context: Context): UserDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    UserDatabase::class.java,
                    "userdata.db",
                ).build().also { instance = it }
            }
    }
}
