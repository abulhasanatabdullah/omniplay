package com.abdullah.omniplay.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [VideoEntity::class, FolderEntity::class],
    version = 1,
    exportSchema = false,
)
abstract class OmniPlayDatabase : RoomDatabase() {

    abstract fun videoDao(): VideoDao

    companion object {
        @Volatile
        private var instance: OmniPlayDatabase? = null

        fun get(context: Context): OmniPlayDatabase =
            instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    OmniPlayDatabase::class.java,
                    "omniplay.db",
                ).build().also { instance = it }
            }
    }
}
