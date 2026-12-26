package com.abdullah.omniplay.player

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.abdullah.omniplay.data.EqualiserStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Keeps playback alive outside the player screen and owns the notification / lock-screen controls.
 *
 * The service does not create its own player — it wraps the shared [PlayerHolder] instance so the
 * notification and the on-screen surface are the same playback. Media3 posts and updates the
 * media notification itself once a session exists, and promotes the service to the foreground
 * while something is playing; there is no notification code of our own to maintain.
 *
 * When playback moved to libmpv ([MpvHolder]) the session is pointed at an [MpvSessionPlayer]
 * instead, so the notification and lock-screen controls follow whichever engine is playing.
 */
class PlaybackService : MediaSessionService() {

    private var session: MediaSession? = null
    private var mpvBridge: MpvSessionPlayer? = null
    private var equaliser: EqualiserSession? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    override fun onCreate() {
        super.onCreate()

        // Tapping the notification returns to the player rather than starting a second one.
        val open = Intent(this, PlayerActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK)
        val pending = PendingIntent.getActivity(
            this,
            0,
            open,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        session = MediaSession.Builder(this, PlayerHolder.get(this))
            .setSessionActivity(pending)
            .build()
            // Register it explicitly. Media3 only adopts the session returned from onGetSession
            // when a MediaController connects, and this app deliberately has no controller —
            // MediaController cannot render video, so the activity drives the player directly.
            // Without this the service never goes foreground and no notification is ever posted.
            .also { addSession(it) }
        val player = PlayerHolder.get(this)
        val announced = EqualiserSession(this, player).also { equaliser = it }
        scope.launch {
            EqualiserStore.state(this@PlaybackService).map { it.on }.distinctUntilChanged()
                .collect { announced.refresh() }
        }

        scope.launch {
            MpvHolder.active.combine(MpvHolder.inUse) { mpv, inUse -> mpv.takeIf { inUse } }
                .distinctUntilChanged()
                .collect { mpv -> useEngine(mpv) }
        }
    }

    @OptIn(UnstableApi::class)
    private fun useEngine(mpv: MpvEngine?) {
        val current = session ?: return
        val old = mpvBridge
        val bridge = mpv?.let { MpvSessionPlayer(it) }
        mpvBridge = bridge
        current.player = bridge ?: PlayerHolder.get(this)
        old?.release()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    /**
     * Swiping the app out of recents should not strand a paused notification, but it must not
     * kill playback that is still running either — background audio is the point of this service.
     */
    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    @OptIn(UnstableApi::class)
    override fun onDestroy() {
        scope.cancel()
        session?.run {
            player.stop()
            release()
        }
        session = null
        mpvBridge?.release()
        mpvBridge = null
        PlaybackController.release()
        MpvHolder.release()
        equaliser?.release()
        equaliser = null
        PlayerHolder.release()
        super.onDestroy()
    }
}
