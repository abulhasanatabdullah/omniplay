@file:Suppress("DEPRECATION")

package com.abdullah.omniplay.media

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.LruCache
import android.util.Size
import com.abdullah.omniplay.data.VideoItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Small in-memory thumbnail cache backed by the platform thumbnailer.
 *
 * Deliberately not an image-loading library: the only source is MediaStore, the sizes are
 * fixed, and an eighth of the heap holds several hundred grid cells on a low-end device.
 */
object ThumbnailCache {

    private val cache = object : LruCache<Long, Bitmap>(
        (Runtime.getRuntime().maxMemory() / 8).toInt()
    ) {
        override fun sizeOf(key: Long, value: Bitmap): Int = value.byteCount
    }

    fun peek(id: Long): Bitmap? = cache.get(id)

    /** A song's cover, if it has one. The platform can only say from Android 10. */
    suspend fun loadArt(context: Context, id: Long, uri: Uri): Bitmap? {
        cache.get(id)?.let { return it }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        val bmp = withContext(Dispatchers.IO) {
            runCatching { context.contentResolver.loadThumbnail(uri, Size(256, 256), null) }.getOrNull()
        }
        if (bmp != null) cache.put(id, bmp)
        return bmp
    }

    /** The same cover at full-screen size. Not cached: one at a time is ever on screen. */
    suspend fun loadLargeArt(context: Context, uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return withContext(Dispatchers.IO) {
            runCatching { context.contentResolver.loadThumbnail(uri, Size(1024, 1024), null) }.getOrNull()
        }
    }

    suspend fun load(context: Context, item: VideoItem): Bitmap? {
        cache.get(item.id)?.let { return it }
        val bmp = withContext(Dispatchers.IO) {
            runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    context.contentResolver.loadThumbnail(item.uri, Size(512, 512), null)
                } else {
                    MediaStore.Video.Thumbnails.getThumbnail(
                        context.contentResolver,
                        item.id,
                        MediaStore.Video.Thumbnails.MINI_KIND,
                        null,
                    )
                }
            }.getOrNull()
        }
        if (bmp != null) cache.put(item.id, bmp)
        return bmp
    }
}
