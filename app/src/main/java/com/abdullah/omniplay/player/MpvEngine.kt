package com.abdullah.omniplay.player

import android.content.BroadcastReceiver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.os.ParcelFileDescriptor
import android.os.SystemClock
import android.provider.MediaStore
import android.view.SurfaceHolder
import android.view.SurfaceView
import android.view.View
import androidx.core.content.ContextCompat
import com.abdullah.omniplay.data.EqualiserStore
import com.abdullah.omniplay.data.SubtitleStyleStore
import com.abdullah.omniplay.data.moved
import com.abdullah.omniplay.player.dsp.Reverb
import dev.jdtech.mpv.MPVLib
import dev.jdtech.mpv.MPVLib.MpvEndFileReason
import dev.jdtech.mpv.MPVLib.MpvError
import dev.jdtech.mpv.MPVLib.MpvEvent
import dev.jdtech.mpv.MPVLib.MpvFormat
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * libmpv implementation of [PlaybackEngine], for the files Media3 refuses (see [FailoverEngine]).
 *
 * Unlike [Media3Engine] it owns its player: one mpv instance, created with the engine and
 * destroyed with it. The queue is kept here, one file loaded at a time, because mpv's own
 * playlist would need every file opened up front.
 *
 * It outlives the player screen, like the ExoPlayer in [PlayerHolder]: [MpvHolder] owns it and
 * [PlaybackService] releases it. When the render surface goes away (Home, another app) video
 * output and decoding stop but the audio keeps playing, and [MpvSessionPlayer] shows it in the
 * media notification. Audio focus and "headphones unplugged" are handled here, because mpv knows
 * nothing about either.
 */
class MpvEngine(context: Context) : PlaybackEngine {

    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val main = Handler(Looper.getMainLooper())

    private val _state = MutableStateFlow(PlaybackState())
    override val state: StateFlow<PlaybackState> = _state.asStateFlow()

    private val mpv: MPVLib = (createMpv() ?: error("MPVLib.create returned null")).also {
        // No video output until a surface exists; see createView.
        it.setOptionString("vo", "null")
        it.setOptionString("gpu-context", "android")
        it.setOptionString("opengl-es", "yes")
        it.setOptionString("hwdec", "mediacodec,mediacodec-copy")
        it.setOptionString("ao", "audiotrack,opensles")
        // Stay on the last frame at the end instead of going idle; eof-reached tells us.
        it.setOptionString("keep-open", "yes")
        // Nothing sounds until a load or play() asks for it.
        it.setOptionString("pause", "yes")
        it.init()
    }

    private fun createMpv(): MPVLib? {
        writeFontConfig()
        return MPVLib.create(appContext)
    }

    /**
     * libass finds fonts through fontconfig, and the libmpv build ships no fontconfig file, so
     * without one there are no fonts and no subtitle text. Point it at the system fonts.
     */
    private fun writeFontConfig() = runCatching {
        val cache = File(appContext.cacheDir, "fontconfig").apply { mkdirs() }
        val conf = File(appContext.filesDir, "fonts.conf")
        conf.writeText(
            """<?xml version="1.0"?>
<!DOCTYPE fontconfig SYSTEM "fonts.dtd">
<fontconfig>
  <dir>/system/fonts</dir>
  <dir>/product/fonts</dir>
  <cachedir>${cache.absolutePath}</cachedir>
</fontconfig>
""",
        )
        android.system.Os.setenv("FONTCONFIG_FILE", conf.absolutePath, true)
    }

    private var surfaceView: SurfaceView? = null
    private var resize = ResizeMode.FIT

    private var queue: List<MediaEntry> = emptyList()
    private var index = 0

    /** Bumped on every load, so a slow source lookup for an old file cannot start over a newer one. */
    private var loadToken = 0

    /**
     * True from the moment a file is asked for until mpv starts opening it. What mpv still reports
     * in that time (position, end of file, an error) is about the file before, not this one.
     */
    private var awaitingStart = false

    /** Whether playback is wanted, even while a file is still being looked up or opened. */
    var playWhenReady = false
        private set

    private var pausedForCache = false

