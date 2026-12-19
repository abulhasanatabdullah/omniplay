package com.abdullah.omniplay.player

import android.media.audiofx.LoudnessEnhancer
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer

/**
 * Plays louder than the system volume's maximum, by adding gain to the player's audio session.
 *
 * It is tied to the player, not to a screen: [PlayerHolder] creates it with the player and
 * releases it with the player, so the boost keeps working when the player screen is closed and
 * audio carries on from the notification.
 */
@OptIn(markerClass = [UnstableApi::class])
class LoudnessBooster(private val player: ExoPlayer) {

    private var enhancer: LoudnessEnhancer? = null
    private var level = 0f

    private val listener = object : Player.Listener {
        // A new session means the old effect is attached to nothing; build it again.
        override fun onAudioSessionIdChanged(audioSessionId: Int) = attach(audioSessionId)
    }

    init {
        player.addListener(listener)
        attach(player.audioSessionId)
    }

    /** [level] 0 is no boost, 1 is the most: [MAX_GAIN_MB] on top of the system volume. */
    fun set(level: Float) {
        this.level = level.coerceIn(0f, 1f)
        apply()
    }

    private fun attach(sessionId: Int) {
        enhancer?.release()
        enhancer = null
        // 0 means no session yet (nothing has been prepared); it is announced once there is one.
        if (sessionId == 0) return
        // Some devices refuse the effect; plain system volume still works without it.
        enhancer = runCatching { LoudnessEnhancer(sessionId) }.getOrNull()
        apply()
    }

    private fun apply() {
        val e = enhancer ?: return
        runCatching {
            e.setTargetGain((level * MAX_GAIN_MB).toInt())
            e.enabled = level > 0f
        }
    }

    fun release() {
        player.removeListener(listener)
        enhancer?.release()
        enhancer = null
    }

    companion object {
        /** +6 dB: twice the signal, which is what "200%" means. */
        const val MAX_GAIN_MB = 600
    }
}
