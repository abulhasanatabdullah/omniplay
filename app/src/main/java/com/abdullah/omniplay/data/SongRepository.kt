package com.abdullah.omniplay.data

import android.content.Context
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.edit
import com.abdullah.omniplay.data.db.OmniPlayDatabase
import com.abdullah.omniplay.data.db.SongEntity
import com.abdullah.omniplay.media.MediaStoreScanner
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** [loading] until a first answer exists, from the cache or a scan. */
data class SongLibrary(val loading: Boolean = true, val songs: List<Song> = emptyList())

/**
 * The music on the phone, cached the way [MediaRepository] caches videos: shown from Room at once,
 * then brought in line with MediaStore. A failed scan leaves both alone.
 */
class SongRepository private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val lock = Mutex()
    private val dao = OmniPlayDatabase.get(appContext).songDao()
    private val prefs = appContext.getSharedPreferences("song_scan", Context.MODE_PRIVATE)

    private val _state = MutableStateFlow(SongLibrary())
    val state: StateFlow<SongLibrary> = _state.asStateFlow()

    /** Re-reads the music if anything in MediaStore has changed. Needs [AudioAccess]. */
    fun refresh(force: Boolean = false) {
        if (!AudioAccess.granted(appContext)) return
        scope.launch {
            lock.withLock {
                if (_state.value.songs.isEmpty()) {
                    val cached = runCatching { dao.all() }.getOrElse { emptyList() }
                    if (cached.isNotEmpty()) publish(cached.map { it.toSong() })
                }
                val generation = currentGeneration()
                if (!force && generation != null && generation == prefs.getLong(KEY_GENERATION, -1L) &&
                    _state.value.songs.isNotEmpty()
                ) return@withLock
                val scanned = runCatching { MediaStoreScanner.scanSongs(appContext) }.getOrElse {
                    _state.value = _state.value.copy(loading = false)
                    return@withLock
                }
                val synced = runCatching { dao.replaceWith(scanned.map { SongEntity.from(it) }) }.isSuccess
                if (synced && generation != null) prefs.edit { putLong(KEY_GENERATION, generation) }
                publish(scanned)
            }
        }
    }

    private fun publish(songs: List<Song>) {
        _state.value = SongLibrary(loading = false, songs = sortedByTitle(songs) { it.title })
    }

    private fun currentGeneration(): Long? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return runCatching { MediaStore.getGeneration(appContext, MediaStore.VOLUME_EXTERNAL) }.getOrNull()
    }

    companion object {
        private const val KEY_GENERATION = "media_generation"

        @Volatile
        private var instance: SongRepository? = null

        fun get(context: Context): SongRepository =
            instance ?: synchronized(this) {
                instance ?: SongRepository(context.applicationContext).also { instance = it }
            }
    }
}
