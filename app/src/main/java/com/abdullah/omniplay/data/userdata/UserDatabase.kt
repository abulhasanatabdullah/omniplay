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
