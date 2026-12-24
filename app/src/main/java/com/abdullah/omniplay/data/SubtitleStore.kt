package com.abdullah.omniplay.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.core.content.edit
import androidx.core.net.toUri
import com.abdullah.omniplay.player.ExternalSubtitle

/**
 * Which subtitle file goes with which video: the one the user picked, or failing that the one lying
 * next to the video ([SidecarSubtitles]).
 *
 * The app may not hold all-files access, so any other file can only come from the system file
 * picker. The picker grants access to that one URI; we ask for it to be kept across restarts and
 * store the URI against the video's MediaStore id.
 */
object SubtitleStore {

    private const val PREFS = "subtitle_files"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Subtitle types the player can show, by file extension. */
    private val MIME_BY_EXTENSION = mapOf(
        "srt" to "application/x-subrip",
        "vtt" to "text/vtt",
        "ass" to "text/x-ssa",
        "ssa" to "text/x-ssa",
    )

    val EXTENSIONS: String = MIME_BY_EXTENSION.keys.joinToString(", ") { ".$it" }

    /**
     * Works out what the picked file is, or null if it is not a subtitle type we can show. The
     * extension decides, because pickers report `.srt` as `application/octet-stream` or similar.
     */
    fun describe(context: Context, uri: Uri): ExternalSubtitle? {
        return describe(uri, displayName(context, uri) ?: uri.lastPathSegment.orEmpty())
    }

    internal fun describe(uri: Uri, name: String): ExternalSubtitle? =
        mimeTypeOf(name)?.let { ExternalSubtitle(uri, it, name) }

    internal fun mimeTypeOf(name: String): String? =
        MIME_BY_EXTENSION[name.substringAfterLast('.', "").lowercase()]

    /** Keeps access to [uri] across restarts and remembers it for [mediaId]. */
    fun save(context: Context, mediaId: Long, uri: Uri) {
        if (mediaId < 0) return
        try {
            context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
            // Not every provider offers persistable grants; it will work until the app restarts.
        }
        prefs(context).edit { putString(mediaId.toString(), uri.toString()) }
    }

    /** The subtitle to show with [mediaId]: the user's own pick wins over a file found next to it. */
    fun get(context: Context, mediaId: Long): ExternalSubtitle? =
        picked(context, mediaId) ?: SidecarSubtitles.get(mediaId)

    /**
     * The remembered subtitle for [mediaId], or null if there is none or it can no longer be read
     * (file deleted, permission gone). An unreadable one is forgotten so it cannot make the video
     * fail to start.
     */
    private fun picked(context: Context, mediaId: Long): ExternalSubtitle? {
        val stored = prefs(context).getString(mediaId.toString(), null) ?: return null
        val uri = stored.toUri()
        val readable = runCatching { context.contentResolver.openInputStream(uri)?.use { true } ?: false }
            .getOrDefault(false)
        val subtitle = if (readable) describe(context, uri) else null
        if (subtitle == null) prefs(context).edit { remove(mediaId.toString()) }
        return subtitle
    }

    fun clear(context: Context, mediaId: Long) = prefs(context).edit { remove(mediaId.toString()) }

    private fun displayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { if (it.moveToFirst()) it.getString(0) else null }
    }.getOrNull()
}
