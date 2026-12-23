package com.abdullah.omniplay.media

import android.app.RecoverableSecurityException
import android.content.ClipData
import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import com.abdullah.omniplay.data.VideoItem

/**
 * Share, rename and delete for library videos, with no storage permission beyond reading media.
 *
 * - API 30+: the system asks the user through `createWriteRequest` / `createDeleteRequest`.
 * - API 29: the operation is tried first; a [RecoverableSecurityException] hands back the
 *   system's own permission prompt, after which the caller retries.
 * - API 26-28: rename and delete need a write permission this app does not request, so
 *   [canModify] is false and the UI only offers share.
 */
object VideoFileActions {

    /** Whether rename and delete can be offered on this device. */
    val canModify: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q

    /** Whether the system itself shows the delete confirmation (API 30+). */
    val systemConfirmsDelete: Boolean get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R

    private val ILLEGAL_CHARS = charArrayOf('/', '\\', ':', '*', '?', '"', '<', '>', '|')

    /** What an operation came to. */
    sealed interface Outcome {
        data object Done : Outcome

        /** The user must approve first; launch [sender], then retry (rename) or finish (API 30 delete). */
        class NeedsGrant(val sender: IntentSender) : Outcome

        data object Failed : Outcome
    }

    sealed interface NameCheck {
        class Ok(val fullName: String) : NameCheck
        data object Empty : NameCheck
        data object BadChars : NameCheck
    }

    fun uriFor(id: Long): Uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)

    /** "movie.mp4" -> ("movie", ".mp4"). A name with no usable extension keeps it all as the base. */
    fun splitName(displayName: String): Pair<String, String> {
        val dot = displayName.lastIndexOf('.')
        return if (dot > 0) displayName.substring(0, dot) to displayName.substring(dot) else displayName to ""
    }

    /** Validates what the user typed and puts the original extension back on. */
    fun checkName(input: String, extension: String): NameCheck {
        val base = input.trim()
        if (base.isEmpty() || base == "." || base == "..") return NameCheck.Empty
        if (base.any { it in ILLEGAL_CHARS }) return NameCheck.BadChars
        return NameCheck.Ok(base + extension)
    }

    fun share(context: Context, item: VideoItem, chooserTitle: String) {
        val send = Intent(Intent.ACTION_SEND).apply {
            type = item.mimeType.ifBlank { "video/*" }
            putExtra(Intent.EXTRA_STREAM, item.uri)
            // The chooser only passes the read grant on when the Uri is also in the clip data.
            clipData = ClipData.newRawUri(null, item.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, chooserTitle))
    }

    /** One share sheet for several videos. */
    fun shareAll(context: Context, items: List<VideoItem>, chooserTitle: String) {
        val uris = ArrayList(items.map { it.uri })
        val send = Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = items.map { it.mimeType }.distinct().singleOrNull()?.ifBlank { null } ?: "video/*"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
            clipData = ClipData.newRawUri(null, uris.first()).apply {
                uris.drop(1).forEach { addItem(ClipData.Item(it)) }
            }
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(send, chooserTitle))
    }

    /** True if another video in the same folder already has [fullName]. */
    fun nameTaken(context: Context, id: Long, fullName: String): Boolean = runCatching {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return false
        val resolver = context.contentResolver
        val relativePath = resolver.query(
            uriFor(id), arrayOf(MediaStore.MediaColumns.RELATIVE_PATH), null, null, null,
        )?.use { if (it.moveToFirst()) it.getString(0) else null } ?: return false
        resolver.query(
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
            arrayOf(MediaStore.MediaColumns._ID),
            "${MediaStore.MediaColumns.RELATIVE_PATH} = ? AND ${MediaStore.MediaColumns.DISPLAY_NAME} = ? COLLATE NOCASE AND ${MediaStore.MediaColumns._ID} != ?",
            arrayOf(relativePath, fullName, id.toString()),
            null,
        )?.use { it.count > 0 } ?: false
    }.getOrDefault(false)

    /** API 30+: the system prompt that lets this app write to [id]. Launch it, then call [rename]. */
    @RequiresApi(Build.VERSION_CODES.R)
    fun writeRequest(context: Context, id: Long): IntentSender =
        MediaStore.createWriteRequest(context.contentResolver, listOf(uriFor(id))).intentSender

    /** API 30+: the system's delete prompt, which is also the confirmation. One prompt for all [ids]. */
    @RequiresApi(Build.VERSION_CODES.R)
    fun deleteRequest(context: Context, ids: List<Long>): IntentSender =
        MediaStore.createDeleteRequest(context.contentResolver, ids.map(::uriFor)).intentSender

    /** Renames by updating the display name. Call after the grant on API 30+; on API 29 call directly. */
    fun rename(context: Context, id: Long, fullName: String): Outcome = try {
        val values = ContentValues().apply { put(MediaStore.MediaColumns.DISPLAY_NAME, fullName) }
        if (context.contentResolver.update(uriFor(id), values, null, null) > 0) Outcome.Done else Outcome.Failed
    } catch (e: Exception) {
        failureOf(e)
    }

    /** A recoverable security exception (API 29) carries the system's own permission prompt. */
    private fun failureOf(e: Exception): Outcome {
        val sender = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) grantSenderOf(e) else null
        return if (sender != null) Outcome.NeedsGrant(sender) else Outcome.Failed
    }

    @RequiresApi(Build.VERSION_CODES.Q)
    private fun grantSenderOf(e: Exception): IntentSender? =
        (e as? RecoverableSecurityException)?.userAction?.actionIntent?.intentSender

    /** API 29 only: deletes directly. API 30+ deletes through [deleteRequest] instead. */
    fun delete(context: Context, id: Long): Outcome = try {
        if (context.contentResolver.delete(uriFor(id), null, null) > 0) Outcome.Done else Outcome.Failed
    } catch (e: Exception) {
        failureOf(e)
    }
}
