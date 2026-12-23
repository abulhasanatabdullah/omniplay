package com.abdullah.omniplay.data

import android.content.Context
import androidx.core.content.edit
import com.abdullah.omniplay.data.userdata.HistoryEntity
import com.abdullah.omniplay.data.userdata.UserDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull

/** One video in history. [video] is null when the file can't be found on the phone. */
data class HistoryEntry(val rowId: Long, val name: String, val video: VideoItem?, val playedAtMs: Long)

/**
 * What was played in the last [HISTORY_DAYS] days, newest first, one entry per video. The user
 * can turn recording off; what is already there stays until cleared or too old.
 */
class History private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()
    private val dao = UserDatabase.get(appContext).history()
    private val library = MediaRepository.get(appContext).state
    private val prefs = appContext.getSharedPreferences("history", Context.MODE_PRIVATE)

    private val _enabled = MutableStateFlow(prefs.getBoolean(KEY_ENABLED, true))
    val enabled: StateFlow<Boolean> = _enabled.asStateFlow()

    val entries: StateFlow<List<HistoryEntry>> = combine(dao.observe(), library) { rows, state ->
        val matcher = MediaMatcher(state.videos)
        val cutoff = historyCutoffMs(System.currentTimeMillis())
        rows.filter { it.playedAtMs >= cutoff }.map {
            val video = matcher.find(it.media)
            HistoryEntry(it.rowId, video?.title ?: it.media.name, video, it.playedAtMs)
        }
    }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    init {
        write { dao.deleteBefore(historyCutoffMs(System.currentTimeMillis())) }
        scope.launch {
            combine(dao.observe(), library) { _, state -> state.videos }.collect { videos -> relink(videos) }
        }
    }

    private suspend fun relink(videos: List<VideoItem>) {
        if (videos.isEmpty() || MediaAccess.current(appContext) == MediaAccess.PARTIAL) return
        lock.withLock {
            val matcher = MediaMatcher(videos)
            val changed = dao.all().mapNotNull { row ->
                val now = matcher.find(row.media)?.let { MediaRef.of(it) } ?: return@mapNotNull null
                if (now == row.media) null else row.copy(media = now)
            }
            if (changed.isNotEmpty()) dao.update(changed)
        }
    }

    private fun write(block: suspend () -> Unit) {
        scope.launch { lock.withLock { block() } }
    }

    fun setEnabled(on: Boolean) {
        prefs.edit { putBoolean(KEY_ENABLED, on) }
        _enabled.value = on
    }

    /** Notes that the library video [mediaId] is being played now. */
    fun record(mediaId: Long) {
        if (!_enabled.value) return
        val time = System.currentTimeMillis()
        scope.launch {
            // A file opened from another app can start before the library has been read.
            val state = withTimeoutOrNull(LIBRARY_WAIT_MS) {
                library.first { state -> state.videos.any { it.id == mediaId } }
            } ?: return@launch
            val video = state.videos.first { it.id == mediaId }
            lock.withLock {
                val matcher = MediaMatcher(state.videos)
                dao.delete(dao.all().filter { matcher.find(it.media)?.id == mediaId })
                dao.deleteBefore(historyCutoffMs(time))
                dao.insert(HistoryEntity(media = MediaRef.of(video), playedAtMs = time))
            }
        }
    }

    fun remove(rowId: Long) = write { dao.delete(dao.all().filter { it.rowId == rowId }) }

    fun clear() = write { dao.clear() }

    /** For a video the user deleted from inside the app. */
    fun forget(mediaId: Long) = write { dao.delete(dao.all().filter { it.media.mediaId == mediaId }) }

    companion object {
        private const val KEY_ENABLED = "enabled"
        private const val LIBRARY_WAIT_MS = 10_000L

        @Volatile
        private var instance: History? = null

        fun get(context: Context): History =
            instance ?: synchronized(this) {
                instance ?: History(context.applicationContext).also { instance = it }
            }
    }
}
