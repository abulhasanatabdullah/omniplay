package com.abdullah.omniplay.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import com.abdullah.omniplay.data.EqualiserStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * The one ExoPlayer instance in the process.
 *
 * It has to be a singleton rather than something [PlayerActivity] owns, because the activity and
 * [PlaybackService] must drive the *same* player: Media3's `MediaController` deliberately does
 * not support video surfaces, so the usual "activity holds a controller, service holds the
 * player" split cannot render video. Sharing the instance in-process is what lets the notification
 * and the on-screen surface control one playback.
 *
 * Lifetime belongs to [PlaybackService]: it creates the session around this player and calls
 * [release] when it is destroyed. The activity must never release it — closing the player screen
 * while audio keeps playing in the notification is a supported state.
 */
@OptIn(UnstableApi::class)
object PlayerHolder {

    private var player: ExoPlayer? = null
    private var sound: SoundProcessor? = null
    private var soundScope: CoroutineScope? = null
    private var sleepTimer: SleepTimer? = null

    /** Sleep timer for the running player, or null when there is none. */
    fun sleepTimer(): SleepTimer? = sleepTimer

    /**
     * Volume boost for the running player, 0..1. It belongs to the player, not to a screen, so it
     * holds when the player screen is closed and audio carries on from the notification.
     */
    fun setLoudnessBoost(level: Float) {
        sound?.boost = level.coerceIn(0f, 1f)
    }

    fun get(context: Context): ExoPlayer = player ?: create(context).also { player = it }

    /** Non-creating accessor, for callers that only want to act on an already-running player. */
    fun peek(): ExoPlayer? = player

    private fun create(context: Context): ExoPlayer {
        val app = context.applicationContext
        val processor = SoundProcessor().also { sound = it }
        // Our own equaliser, set before the first sound and following every change after.
        val store = EqualiserStore.state(app)
        processor.settings = soundSettings(store.value)
        soundScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also { scope ->
            scope.launch { EqualiserStore.heard(app).collect { processor.settings = soundSettings(it) } }
        }
        return ExoPlayer.Builder(
            app,
            OmniRenderersFactory(app, processor)
                // Retry in software when a hardware decoder fails to initialise; this alone
                // recovers a large share of "won't play" failures on low-end SoCs.
                .setEnableDecoderFallback(true)
                .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER),
        ).build().apply {
            setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            setHandleAudioBecomingNoisy(true)
        }.also {
            sleepTimer = SleepTimer(it)
        }
    }

    fun release() {
        soundScope?.cancel()
        soundScope = null
        sound = null
        sleepTimer?.release()
        sleepTimer = null
        player?.release()
        player = null
    }
}
