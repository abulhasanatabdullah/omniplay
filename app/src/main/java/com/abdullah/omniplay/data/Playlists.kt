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

/** One place in a playlist. [file] is null when it can't be found on the phone. */
data class PlaylistEntry(val rowId: Long, val name: String, val file: MediaFile?) {
    val video: VideoItem? get() = file as? VideoItem
    val song: Song? get() = file as? Song
}

/**
 * [kind] is what the playlist holds, [MediaRef.VIDEO] or [MediaRef.AUDIO]; null while it is empty.
 * A playlist never holds both.
 */
data class Playlist(val id: Long, val name: String, val entries: List<PlaylistEntry>, val kind: String? = null) {
    fun takes(files: List<MediaFile>): Boolean = files.all { kind == null || it.kind == kind }
}

/**
 * The user's playlists. Like [Favourites], matched against the whole library; screens leave out
 * the files of hidden folders.
 */
class Playlists private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()
    private val dao = UserDatabase.get(appContext).playlists()
    private val library = MediaRepository.get(appContext).state

    private val songs = SongRepository.get(appContext).state

    /** In the order they were made. */
    val all: StateFlow<List<Playlist>> =
        combine(dao.observePlaylists(), dao.observeItems(), library, songs) { lists, items, state, music ->
            val matcher = LibraryMatcher(state.videos, music.songs)
            val byList = items.groupBy { it.playlistId }
            lists.map { list ->
                val entries = byList[list.id].orEmpty().map {
                    val file = matcher.find(it.media)
                    PlaylistEntry(it.rowId, file?.title ?: it.media.name, file)
                }
                Playlist(list.id, list.name, entries, byList[list.id]?.firstOrNull()?.media?.kind)
            }
        }.stateIn(scope, SharingStarted.Eagerly, emptyList())

    init {
        scope.launch {
            combine(dao.observeItems(), library, songs) { _, state, music -> state.videos to music.songs }
                .collect { (videos, songs) -> relink(videos, songs) }
        }
    }

    private suspend fun relink(videos: List<VideoItem>, songs: List<Song>) {
        val visible = if (MediaAccess.current(appContext) == MediaAccess.PARTIAL) emptyList() else videos
        lock.withLock {
            val matcher = LibraryMatcher(visible, songs)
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

    private fun matcher() = LibraryMatcher(library.value.videos, songs.value.songs)

    /** [first] goes straight into the new playlist. */
    fun create(name: String, first: List<MediaFile> = emptyList()) = write {
        val id = dao.insert(PlaylistEntity(name = name, createdAtMs = System.currentTimeMillis()))
        first.filter { it.kind == first.first().kind }.forEachIndexed { position, file ->
            dao.insert(PlaylistItemEntity(playlistId = id, position = position, media = MediaRef.of(file)))
        }
    }

    fun rename(id: Long, name: String) = write { dao.rename(id, name) }

    fun delete(id: Long) = write { dao.delete(id) }

    /**
     * Adds those of [files] that are not there yet at the end, or takes all of them out. A file of
     * the other kind than the playlist holds is not added.
     */
    fun setAll(playlistId: Long, files: List<MediaFile>, included: Boolean) = write {
        val rows = dao.allItems().filter { it.playlistId == playlistId }
        val matcher = matcher()
        if (included) {
            val there = rows.mapNotNull { matcher.find(it.media)?.id }.toSet()
            var position = rows.maxOfOrNull { it.position } ?: -1
            val kind = rows.firstOrNull()?.media?.kind ?: files.firstOrNull()?.kind
            files.filter { it.kind == kind && it.id !in there }.forEach {
                position++
                dao.insert(PlaylistItemEntity(playlistId = playlistId, position = position, media = MediaRef.of(it)))
            }
        } else {
            val ids = files.map { it.id }.toSet()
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

    /** For a file the user deleted from inside the app. */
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
