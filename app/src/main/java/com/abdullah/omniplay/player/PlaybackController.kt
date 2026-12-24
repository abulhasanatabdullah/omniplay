package com.abdullah.omniplay.player

import android.content.Context
import android.content.Intent
import androidx.media3.common.Player
import com.abdullah.omniplay.data.History
import com.abdullah.omniplay.data.QueueStore
import com.abdullah.omniplay.data.ResumeStore
import com.abdullah.omniplay.data.SavedQueue
import com.abdullah.omniplay.data.Song
import com.abdullah.omniplay.data.restoredQueue
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * The process's one [FailoverEngine], with the bookkeeping that has to happen whether or not a
 * player screen exists: resume positions, history and the move to libmpv.
 *
 * Like the players, it lives as long as [PlaybackService]. Main thread only.
 */
object PlaybackController {

    /** How often queue edits and the position are written down while a song is loaded. */
    private const val QUEUE_SAVE_MS = 5_000L

    private var engine: FailoverEngine? = null
    private var scope: CoroutineScope? = null
    private var appContext: Context? = null

    /** The ids loaded as songs. Videos and songs share MediaStore's ids, so none means both. */
    private val songIds = HashSet<Long>()

    fun engine(context: Context): FailoverEngine = engine ?: create(context.applicationContext)

    fun isSong(id: Long): Boolean = id in songIds

    private val _shuffled = MutableStateFlow(false)

    /** Whether the songs queued are in a shuffled order. */
    val shuffled: StateFlow<Boolean> = _shuffled.asStateFlow()

    private var unshuffled: List<MediaEntry> = emptyList()

    /** Whether a video was the last thing played: going Back from it must not bring songs up. */
    private var videoWasLast = false

    private var lastSaved: SavedQueue? = null

    /** The song loaded in the player, or null when it holds none. */
    fun currentSongId(): Long? =
        engine?.takeIf { it.hasMedia }?.state?.value?.currentId?.takeIf { isSong(it) }

    /** The engine, while it holds a song. */
    fun songEngine(): FailoverEngine? = engine?.takeIf { currentSongId() != null }

    fun toggleShuffle() {
        val playing = engine ?: return
        val queue = playing.queue()
        if (_shuffled.value) {
            playing.reorderQueue(restoredOrder(unshuffled, queue) { it.id })
        } else {
            unshuffled = queue
            playing.reorderQueue(shuffledFrom(queue, playing.queueIndex()))
        }
        _shuffled.value = !_shuffled.value
    }

    /**
     * Puts the last song queue back, paused, when the player holds nothing. [songs] are the ones
     * that may be shown now.
     */
    fun restoreQueue(context: Context, songs: List<Song>) {
        if (videoWasLast || songs.isEmpty()) return
        if ((PlayerHolder.peek()?.mediaItemCount ?: 0) > 0 || MpvHolder.peek()?.hasMedia == true) return
        val app = context.applicationContext
        val saved = QueueStore.load(app) ?: return
        val queue = restoredQueue(saved, songs.associateBy { it.id }) ?: return
        // Refused when the app has already left the screen; it is tried again on the next visit.
        if (runCatching { app.startService(Intent(app, PlaybackService::class.java)) }.isFailure) return
        queue.items.forEach { songIds += it.id }
        unshuffled = queue.unshuffled.map { entryOf(it) }
        _shuffled.value = saved.shuffled
        engine(app).run {
            setRepeat(RepeatMode.entries.find { it.name == saved.repeat } ?: RepeatMode.OFF)
            playSongs(queue.items.map { entryOf(it) }, queue.index, queue.positionMs, play = false)
        }
    }

    /** The songs were closed on purpose, so they are not to come back. */
    fun forgetQueue(context: Context) {
        lastSaved = null
        QueueStore.clear(context)
    }

    private fun saveQueue(context: Context) {
        val playing = engine ?: return
        val currentId = currentSongId() ?: return
        val state = playing.state.value
        // Coming back to the last instant of a finished song would be no use.
        val finished = state.durationMs > 0 && state.positionMs >= state.durationMs
        val queue = SavedQueue(
            ids = playing.queue().map { it.id },
            currentId = currentId,
            positionMs = if (finished) 0L else state.positionMs,
            unshuffledIds = unshuffled.map { it.id },
            shuffled = _shuffled.value,
            repeat = state.repeat.name,
        )
        if (queue == lastSaved || queue.ids.isEmpty()) return
        lastSaved = queue
        QueueStore.save(context, queue)
    }