    /** mpv's own pause flag, as last reported. It also pauses itself at the end of a file. */
    private var mpvPaused = true

    /**
     * Whether the queue has played to its end and stopped there. mpv pauses itself at the end
     * (`keep-open`), so its pause flag cannot tell this from the user's pause.
     */
    var playedOut = false
        private set

    /** Whether the last seek was made while paused: reaching the end that way is not playing to it. */
    private var soughtPaused = false
    private var released = false
    private var sleepTask: Runnable? = null

    private val observer = object : MPVLib.EventObserver {
        override fun eventProperty(property: String) {
            if (property == "track-list") main.post { refreshTracks() }
        }

        override fun eventProperty(property: String, value: Long) {
            main.post {
                when (property) {
                    "video-params/w" -> _state.update { it.copy(videoWidth = value.toInt()) }
                    "video-params/h" -> _state.update { it.copy(videoHeight = value.toInt()) }
                    "audio-params/channel-count" -> {
                        channels = value.toInt()
                        applySound()
                    }
                }
            }
        }

        override fun eventProperty(property: String, value: Boolean) {
            main.post {
                when (property) {
                    "pause" -> {
                        mpvPaused = value
                        if (!value) soughtPaused = false
                        publishPlaying()
                    }
                    "paused-for-cache" -> {
                        pausedForCache = value
                        publishPlaying()
                    }
                    "eof-reached" -> if (value && !awaitingStart) onEndOfFile()
                }
            }
        }

        override fun eventProperty(property: String, value: Double) {
            main.post {
                if (awaitingStart && property in FILE_PROPERTIES) return@post
                when (property) {
                    "time-pos" -> onPosition((value * 1000).toLong())
                    "duration" -> _state.update { it.copy(durationMs = (value * 1000).toLong()) }
                    "speed" -> _state.update { it.copy(speed = value.toFloat()) }
                    "demuxer-cache-time" -> _state.update { it.copy(bufferedMs = (value * 1000).toLong()) }
                }
            }
        }

        override fun event(eventId: Int) {
            main.post {
                when (eventId) {
                    MpvEvent.MPV_EVENT_START_FILE -> onStartFile()
                    MpvEvent.MPV_EVENT_FILE_LOADED -> onFileLoaded()
                }
            }
        }

        override fun eventEndFile(reason: Int, error: Int) {
            if (reason != MpvEndFileReason.MPV_END_FILE_REASON_ERROR) return
            main.post { if (!awaitingStart) onFailed(error.toPlaybackError(), "libmpv error $error") }
        }
    }

    init {
        mpv.addObserver(observer)
        mpv.observeProperty("time-pos", MpvFormat.MPV_FORMAT_DOUBLE)
        mpv.observeProperty("duration", MpvFormat.MPV_FORMAT_DOUBLE)
        mpv.observeProperty("speed", MpvFormat.MPV_FORMAT_DOUBLE)
        mpv.observeProperty("demuxer-cache-time", MpvFormat.MPV_FORMAT_DOUBLE)
        mpv.observeProperty("pause", MpvFormat.MPV_FORMAT_FLAG)
        mpv.observeProperty("paused-for-cache", MpvFormat.MPV_FORMAT_FLAG)
        mpv.observeProperty("eof-reached", MpvFormat.MPV_FORMAT_FLAG)
        mpv.observeProperty("video-params/w", MpvFormat.MPV_FORMAT_INT64)
        mpv.observeProperty("video-params/h", MpvFormat.MPV_FORMAT_INT64)
        mpv.observeProperty("track-list", MpvFormat.MPV_FORMAT_NONE)
        mpv.observeProperty("audio-params/channel-count", MpvFormat.MPV_FORMAT_INT64)
        applySubtitleStyle()
    }

    // ---- the app's sound engine, as mpv filters ----------------------------------------------

    private var sound = SoundSettings()

    /** Of the file playing, as decoded; stereo until mpv says otherwise. */
    private var channels = 2
    private var appliedFilter = ""
    private val writtenImpulses = mutableSetOf<String>()

    init {
        scope.launch {
            EqualiserStore.heard(appContext).collect {
                sound = soundSettings(it)
                applySound()
            }
        }
    }

