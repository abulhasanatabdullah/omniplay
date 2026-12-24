package com.abdullah.omniplay.data

import android.content.Context
import android.net.Uri
import java.io.File

/**
 * Lyrics files the user picked, copied into the app under the song's MediaStore id. A copy keeps
 * working when the original is moved, and needs no lasting access to it.
 */
object LyricsStore {

    private const val MAX_BYTES = 512 * 1024

    private fun file(context: Context, songId: Long) =
        File(File(context.applicationContext.filesDir, "lyrics"), "$songId.lrc")

    fun load(context: Context, songId: Long): Lyrics? = runCatching {
        file(context, songId).takeIf { it.exists() }?.readText()?.let(::parseLyrics)
    }.getOrNull()

    /** Null, and nothing kept, when [uri] cannot be read or holds no lyrics. */
    fun import(context: Context, songId: Long, uri: Uri): Lyrics? = runCatching {
        val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
            val buffer = ByteArray(MAX_BYTES + 1)
            var size = 0
            while (size < buffer.size) {
                val read = input.read(buffer, size, buffer.size - size)
                if (read < 0) break
                size += read
            }
            buffer.copyOf(size)
        }
        val text = bytes?.takeIf { it.size <= MAX_BYTES }?.let(::decodeText)
        val lyrics = text?.let(::parseLyrics)
        if (lyrics != null) {
            file(context, songId).run {
                parentFile?.mkdirs()
                writeText(text)
            }
        }
        lyrics
    }.getOrNull()

    fun remove(context: Context, songId: Long) {
        file(context, songId).delete()
    }
}
