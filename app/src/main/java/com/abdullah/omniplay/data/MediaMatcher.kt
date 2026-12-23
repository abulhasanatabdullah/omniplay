package com.abdullah.omniplay.data

/**
 * How a saved list remembers one video. A MediaStore id alone is not enough: it changes when a
 * file is moved or indexed again, and an old id can end up on another file.
 */
data class MediaRef(
    val mediaId: Long,
    /** "video" for now; music gets its own value. */
    val kind: String,
    val name: String,
    val sizeBytes: Long,
    val durationMs: Long,
) {
    companion object {
        const val VIDEO = "video"

        fun of(video: VideoItem) = MediaRef(video.id, VIDEO, video.title, video.sizeBytes, video.durationMs)
    }
}

/** Finds the video each [MediaRef] stands for in one scan of the library. */
internal class MediaMatcher(private val videos: List<VideoItem>) {

    private val byId = videos.associateBy { it.id }

    /**
     * The file at the saved id if its size or name still matches. Otherwise the one file with the
     * same size and duration, the same name winning. Null when there is none or more than one.
     */
    fun find(ref: MediaRef): VideoItem? {
        byId[ref.mediaId]?.let { if (it.sizeBytes == ref.sizeBytes || it.title == ref.name) return it }
        val same = videos.filter { it.sizeBytes == ref.sizeBytes && it.durationMs == ref.durationMs }
        return same.filter { it.title == ref.name }.ifEmpty { same }.singleOrNull()
    }
}