    /** Sets `af` to what the equaliser and the volume boost ask for; empty when they ask nothing. */
    private fun applySound() {
        if (released) return
        val impulse = mpvReverbPreset(sound, channels)?.let { impulseFile(it, channels) }
        val filter = mpvAudioFilter(mpvFilterGraph(sound, _state.value.loudnessBoost, channels, impulse))
        if (filter == appliedFilter) return
        appliedFilter = filter
        mpv.setPropertyString("af", filter)
    }

    /** The room for the echo, as a file the filter graph can read. Null if it cannot be written. */
    private fun impulseFile(preset: Reverb.Preset, channels: Int): String? = runCatching {
        val file = File(appContext.cacheDir, "mpv-reverb-${preset.ordinal}-$channels.wav")
        // Written once a run, so that one from an older version of the app is never used.
        if (file.name !in writtenImpulses || !file.exists()) {
            file.writeBytes(floatWav(reverbImpulse(preset, channels), channels))
            writtenImpulses += file.name
        }
        file.absolutePath
    }.getOrNull()

    // ---- audio focus ------------------------------------------------------------------------

    private val audioManager = appContext.getSystemService(AudioManager::class.java)
    private var focusRequest: AudioFocusRequest? = null
    private var resumeOnFocusGain = false
    private var ducked = false

