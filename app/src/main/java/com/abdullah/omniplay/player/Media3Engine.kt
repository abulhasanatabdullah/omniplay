package com.abdullah.omniplay.player

import android.content.Context
import android.view.View
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Media3/ExoPlayer implementation of [PlaybackEngine].
 *
 * Wraps a [Player] it does not own — the instance comes from [PlayerHolder] and outlives this
 * engine, so that closing the player screen leaves audio running under the notification. Nothing
 * here releases the player; see [PlaybackService].
 */
@OptIn(UnstableApi::class)
class Media3Engine(private val player: Player) : PlaybackEngine {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(PlaybackState())
    override val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private var view: PlayerView? = null
    private var resize: ResizeMode = ResizeMode.FIT

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) = pushState()

        override fun onPlayerError(error: PlaybackException) {
            _state.value = _state.value.copy(error = error.toPlaybackError())
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            // A new file starts clean; an error belongs to the file that raised it.
            _state.value = _state.value.copy(error = null)
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            _state.value = _state.value.copy(
                videoWidth = videoSize.width,
                videoHeight = videoSize.height,
            )
        }
    }

    init {
        player.addListener(listener)
        pushState()
        // Position is polled rather than pushed; Player has no continuous progress callback.
        scope.launch {
            while (isActive) {
                if (player.isPlaying) pushState()
                delay(200)
            }
        }
    }

    private fun pushState() {
        val duration = player.duration
        _state.value = _state.value.copy(
            ready = player.playbackState != Player.STATE_IDLE,
            playing = player.isPlaying,
            buffering = player.playbackState == Player.STATE_BUFFERING,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = if (duration == C.TIME_UNSET) 0L else duration,
            bufferedMs = player.bufferedPosition.coerceAtLeast(0L),
            speed = player.playbackParameters.speed,
            currentId = player.currentMediaItem?.mediaId?.toLongOrNull() ?: -1L,
            currentTitle = player.currentMediaItem?.mediaMetadata?.title?.toString().orEmpty(),
            hasNext = player.hasNextMediaItem(),
            hasPrevious = player.hasPreviousMediaItem(),
        )
    }

    override fun createView(context: Context): View =
        PlayerView(context).apply {
            useController = false
            setKeepContentOnPlayerReset(true)
            resizeMode = resize.toMedia3()
            this.player = this@Media3Engine.player
            view = this
        }

    override fun detachView() {
        view?.player = null
        view = null
    }

    override fun setQueue(items: List<MediaEntry>, startIndex: Int, startPositionMs: Long) {
        if (items.isEmpty()) return
        val mediaItems = items.map { entry ->
            MediaItem.Builder()
                .setUri(entry.uri)
                // The MediaStore id rides along as the media id so resume positions can be keyed
                // to the right file after an automatic transition.
                .setMediaId(entry.id.toString())
                .setMediaMetadata(MediaMetadata.Builder().setTitle(entry.title).build())
                .build()
        }
        player.setMediaItems(mediaItems, startIndex.coerceIn(0, items.lastIndex), startPositionMs)
        player.prepare()
        player.playWhenReady = true
        pushState()
    }

    override fun play() { player.play() }

    override fun pause() { player.pause() }

    override fun togglePlay() { if (player.isPlaying) player.pause() else player.play() }

    override fun seekTo(positionMs: Long) {
        val duration = player.duration
        val max = if (duration == C.TIME_UNSET) Long.MAX_VALUE else duration
        player.seekTo(positionMs.coerceIn(0L, max))
        pushState()
    }

    override fun seekBy(deltaMs: Long) = seekTo(player.currentPosition + deltaMs)

    override fun next() {
        if (!player.hasNextMediaItem()) return
        player.seekToNextMediaItem()
        // After an error the player sits idle and would not start the next item on its own.
        if (player.playbackState == Player.STATE_IDLE) player.prepare()
        player.play()
    }

    override fun retry() {
        _state.value = _state.value.copy(error = null)
        player.prepare()
        player.play()
    }

    override fun previous() {
        // Match every other player: restart the current file unless already near its start.
        if (player.currentPosition > 3_000L || !player.hasPreviousMediaItem()) player.seekTo(0L)
        else player.seekToPreviousMediaItem()
    }

    override fun setSpeed(speed: Float) {
        player.setPlaybackSpeed(speed)
        pushState()
    }

    override fun setResizeMode(mode: ResizeMode) {
        resize = mode
        view?.resizeMode = mode.toMedia3()
    }

    override fun stop() {
        player.stop()
        player.clearMediaItems()
        pushState()
    }

    /** Detaches this engine from the shared player. Does not release the player itself. */
    fun dispose() {
        scope.cancel()
        detachView()
        player.removeListener(listener)
    }

    private fun PlaybackException.toPlaybackError(): PlaybackError = when (errorCode) {
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED,
        PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED,
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_MALFORMED,
        PlaybackException.ERROR_CODE_PARSING_MANIFEST_UNSUPPORTED,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED,
        PlaybackException.ERROR_CODE_DECODING_FORMAT_EXCEEDS_CAPABILITIES,
        -> PlaybackError.UnsupportedFormat

        PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND,
        PlaybackException.ERROR_CODE_IO_NO_PERMISSION,
        -> PlaybackError.SourceUnavailable

        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED,
        PlaybackException.ERROR_CODE_DECODER_QUERY_FAILED,
        PlaybackException.ERROR_CODE_DECODING_FAILED,
        -> PlaybackError.DecoderFailed

        else -> PlaybackError.Unknown
    }

    private fun ResizeMode.toMedia3(): Int = when (this) {
        ResizeMode.FIT -> AspectRatioFrameLayout.RESIZE_MODE_FIT
        ResizeMode.CROP -> AspectRatioFrameLayout.RESIZE_MODE_ZOOM
        ResizeMode.STRETCH -> AspectRatioFrameLayout.RESIZE_MODE_FILL
    }
}
