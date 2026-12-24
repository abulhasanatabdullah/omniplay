package com.abdullah.omniplay.player

import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Shows an [MpvEngine] to Media3 as a [Player], so [PlaybackService]'s MediaSession can post the
 * media notification, lock-screen controls and headset buttons for libmpv playback exactly as it
 * does for ExoPlayer. It holds no playback of its own: it mirrors the engine's state and forwards
 * the commands.
 *
 * The playlist it reports is just the current file; next/previous are offered through the
 * seek-to-next/previous commands instead, since the queue itself lives in the engine.
 */
@OptIn(UnstableApi::class)
class MpvSessionPlayer(private val engine: MpvEngine) : SimpleBasePlayer(Looper.getMainLooper()) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var lastKey: List<Any?> = emptyList()
    private var lastPositionMs = 0L
    private var lastAtMs = 0L

    init {
        scope.launch {
            engine.state.collect { s ->
                val key = listOf(
                    s.currentId, s.currentTitle, s.durationMs, s.playing, s.buffering, s.ready,
                    s.error, s.hasNext, s.hasPrevious, s.speed, engine.playWhenReady,
                )
                // The notification extrapolates the position while playing, so only tell
                // Media3 about it again when it jumped (a seek), not on every tick.
                val now = android.os.SystemClock.elapsedRealtime()
                val expected = if (lastKey.getOrNull(3) == true) {
                    lastPositionMs + ((now - lastAtMs) * s.speed).toLong()
                } else {
                    lastPositionMs
                }
                val jumped = abs(s.positionMs - expected) > JUMP_MS
                if (key != lastKey || jumped) {
                    lastKey = key
                    lastPositionMs = s.positionMs
                    lastAtMs = now
                    invalidateState()
                }
            }
        }
    }

    override fun getState(): State {
        val s = engine.state.value
        val hasMedia = engine.hasMedia

        val commands = Player.Commands.Builder().addAll(
            Player.COMMAND_PLAY_PAUSE,
            Player.COMMAND_STOP,
            Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
            Player.COMMAND_GET_TIMELINE,
            Player.COMMAND_GET_METADATA,
            Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
            Player.COMMAND_SEEK_BACK,
            Player.COMMAND_SEEK_FORWARD,
            Player.COMMAND_SEEK_TO_PREVIOUS,
            Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
        )
        if (s.hasNext) commands.addAll(Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)

        val builder = State.Builder()
            .setAvailableCommands(commands.build())
            // What is wanted, not what sounds: between two files the service must stay in the foreground.
            .setPlayWhenReady(engine.playWhenReady, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
            .setPlaybackParameters(PlaybackParameters(s.speed))
            .setPlaybackState(
                when {
                    !hasMedia || s.error != null -> Player.STATE_IDLE
                    s.buffering || !s.ready -> Player.STATE_BUFFERING
                    else -> Player.STATE_READY
                },
            )

        if (hasMedia) {
            val item = MediaItem.Builder()
                .setMediaId(s.currentId.toString())
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(s.currentTitle)
                        .setArtist(engine.queue().getOrNull(engine.queueIndex())?.artist)
                        .build(),
                )
                .build()
            builder
                .setPlaylist(
                    ImmutableList.of(
                        MediaItemData.Builder(s.currentId)
                            .setMediaItem(item)
                            .setDurationUs(if (s.durationMs > 0) s.durationMs * 1000 else C.TIME_UNSET)
                            .setIsSeekable(true)
                            .build(),
                    ),
                )
                .setCurrentMediaItemIndex(0)
                .setContentPositionMs(
                    if (s.playing) PositionSupplier.getExtrapolating(s.positionMs, s.speed)
                    else PositionSupplier.getConstant(s.positionMs),
                )
        }
        return builder.build()
    }

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> {
        if (playWhenReady) engine.play() else engine.pause()
        return Futures.immediateVoidFuture()
    }

    override fun handleSeek(mediaItemIndex: Int, positionMs: Long, seekCommand: Int): ListenableFuture<*> {
        when (seekCommand) {
            Player.COMMAND_SEEK_TO_NEXT, Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> engine.next()
            Player.COMMAND_SEEK_TO_PREVIOUS, Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> engine.previous()
            else -> engine.seekTo(positionMs)
        }
        return Futures.immediateVoidFuture()
    }

    override fun handleStop(): ListenableFuture<*> {
        engine.pause()
        return Futures.immediateVoidFuture()
    }

    override fun handleRelease(): ListenableFuture<*> {
        scope.cancel()
        return Futures.immediateVoidFuture()
    }

    private companion object {
        const val JUMP_MS = 1_500L
    }
}
