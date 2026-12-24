package com.abdullah.omniplay.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [VideoEntity::class, FolderEntity::class, SongEntity::class],
    version = 2,
    exportSchema = false,
)
abstract class OmniPlayDatabase : RoomDatabase() {

    abstract fun videoDao(): VideoDao
    abstract fun songDao(): SongDao

    companion object {
        @Volatile
        private var instance: OmniPlayDatabase? = null

        fun get(context: Context): OmniPlayDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    OmniPlayDatabase::class.java,
                    "omniplay.db",
                )
                    // Only a mirror of MediaStore: rebuilt by the next scan, so nothing is lost.
                    .fallbackToDestructiveMigration(dropAllTables = true)
                    .build().also { instance = it }
            }
    }
}
