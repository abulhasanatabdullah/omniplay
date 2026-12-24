package com.abdullah.omniplay.player

import android.content.Context
import android.net.Uri
import android.view.View
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.abdullah.omniplay.data.SubtitleStyleStore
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

internal const val MIN_LOOP_MS = 500L

/** The longest the picture may stand still for the sound when the audio delay changes. */
private const val MAX_PICTURE_WAIT_MS = 200L

/**
 * Whether the file has a video track that nothing can decode: at least one video track is listed
 * and none of them is supported (a track that merely exceeds the device's capabilities counts as
 * supported, so that is left to Media3). Judged only once playback is ready, when the track list
 * is final. Audio-only files (no video track) and files with any playable video are never flagged.
 *
 * [videoTrackSupported] has one entry per video track.
 */
internal fun isVideoTrackUnplayable(videoTrackSupported: List<Boolean>, ready: Boolean): Boolean =
    ready && videoTrackSupported.isNotEmpty() && videoTrackSupported.none { it }

/** Whether the player has read enough of the file for its track list to be complete. */
internal fun areTracksFinal(playbackState: Int): Boolean =
    playbackState == Player.STATE_READY || playbackState == Player.STATE_ENDED

/**
 * Plays from whatever state the player is in. One that failed, or that a swiped-away notification
 * stopped, is idle and ignores a bare `play()`; at the end of the last file, play means start over.
 */
internal fun Player.playFromAnyState() {
    if (playbackState == Player.STATE_ENDED) seekTo(0L)
    prepareIfIdle()
    play()
}

/** Keeps a paused player paused. */
internal fun Player.prepareIfIdle() {
    if (playbackState == Player.STATE_IDLE) prepare()
}

/** A queue entry as the shared player holds it. */
@OptIn(UnstableApi::class)
internal fun buildMediaItem(
    id: Long,
    uri: Uri,
    title: CharSequence,
    subtitle: ExternalSubtitle?,
    artist: CharSequence? = null,
): MediaItem =
    MediaItem.Builder()
        .setUri(uri)
        // The MediaStore id rides along as the media id so resume positions can be keyed
        // to the right file after an automatic transition.
        .setMediaId(id.toString())
        .setMediaMetadata(MediaMetadata.Builder().setTitle(title).setArtist(artist).build())
        .apply {
            if (subtitle != null) {
                // Media3 swaps a replaced item's contents in place when the media itself looks
                // unchanged, and then ignores subtitles added to it. A different cache key
                // makes it build the source again, so the new subtitle actually loads.
                setCustomCacheKey("subtitle:${subtitle.uri}")
                setSubtitleConfigurations(
                    listOf(
                        MediaItem.SubtitleConfiguration.Builder(subtitle.uri)
                            .setMimeType(subtitle.mimeType)
                            .setLabel(subtitle.name)
                            .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                            .build()
                    )
                )
            }
        }
        .build()

/**
 * Media3/ExoPlayer implementation of [PlaybackEngine].
 *
 * Wraps an [ExoPlayer] it does not own — the instance comes from [PlayerHolder] and outlives this
 * engine, so that closing the player screen leaves audio running under the notification. Nothing
 * here releases the player; see [PlaybackService].
 */