    /** Plays [songs] from [startIndex], with or without a player screen. */
    fun playSongs(context: Context, songs: List<Song>, startIndex: Int, shuffle: Boolean = false) {
        if (songs.isEmpty()) return
        val app = context.applicationContext
        app.startService(Intent(app, PlaybackService::class.java))
        // A video screen still around (picture-in-picture, say) has nothing to show for a song.
        NowPlayingControl.dismissScreen?.invoke()
        // Before the queue: the bookkeeping must know these are songs when they start.
        songs.forEach { songIds += it.id }
        val entries = songs.map { entryOf(it) }
        unshuffled = entries
        _shuffled.value = shuffle
        if (shuffle) {
            engine(app).playSongs(shuffledFrom(entries, startIndex), 0)
        } else {
            engine(app).playSongs(entries, startIndex)
        }
    }

    /**
     * Puts [song] right after the one playing. False when it was played straight away instead:
     * no song was loaded, or the queue had played to its end.
     */
    fun playNext(context: Context, song: Song): Boolean = enqueue(context, song, next = true)

    /** Puts [song] at the end of the queue. False as for [playNext]. */
    fun addToQueue(context: Context, song: Song): Boolean = enqueue(context, song, next = false)

    /** A song already queued is moved, not duplicated; the one playing stays where it is. */
    private fun enqueue(context: Context, song: Song, next: Boolean): Boolean {
        val playing = engine
        val currentId = currentSongId()
        if (playing == null || currentId == null) {
            playSongs(context, listOf(song), 0)
            return false
        }
        if (currentId == song.id) return true

        // Asked before the queue changes.
        val playedOut = hasPlayedOut(playing)
        val queue = playing.queue()
        val current = playing.queueIndex()
        val existing = queue.indexOfFirst { it.id == song.id }
        // Before the queue changes, as in playSongs.
        songIds += song.id
        val entry = entryOf(song)
        val slot = queueSlot(existing, current, queue.size, next)
        if (existing >= 0) playing.moveInQueue(existing, slot) else playing.insertInQueue(slot, entry)
        // The same change in the order that turning shuffle off goes back to.
        val rest = unshuffled.filter { it.id != song.id }
        val at = if (next) rest.indexOfFirst { it.id == currentId } + 1 else rest.size
        unshuffled = rest.toMutableList().apply { add(at, entry) }
        if (playedOut) playing.playAt(slot)
        return !playedOut
    }

    /**
     * Whether playback stopped only because the queue ran out. A pause does not count, wherever it
     * came from: the user, the sleep timer, another app's sound or a queue brought back paused.
     */
    private fun hasPlayedOut(playing: FailoverEngine): Boolean =
        if (playing.usingMpv) MpvHolder.peek()?.playedOut == true
        else PlayerHolder.peek()?.run { playbackState == Player.STATE_ENDED && playWhenReady } == true

    private fun entryOf(song: Song) = MediaEntry(song.id, song.uri, song.title, artist = song.artist)

    /** A video's place, to come back to. Songs always start from the beginning. */
    fun saveResume(context: Context, id: Long, positionMs: Long, durationMs: Long) {
        if (id >= 0 && !isSong(id)) ResumeStore.save(context, id, positionMs, durationMs)
    }

    private fun create(app: Context): FailoverEngine {
        val created = FailoverEngine(app, Media3Engine(PlayerHolder.get(app)) { preferredLanguages(app, it) })
        engine = created
        appContext = app
        val ledger = PlaybackLedger()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also {
            it.launch {
                created.state.collect { s ->
                    val step = ledger.next(s.currentId, s.positionMs, s.durationMs, s.playing)
                    step.save?.let { at -> saveResume(app, at.id, at.positionMs, at.durationMs) }
                    step.started?.let { id -> if (!isSong(id)) History.get(app).record(id) }
                    if (created.hasMedia) videoWasLast = !isSong(s.currentId)
                }
            }
            it.launch {
                created.state.map { s -> s.currentId to s.playing }.distinctUntilChanged()
                    .collect { saveQueue(app) }
            }
            it.launch {
                while (true) {
                    delay(QUEUE_SAVE_MS)
                    saveQueue(app)
                }
            }
        }
        return created
    }

    /** Before the players are released. Only [PlaybackService] calls this. */
    fun release() {
        appContext?.let { saveQueue(it) }
        scope?.cancel()
        scope = null
        engine?.dispose()
        engine = null
    }
}
