@file:Suppress("DEPRECATION")

package com.abdullah.omniplay.media

import android.content.ContentUris
import android.content.Context
import android.os.Build
import android.provider.MediaStore
import com.abdullah.omniplay.data.VideoFolder
import com.abdullah.omniplay.data.Song
import com.abdullah.omniplay.data.VideoItem
import com.abdullah.omniplay.data.cleanTag
import java.io.File

/**
 * Reads the device video index out of MediaStore.
 *
 * Folder grouping comes from BUCKET_ID/BUCKET_DISPLAY_NAME on API 29+, and from the parent
 * directory of DATA below that. DATA is deprecated and unreliable for *writing* on modern
 * Android, but it is still readable, and on API 24-28 it is the only way to learn the folder.
 */
object MediaStoreScanner {

    private val hasBuckets = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    private fun projection(): Array<String> = buildList {
        add(MediaStore.Video.Media._ID)
        add(MediaStore.Video.Media.DISPLAY_NAME)
        add(MediaStore.Video.Media.DURATION)
        add(MediaStore.Video.Media.SIZE)
        add(MediaStore.Video.Media.DATE_ADDED)
        add(MediaStore.Video.Media.WIDTH)
        add(MediaStore.Video.Media.HEIGHT)
        add(MediaStore.Video.Media.MIME_TYPE)
        add(MediaStore.Video.Media.DATA)
        if (hasBuckets) {
            add(MediaStore.Video.Media.BUCKET_ID)
            add(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)
        }
    }.toTypedArray()

    /**
     * Throws if MediaStore cannot be queried (including a null cursor), so callers can tell
     * "the device has no videos" apart from "the scan failed".
     */
    fun scanVideos(context: Context): List<VideoItem> = queryVideos(context, null, null)

    /** The video with this MediaStore id, or null if there is none (or it cannot be queried). */
    fun findById(context: Context, id: Long): VideoItem? = runCatching {
        queryVideos(context, "${MediaStore.Video.Media._ID} = ?", arrayOf(id.toString()))
    }.getOrNull()?.firstOrNull()

    /**
     * The one video with this file name and size, for matching a file a file manager handed us
     * (whose URI says nothing about MediaStore) back to the library. Null when nothing matches
     * or more than one does: two identical copies in different folders cannot be told apart, and
     * guessing would resume the wrong file.
     */
    fun findByNameAndSize(context: Context, name: String, sizeBytes: Long): VideoItem? =
        runCatching {
            queryVideos(
                context,
                "${MediaStore.Video.Media.DISPLAY_NAME} = ? AND ${MediaStore.Video.Media.SIZE} = ?",
                arrayOf(name, sizeBytes.toString()),
            )
        }.getOrNull()?.singleOrNull()

    private fun queryVideos(
        context: Context,
        selection: String?,
        selectionArgs: Array<String>?,
    ): List<VideoItem> {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Video.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        }

        val out = ArrayList<VideoItem>(256)
        context.contentResolver.query(
            collection,
            projection(),
            selection,
            selectionArgs,
            "${MediaStore.Video.Media.DATE_ADDED} DESC",
        )?.use { c ->
            val idCol = c.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
            val nameCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
            val durCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
            val sizeCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
            val dateCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
            val wCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
            val hCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
            val mimeCol = c.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
            val bucketIdCol = if (hasBuckets) c.getColumnIndex(MediaStore.Video.Media.BUCKET_ID) else -1
            val bucketNameCol = if (hasBuckets) c.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME) else -1
            val dataCol = c.getColumnIndex(MediaStore.Video.Media.DATA)

