package com.abdullah.omniplay.player

import android.content.Context
import android.content.Intent
import androidx.media3.common.Player

/** What is loaded in the shared player, as the library's mini player needs it. */
data class NowPlaying(
    val id: Long,
    val title: String,
    val playing: Boolean,
    val positionMs: Long,
    val durationMs: Long,
    val hasNext: Boolean,
)

/**
 * Lets the library see and control playback that carries on without the player screen.
 *
 * It only ever looks at players that already exist ([PlayerHolder.peek], [MpvHolder.peek]): it
 * must not create one, and releasing them stays the job of [PlaybackService]. Main thread only.
 */
object NowPlayingControl {

    /** True while the player screen is on screen, picture-in-picture included. */
    var screenVisible = false

    /** Stops playback the way the player's Back does, while a player screen still exists. */
    var closeScreen: (() -> Unit)? = null

    /** Closes a player screen that still exists, leaving playback alone. */
    var dismissScreen: (() -> Unit)? = null

    /** Null when there is nothing to show: nothing loaded, finished, failed, or on screen already. */
    fun read(): NowPlaying? {
        if (screenVisible) return null
        val mpv = runningMpv()
        if (mpv != null) {
            val s = mpv.state.value
            if (s.error != null) return null
            return NowPlaying(s.currentId, s.currentTitle, s.playing, s.positionMs, s.durationMs, s.hasNext)
        }
        val player = PlayerHolder.peek() ?: return null
        val item = player.currentMediaItem ?: return null
        // Idle is stopped or failed.
        if (player.playbackState == Player.STATE_IDLE || player.playbackState == Player.STATE_ENDED) return null
        return NowPlaying(
            id = item.mediaId.toLongOrNull() ?: -1L,
            title = item.mediaMetadata.title?.toString().orEmpty(),
            playing = player.playWhenReady,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = player.duration.coerceAtLeast(0L),
            hasNext = player.hasNextMediaItem(),
        )
    }

    fun togglePlay(context: Context) {
        saveResume(context)
        val mpv = runningMpv()
        if (mpv != null) {
            mpv.togglePlay()
        } else {
            PlayerHolder.peek()?.run { if (playWhenReady) pause() else play() }
        }
    }

    fun next(context: Context) {
        // With no player screen there is nobody else to bank the file being left.
        saveResume(context)
        val mpv = runningMpv()
        if (mpv != null) mpv.next() else PlayerHolder.peek()?.seekToNextMediaItem()
    }

    /** Queues [entry] to play after the current file, on whichever engine is playing. */
    fun playNext(entry: MediaEntry) {
        val mpv = runningMpv()
        if (mpv != null) {
            mpv.playNext(entry)
            return
        }
        val player = PlayerHolder.peek() ?: return
        val current = player.currentMediaItemIndex
        val existing = (0 until player.mediaItemCount).indexOfFirst {
            player.getMediaItemAt(it).mediaId == entry.id.toString()
        }
        when {
            existing == current -> Unit
            existing >= 0 -> player.moveMediaItem(existing, nextSlot(existing, current))
            else -> player.addMediaItem(current + 1, buildMediaItem(entry.id, entry.uri, entry.title, entry.subtitle))
        }
    }

    fun close(context: Context) {
        closeScreen?.let {
            it()
            return
        }
        saveResume(context)
        val songs = PlaybackController.currentSongId() != null
        runningMpv()?.stop()
        PlayerHolder.peek()?.run {
            stop()
            clearMediaItems()
        }
        // Last: stopping writes the queue down.
        if (songs) PlaybackController.forgetQueue(context)
        context.stopService(Intent(context, PlaybackService::class.java))
    }

    private fun runningMpv() = MpvHolder.peek()?.takeIf { it.hasMedia }

    private fun saveResume(context: Context) {
        val now = read() ?: return
        PlaybackController.saveResume(context, now.id, now.positionMs, now.durationMs)
    }
}