    private val focusListener = AudioManager.OnAudioFocusChangeListener { change ->
        main.post {
            if (released) return@post
            when (change) {
                AudioManager.AUDIOFOCUS_LOSS -> {
                    pause()
                    abandonAudioFocus()
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                    val wasPlaying = playWhenReady
                    pause()
                    resumeOnFocusGain = wasPlaying
                }
                AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                    ducked = true
                    applyVolume()
                }
                AudioManager.AUDIOFOCUS_GAIN -> {
                    ducked = false
                    applyVolume()
                    if (resumeOnFocusGain) {
                        resumeOnFocusGain = false
                        startSounding()
                    }
                }
            }
        }
    }

    private fun requestAudioFocus() {
        if (focusRequest != null) return
        val request = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                    .build(),
            )
            .setOnAudioFocusChangeListener(focusListener, main)
            .build()
        if (audioManager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            focusRequest = request
        }
    }

    private fun abandonAudioFocus() {
        focusRequest?.let { audioManager.abandonAudioFocusRequest(it) }
        focusRequest = null
        resumeOnFocusGain = false
        // Nobody will say that the ducking is over any more.
        if (ducked) {
            ducked = false
            applyVolume()
        }
    }

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (!released) pause()
        }
    }

    init {
        ContextCompat.registerReceiver(
            appContext,
            noisyReceiver,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_NOT_EXPORTED,
        )
    }

    /** mpv's volume comes after the filters and their limiter, so it only ever turns down. */
    private fun applyVolume() {
        mpv.setPropertyDouble("volume", if (ducked) 20.0 else 100.0)
    }

    // ---- view -------------------------------------------------------------------------------

    override fun createView(context: Context): View =
        SurfaceView(context).also { view ->
            surfaceView = view
            var attached: SurfaceHolder? = null
            view.holder.addCallback(object : SurfaceHolder.Callback {
                override fun surfaceCreated(holder: SurfaceHolder) {
                    if (released) return
                    attached = holder
                    mpv.attachSurface(holder.surface)
                    mpv.setPropertyString("vo", "gpu")
                    mpv.setPropertyString("vid", "auto")
                }

                override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
                    if (released) return
                    mpv.setPropertyString("android-surface-size", "${width}x$height")
                }

                override fun surfaceDestroyed(holder: SurfaceHolder) {
                    // A view that was replaced can lose its surface after the new one has
                    // attached; only the surface mpv is actually using counts.
                    if (released || attached !== holder) return
                    attached = null
                    // Audio carries on in the background; stop drawing and decoding video.
                    mpv.setPropertyString("vid", "no")
                    mpv.setPropertyString("vo", "null")
                    mpv.detachSurface()
                }
            })
        }

    override fun detachView() {
        surfaceView = null
    }

    override fun setResizeMode(mode: ResizeMode) {
        resize = mode
        mpv.setPropertyBoolean("keepaspect", mode != ResizeMode.STRETCH)
        mpv.setPropertyDouble("panscan", if (mode == ResizeMode.CROP) 1.0 else 0.0)
    }

    // ---- queue ------------------------------------------------------------------------------

    /**
     * Whether a file is loaded. Not the same as `currentId >= 0`: a file opened from outside the
     * library has the id -1.
     */
    val hasMedia: Boolean get() = queue.isNotEmpty()

    override fun setQueue(items: List<MediaEntry>, startIndex: Int, startPositionMs: Long) =
        load(items, startIndex, startPositionMs, play = true)

    /** Replaces the queue. With [play] false the file opens paused and takes no audio focus. */
    fun load(items: List<MediaEntry>, startIndex: Int, startPositionMs: Long, play: Boolean) {
        if (items.isEmpty()) return
        pickedFor = null
        queue = items
        index = startIndex.coerceIn(0, items.lastIndex)
        load(startPositionMs, play)
    }

    /** The file the picks below belong to; a file loaded again (retry, repeat) keeps them. */
    private var pickedFor: MediaEntry? = null
    private var pickedAudio: String? = null
    private var pickedText: String? = null
    private var languageListsSet = false

    /** Tells mpv the preferred languages for [entry], and returns its options for `loadfile`. */
    private fun trackOptionsFor(entry: MediaEntry): String? {
        if (pickedFor?.uri != entry.uri) {
            pickedAudio = null
            pickedText = null
        }
        pickedFor = entry
        val wanted = preferredLanguages(appContext, entry.id)
        if (languageListsSet || wanted != PreferredLanguages()) {
            val here = wanted.forFile(hasSubtitleFile = entry.subtitle != null)
            mpv.setPropertyString("alang", mpvLanguageList(here.audio))
            mpv.setPropertyString("slang", mpvLanguageList(here.text))
            languageListsSet = true
        }
        return mpvTrackOptions(wanted, pickedAudio, pickedText)
    }

    private fun load(startMs: Long, play: Boolean = true, sameFile: Boolean = false) {
        val entry = queue.getOrNull(index) ?: return
        val token = ++loadToken
        awaitingStart = true
        playWhenReady = play
        playedOut = false
        soughtPaused = false
        _state.update {
            it.copy(
                currentId = entry.id,
                currentTitle = entry.title,
                hasNext = hasNextAt(it.repeat),
                hasPrevious = index > 0,
                error = null,
                positionMs = startMs,
                durationMs = 0L,
                subtitleDelayMs = if (sameFile) it.subtitleDelayMs else 0L,
                audioDelayMs = if (sameFile) it.audioDelayMs else 0L,
                loopStartMs = -1L,
                loopEndMs = -1L,
                audioTracks = emptyList(),
                textTracks = emptyList(),
            )
        }
        // mpv keeps both from file to file.
        if (!sameFile) {
            mpv.setPropertyDouble("sub-delay", 0.0)
            mpv.setPropertyDouble("audio-delay", 0.0)
        }
        val trackOptions = trackOptionsFor(entry)
        scope.launch {
            val source = withContext(Dispatchers.IO) { sourceFor(entry.uri, entry.id) }
            if (token != loadToken || released) {
                source?.close()
                return@launch
            }
            if (source == null) {
                // The file before this one may still be sounding.
                mpv.command(arrayOf("stop"))
                onFailed(PlaybackError.SourceUnavailable, null)
                return@launch
            }
            // Asked now, not when the load began: the user may have paused in the meantime.
            if (!playWhenReady) mpv.setPropertyBoolean("pause", true)
            val url = source.url()
            val options = listOfNotNull("start=${startMs / 1000.0}".takeIf { startMs > 0 }, trackOptions)
            if (options.isNotEmpty()) {
                mpv.command(arrayOf("loadfile", url, "replace", "-1", options.joinToString(",")))
            } else {
                mpv.command(arrayOf("loadfile", url, "replace"))
            }
            // After the load: at the end of a file mpv would put its own pause straight back.
            if (playWhenReady) startSounding()
        }
    }

    private fun onFailed(error: PlaybackError, detail: String?) {
        abandonAudioFocus()
        _state.update { it.copy(error = error, errorDetail = detail, playing = false) }
    }

    /** A file as mpv can open it: a path, or a descriptor that is ours until [url] is called. */
    private class Source(private val path: String?, private val descriptor: ParcelFileDescriptor? = null) {

        /**
         * What to hand mpv, once only. With `fdclose://` mpv owns the descriptor and closes it with
         * the file; detaching it here means that nothing on this side ever does.
         */
        fun url(): String = path ?: "fdclose://${descriptor!!.detachFd()}"

        /** For a load that was overtaken before mpv got the file. */
        fun close() {
            runCatching { descriptor?.close() }
        }
    }

    /**
     * What to hand mpv for a file. A library video is opened by its path (the app may read media
     * files by path with the media permission, and mpv wants a path). Anything else gets a file
     * descriptor. Blocking: call off the main thread.
     */
    private fun sourceFor(uri: Uri, id: Long): Source? {
        if (uri.scheme == "file") return uri.path?.let { Source(it) }
        if (uri.scheme == "content" && uri.authority == MediaStore.AUTHORITY) {
            val rowId = if (id >= 0) id else runCatching { ContentUris.parseId(uri) }.getOrNull()
            if (rowId != null) {
                val path = runCatching {
                    appContext.contentResolver.query(
                        ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, rowId),
                        arrayOf(MediaStore.Video.Media.DATA), null, null, null,
                    )?.use { c -> if (c.moveToFirst() && !c.isNull(0)) c.getString(0) else null }
                }.getOrNull()
                if (!path.isNullOrEmpty() && File(path).canRead()) return Source(path)
            }
        }
        return runCatching { appContext.contentResolver.openFileDescriptor(uri, "r") }.getOrNull()
            ?.let { Source(path = null, descriptor = it) }
    }

    override fun next() {
        if (index < queue.lastIndex) index++
        else if (_state.value.repeat == RepeatMode.ALL && queue.isNotEmpty()) index = 0
        else return
        load(0L)
    }

    override fun reorderQueue(order: List<MediaEntry>) = reorder(order)

    override fun setRepeat(mode: RepeatMode) {
        _state.update { it.copy(repeat = mode, hasNext = hasNextAt(mode)) }
    }

    private fun hasNextAt(mode: RepeatMode) =
        index < queue.lastIndex || (mode == RepeatMode.ALL && queue.size > 1)

    override fun previous() {
        // Match every other player: restart the current file unless already near its start.
        val restart = _state.value.positionMs > 3_000L || index == 0
        // A file that failed is not open, so there is nothing to seek in.
        if (restart && _state.value.error == null) {
            seekTo(0L)
            return
        }
        if (!restart) index--
        load(0L)
    }

    override fun queue(): List<MediaEntry> = queue

    override fun queueIndex(): Int = index

    override fun playAt(index: Int) {
        if (index !in queue.indices) return
        this.index = index
        load(0L)
    }

    /** Moves on from a file that failed. A queue waiting paused keeps waiting. */
    fun skipTo(index: Int) {
        if (index !in queue.indices) return
        this.index = index
        load(0L, playWhenReady)
    }

    override fun insertInQueue(index: Int, entry: MediaEntry) {
        if (index in 0..queue.size) reorder(queue.toMutableList().apply { add(index, entry) })
    }

    override fun moveInQueue(from: Int, to: Int) = reorder(queue.moved(from, to))

    override fun removeFromQueue(index: Int) {
        if (index != this.index && index in queue.indices) reorder(queue.filterIndexed { i, _ -> i != index })
    }

    /** Puts [entry] right after the file playing, moving it there if it is already queued. */
    fun playNext(entry: MediaEntry) {
        val current = queue.getOrNull(index) ?: return
        if (current.id == entry.id) return
        val existing = queue.indexOfFirst { it.id == entry.id }
        val rest = queue.filterIndexed { i, _ -> i != existing }.toMutableList()
        rest.add(nextSlot(existing, index), entry)
        reorder(rest)
    }

    /** Takes over a changed queue; the file playing is in it and carries on. */
    private fun reorder(changed: List<MediaEntry>) {
        val current = queue.getOrNull(index) ?: return
        queue = changed
        index = changed.indexOfFirst { it === current }.coerceAtLeast(0)
        _state.update { it.copy(hasNext = hasNextAt(it.repeat), hasPrevious = index > 0) }
    }

    override fun retry() {
        load(_state.value.positionMs)
    }

    private fun onStartFile() {
        awaitingStart = false
        // Play may have been pressed after mpv got the file and before it said so.
        if (playWhenReady) startSounding()
        _state.update { it.copy(ready = false) }
    }

    private fun onFileLoaded() {
        _state.update { it.copy(ready = true, error = null) }
        // mpv reports its pause flag only when it changes, which it may not have done.
        publishPlaying()
        queue.getOrNull(index)?.subtitle?.let { addSubtitle(it) }
        refreshTracks()
        applySubtitleStyle()
    }

    private fun onEndOfFile() {
        val s = _state.value
        if (s.sleepTimer.atEndOfFile) {
            clearSleep()
            pause()
            return
        }
        // Brought to its end while paused, a file does not set the next one off.
        if (s.repeat == RepeatMode.ONE) load(0L, playWhenReady, sameFile = true)
        else if (index < queue.lastIndex || s.repeat == RepeatMode.ALL) {
            index = (index + 1) % queue.size
            load(0L, playWhenReady)
        } else {
            playedOut = !soughtPaused
            playWhenReady = false
            _state.update { it.copy(playing = false) }
        }
    }

    // ---- transport --------------------------------------------------------------------------

    override fun play() {
        if (queue.isEmpty()) return
        if (_state.value.error != null) {
            retry()
            return
        }
        playWhenReady = true
        // Not open yet: it starts when it is.
        if (awaitingStart) return
        // At the end of the last file, play means start over.
        if (mpv.getPropertyBoolean("eof-reached") == true) seekTo(0L)
        startSounding()
    }

    /** The one place that unpauses mpv, so that nothing sounds without asking for audio focus. */
    private fun startSounding() {
        playWhenReady = true
        requestAudioFocus()
        mpv.setPropertyBoolean("pause", false)
    }

    override fun pause() {
        playWhenReady = false
        // A pause during a call, say, is not undone when the call ends.
        resumeOnFocusGain = false
        mpv.setPropertyBoolean("pause", true)
    }

    override fun togglePlay() {
        if (playWhenReady && _state.value.error == null) pause() else play()
    }

    override fun seekTo(positionMs: Long) {
        val duration = _state.value.durationMs
        val target = if (duration > 0) positionMs.coerceIn(0L, duration) else positionMs.coerceAtLeast(0L)
        playedOut = false
        soughtPaused = mpvPaused
        mpv.command(arrayOf("seek", (target / 1000.0).toString(), "absolute"))
        _state.update { it.copy(positionMs = target) }
    }

    override fun seekBy(deltaMs: Long) = seekTo(_state.value.positionMs + deltaMs)

    override fun setSpeed(speed: Float) {
        mpv.setPropertyDouble("speed", speed.toDouble())
        _state.update { it.copy(speed = speed) }
    }

    private fun publishPlaying() {
        _state.update {
            it.copy(playing = !mpvPaused && !pausedForCache && it.error == null, buffering = pausedForCache)
        }
    }

    private var lastPublishedMs = Long.MIN_VALUE

    private fun onPosition(ms: Long) {
        enforceLoop(ms)
        // The UI redraws on every state change; position moves per frame, so thin it out.
        if (abs(ms - lastPublishedMs) < POSITION_STEP_MS) return
        lastPublishedMs = ms
        _state.update { it.copy(positionMs = ms) }
    }

    // ---- loop, sleep, boost -----------------------------------------------------------------

    override fun cycleLoop() {
        val s = _state.value
        val now = s.positionMs
        _state.value = when {
            s.loopStartMs < 0 -> s.copy(loopStartMs = now)
            s.loopEndMs < 0 ->
                if (now - s.loopStartMs < MIN_LOOP_MS) s.copy(loopStartMs = -1L)
                else s.copy(loopEndMs = now)
            else -> s.copy(loopStartMs = -1L, loopEndMs = -1L)
        }
    }

    private fun enforceLoop(positionMs: Long) {
        val s = _state.value
        if (s.loopStartMs < 0 || s.loopEndMs < 0) return
        if (positionMs >= s.loopEndMs) {
            mpv.command(arrayOf("seek", (s.loopStartMs / 1000.0).toString(), "absolute+exact"))
        }
    }

    override fun setSleepTimer(minutes: Int?) {
        clearSleep()
        if (minutes != null) startSleep(minutes * 60_000L)
    }

    /** Takes over a timer set while the other engine was playing. */
    fun carrySleepTimer(timer: SleepTimerState) = when {
        timer.atEndOfFile -> setSleepAtEndOfFile()
        timer.endsAtMs >= 0 -> {
            clearSleep()
            startSleep(timer.remainingMs(SystemClock.elapsedRealtime()))
        }
        else -> clearSleep()
    }

    private fun startSleep(delayMs: Long) {
        val task = Runnable {
            pause()
            clearSleep()
        }
        sleepTask = task
        main.postDelayed(task, delayMs)
        _state.update { it.copy(sleepTimer = SleepTimerState(endsAtMs = SystemClock.elapsedRealtime() + delayMs)) }
    }

    override fun setSleepAtEndOfFile() {
        clearSleep()
        _state.update { it.copy(sleepTimer = SleepTimerState(atEndOfFile = true)) }
    }

    private fun clearSleep() {
        sleepTask?.let { main.removeCallbacks(it) }
        sleepTask = null
        _state.update { it.copy(sleepTimer = SleepTimerState()) }
    }

    override fun setLoudnessBoost(level: Float) {
        val clamped = level.coerceIn(0f, 1f)
        _state.update { it.copy(loudnessBoost = clamped) }
        applySound()
    }

    // ---- tracks and subtitles ---------------------------------------------------------------

    private fun refreshTracks() {
        if (released) return
        val count = mpv.getPropertyInt("track-list/count") ?: return
        val audio = mutableListOf<TrackInfo>()
        val text = mutableListOf<TrackInfo>()
        for (i in 0 until count) {
            val type = mpv.getPropertyString("track-list/$i/type") ?: continue
            if (type != "audio" && type != "sub") continue
            val id = mpv.getPropertyInt("track-list/$i/id") ?: continue
            // mpv also finds the subtitle files next to the video by itself, and titles them "srt".
            val foundFile = mpv.getPropertyString("track-list/$i/external-filename")
                ?.takeIf { type == "sub" && !it.startsWith(appContext.cacheDir.path) }
                ?.substringAfterLast('/')
            // The one we load ourselves (addSubtitle) would be in the list twice.
            if (foundFile != null && foundFile == queue.getOrNull(index)?.subtitle?.name) continue
            val info = TrackInfo(
                id = id.toString(),
                language = mpv.getPropertyString("track-list/$i/lang")?.takeIf { it.isNotBlank() && it != "und" },
                label = foundFile ?: mpv.getPropertyString("track-list/$i/title")?.takeIf { it.isNotBlank() },
                codec = shortCodecName(mpv.getPropertyString("track-list/$i/codec")),
                channels = if (type == "audio") mpv.getPropertyInt("track-list/$i/demux-channel-count") ?: 0 else 0,
                selected = mpv.getPropertyString("track-list/$i/selected") == "yes",
            )
            if (type == "audio") audio += info else text += info
        }
        _state.update { it.copy(audioTracks = audio, textTracks = text) }
    }

    private fun shortCodecName(codec: String?): String? = when (codec?.lowercase()) {
        null, "" -> null
        "ac3" -> "AC3"
        "eac3" -> "E-AC3"
        "dts" -> "DTS"
        "truehd" -> "TrueHD"
        "subrip" -> "SRT"
        "ass", "ssa" -> "ASS"
        "webvtt" -> "VTT"
        "mov_text" -> "Text"
        else -> codec.uppercase()
    }

    override fun selectAudioTrack(id: String) {
        pickedAudio = id
        mpv.setPropertyString("aid", id)
        refreshTracks()
    }

    override fun selectTextTrack(id: String?) {
        pickedText = id ?: "no"
        mpv.setPropertyString("sid", id ?: "no")
        refreshTracks()
    }

    override fun addSubtitle(subtitle: ExternalSubtitle) {
        scope.launch {
            val file = withContext(Dispatchers.IO) { copyToCache(subtitle) } ?: return@launch
            mpv.command(arrayOf("sub-add", file.absolutePath, "select", subtitle.name))
            refreshTracks()
        }
    }

    /** mpv needs a path for a subtitle, and the picked file only has a URI. */
    private fun copyToCache(subtitle: ExternalSubtitle): File? = runCatching {
        val ext = when {
            subtitle.mimeType.contains("subrip") -> "srt"
            subtitle.mimeType.contains("vtt") -> "vtt"
            subtitle.mimeType.contains("ssa") || subtitle.mimeType.contains("ass") -> "ass"
            else -> "sub"
        }
        val file = File(appContext.cacheDir, "mpv-sub-${subtitle.uri.hashCode()}.$ext")
        appContext.contentResolver.openInputStream(subtitle.uri)?.use { input ->
            file.outputStream().use { input.copyTo(it) }
        } ?: return null
        file
    }.getOrNull()

    override fun setSubtitleDelay(delayMs: Long) {
        val clamped = delayMs.coerceIn(-MAX_SUBTITLE_DELAY_MS, MAX_SUBTITLE_DELAY_MS)
        mpv.setPropertyDouble("sub-delay", clamped / 1000.0)
        _state.update { it.copy(subtitleDelayMs = clamped) }
    }

    /** libmpv has nothing like it. */
    override fun setSkipSilence(skip: Boolean) = Unit

    override fun setAudioDelay(delayMs: Long) {
        val limited = limitAudioDelay(delayMs)
        mpv.setPropertyDouble("audio-delay", limited / 1000.0)
        _state.update { it.copy(audioDelayMs = limited) }
    }

    private fun applySubtitleStyle() {
        val style = SubtitleStyleStore.get(appContext)
        mpv.setPropertyDouble("sub-scale", style.sizePercent / 100.0)
        mpv.setPropertyString("sub-color", "#%08X".format(style.textColor))
        mpv.setPropertyString("sub-back-color", "#%08X".format(style.backgroundColor))
        if ((style.backgroundColor ushr 24) != 0) mpv.setPropertyString("sub-border-style", "background-box")
    }

    // ---- end --------------------------------------------------------------------------------

    override fun stop() {
        loadToken++
        awaitingStart = false
        playedOut = false
        queue = emptyList()
        clearSleep()
        pause()
        mpv.command(arrayOf("stop"))
        // mpv keeps its speed from file to file; the next one must not inherit it.
        mpv.setPropertyDouble("speed", 1.0)
        abandonAudioFocus()
        _state.update { PlaybackState() }
        applySound()
    }

    /** Frees mpv. The engine cannot be used afterwards. Only [MpvHolder] calls this. */
    fun dispose() {
        if (released) return
        released = true
        clearSleep()
        abandonAudioFocus()
        runCatching { appContext.unregisterReceiver(noisyReceiver) }
        scope.cancel()
        main.removeCallbacksAndMessages(null)
        mpv.removeObserver(observer)
        mpv.detachSurface()
        mpv.destroy()
    }

    private fun Int.toPlaybackError(): PlaybackError = when (this) {
        MpvError.MPV_ERROR_UNKNOWN_FORMAT,
        MpvError.MPV_ERROR_UNSUPPORTED,
        MpvError.MPV_ERROR_NOTHING_TO_PLAY,
        -> PlaybackError.UnsupportedFormat

        MpvError.MPV_ERROR_LOADING_FAILED -> PlaybackError.SourceUnavailable

        MpvError.MPV_ERROR_AO_INIT_FAILED,
        MpvError.MPV_ERROR_VO_INIT_FAILED,
        -> PlaybackError.DecoderFailed

        else -> PlaybackError.Unknown
    }

    private companion object {
        const val POSITION_STEP_MS = 150L

        /** What mpv reports about the file that is open. */
        val FILE_PROPERTIES = setOf("time-pos", "duration", "demuxer-cache-time")
    }
}
