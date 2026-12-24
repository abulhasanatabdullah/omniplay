package com.abdullah.omniplay.player

import android.content.Context
import android.content.Intent
import android.media.audiofx.AudioEffect
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer

/**
 * Tells the phone's equaliser which audio session is ours, for as long as the player lives.
 *
 * Media3 does not do this itself. Without it an equaliser can only learn of the session when its
 * panel is opened from here, so settings the user already made would not be applied to the next
 * player. [PlaybackService] creates and releases this, because it owns the player's lifetime.
 *
 * libmpv makes its own audio output with a session we do not know, so it is not covered.
 */
@OptIn(UnstableApi::class)
class EqualiserSession(context: Context, private val player: ExoPlayer) {

    private val app = context.applicationContext
    private var announced = C.AUDIO_SESSION_ID_UNSET

    private val listener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) = announce(audioSessionId)
    }

    init {
        player.addListener(listener)
        announce(player.audioSessionId)
    }

    private fun announce(sessionId: Int) {
        if (sessionId == announced) return
        send(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION)
        announced = sessionId
        send(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION)
    }

    private fun send(action: String) {
        if (announced == C.AUDIO_SESSION_ID_UNSET) return
        app.sendBroadcast(equaliserIntent(app, action, announced))
    }

    /** Before the player is released, while the session still exists. */
    fun release() {
        player.removeListener(listener)
        announce(C.AUDIO_SESSION_ID_UNSET)
    }
}

/** The extras are the same for the panel and for announcing a session. */
internal fun equaliserIntent(context: Context, action: String, sessionId: Int): Intent =
    Intent(action)
        .putExtra(AudioEffect.EXTRA_AUDIO_SESSION, sessionId)
        .putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
        .putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC)
