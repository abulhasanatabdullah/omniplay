package com.abdullah.omniplay.data

import android.content.Context
import android.os.Build
import android.provider.MediaStore
import androidx.core.content.edit
import com.abdullah.omniplay.data.db.FolderEntity
import com.abdullah.omniplay.data.db.OmniPlayDatabase
import com.abdullah.omniplay.data.db.VideoEntity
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

/**
 * Process-wide library cache backed by Room for instant cold starts.
 * Follows the same singleton-with-get(context) wiring the rest of these apps use — no DI framework.
 */
class MediaRepository private constructor(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val refreshLock = Mutex()
    private val database = OmniPlayDatabase.get(appContext)
    private val videoDao = database.videoDao()

    private val _state = MutableStateFlow(LibraryState())
    val state: StateFlow<LibraryState> = _state.asStateFlow()

    init {
        // Read instantly from Room so the UI has cached media before MediaStore scanner finishes.
        scope.launch {
            val cached = runCatching { videoDao.getAllVideosSync() }.getOrElse { emptyList() }
            if (cached.isNotEmpty()) {
                val videos = cached.map { it.toVideoItem() }
                _state.value = LibraryState(
                    loading = false,
                    videos = videos,
                    folders = MediaStoreScanner.foldersOf(videos),
                )
            }
        }
    }

    /**
     * MediaStore's change counter for the whole volume (API 30+), or null where it does not
     * exist. It only ever goes up, whenever any media row is added, changed or removed.
     */
    private fun currentGeneration(): Long? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
        return runCatching { MediaStore.getGeneration(appContext, MediaStore.VOLUME_EXTERNAL) }.getOrNull()
    }

    private val prefs get() = appContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /**
     * Re-reads MediaStore and syncs Room. Safe to call repeatedly; overlapping calls are
     * serialised. On API 30+ the scan is skipped when MediaStore's generation has not moved
     * since the last scan that was fully written to Room, and the library is not empty.
     *
     * A change in what the app may read does not move the generation, so it is compared too; with
     * partial access the picked set can change unseen, so that always scans. [force] scans
     * regardless.
     */
    fun refresh(force: Boolean = false) {
        scope.launch {
            refreshLock.withLock {
                // Read before scanning: a change made during the scan then shows up next time.
                val generation = currentGeneration()
                val access = MediaAccess.current(appContext)
                if (!force &&
                    access != MediaAccess.PARTIAL &&
                    access.name == prefs.getString(KEY_ACCESS, null) &&
                    generation != null &&
                    generation == prefs.getLong(KEY_GENERATION, -1L) &&
                    _state.value.videos.isNotEmpty()
                ) {
                    _state.value = _state.value.copy(loading = false)
                    // Kept in memory only, so a new process reads them even with nothing to scan.
                    if (!SidecarSubtitles.isLoaded) SidecarSubtitles.load(appContext, _state.value.videos)
                    return@withLock
                }
                if (_state.value.videos.isEmpty()) {
                    _state.value = _state.value.copy(loading = true)
                }
                val scanned = runCatching { MediaStoreScanner.scanVideos(appContext) }
                    .getOrElse {
                        // A failed scan is not "no videos": keep the cached library and leave
                        // Room untouched, or one transient failure wipes the whole index.
                        _state.value = _state.value.copy(loading = false)
                        return@withLock
                    }
                val folders = MediaStoreScanner.foldersOf(scanned)
                SidecarSubtitles.load(appContext, scanned)

                // Sync to Room in background. The generation is remembered only once the cache
                // holds this scan, so a failed write cannot make a later scan look unnecessary.
                val synced = runCatching {
                    val videoEntities = scanned.map { VideoEntity.fromVideoItem(it) }
                    val folderEntities = folders.map { FolderEntity.fromVideoFolder(it) }
                    videoDao.syncLibrary(videoEntities, folderEntities)
                }.isSuccess
                if (synced) {
                    prefs.edit {
                        if (generation != null) putLong(KEY_GENERATION, generation)
                        putString(KEY_ACCESS, access.name)
                    }
                }

                _state.value = LibraryState(
                    loading = false,
                    videos = scanned,
                    folders = folders,
                )
            }
        }
    }

    companion object {
        private const val PREFS = "library_scan"
        private const val KEY_GENERATION = "media_generation"
        private const val KEY_ACCESS = "media_access"

        @Volatile
        private var instance: MediaRepository? = null

        fun get(context: Context): MediaRepository =
            instance ?: synchronized(this) {
                instance ?: MediaRepository(context.applicationContext).also { instance = it }
            }
    }
}
