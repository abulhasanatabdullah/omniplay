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

    @Query("DELETE FROM videos WHERE id IN (:ids)")
    suspend fun deleteVideosByIds(ids: List<Long>)

    @Query("DELETE FROM videos")
    suspend fun clearVideos()

    @Query("SELECT * FROM folders ORDER BY newestDateSec DESC")
    fun getAllFolders(): Flow<List<FolderEntity>>

    @Query("SELECT * FROM folders ORDER BY newestDateSec DESC")
    suspend fun getAllFoldersSync(): List<FolderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertFolders(folders: List<FolderEntity>)

    @Query("DELETE FROM folders WHERE `key` IN (:keys)")
    suspend fun deleteFoldersByKeys(keys: List<String>)

    @Query("DELETE FROM folders")
    suspend fun clearFolders()

    /**
     * Brings the cache in line with a fresh scan by writing only what differs: new and changed
     * rows are upserted, rows that are gone are deleted. Rewriting every row on each scan costs
     * a lot on a library of hundreds of files and changes nothing.
     *
     * Deletes are done by explicit id in chunks: a `NOT IN (...)` over the whole library hits
     * SQLite's bound-variable limit (999 on older Android) on big libraries.
     */
    @Transaction
    suspend fun syncLibrary(videos: List<VideoEntity>, folders: List<FolderEntity>) {
        if (videos.isEmpty()) {
            clearVideos()
            clearFolders()
            return
        }
        val oldVideos = getAllVideosSync().associateBy { it.id }
        insertVideos(videos.filter { oldVideos[it.id] != it })
        val newIds = videos.mapTo(HashSet()) { it.id }
        oldVideos.keys.filter { it !in newIds }.chunked(CHUNK).forEach { deleteVideosByIds(it) }

        val oldFolders = getAllFoldersSync().associateBy { it.key }
        insertFolders(folders.filter { oldFolders[it.key] != it })
        val newKeys = folders.mapTo(HashSet()) { it.key }
        oldFolders.keys.filter { it !in newKeys }.chunked(CHUNK).forEach { deleteFoldersByKeys(it) }
    }

    private companion object {
        const val CHUNK = 500
    }
}
