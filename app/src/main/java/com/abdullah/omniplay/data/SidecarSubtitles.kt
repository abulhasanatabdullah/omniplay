package com.abdullah.omniplay.data

import android.content.ContentUris
import android.content.Context
import android.content.res.Resources
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.annotation.RequiresApi
import com.abdullah.omniplay.player.ExternalSubtitle
import java.text.Normalizer
import java.util.Locale

/**
 * Subtitle files that sit next to a video and carry its name: `film.srt`, then `film.bn.srt`.
 *
 * From Android 11 MediaStore lists `.srt` files, and whoever may read all videos may read them too.
 * Below that, or with only some videos allowed, there is nothing to read and nothing is found.
 *
 * The whole list is read at once, after a library scan, so that opening a video is only a lookup.
 */
object SidecarSubtitles {

    /** By the video's MediaStore id; null until a list has been read in this process. */
    @Volatile
    private var byVideo: Map<Long, ExternalSubtitle>? = null

    /** What the last match was made from: the videos' paths by id, and the subtitle files by path. */
    private var read: Pair<Map<Long, String>, Map<String, Uri>>? = null

    val isLoaded: Boolean get() = byVideo != null

    /** The file belonging to this video, if one was there when the list was last read. */
    fun get(mediaId: Long): ExternalSubtitle? = byVideo?.get(mediaId)

    /** Blocking: call off the main thread. A failed read keeps what was found before. */
    fun load(context: Context, videos: List<VideoItem>) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || MediaAccess.current(context) != MediaAccess.FULL) {
            synchronized(this) {
                read = null
                byVideo = emptyMap()
            }
            return
        }
        val files = runCatching { subtitleFiles(context) }.getOrNull() ?: return
        synchronized(this) {
            read = videos.associate { it.id to it.path } to files
            match(context)
        }
    }

    /** The preferred subtitle language changed. Blocking; does nothing before the first [load]. */
    @Synchronized
    fun rematch(context: Context) = match(context)

    private fun match(context: Context) {
        val (videos, files) = read ?: return
        val locales = Resources.getSystem().configuration.locales
        byVideo = matchSidecars(
            videos = videos,
            subtitles = files.keys,
            languages = (0 until locales.size()).map { locales[it].language },
            preferred = PlaybackPrefsStore.get(context).subtitleLanguage,
        ).mapNotNull { (id, path) ->
            SubtitleStore.describe(files.getValue(path), path.substringAfterLast('/'))?.let { id to it }
        }.toMap()
    }

    /** Every subtitle file MediaStore lists, by path; null if it could not be asked. */
    @RequiresApi(Build.VERSION_CODES.R)
    private fun subtitleFiles(context: Context): Map<String, Uri>? {
        val collection = MediaStore.Files.getContentUri(MediaStore.VOLUME_EXTERNAL)
        return context.contentResolver.query(
            collection,
            arrayOf(MediaStore.Files.FileColumns._ID, MediaStore.Files.FileColumns.DATA),
            "${MediaStore.Files.FileColumns.MEDIA_TYPE} = ?",
            arrayOf(MediaStore.Files.FileColumns.MEDIA_TYPE_SUBTITLE.toString()),
            null,
        )?.use { c ->
            buildMap {
                while (c.moveToNext()) {
                    val path = c.getString(1) ?: continue
                    put(path, ContentUris.withAppendedId(collection, c.getLong(0)))
                }
            }
        }
    }
}

/**
 * Which of the [subtitles] (paths) belongs to which of the [videos] (paths by id). Only files in the
 * same folder count: the video's own name first, then its name with a language after it, those in
 * [languages] (the phone's, two-letter codes) before any other.
 *
 * A file in the [preferred] language, the one set for subtitles in the settings, goes before even
 * the plain name: which language that one is in cannot be told. Whichever file is chosen here is
 * then shown over any track inside the video, see `PreferredLanguages.forFile`.
 */
internal fun matchSidecars(
    videos: Map<Long, String>,
    subtitles: Collection<String>,
    languages: List<String>,
    preferred: String? = null,
): Map<Long, String> {
    val first = preferred?.let { languageOf(it) }
    val candidates = HashMap<String, MutableList<Pair<Int, String>>>()
    for (path in subtitles) {
        if (SubtitleStore.mimeTypeOf(path) == null) continue
        val name = nameKey(path)
        candidates.getOrPut(name) { ArrayList() } += 0 to path
        val language = languageOf(name.substringAfterLast('/').substringAfterLast('.', "")) ?: continue
        val rank = when (language) {
            first -> -1
            in languages -> languages.indexOf(language) + 1
            else -> languages.size + 1
        }
        candidates.getOrPut(name.substringBeforeLast('.')) { ArrayList() } += rank to path
    }
    return buildMap {
        for ((id, path) in videos) {
            candidates[nameKey(path)]
                ?.minWith(compareBy({ it.first }, { it.second.lowercase() }))
                ?.let { put(id, it.second) }
        }
    }
}

/**
 * The path without its extension, in one spelling: shared storage ignores case, and Bangla letters
 * such as য় can be written as one character or two.
 */
private fun nameKey(path: String): String {
    val stem = path.substringAfterLast('/').substringBeforeLast('.')
    return Normalizer.normalize(path.substringBeforeLast('/', "") + "/" + stem, Normalizer.Form.NFC)
        .lowercase(Locale.ROOT)
}

private val LANGUAGE_TAG = Regex("([a-z]{2,3})([-_][a-z0-9]{2,8})*")

/** Two-letter codes by themselves and by their three-letter form. */
private val LANGUAGE_CODES: Map<String, String> by lazy {
    buildMap {
        for (code in Locale.getISOLanguages()) {
            put(code, code)
            runCatching { Locale(code).isO3Language }.getOrNull()?.let { put(it, code) }
        }
    }
}

/** The two-letter code of a tag such as `bn`, `ben` or `pt-br`; null when it names no language. */
private fun languageOf(tag: String): String? =
    LANGUAGE_TAG.matchEntire(tag)?.let { LANGUAGE_CODES[it.groupValues[1]] }
