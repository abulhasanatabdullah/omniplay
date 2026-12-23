package com.abdullah.omniplay.data

import android.content.Context
import com.abdullah.omniplay.data.userdata.PlaylistEntity
import com.abdullah.omniplay.data.userdata.PlaylistItemEntity
import com.abdullah.omniplay.data.userdata.UserDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** One place in a playlist. [video] is null when the file can't be found on the phone. */
data class PlaylistEntry(val rowId: Long, val name: String, val video: VideoItem?)

data class Playlist(val id: Long, val name: String, val entries: List<PlaylistEntry>)

/**
 * The user's playlists. Like [Favourites], matched against the whole library; screens leave out
 * the videos of hidden folders.
 */
class Playlists private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()
    private val dao = UserDatabase.get(appContext).playlists()
    private val library = MediaRepository.get(appContext).state

    /** In the order they were made. */
    val all: StateFlow<List<Playlist>> =
        combine(dao.observePlaylists(), dao.observeItems(), library) { lists, items, state ->
            val matcher = MediaMatcher(state.videos)
            val byList = items.groupBy { it.playlistId }
            lists.map { list ->
                val entries = byList[list.id].orEmpty().map {
                    val video = matcher.find(it.media)
                    PlaylistEntry(it.rowId, video?.title ?: it.media.name, video)
                }
                Playlist(list.id, list.name, entries)
            }
        }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    init {
        scope.launch {
            combine(dao.observeItems(), library) { _, state -> state.videos }.collect { videos -> relink(videos) }
        }
    }

    private suspend fun relink(videos: List<VideoItem>) {
        if (videos.isEmpty() || MediaAccess.current(appContext) == MediaAccess.PARTIAL) return
        lock.withLock {
            val matcher = MediaMatcher(videos)
            val changed = dao.allItems().mapNotNull { row ->
                val now = matcher.find(row.media)?.let { MediaRef.of(it) } ?: return@mapNotNull null
                if (now == row.media) null else row.copy(media = now)
            }
            if (changed.isNotEmpty()) dao.update(changed)
        }
    }

    private fun write(block: suspend () -> Unit) {
        scope.launch { lock.withLock { block() } }
    }

    /** [first] goes straight into the new playlist. */
    fun create(name: String, first: List<VideoItem> = emptyList()) = write {
        val id = dao.insert(PlaylistEntity(name = name, createdAtMs = System.currentTimeMillis()))
        first.forEachIndexed { position, video ->
            dao.insert(PlaylistItemEntity(playlistId = id, position = position, media = MediaRef.of(video)))
        }
    }

    fun rename(id: Long, name: String) = write { dao.rename(id, name) }

    fun delete(id: Long) = write { dao.delete(id) }

    /** Adds those of [videos] that are not there yet at the end, or takes all of them out. */
    fun setAll(playlistId: Long, videos: List<VideoItem>, included: Boolean) = write {
        val rows = dao.allItems().filter { it.playlistId == playlistId }
        val matcher = MediaMatcher(library.value.videos)
        if (included) {
            val there = rows.mapNotNull { matcher.find(it.media)?.id }.toSet()
            var position = rows.maxOfOrNull { it.position } ?: -1
            videos.filter { it.id !in there }.forEach {
                position++
                dao.insert(PlaylistItemEntity(playlistId = playlistId, position = position, media = MediaRef.of(it)))
            }
        } else {
            val ids = videos.map { it.id }.toSet()
            dao.deleteItems(rows.filter { matcher.find(it.media)?.id in ids })
        }
    }

    fun remove(rowId: Long) = write { dao.deleteItems(dao.allItems().filter { it.rowId == rowId }) }

    /** Puts the entry [rowId] where the entry [targetRowId] is now. */
    fun move(playlistId: Long, rowId: Long, targetRowId: Long) = write {
        val rows = dao.allItems().filter { it.playlistId == playlistId }
        val ordered = rows.moved(
            rows.indexOfFirst { it.rowId == rowId },
            rows.indexOfFirst { it.rowId == targetRowId },
        )
        dao.update(ordered.mapIndexed { index, row -> row.copy(position = index) })
    }

    /** For a video the user deleted from inside the app. */
    fun forget(mediaId: Long) = write { dao.deleteItems(dao.allItems().filter { it.media.mediaId == mediaId }) }

    companion object {
        @Volatile
        private var instance: Playlists? = null

        fun get(context: Context): Playlists =
            instance ?: synchronized(this) {
                instance ?: Playlists(context.applicationContext).also { instance = it }
            }
    }
}
