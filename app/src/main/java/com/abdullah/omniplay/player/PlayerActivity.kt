package com.abdullah.omniplay.player

import android.app.PictureInPictureParams
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.util.Rational
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.annotation.RequiresApi
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.IntentCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import com.abdullah.omniplay.data.MediaRepository
import com.abdullah.omniplay.data.ResumeStore
import com.abdullah.omniplay.ui.theme.OmniPlayTheme
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Fullscreen player.
 *
 * Owns the immersive window flags and the PiP transition, but **not** the player: that lives in
 * [PlayerHolder] and is kept alive by [PlaybackService], so leaving this screen via home or
 * recents keeps playback running under the notification. Only an explicit Back stops it.
 */
class PlayerActivity : ComponentActivity() {

    private lateinit var engine: Media3Engine
    private var inPip by mutableStateOf(false)

    /** Last position seen for the current file, so a queue transition can bank it. */
    private var lastId: Long = -1L
    private var lastPositionMs: Long = 0L
    private var lastDurationMs: Long = 0L

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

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

        val player = PlayerHolder.get(this)
        engine = Media3Engine(player)

        if (!applyIntent(intent)) {
            finish()
            return
        }

        trackResumePositions()

        setContent {
            OmniPlayTheme(darkTheme = true, dynamicColor = false) {
                PlayerScreen(
                    engine = engine,
                    inPip = inPip,
                    onBack = { stopPlaybackAndExit() },
                    onEnterPip = { enterPipIfPossible() },
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        applyIntent(intent)
    }

    /**
     * Loads whatever the intent asked for. Returns false only when there is nothing to play —
     * an intent with no data and an empty player, which happens if the notification is tapped
     * after playback was already stopped.
     */
    private fun applyIntent(intent: Intent): Boolean {
        val uri: Uri? = mediaUriOf(intent)
        val player = PlayerHolder.get(this)

        if (uri == null) return player.mediaItemCount > 0

        val mediaId = intent.getLongExtra(EXTRA_MEDIA_ID, -1L)

        // Reopening the file that is already loaded should resume it, not restart it.
        if (mediaId >= 0 && player.mediaItemCount > 0 &&
            player.currentMediaItem?.mediaId == mediaId.toString()
        ) {
            return true
        }

        val queueIds = intent.getLongArrayExtra(EXTRA_QUEUE_IDS)?.toList().orEmpty()
        val library = MediaRepository.get(this).state.value.videos
        val queue = queueIds.mapNotNull { id -> library.firstOrNull { it.id == id } }
            .map { MediaEntry(it.id, it.uri, it.title) }

        val entries: List<MediaEntry>
        val startIndex: Int
        if (queue.isNotEmpty() && mediaId >= 0) {
            entries = queue
            startIndex = queue.indexOfFirst { it.id == mediaId }.coerceAtLeast(0)
        } else {
            // Opened from a file manager or share sheet: a queue of one.
            val title = intent.getStringExtra(EXTRA_TITLE) ?: uri.lastPathSegment.orEmpty()
            entries = listOf(MediaEntry(mediaId, uri, title))
            startIndex = 0
        }

        val startAt = if (mediaId >= 0) ResumeStore.position(this, mediaId) else 0L
        engine.setQueue(entries, startIndex, startAt)
        return true
    }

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
     * Keeps a running copy of the current position so a queue transition can write the resume
     * point for the file being *left*, which is gone from the player by the time it is reported.
     */
    private fun trackResumePositions() {
        lifecycleScope.launch {
            engine.state.collect { state ->
                if (state.currentId != lastId) {
                    if (lastId >= 0) {
                        ResumeStore.save(this@PlayerActivity, lastId, lastPositionMs, lastDurationMs)
                    }
                    lastId = state.currentId
                }
                if (state.positionMs > 0) lastPositionMs = state.positionMs
                if (state.durationMs > 0) lastDurationMs = state.durationMs
            }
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
        val state = engine.state.value
        if (state.currentId < 0) return
        ResumeStore.save(this, state.currentId, state.positionMs, state.durationMs)
    }

    override fun onStop() {
        super.onStop()
        saveResume()
    }

    override fun onDestroy() {
        saveResume()
        // Detach from the shared player; PlaybackService owns its lifetime.
        if (this::engine.isInitialized) engine.dispose()
        super.onDestroy()
    }

    companion object {
        const val EXTRA_MEDIA_ID = "media_id"
        const val EXTRA_TITLE = "title"
        const val EXTRA_QUEUE_IDS = "queue_ids"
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
