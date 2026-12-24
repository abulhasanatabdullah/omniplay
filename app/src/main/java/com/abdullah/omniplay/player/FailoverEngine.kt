package com.abdullah.omniplay.player

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.FrameLayout
import com.abdullah.omniplay.data.PlaybackPrefsStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * The engine the player screen talks to. It starts on [Media3Engine] and, if Media3 reports that
 * it cannot read or decode the file ([PlaybackError.UnsupportedFormat], [PlaybackError.DecoderFailed]),
 * when the file plays but none of its video tracks can be decoded ([PlaybackState.videoUnsupported]),
 * or when a Matroska file has a video track that Media3 dropped from its track list ([probeMatroskaVideoTracks]),
 * moves the same queue, at the same position, to a [MpvEngine]. The screen never learns.
 *
 * Once on libmpv it stays there until a screen is opened with nothing loaded in it; a switch back
 * per file would mean tearing down mpv between files. A video that libmpv cannot play either shows
 * libmpv's error. A song that nothing can play is skipped ([SongFailures]).
 */
class FailoverEngine(
    private val context: Context,
    private val media3: Media3Engine,
) : PlaybackEngine {

    /** Debug builds only: skip Media3 and go straight to libmpv, to try libmpv on any file. */
    private var startOnMpv = false

    /** Counts player screens, so that one on its way out cannot take the view from its successor. */
    private var screen = 0

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var active: PlaybackEngine = media3
    private var mpv: MpvEngine? = null

    private val _state = MutableStateFlow(media3.state.value)
    override val state: StateFlow<PlaybackState> = _state.asStateFlow()
    private var relay: Job? = null
    private var probedId = -2L

    private val main = Handler(Looper.getMainLooper())
    private val failures = SongFailures()
    private val skipFailedSong = Runnable { skipFailedSong() }

    private var container: FrameLayout? = null
    private var resize = ResizeMode.FIT
    private var boost = 0f
    private var repeat = RepeatMode.OFF

    /** True while libmpv is the one playing. */
    val usingMpv: Boolean get() = active !== media3

    /** Whether anything is loaded, for "open the file that is already playing" checks. */
    val hasMedia: Boolean get() = if (usingMpv) mpv?.hasMedia == true else media3.hasMedia

    init {
        // Libmpv may already be playing in the background (the screen was closed and reopened
        // from the notification): pick it up instead of starting over on Media3.
        val running = MpvHolder.peek()?.takeIf { it.hasMedia }
        if (running != null) {
            mpv = running
            active = running
            follow(running)
        } else {
            follow(media3)
        }
    }

    private fun follow(engine: PlaybackEngine) {
        relay?.cancel()
        relay = scope.launch {
            engine.state.collect { s ->
                _state.value = s
                failures.seen(s.currentId, s.positionMs, s.playing, failed = s.error != null)
                if (engine === media3 && (s.error.isFailoverWorthy() || s.videoUnsupported) && MpvHolder.isAvailable()) switchToMpv(s)
                if (engine === media3 && MpvHolder.isAvailable() &&
                    shouldProbeForDroppedVideo(s.tracksFinal, s.videoTrackCount, probedId == s.currentId)
                ) probeDroppedVideo(s)
                // Once the engine is done reporting the error, which can come many times over. At the
                // front of the queue, before the media session hears that playback is idle: the
                // service would leave the foreground, and may not get back there from the background.
                if (s.error != null && engine === active && PlaybackController.isSong(s.currentId)) {
                    main.removeCallbacks(skipFailedSong)
                    main.postAtFrontOfQueue(skipFailedSong)
                }
            }
        }
    }

    /** A video keeps its error screen; a song has none, and its queue should not end over one file. */
    private fun skipFailedSong() {
        val s = active.state.value
        if (s.error == null || !PlaybackController.isSong(s.currentId)) return
        val next = failures.next(
            ids = active.queue().map { it.id },
            index = active.queueIndex(),
            wrap = s.repeat == RepeatMode.ALL,
        ) ?: return
        if (usingMpv) mpv?.skipTo(next) else media3.skipTo(next)
    }

    private fun PlaybackError?.isFailoverWorthy() =
        this == PlaybackError.UnsupportedFormat || this == PlaybackError.DecoderFailed

    private fun probeDroppedVideo(s: PlaybackState) {
        val entry = media3.queue().firstOrNull { it.id == s.currentId } ?: return
        probedId = s.currentId
        scope.launch {
            val count = withContext(Dispatchers.IO) { probeMatroskaVideoTracks(context, entry.uri) }
            // Still the same file, still on Media3, and the file really has a video track Media3 lacks.
            if (shouldFailOverForDroppedVideo(count) && !usingMpv && _state.value.currentId == s.currentId) {
                switchToMpv(_state.value)
            }
        }
    }

    private fun switchToMpv(from: PlaybackState) {
        // Asked of the player each time: the library can change the queue behind this screen.
        val queue = media3.queue()
        if (usingMpv || queue.isEmpty()) return
        val index = queue.indexOfFirst { it.id == from.currentId }.coerceAtLeast(0)
        val position = from.positionMs
        // A restored queue waits for the user, whichever engine ends up with it.
        val play = media3.playWhenReady
        val engine = activateMpv() ?: return
        media3.stop()
        engine.load(queue, index, position, play)
    }

    /** Creates libmpv and makes it the active engine, moving the render view over. */
    private fun activateMpv(): MpvEngine? {
        val engine = MpvHolder.get(context) ?: return null
        val before = media3.state.value
        mpv = engine
        active = engine
        MpvHolder.setInUse(true)
        follow(engine)
        engine.setResizeMode(resize)
        engine.setLoudnessBoost(boost)
        engine.setRepeat(repeat)
        engine.setSpeed(before.speed)
        engine.carrySleepTimer(before.sleepTimer)
        // Handed over; left running it would only pause a player that is not playing.
        media3.setSleepTimer(null)
        container?.let { host ->
            host.removeAllViews()
            host.addView(engine.createView(host.context))
        }
        return engine
    }

    // ---- music ------------------------------------------------------------------------------

    /**
     * Songs start on Media3, and take none of the last video's speed, repeat, boost or skipping of
     * silence with them.
     */
    fun playSongs(items: List<MediaEntry>, startIndex: Int, startPositionMs: Long = 0L, play: Boolean = true) {
        if (usingMpv) backToMedia3()
        boost = 0f
        media3.setLoudnessBoost(0f)
        media3.setSpeed(1f)
        media3.setSkipSilence(false)
        media3.setRepeat(repeat)
        media3.load(items, startIndex, startPositionMs, play)
    }

    /** Libmpv does not hand over the tags, so a song it plays shows only a picked file. */
    fun embeddedLyrics(): String? = if (usingMpv) null else media3.embeddedLyrics()

    private fun backToMedia3() {
        val before = active.state.value
        mpv?.stop()
        mpv?.detachView()
        active = media3
        media3.setSpeed(before.speed)
        media3.carrySleepTimer(before.sleepTimer)
        MpvHolder.setInUse(false)
        follow(media3)
        container?.let { host ->
            host.removeAllViews()
            host.addView(media3.createView(host.context))
        }
    }

    // ---- screens ----------------------------------------------------------------------------

    /**
     * A player screen is about to use this engine. It starts from a fitted picture at normal
     * volume with silence not skipped, on Media3 unless libmpv still holds a file. Pass the result
     * to [closeScreen].
     */
    fun openScreen(startOnMpv: Boolean): Int {
        this.startOnMpv = startOnMpv
        if (usingMpv && mpv?.hasMedia != true) backToMedia3()
        resize = ResizeMode.FIT
        active.setResizeMode(ResizeMode.FIT)
        media3.setSkipSilence(false)
        if (!usingMpv) {
            boost = 0f
            media3.setLoudnessBoost(0f)
        }
        return ++screen
    }

    /** Takes the view away from the screen that got [token], unless a newer screen has it now. */
    fun closeScreen(token: Int) {
        if (token == screen) detachView()
    }

    // ---- view -------------------------------------------------------------------------------

    override fun createView(context: Context): View =
        FrameLayout(context).also { host ->
            container = host
            host.addView(active.createView(context))
        }

    override fun detachView() {
        container?.removeAllViews()
        container = null
        active.detachView()
    }

    // ---- everything else goes to whoever is playing -----------------------------------------

    override fun setQueue(items: List<MediaEntry>, startIndex: Int, startPositionMs: Long) {
        // A song that needed libmpv must not take the next video there with it.
        if (usingMpv && PlaybackController.isSong(active.state.value.currentId)) backToMedia3()
        // Only videos come this way, and they do not inherit a song's repeat.
        setRepeat(RepeatMode.OFF)
        // A screen still open gets its next video this way too.
        media3.setSkipSilence(false)
        if (startOnMpv && !usingMpv) activateMpv()
        PlaybackPrefsStore.get(context).startSpeed?.let { active.setSpeed(it) }
        active.setQueue(items, startIndex, startPositionMs)
    }

    override fun play() = active.play()
    override fun pause() = active.pause()
    override fun togglePlay() = active.togglePlay()
    override fun seekTo(positionMs: Long) = active.seekTo(positionMs)
    override fun seekBy(deltaMs: Long) = active.seekBy(deltaMs)
    override fun next() = active.next()
    override fun retry() = active.retry()
    override fun queue() = active.queue()
    override fun queueIndex() = active.queueIndex()
    override fun playAt(index: Int) = active.playAt(index)
    override fun reorderQueue(order: List<MediaEntry>) = active.reorderQueue(order)

    override fun setRepeat(mode: RepeatMode) {
        repeat = mode
        active.setRepeat(mode)
    }
    override fun insertInQueue(index: Int, entry: MediaEntry) = active.insertInQueue(index, entry)
    override fun moveInQueue(from: Int, to: Int) = active.moveInQueue(from, to)
    override fun removeFromQueue(index: Int) = active.removeFromQueue(index)
    override fun previous() = active.previous()
    override fun setSpeed(speed: Float) = active.setSpeed(speed)
    override fun setSkipSilence(skip: Boolean) = active.setSkipSilence(skip)

    override fun setLoudnessBoost(level: Float) {
        boost = level
        active.setLoudnessBoost(level)
    }

    override fun setSleepTimer(minutes: Int?) = active.setSleepTimer(minutes)
    override fun setSleepAtEndOfFile() = active.setSleepAtEndOfFile()
    override fun cycleLoop() = active.cycleLoop()
    override fun selectAudioTrack(id: String) = active.selectAudioTrack(id)
    override fun selectTextTrack(id: String?) = active.selectTextTrack(id)
    override fun addSubtitle(subtitle: ExternalSubtitle) = active.addSubtitle(subtitle)
    override fun setSubtitleDelay(delayMs: Long) = active.setSubtitleDelay(delayMs)
    override fun setAudioDelay(delayMs: Long) = active.setAudioDelay(delayMs)

    override fun setResizeMode(mode: ResizeMode) {
        resize = mode
        active.setResizeMode(mode)
    }

    override fun stop() {
        active.stop()
    }

    /** Detaches from the shared players, which [PlaybackService] releases, libmpv's included. */
    fun dispose() {
        scope.cancel()
        main.removeCallbacks(skipFailedSong)
        detachView()
        mpv = null
        media3.dispose()
    }
}
