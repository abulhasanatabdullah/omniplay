package com.abdullah.omniplay.player

import android.content.Context
import android.net.Uri
import android.view.View
import kotlinx.coroutines.flow.StateFlow

/** How the video is fitted into the surface. Cycled by the resize button. */
enum class ResizeMode { FIT, CROP, STRETCH }

/** A subtitle in a file of its own, picked by the user or found next to the video. [mimeType] is the standard type. */
data class ExternalSubtitle(val uri: Uri, val mimeType: String, val name: String)

/**
 * One entry in the playback queue. [id] is the MediaStore row id, or -1 for external files.
 * [subtitle] is the subtitle file that goes with this video, if any.
 */
data class MediaEntry(
    val id: Long,
    val uri: Uri,
    val title: String,
    val subtitle: ExternalSubtitle? = null,
    /** Songs only, for the notification where the engine does not read tags itself. */
    val artist: String? = null,
)

/** What happens at the end of a file, or of the queue. */
enum class RepeatMode { OFF, ALL, ONE }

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

/**
 * One selectable audio or subtitle track of the current file, described without any engine types
 * so the UI never touches Media3's `Tracks`. [id] is only meaningful to the engine that issued it
 * and only for the file that is playing now.
 */
data class TrackInfo(
    val id: String,
    /** BCP-47 language code as the container reports it, or null. */
    val language: String?,
    /** The container's own name for the track, or null. */
    val label: String?,
    /** Short codec name such as "AC3" or "SRT", or null if unknown. */
    val codec: String?,
    /** Audio channel count, 0 for subtitles or when unknown. */
    val channels: Int,
    val selected: Boolean,
)

data class PlaybackState(
    val ready: Boolean = false,
    val playing: Boolean = false,
    val buffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val bufferedMs: Long = 0L,
    val speed: Float = 1f,
    val repeat: RepeatMode = RepeatMode.OFF,
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val currentId: Long = -1L,
    val currentTitle: String = "",
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
    val error: PlaybackError? = null,
    /** The engine's own name for [error], for "Show details". Stale when [error] is null. */
    val errorDetail: String? = null,
    /**
     * The file has a video track and none of its video tracks can be decoded, while playback
     * still goes on (usually audio only). Not an error, so the error screen stays out of it; it
     * lets [FailoverEngine] hand the file to libmpv.
     */
    val videoUnsupported: Boolean = false,
    /** How many video tracks Media3 lists for the current file (0 for audio-only, or one it dropped). */
    val videoTrackCount: Int = 0,
    /**
     * Media3 has finished reading the current file, so [videoTrackCount] is its final answer.
     * While a file is still opening the count is 0 for every file.
     */
    val tracksFinal: Boolean = false,
    val audioTracks: List<TrackInfo> = emptyList(),
    val textTracks: List<TrackInfo> = emptyList(),
    /** How much later (positive) or earlier (negative) subtitles show, in ms. */
    val subtitleDelayMs: Long = 0L,
    /** How much later (positive) or earlier (negative) the sound plays, in ms. */
    val audioDelayMs: Long = 0L,
    /** Whether silent parts are skipped, or null while the engine playing cannot do that. */
    val skipSilence: Boolean? = null,
    /** Volume above the system maximum: 0 is none, 1 is the most (twice the signal). */
    val loudnessBoost: Float = 0f,
    val sleepTimer: SleepTimerState = SleepTimerState(),
    /** A-B repeat: -1 means that point is not set. Both set means the section is looping. */
    val loopStartMs: Long = -1L,
    val loopEndMs: Long = -1L,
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

    /** The queue as it is now. */
    fun queue(): List<MediaEntry>

    /** Where in [queue] the current file is. */
    fun queueIndex(): Int

    /** Plays the queue's file at [index] from its start. */
    fun playAt(index: Int)

    /** Puts [entry] into the queue at [index], from 0 to the queue's size; what is playing carries on. */
    fun insertInQueue(index: Int, entry: MediaEntry)

    /** Moves a queued file; what is playing carries on. */
    fun moveInQueue(from: Int, to: Int)

    /** Takes a file out of the queue. The one playing stays. */
    fun removeFromQueue(index: Int)

    /** Takes the same files in another [order]; what is playing carries on. */
    fun reorderQueue(order: List<MediaEntry>)

    fun setRepeat(mode: RepeatMode)

    /** Tries the current file again after an error. */
    fun retry()
    fun previous()
    fun setSpeed(speed: Float)

    /** Skips the silent parts. Does nothing while [PlaybackState.skipSilence] is null. */
    fun setSkipSilence(skip: Boolean)

    /** Plays louder than the system volume allows. [level] runs from 0 (off) to 1 (the most). */
    fun setLoudnessBoost(level: Float)

    /** Pauses playback after [minutes], or null for no timer. See [setSleepAtEndOfFile]. */
    fun setSleepTimer(minutes: Int?)

    /** Pauses playback when the file now playing ends. */
    fun setSleepAtEndOfFile()

    /**
     * Steps A-B repeat: the first call marks A at the current position, the second marks B and
     * starts looping A to B, the third clears it. Clears itself when the file changes.
     */
    fun cycleLoop()

    /** Switches to the audio track with this [TrackInfo.id]; playback position is kept. */
    fun selectAudioTrack(id: String)

    /** Shows the subtitle track with this id, or turns subtitles off when [id] is null. */
    fun selectTextTrack(id: String?)

    /** Adds a subtitle file to the file now playing and shows it, keeping the position. */
    fun addSubtitle(subtitle: ExternalSubtitle)

    /** Shows subtitles [delayMs] later (positive) or earlier (negative) than the file says. */
    fun setSubtitleDelay(delayMs: Long)

    /** Plays the sound [delayMs] later (positive) or earlier (negative), until the file changes. */
    fun setAudioDelay(delayMs: Long)

    fun setResizeMode(mode: ResizeMode)

    /** Ends playback and empties the queue. */
    fun stop()
}
