package com.abdullah.omniplay.data

import android.content.Context
import com.abdullah.omniplay.data.userdata.FavouriteEntity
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

/**
 * The favourite videos. Matched against the whole library, hidden folders included, so hiding a
 * folder never makes a favourite move to a copy of the file somewhere else.
 */
class Favourites private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()
    private val dao = UserDatabase.get(appContext).favourites()
    private val library = MediaRepository.get(appContext).state

    /** Ids, in the current library, of the favourite videos. */
    val ids: StateFlow<Set<Long>> = combine(dao.observe(), library) { rows, state ->
        val matcher = MediaMatcher(state.videos)
        rows.mapNotNull { matcher.find(it.media)?.id }.toSet()
    }.stateIn(scope, SharingStarted.Eagerly, emptySet())

    init {
        // Keeps the saved id and name up to date, so that a rename followed by a move still matches.
        scope.launch {
            combine(dao.observe(), library) { _, state -> state.videos }.collect { videos -> relink(videos) }
        }
    }

    private suspend fun relink(videos: List<VideoItem>) {
        // With partial access the real file may only be out of sight; do not adopt a look-alike.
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

    fun toggle(video: VideoItem) {
        scope.launch {
            lock.withLock {
                val matcher = MediaMatcher(library.value.videos)
                val saved = dao.all().filter { matcher.find(it.media)?.id == video.id }
                if (saved.isEmpty()) {
                    dao.insert(FavouriteEntity(media = MediaRef.of(video), addedAtMs = System.currentTimeMillis()))
                } else {
                    dao.delete(saved)
                }
            }
        }
    }

    /** Makes every one of [videos] a favourite, or none of them. */
    fun setAll(videos: List<VideoItem>, favourite: Boolean) {
        scope.launch {
            lock.withLock {
                val matcher = MediaMatcher(library.value.videos)
                val rows = dao.all()
                val saved = rows.mapNotNull { matcher.find(it.media)?.id }.toSet()
                if (favourite) {
                    val now = System.currentTimeMillis()
                    videos.filter { it.id !in saved }.forEach {
                        dao.insert(FavouriteEntity(media = MediaRef.of(it), addedAtMs = now))
                    }
                } else {
                    val ids = videos.map { it.id }.toSet()
                    dao.delete(rows.filter { matcher.find(it.media)?.id in ids })
                }
            }
        }
    }

    /** For a video the user deleted from inside the app. */
    fun forget(mediaId: Long) {
        scope.launch {
            lock.withLock { dao.delete(dao.all().filter { it.media.mediaId == mediaId }) }
        }
    }

    companion object {
        @Volatile
        private var instance: Favourites? = null

        fun get(context: Context): Favourites =
            instance ?: synchronized(this) {
                instance ?: Favourites(context.applicationContext).also { instance = it }
            }
    }
}