@OptIn(UnstableApi::class)
class Media3Engine(
    private val player: ExoPlayer,
    languagesFor: (Long) -> PreferredLanguages,
) : PlaybackEngine {

    private val preferredTracks = PreferredTracks(player, languagesFor)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private val _state = MutableStateFlow(PlaybackState())
    override val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private var view: PlayerView? = null

    /** Whether anything is queued in the shared player. */
    val hasMedia: Boolean get() = player.mediaItemCount > 0
    private var resize: ResizeMode = ResizeMode.FIT

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            pushState()
        }

        override fun onPlayerError(error: PlaybackException) {
            _state.value = _state.value.copy(
                error = error.toPlaybackError(),
                errorDetail = listOfNotNull(error.errorCodeName, error.cause?.message).joinToString("\n"),
            )
        }

        override fun onPlayerErrorChanged(error: PlaybackException?) {
            // Prepared again, perhaps by the mini player or the notification rather than from here.
            if (error == null) _state.value = _state.value.copy(error = null)
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            // The same file from its start again, so what was tuned for it stays.
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT) return
            // A new file starts clean; an error belongs to the file that raised it, and the
            // delays were tuned for the previous file.
            SubtitleDelay.ms = 0L
            val soundWasAhead = AudioDelay.ms < 0
            AudioDelay.ms = 0L
            // Sound that ran ahead is already some way into this file; its picture starts now.
            if (soundWasAhead && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) player.seekTo(0L)
            preferredTracks.movedTo(mediaItem)
            _state.value = _state.value.copy(error = null, subtitleDelayMs = 0L, audioDelayMs = 0L, videoUnsupported = false, videoTrackCount = 0, tracksFinal = false)
        }

        override fun onTracksChanged(tracks: Tracks) {
            preferredTracks.tracksChanged(tracks)
            _state.value = _state.value.copy(
                audioTracks = tracks.toTrackInfos(C.TRACK_TYPE_AUDIO),
                textTracks = tracks.toTrackInfos(C.TRACK_TYPE_TEXT),
            )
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
        PlayerHolder.sleepTimer()?.let { timer ->
            scope.launch { timer.state.collect { _state.value = _state.value.copy(sleepTimer = it) } }
        }
        pushState()
        // Position is polled rather than pushed; Player has no continuous progress callback.
        scope.launch {
            while (isActive) {
                if (player.isPlaying) {
                    enforceLoop()
                    pushState()
                }
                // Finer while looping, so B is hit close to where it was set.
                delay(if (_state.value.loopEndMs >= 0) 50 else 200)
            }
        }
    }

    private fun pushState() {
        val duration = player.duration
        val newId = player.currentMediaItem?.mediaId?.toLongOrNull() ?: -1L
        val fileChanged = newId != _state.value.currentId
        // Published in the same update as `ready`: FailoverEngine collects immediately and must
        // never see a finished file with the track count of a moment earlier.
        val support = videoTrackSupport(player.currentTracks)
        _state.value = _state.value.copy(
            videoUnsupported = isVideoTrackUnplayable(support, player.playbackState == Player.STATE_READY),
            videoTrackCount = support.size,
            tracksFinal = areTracksFinal(player.playbackState),
            loopStartMs = if (fileChanged) -1L else _state.value.loopStartMs,
            loopEndMs = if (fileChanged) -1L else _state.value.loopEndMs,
            ready = player.playbackState != Player.STATE_IDLE,
            playing = player.isPlaying,
            buffering = player.playbackState == Player.STATE_BUFFERING,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = if (duration == C.TIME_UNSET) 0L else duration,
            bufferedMs = player.bufferedPosition.coerceAtLeast(0L),
            speed = player.playbackParameters.speed,
            skipSilence = player.skipSilenceEnabled,
            repeat = when (player.repeatMode) {
                Player.REPEAT_MODE_ALL -> RepeatMode.ALL
                Player.REPEAT_MODE_ONE -> RepeatMode.ONE
                else -> RepeatMode.OFF
            },
            // Read here too: a screen opened onto a file already playing gets no size callback.
            videoWidth = player.videoSize.width,
            videoHeight = player.videoSize.height,
            currentId = newId,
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
            subtitleView?.applyStyle(SubtitleStyleStore.get(context))
            this.player = this@Media3Engine.player
            view = this
        }

    override fun detachView() {
        view?.player = null
        view = null
    }

    /** Lyrics in the tags of the file loaded, once its tracks are known. */
    fun embeddedLyrics(): String? = embeddedLyrics(player.currentTracks)

    /** Whether playback is wanted, even while it cannot run yet. */
    val playWhenReady: Boolean get() = player.playWhenReady

    override fun setQueue(items: List<MediaEntry>, startIndex: Int, startPositionMs: Long) =
        load(items, startIndex, startPositionMs, play = true)

    fun load(items: List<MediaEntry>, startIndex: Int, startPositionMs: Long, play: Boolean) {
        if (items.isEmpty()) return
        val mediaItems = items.map { entry -> buildMediaItem(entry.id, entry.uri, entry.title, entry.subtitle, entry.artist) }
        val start = startIndex.coerceIn(0, items.lastIndex)
        preferredTracks.opened(mediaItems[start])
        player.setMediaItems(mediaItems, start, startPositionMs)
        player.prepare()
        player.playWhenReady = play
        pushState()
    }

    override fun addSubtitle(subtitle: ExternalSubtitle) {
        val current = player.currentMediaItem ?: return
        val index = player.currentMediaItemIndex
        val position = player.currentPosition
        // A media item cannot be edited in place, so swap it for a copy that carries the subtitle.
        // Re-preparing the same index keeps the queue and play/pause state; only the position has
        // to be put back.
        val replacement = buildMediaItem(
            current.mediaId.toLongOrNull() ?: -1L,
            current.localConfiguration?.uri ?: return,
            current.mediaMetadata.title ?: "",
            subtitle,
            current.mediaMetadata.artist,
        )
        // Picked to be seen, even if subtitles were turned off or another track was chosen before.
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
            .clearOverridesOfType(C.TRACK_TYPE_TEXT)
            .build()
        val audioDelayMs = AudioDelay.ms
        player.replaceMediaItem(index, replacement)
        // The player takes this for another file, but it is the same sound.
        AudioDelay.ms = audioDelayMs
        _state.value = _state.value.copy(audioDelayMs = audioDelayMs)
        player.seekTo(index, soundPosition(position))
    }

    override fun setSubtitleDelay(delayMs: Long) {
        SubtitleDelay.ms = delayMs.coerceIn(-MAX_SUBTITLE_DELAY_MS, MAX_SUBTITLE_DELAY_MS)
        _state.value = _state.value.copy(subtitleDelayMs = SubtitleDelay.ms)
        // The renderer only reads the delay while it renders; seeking in place makes it drop the
        // cue on screen and pick up the right one now, even while paused.
        seekInPlace()
    }

    override fun setAudioDelay(delayMs: Long) {
        val before = AudioDelay.ms
        AudioDelay.ms = limitAudioDelay(delayMs)
        _state.value = _state.value.copy(audioDelayMs = AudioDelay.ms)
        // The picture never goes back: it waits for the sound instead. Fine for a step, not for
        // a reset from seconds away.
        if (before - AudioDelay.ms > MAX_PICTURE_WAIT_MS) seekInPlace()
    }

    private fun seekInPlace() = player.seekTo(player.currentMediaItemIndex, soundPosition(player.currentPosition))

    /**
     * Where to seek so that the picture ends up at [positionMs]. The sound starts from the place
     * asked for, and the picture runs ahead of a late sound.
     */
    private fun soundPosition(positionMs: Long): Long =
        (positionMs - AudioDelay.ms.coerceAtLeast(0L)).coerceAtLeast(0L)

    override fun play() { player.playFromAnyState() }

    override fun pause() { player.pause() }

    override fun togglePlay() {
        if (player.isPlaying) player.pause() else player.playFromAnyState()
    }

    override fun reorderQueue(order: List<MediaEntry>) {
        val current = player.currentMediaItemIndex
        val playing = player.currentMediaItem?.mediaId ?: return
        val at = order.indexOfFirst { it.id.toString() == playing }
        if (at < 0 || order.size != player.mediaItemCount) return
        fun items(entries: List<MediaEntry>) =
            entries.map { buildMediaItem(it.id, it.uri, it.title, it.subtitle, it.artist) }
        // Built around the file playing, which is never taken out, so it does not stutter.
        player.removeMediaItems(current + 1, player.mediaItemCount)
        player.removeMediaItems(0, current)
        player.addMediaItems(0, items(order.subList(0, at)))
        player.addMediaItems(items(order.subList(at + 1, order.size)))
        pushState()
    }

    override fun setRepeat(mode: RepeatMode) {
        player.repeatMode = when (mode) {
            RepeatMode.OFF -> Player.REPEAT_MODE_OFF
            RepeatMode.ALL -> Player.REPEAT_MODE_ALL
            RepeatMode.ONE -> Player.REPEAT_MODE_ONE
        }
        pushState()
    }

    override fun seekTo(positionMs: Long) {
        val duration = player.duration
        val max = if (duration == C.TIME_UNSET) Long.MAX_VALUE else duration
        player.seekTo(soundPosition(positionMs.coerceIn(0L, max)))
        pushState()
    }

    override fun seekBy(deltaMs: Long) = seekTo(player.currentPosition + deltaMs)

    override fun next() {
        if (!player.hasNextMediaItem()) return
        player.seekToNextMediaItem()
        // After an error the player sits idle and would not start the next item on its own.
        player.prepareIfIdle()
        player.play()
    }

    /** Read back from the player, so that a change made from the library is never missed. */
    override fun queue(): List<MediaEntry> = (0 until player.mediaItemCount).map { i ->
        val item = player.getMediaItemAt(i)
        val subtitle = item.localConfiguration?.subtitleConfigurations?.firstOrNull()
        MediaEntry(
            id = item.mediaId.toLongOrNull() ?: -1L,
            uri = item.localConfiguration?.uri ?: Uri.EMPTY,
            title = item.mediaMetadata.title?.toString().orEmpty(),
            subtitle = subtitle?.let { ExternalSubtitle(it.uri, it.mimeType.orEmpty(), it.label.orEmpty()) },
            artist = item.mediaMetadata.artist?.toString(),
        )
    }

    override fun queueIndex(): Int = player.currentMediaItemIndex

    override fun playAt(index: Int) {
        if (index !in 0 until player.mediaItemCount) return
        player.seekTo(index, 0L)
        player.prepareIfIdle()
        player.play()
    }

    /** Moves on from a file that failed. A queue waiting paused keeps waiting. */
    fun skipTo(index: Int) {
        if (index !in 0 until player.mediaItemCount) return
        player.seekTo(index, 0L)
        player.prepareIfIdle()
    }

    override fun insertInQueue(index: Int, entry: MediaEntry) {
        if (index !in 0..player.mediaItemCount) return
        player.addMediaItem(index, buildMediaItem(entry.id, entry.uri, entry.title, entry.subtitle, entry.artist))
        pushState()
    }

    override fun moveInQueue(from: Int, to: Int) {
        val range = 0 until player.mediaItemCount
        if (from in range && to in range) player.moveMediaItem(from, to)
    }

    override fun removeFromQueue(index: Int) {
        if (index != player.currentMediaItemIndex && index in 0 until player.mediaItemCount) player.removeMediaItem(index)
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
        player.prepareIfIdle()
    }

    override fun cycleLoop() {
        val s = _state.value
        val now = player.currentPosition.coerceAtLeast(0L)
        _state.value = when {
            s.loopStartMs < 0 -> s.copy(loopStartMs = now)
            s.loopEndMs < 0 ->
                // A section shorter than this would just stutter; treat the tap as a mistake.
                if (now - s.loopStartMs < MIN_LOOP_MS) s.copy(loopStartMs = -1L)
                else s.copy(loopEndMs = now)
            else -> s.copy(loopStartMs = -1L, loopEndMs = -1L)
        }
    }

    /** Called from the polling loop: at B, jump back to A. */
    private fun enforceLoop() {
        val s = _state.value
        if (s.loopEndMs < 0 || s.loopStartMs < 0) return
        if (player.currentPosition >= s.loopEndMs) player.seekTo(soundPosition(s.loopStartMs))
    }

    override fun setSleepTimer(minutes: Int?) {
        val timer = PlayerHolder.sleepTimer() ?: return
        if (minutes == null) timer.cancel() else timer.startIn(minutes)
    }

    override fun setSleepAtEndOfFile() {
        PlayerHolder.sleepTimer()?.startAtEndOfFile()
    }

    /** Takes over a timer set while libmpv was playing. */
    fun carrySleepTimer(timer: SleepTimerState) {
        PlayerHolder.sleepTimer()?.carry(timer)
    }

    override fun setLoudnessBoost(level: Float) {
        val clamped = level.coerceIn(0f, 1f)
        PlayerHolder.loudnessBooster()?.set(clamped)
        _state.value = _state.value.copy(loudnessBoost = clamped)
    }

    override fun setSpeed(speed: Float) {
        player.setPlaybackSpeed(speed)
        pushState()
    }

    override fun setSkipSilence(skip: Boolean) {
        player.skipSilenceEnabled = skip
        pushState()
    }

    override fun selectAudioTrack(id: String) {
        val (group, index) = findTrack(C.TRACK_TYPE_AUDIO, id) ?: return
        preferredTracks.audioPicked(group, index)
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, index))
            .build()
    }

    override fun selectTextTrack(id: String?) {
        val builder = player.trackSelectionParameters.buildUpon()
        if (id == null) {
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            val (group, index) = findTrack(C.TRACK_TYPE_TEXT, id) ?: return
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setOverrideForType(TrackSelectionOverride(group.mediaTrackGroup, index))
        }
        player.trackSelectionParameters = builder.build()
    }

    /** Track ids are "groupIndex:trackIndex" within the player's current tracks. */
    private fun findTrack(type: Int, id: String): Pair<Tracks.Group, Int>? {
        val (g, t) = id.split(":").mapNotNull { it.toIntOrNull() }.takeIf { it.size == 2 } ?: return null
        val group = player.currentTracks.groups.getOrNull(g)?.takeIf { it.type == type } ?: return null
        return if (t in 0 until group.length) group to t else null
    }

    private fun Tracks.toTrackInfos(type: Int): List<TrackInfo> = buildList {
        groups.forEachIndexed { g, group ->
            if (group.type != type) return@forEachIndexed
            for (t in 0 until group.length) {
                if (!group.isTrackSupported(t)) continue
                val format = group.getTrackFormat(t)
                add(
                    TrackInfo(
                        id = "$g:$t",
                        language = format.language?.takeIf { it != C.LANGUAGE_UNDETERMINED },
                        label = format.label,
                        codec = format.shortCodecName(),
                        channels = if (type == C.TRACK_TYPE_AUDIO) format.channelCount.coerceAtLeast(0) else 0,
                        selected = group.isTrackSelected(t),
                    )
                )
            }
        }
    }

    private fun Format.shortCodecName(): String? = when (
        // The extractor converts subtitles to cues up front and keeps the original type in `codecs`.
        if (sampleMimeType == MimeTypes.APPLICATION_MEDIA3_CUES) codecs else sampleMimeType
    ) {
        MimeTypes.AUDIO_AAC -> "AAC"
        MimeTypes.AUDIO_AC3 -> "AC3"
        MimeTypes.AUDIO_E_AC3, MimeTypes.AUDIO_E_AC3_JOC -> "E-AC3"
        MimeTypes.AUDIO_DTS, MimeTypes.AUDIO_DTS_HD, MimeTypes.AUDIO_DTS_EXPRESS -> "DTS"
        MimeTypes.AUDIO_TRUEHD -> "TrueHD"
        MimeTypes.AUDIO_OPUS -> "Opus"
        MimeTypes.AUDIO_VORBIS -> "Vorbis"
        MimeTypes.AUDIO_FLAC -> "FLAC"
        MimeTypes.AUDIO_MPEG -> "MP3"
        MimeTypes.APPLICATION_SUBRIP -> "SRT"
        MimeTypes.TEXT_SSA -> "ASS"
        MimeTypes.TEXT_VTT -> "VTT"
        MimeTypes.APPLICATION_TX3G -> "Text"
        else -> null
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

/** One entry per video track in [tracks]: whether Media3 can play it (exceeding capabilities counts). */
private fun videoTrackSupport(tracks: Tracks): List<Boolean> =
    tracks.groups.filter { it.type == C.TRACK_TYPE_VIDEO }
        .flatMap { g -> (0 until g.length).map { g.isTrackSupported(it, true) } }
