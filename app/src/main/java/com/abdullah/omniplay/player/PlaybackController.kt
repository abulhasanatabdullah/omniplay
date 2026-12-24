package com.abdullah.omniplay.player

import android.content.Context
import android.content.Intent
import com.abdullah.omniplay.data.History
import com.abdullah.omniplay.data.ResumeStore
import com.abdullah.omniplay.data.Song
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/**
 * The process's one [FailoverEngine], with the bookkeeping that has to happen whether or not a
 * player screen exists: resume positions, history and the move to libmpv.
 *
 * Like the players, it lives as long as [PlaybackService]. Main thread only.
 */
object PlaybackController {

    private var engine: FailoverEngine? = null
    private var scope: CoroutineScope? = null

    /** The ids loaded as songs. Videos and songs share MediaStore's ids, so none means both. */
    private val songIds = HashSet<Long>()

    fun engine(context: Context): FailoverEngine = engine ?: create(context.applicationContext)

    fun isSong(id: Long): Boolean = id in songIds

    private val _shuffled = MutableStateFlow(false)

    /** Whether the songs queued are in a shuffled order. */
    val shuffled: StateFlow<Boolean> = _shuffled.asStateFlow()

    private var unshuffled: List<MediaEntry> = emptyList()

    /** The song loaded in the player, or null when it holds none. */
    fun currentSongId(): Long? =
        engine?.takeIf { it.hasMedia }?.state?.value?.currentId?.takeIf { isSong(it) }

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

    /** Plays [songs] from [startIndex], with or without a player screen. */
    fun playSongs(context: Context, songs: List<Song>, startIndex: Int, shuffle: Boolean = false) {
        if (songs.isEmpty()) return
        val app = context.applicationContext
        app.startService(Intent(app, PlaybackService::class.java))
        // A video screen still around (picture-in-picture, say) has nothing to show for a song.
        NowPlayingControl.dismissScreen?.invoke()
        // Before the queue: the bookkeeping must know these are songs when they start.
        songs.forEach { songIds += it.id }
        val entries = songs.map { MediaEntry(it.id, it.uri, it.title, artist = it.artist) }
        unshuffled = entries
        _shuffled.value = shuffle
        if (shuffle) {
            engine(app).playSongs(shuffledFrom(entries, startIndex), 0)
        } else {
            engine(app).playSongs(entries, startIndex)
        }
    }

    /** A video's place, to come back to. Songs always start from the beginning. */
    fun saveResume(context: Context, id: Long, positionMs: Long, durationMs: Long) {
        if (id >= 0 && !isSong(id)) ResumeStore.save(context, id, positionMs, durationMs)
    }

    private fun create(app: Context): FailoverEngine {
        val created = FailoverEngine(app, Media3Engine(PlayerHolder.get(app)))
        engine = created
        val ledger = PlaybackLedger()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also {
            it.launch {
                created.state.collect { s ->
                    val step = ledger.next(s.currentId, s.positionMs, s.durationMs, s.playing)
                    step.save?.let { at -> saveResume(app, at.id, at.positionMs, at.durationMs) }
                    step.started?.let { id -> if (!isSong(id)) History.get(app).record(id) }
                }
            }
        }
        return created
    }

    /** Before the players are released. Only [PlaybackService] calls this. */
    fun release() {
        scope?.cancel()
        scope = null
        engine?.dispose()
        engine = null
    }
}
