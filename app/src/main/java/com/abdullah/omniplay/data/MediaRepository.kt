package com.abdullah.omniplay.data

import android.content.Context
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

    /** Re-reads MediaStore and syncs Room. Safe to call repeatedly; overlapping calls are serialised. */
    fun refresh() {
        scope.launch {
            refreshLock.withLock {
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

                // Sync to Room in background
                runCatching {
                    val videoEntities = scanned.map { VideoEntity.fromVideoItem(it) }
                    val folderEntities = folders.map { FolderEntity.fromVideoFolder(it) }
                    videoDao.syncLibrary(videoEntities, folderEntities)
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
        @Volatile
        private var instance: MediaRepository? = null

        fun get(context: Context): MediaRepository =
            instance ?: synchronized(this) {
                instance ?: MediaRepository(context.applicationContext).also { instance = it }
            }
    }
}