            while (c.moveToNext()) {
                val id = c.getLong(idCol)
                val path = if (dataCol >= 0 && !c.isNull(dataCol)) c.getString(dataCol) ?: "" else ""

                var key: String
                var folder: String
                if (hasBuckets) {
                    key = if (bucketIdCol >= 0 && !c.isNull(bucketIdCol)) c.getString(bucketIdCol) else "unknown"
                    folder = if (bucketNameCol >= 0) c.getString(bucketNameCol) ?: "Unknown" else "Unknown"
                } else {
                    val (parentKey, parentName) = folderOfPath(path)
                    key = parentKey
                    folder = parentName
                }

                out += VideoItem(
                    id = id,
                    uri = ContentUris.withAppendedId(collection, id),
                    title = c.getString(nameCol) ?: "Untitled",
                    durationMs = c.getLong(durCol),
                    sizeBytes = c.getLong(sizeCol),
                    folderKey = key,
                    folderName = folder,
                    dateAddedSec = c.getLong(dateCol),
                    width = c.getInt(wCol),
                    height = c.getInt(hCol),
                    mimeType = c.getString(mimeCol) ?: "video/*",
                    path = path,
                )
            }
        } ?: throw IllegalStateException("MediaStore video query returned no cursor")
        return out
    }

    /** Anything shorter is a ringtone or an alert, whatever it is marked as. */
    private const val MIN_SONG_MS = 30_000L

    /** The files the phone marks as music. Throws where [scanVideos] would. */
    fun scanSongs(context: Context): List<Song> {
        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Audio.Media.getContentUri(MediaStore.VOLUME_EXTERNAL)
        } else {
            MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        }
        val columns = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.TRACK)
            add(MediaStore.Audio.Media.YEAR)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.DATA)
            if (hasBuckets) {
                add(MediaStore.Audio.Media.BUCKET_ID)
                add(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME)
            }
        }.toTypedArray()

        val out = ArrayList<Song>(256)
        context.contentResolver.query(
            collection,
            columns,
            "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= ?",
            arrayOf(MIN_SONG_MS.toString()),
            null,
        )?.use { c ->
            fun column(name: String) = c.getColumnIndexOrThrow(name)
            val idCol = column(MediaStore.Audio.Media._ID)
            val nameCol = column(MediaStore.Audio.Media.DISPLAY_NAME)
            val titleCol = column(MediaStore.Audio.Media.TITLE)
            val artistCol = column(MediaStore.Audio.Media.ARTIST)
            val albumCol = column(MediaStore.Audio.Media.ALBUM)
            val albumIdCol = column(MediaStore.Audio.Media.ALBUM_ID)
            val trackCol = column(MediaStore.Audio.Media.TRACK)
            val yearCol = column(MediaStore.Audio.Media.YEAR)
            val durCol = column(MediaStore.Audio.Media.DURATION)
            val sizeCol = column(MediaStore.Audio.Media.SIZE)
            val dateCol = column(MediaStore.Audio.Media.DATE_ADDED)
            val dataCol = column(MediaStore.Audio.Media.DATA)
            val bucketIdCol = if (hasBuckets) c.getColumnIndex(MediaStore.Audio.Media.BUCKET_ID) else -1
            val bucketNameCol = if (hasBuckets) c.getColumnIndex(MediaStore.Audio.Media.BUCKET_DISPLAY_NAME) else -1

            while (c.moveToNext()) {
                val id = c.getLong(idCol)
                val folder = if (hasBuckets) {
                    val key = if (bucketIdCol >= 0 && !c.isNull(bucketIdCol)) c.getString(bucketIdCol) else "unknown"
                    val name = if (bucketNameCol >= 0) c.getString(bucketNameCol) ?: "Unknown" else "Unknown"
                    key to name
                } else {
                    folderOfPath(c.getString(dataCol) ?: "")
                }
                out += Song(
                    id = id,
                    uri = ContentUris.withAppendedId(collection, id),
                    title = cleanTag(c.getString(titleCol)) ?: c.getString(nameCol) ?: "Untitled",
                    artist = cleanTag(c.getString(artistCol)),
                    album = cleanTag(c.getString(albumCol)),
                    albumId = c.getLong(albumIdCol),
                    track = c.getInt(trackCol),
                    year = c.getInt(yearCol),
                    durationMs = c.getLong(durCol),
                    sizeBytes = c.getLong(sizeCol),
                    dateAddedSec = c.getLong(dateCol),
                    folderKey = folder.first,
                    folderName = folder.second,
                )
            }
        } ?: throw IllegalStateException("MediaStore audio query returned no cursor")
        return out
    }

    /** The folder key and display name for a file path, as used where MediaStore has no buckets. */
    internal fun folderOfPath(path: String): Pair<String, String> {
        val parent = if (path.isNotEmpty()) File(path).parentFile else null
        return (parent?.absolutePath ?: "unknown") to (parent?.name ?: "Unknown")
    }

    /** Groups an already-scanned list; the newest item in each folder becomes its cover. */
    fun foldersOf(videos: List<VideoItem>): List<VideoFolder> =
        videos.groupBy { it.folderKey }
            .map { (key, items) ->
                val newest = items.maxByOrNull { it.dateAddedSec }
                VideoFolder(
                    key = key,
                    name = items.first().folderName,
                    count = items.size,
                    newestDateSec = newest?.dateAddedSec ?: 0L,
                    cover = newest,
                )
            }
            .sortedByDescending { it.newestDateSec }
}
