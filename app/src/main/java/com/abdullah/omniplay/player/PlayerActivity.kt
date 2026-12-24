package com.abdullah.omniplay.player

import android.app.PictureInPictureParams
import android.content.ContentResolver
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.ActivityInfo
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import androidx.core.content.IntentCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.abdullah.omniplay.MainActivity
import com.abdullah.omniplay.data.History
import com.abdullah.omniplay.data.MediaRepository
import com.abdullah.omniplay.data.ResumeStore
import com.abdullah.omniplay.data.SidecarSubtitles
import com.abdullah.omniplay.data.SubtitleStore
import com.abdullah.omniplay.data.VideoItem
import com.abdullah.omniplay.media.MediaStoreScanner
import com.abdullah.omniplay.ui.theme.OmniPlayTheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

/**
 * Fullscreen player.
 *
 * Owns the immersive window flags and the PiP transition, but **not** the player: that lives in
 * [PlayerHolder] and is kept alive by [PlaybackService], so leaving this screen via home or
 * recents keeps playback running under the notification. Only an explicit Back stops it.
 */
class PlayerActivity : ComponentActivity() {

    private lateinit var engine: FailoverEngine
    private var screen = 0
    private var inPip by mutableStateOf(false)
    private val closeFromLibrary = { stopPlaybackAndExit() }
    private val dismiss = { finish() }

    /** Set when a file is opened part-way through, for the player's "Start over". */
    private var resumed by mutableStateOf<Resumed?>(null)

    /** Set by the rotate button. It beats the automatic choice until another file starts. */
    private var orientationChosenFor: Long? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // The notification leads here; for a song the place to be is the library's own screen.
        if (handOverSong(intent)) return

