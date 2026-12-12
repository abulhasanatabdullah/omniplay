package com.abdullah.omniplay.player

import android.content.Context
import android.net.Uri
import android.view.View
import kotlinx.coroutines.flow.StateFlow

/** How the video is fitted into the surface. Cycled by the resize button. */
enum class ResizeMode { FIT, CROP, STRETCH }

/** One entry in the playback queue. [id] is the MediaStore row id, or -1 for external files. */
data class MediaEntry(val id: Long, val uri: Uri, val title: String)

/**
 * Why playback stopped, in terms the UI can explain. Deliberately engine-neutral: a libmpv engine
 * will report the same kinds, and a failover to it is decided from [UnsupportedFormat] and
 * [DecoderFailed].
 */
enum class PlaybackError {
    /** The container or codec is not something this engine can read, or the file is damaged. */
    UnsupportedFormat,

    /** The file is gone, or the app is not allowed to read it. */
    SourceUnavailable,

    /** The codec is known but the device's decoder failed to start or crashed mid-stream. */
    DecoderFailed,

    Unknown,
}

data class PlaybackState(
    val ready: Boolean = false,
    val playing: Boolean = false,
    val buffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedMs: Long = 0L,
    val speed: Float = 1f,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val currentId: Long = -1L,
    val currentTitle: String = "",
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
    val error: PlaybackError? = null,
)

/**
 * The seam between the UI and whatever actually decodes the file.
 *
 * Media3 handles the overwhelming majority of files with the best hardware path on Android, but
 * it refuses some containers and codecs outright. A second libmpv-backed engine will implement
 * this same interface and take over for those files, so the player UI never learns which engine
 * is running. That is the whole reason the engine — not the UI — owns its render view.
 */
interface PlaybackEngine {
    val state: StateFlow<PlaybackState>

    /** The engine supplies its own render view; the UI only positions it. */
    fun createView(context: Context): View

    /** Drops the render view without touching playback, so audio survives the screen closing. */
    fun detachView()

    /**
     * Replaces the queue. Giving the engine the whole list — rather than one file at a time — is
     * what makes next/previous, auto-advance and the notification's transport buttons work
     * without any queue logic of our own.
     */
    fun setQueue(items: List<MediaEntry>, startIndex: Int, startPositionMs: Long)

    fun play()
    fun pause()
    fun togglePlay()
    fun seekTo(positionMs: Long)
    fun seekBy(deltaMs: Long)
    fun next()

    /** Tries the current file again after an error. */
    fun retry()
    fun previous()
    fun setSpeed(speed: Float)
    fun setResizeMode(mode: ResizeMode)

    /** Ends playback and empties the queue. */
    fun stop()
}
