package com.abdullah.omniplay.data

/** What a saved list can hold: a video or a song. */
sealed interface MediaFile {
    val id: Long
    val title: String
    val sizeBytes: Long
    val durationMs: Long
}

/** [MediaRef.VIDEO] or [MediaRef.AUDIO]. */
val MediaFile.kind: String
    get() = when (this) {
        is VideoItem -> MediaRef.VIDEO
        is Song -> MediaRef.AUDIO
    }

/**
 * How a saved list remembers one file. A MediaStore id alone is not enough: it changes when a
 * file is moved or indexed again, and an old id can end up on another file.
 */
data class MediaRef(
    val mediaId: Long,
    val kind: String,
    val name: String,
    val sizeBytes: Long,
    val durationMs: Long,
) {
    companion object {
        const val VIDEO = "video"
        const val AUDIO = "audio"

        fun of(file: MediaFile) = MediaRef(file.id, file.kind, file.title, file.sizeBytes, file.durationMs)
    }
}

/** Finds the file each [MediaRef] stands for among [files], which are all of one kind. */
internal class MediaMatcher<T : MediaFile>(private val files: List<T>) {

    private val byId = files.associateBy { it.id }

    /**
     * The file at the saved id if its size or name still matches. Otherwise the one file with the
     * same size and duration, the same name winning. Null when there is none or more than one.
     */
    fun find(ref: MediaRef): T? {
        byId[ref.mediaId]?.let { if (it.sizeBytes == ref.sizeBytes || it.title == ref.name) return it }
        val same = files.filter { it.sizeBytes == ref.sizeBytes && it.durationMs == ref.durationMs }
        return same.filter { it.title == ref.name }.ifEmpty { same }.singleOrNull()
    }
}

/** Matches within the ref's own kind, so a song is never taken for a video. */
internal class LibraryMatcher(videos: List<VideoItem>, songs: List<Song>) {

    private val videos = MediaMatcher(videos)
    private val songs = MediaMatcher(songs)

    fun find(ref: MediaRef): MediaFile? = when (ref.kind) {
        MediaRef.VIDEO -> videos.find(ref)
        MediaRef.AUDIO -> songs.find(ref)
        else -> null
    }
}