        // Start the session service before touching the player so the notification and the
        // foreground promotion are in place as soon as playback begins.
        startService(Intent(this, PlaybackService::class.java))

        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        WindowCompat.setDecorFitsSystemWindows(window, false)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
        }
        hideSystemBars()

        // `--es engine mpv` on a debuggable build plays through libmpv straight away.
        val debuggable = applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        engine = PlaybackController.engine(this)
        screen = engine.openScreen(startOnMpv = debuggable && intent.getStringExtra("engine") == "mpv")

        if (!applyIntent(intent)) {
            finish()
            return
        }

        NowPlayingControl.closeScreen = closeFromLibrary
        NowPlayingControl.dismissScreen = dismiss
        followVideoOrientation()

        setContent {
            OmniPlayTheme(forceDark = true) {
                PlayerScreen(
                    engine = engine,
                    inPip = inPip,
                    onBack = { stopPlaybackAndExit() },
                    onEnterPip = { enterPipIfPossible() },
                    onRotate = { rotate() },
                    // Asked again when the configuration changes: a foldable may just have been opened.
                    showRotate = !remember(LocalConfiguration.current) { ignoresOrientationRequests() },
                    resumed = resumed,
                    onResumedDismiss = { resumed = null },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        if (handOverSong(intent)) return
        setIntent(intent)
        applyIntent(intent)
    }

    private fun handOverSong(intent: Intent): Boolean {
        if (mediaUriOf(intent) != null || PlaybackController.currentSongId() == null) return false
        startActivity(
            Intent(this, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_NOW_PLAYING, true)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
        )
        finish()
        return true
    }

    /**
     * Loads whatever the intent asked for. Returns false only when there is nothing to play —
     * an intent with no data and an empty player, which happens if the notification is tapped
     * after playback was already stopped.
     */
    private fun applyIntent(intent: Intent): Boolean {
        val uri: Uri? = mediaUriOf(intent)

        if (uri == null) return engine.hasMedia

        val mediaId = intent.getLongExtra(EXTRA_MEDIA_ID, -1L)

        // Not from our own library: a file manager, a share, another app. Work out which library
        // video it is (if any) so resume and the queue work for it as well.
        if (mediaId < 0) {
            lifecycleScope.launch { openExternal(uri, intent.getStringExtra(EXTRA_TITLE)) }
            return true
        }

        // Reopening the file that is already loaded should resume it, not restart it. Playing
        // a playlist still has to bring its own queue, from where the file now is.
        val replaceQueue = intent.getBooleanExtra(EXTRA_REPLACE_QUEUE, false)
        intent.removeExtra(EXTRA_REPLACE_QUEUE)
        val loaded = engine.hasMedia && engine.state.value.currentId == mediaId
        if (loaded && !replaceQueue) {
            // Opened again: it counts as played now, though nothing changes in the player.
            History.get(this).record(mediaId)
            return true
        }

        val queueIds = intent.getLongArrayExtra(EXTRA_QUEUE_IDS)?.toList().orEmpty()
        val library = MediaRepository.get(this).state.value.videos
        val queue = queueIds.mapNotNull { id -> library.firstOrNull { it.id == id } }
            .map { entryFor(it.id, it.uri, it.title) }

        val entries: List<MediaEntry>
        val startIndex: Int
        if (queue.isNotEmpty()) {
            entries = queue
            startIndex = queue.indexOfFirst { it.id == mediaId }.coerceAtLeast(0)
        } else {
            val title = intent.getStringExtra(EXTRA_TITLE) ?: uri.lastPathSegment.orEmpty()
            entries = listOf(entryFor(mediaId, uri, title))
            startIndex = 0
        }

        val position = if (loaded) engine.state.value.positionMs else resumeFrom(mediaId)
        engine.setQueue(entries, startIndex, position)
        return true
    }

    /**
     * Plays a video that did not come from our library. If it can be matched to a library video,
     * it gets that video's resume position and a queue of the other videos in its folder (in the
     * library's order); otherwise it plays alone from the start.
     *
     * The lookup goes to MediaStore directly rather than through [MediaRepository], because on a
     * cold start from another app the library state may not be loaded yet.
     */
    private suspend fun openExternal(uri: Uri, title: String?) {
        val match = withContext(Dispatchers.IO) { matchLibraryVideo(uri) }
        if (match == null) {
            val name = title ?: uri.lastPathSegment.orEmpty()
            engine.setQueue(listOf(MediaEntry(-1L, uri, name)), 0, 0L)
            return
        }

        if (engine.hasMedia && engine.state.value.currentId == match.id) {
            History.get(this).record(match.id)
            return
        }

        val folder = withContext(Dispatchers.IO) {
            runCatching { MediaStoreScanner.scanVideos(this@PlayerActivity) }
                .onSuccess {
                    // The library does this after its own scan, but it may not have run yet. For every
                    // video and not just this folder's, because the library then takes it as done.
                    if (!SidecarSubtitles.isLoaded) SidecarSubtitles.load(this@PlayerActivity, it)
                }
                .getOrElse { emptyList() }
        }.filter { it.folderKey == match.folderKey }
        val videos = if (folder.any { it.id == match.id }) folder else listOf(match)
        val queue = videos.map { entryFor(it.id, it.uri, it.title) }
        engine.setQueue(
            queue,
            queue.indexOfFirst { it.id == match.id }.coerceAtLeast(0),
            resumeFrom(match.id),
        )
    }

    private fun resumeFrom(id: Long): Long {
        val position = ResumeStore.position(this, id)
        resumed = if (position > 0) Resumed(id, position) else null
        return position
    }

    /** A queue entry carrying the subtitle the user attached to this video earlier, if any. */
    private fun entryFor(id: Long, uri: Uri, title: String) =
        MediaEntry(id, uri, title, SubtitleStore.get(this, id))

    /** Which library video this URI is, or null if it cannot be told. Blocking: call off the main thread. */
    private fun matchLibraryVideo(uri: Uri): VideoItem? {
        if (uri.scheme == ContentResolver.SCHEME_CONTENT && uri.authority == MediaStore.AUTHORITY) {
            val id = runCatching { ContentUris.parseId(uri) }.getOrNull() ?: return null
            return MediaStoreScanner.findById(this, id)
        }
        val (name, size) = nameAndSizeOf(uri) ?: return null
        return MediaStoreScanner.findByNameAndSize(this, name, size)
    }

    private fun nameAndSizeOf(uri: Uri): Pair<String, Long>? = runCatching {
        when (uri.scheme) {
            ContentResolver.SCHEME_FILE -> uri.path?.let(::File)?.takeIf { it.isFile }
                ?.let { it.name to it.length() }
            ContentResolver.SCHEME_CONTENT -> contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null,
            )?.use { c ->
                if (!c.moveToFirst()) return@use null
                val name = c.getString(0) ?: return@use null
                if (c.isNull(1)) null else name to c.getLong(1)
            }
            else -> null
        }
    }.getOrNull()

    /**
     * The media this intent points at. A share (`ACTION_SEND`) carries it in `EXTRA_STREAM`, or
     * failing that in the clip data; a plain open (`ACTION_VIEW`, or our own library intent)
     * carries it in `data`.
     */
    private fun mediaUriOf(intent: Intent): Uri? {
        if (intent.action == Intent.ACTION_SEND) {
            IntentCompat.getParcelableExtra(intent, Intent.EXTRA_STREAM, Uri::class.java)
                ?.let { return it }
            intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
                ?.let { return it }
        }
        return intent.data
    }

    /**
     * Turns the screen to suit the video: wide goes landscape, tall goes portrait. The sensor
     * variants are used so it works with the phone's auto-rotate switched off, while still letting
     * the user flip the phone end for end.
     */
    private fun followVideoOrientation() {
        lifecycleScope.launch {
            engine.state
                .map { Triple(it.currentId, it.videoWidth, it.videoHeight) }
                .distinctUntilChanged()
                .collect { (id, width, height) ->
                    if (width <= 0 || height <= 0 || orientationChosenFor == id) return@collect
                    orientationChosenFor = null
                    requestedOrientation = when {
                        width > height -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        height > width -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
                        else -> ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
                    }
                }
        }
    }

    /**
     * From Android 16 the system does not turn a display whose smaller side is 600dp or more for an
     * app, so there the rotate button would do nothing. The display counts, not the window: in split
     * screen the window can be small.
     */
    private fun ignoresOrientationRequests(): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.BAKLAVA) return false
        val display = windowManager.maximumWindowMetrics.bounds
        return minOf(display.width(), display.height()) / resources.displayMetrics.density >= 600f
    }

    private fun rotate() {
        orientationChosenFor = engine.state.value.currentId
        requestedOrientation =
            if (resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT
            } else {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            }
    }

    private fun hideSystemBars() {
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    private fun stopPlaybackAndExit() {
        saveResume()
        engine.stop()
        stopService(Intent(this, PlaybackService::class.java))
        finish()
    }

    private fun enterPipIfPossible() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        if (!packageManager.hasSystemFeature(PackageManager.FEATURE_PICTURE_IN_PICTURE)) return
        enterPip()
    }

    @RequiresApi(Build.VERSION_CODES.O)
    private fun enterPip() {
        val state = engine.state.value
        val w = state.videoWidth.takeIf { it > 0 } ?: 16
        val h = state.videoHeight.takeIf { it > 0 } ?: 9
        // Android rejects aspect ratios outside roughly 1:2.39 .. 2.39:1.
        val ratio = (w.toFloat() / h.toFloat()).coerceIn(0.42f, 2.38f)
        val params = PictureInPictureParams.Builder()
            .setAspectRatio(Rational((ratio * 1000).toInt(), 1000))
            .build()
        runCatching { enterPictureInPictureMode(params) }
    }

    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (engine.state.value.playing) enterPipIfPossible()
    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration,
    ) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        inPip = isInPictureInPictureMode
    }

    private fun saveResume() {
        // A screen that handed a song over never took the engine.
        if (!this::engine.isInitialized) return
        val state = engine.state.value
        PlaybackController.saveResume(this, state.currentId, state.positionMs, state.durationMs)
    }

    override fun onStart() {
        super.onStart()
        NowPlayingControl.screenVisible = true
    }

    override fun onStop() {
        super.onStop()
        NowPlayingControl.screenVisible = false
        saveResume()
    }

    override fun onDestroy() {
        if (NowPlayingControl.closeScreen === closeFromLibrary) NowPlayingControl.closeScreen = null
        if (NowPlayingControl.dismissScreen === dismiss) NowPlayingControl.dismissScreen = null
        saveResume()
        // Only the view goes; the engine carries on for as long as PlaybackService does.
        if (this::engine.isInitialized) engine.closeScreen(screen)
        super.onDestroy()
    }

    companion object {
        const val EXTRA_MEDIA_ID = "media_id"
        const val EXTRA_TITLE = "title"
        const val EXTRA_QUEUE_IDS = "queue_ids"
        const val EXTRA_REPLACE_QUEUE = "replace_queue"
    }
}

/** Current music-stream volume as a 0..1 fraction. */
fun Context.volumeFraction(): Float {
    val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    return am.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max
}

fun Context.setVolumeFraction(fraction: Float) {
    val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
    val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    val target = (fraction.coerceIn(0f, 1f) * max).roundToInt()
    runCatching { am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0) }
}
