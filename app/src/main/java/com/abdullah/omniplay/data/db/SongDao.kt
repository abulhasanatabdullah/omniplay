package com.abdullah.omniplay.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction

@Dao
interface SongDao {

    @Query("SELECT * FROM songs")
    suspend fun all(): List<SongEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(songs: List<SongEntity>)

    @Query("DELETE FROM songs")
    suspend fun clear()

    /** Writes a fresh scan, or nothing when it says what the cache already does. */
    @Transaction
    suspend fun replaceWith(songs: List<SongEntity>) {
        if (all().toHashSet() == songs.toHashSet()) return
        clear()
        insert(songs)
    }
}
