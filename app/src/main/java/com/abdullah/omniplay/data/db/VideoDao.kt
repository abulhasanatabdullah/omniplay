package com.abdullah.omniplay.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface VideoDao {

    @Query("SELECT * FROM videos ORDER BY dateAddedSec DESC")
    fun getAllVideos(): Flow<List<VideoEntity>>

    @Query("SELECT * FROM videos ORDER BY dateAddedSec DESC")
    suspend fun getAllVideosSync(): List<VideoEntity>

    @Query("SELECT * FROM videos WHERE folderKey = :folderKey ORDER BY dateAddedSec DESC")
    fun getVideosInFolder(folderKey: String): Flow<List<VideoEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertVideos(videos: List<VideoEntity>)

    @Query("DELETE FROM videos WHERE id NOT IN (:currentIds)")
    suspend fun deleteRemovedVideos(currentIds: List<Long>)

    @Query("DELETE FROM videos")
    suspend fun clearVideos()

    @Query("SELECT * FROM folders ORDER BY newestDateSec DESC")
    fun getAllFolders(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders ORDER BY newestDateSec DESC")
    suspend fun getAllFoldersSync(): List<FolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolders(folders: List<FolderEntity>)

    @Query("DELETE FROM folders WHERE `key` NOT IN (:currentKeys)")
    suspend fun deleteRemovedFolders(currentKeys: List<String>)

    @Query("DELETE FROM folders")
    suspend fun clearFolders()

    @Transaction
    suspend fun syncLibrary(videos: List<VideoEntity>, folders: List<FolderEntity>) {
        if (videos.isEmpty()) {
            clearVideos()
            clearFolders()
        } else {
            insertVideos(videos)
            deleteRemovedVideos(videos.map { it.id })
            insertFolders(folders)
            deleteRemovedFolders(folders.map { it.key })
        }
    }
}
