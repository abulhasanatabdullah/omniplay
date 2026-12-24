package com.abdullah.omniplay.player

import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** What the sleep timer is doing. At most one of the two is set. */
data class SleepTimerState(
    /** [SystemClock.elapsedRealtime] at which playback pauses, or -1 for no countdown. */
    val endsAtMs: Long = -1L,
    /** True while playback is set to pause when the current file ends. */
    val atEndOfFile: Boolean = false,
) {
    val active: Boolean get() = endsAtMs >= 0 || atEndOfFile

    /** What is left of a countdown at [nowMs], on the same clock as [endsAtMs]. */
    fun remainingMs(nowMs: Long): Long = (endsAtMs - nowMs).coerceAtLeast(0L)
}

/**
 * Pauses playback after a while, or when the current file ends.
 *
 * It lives next to the player in [PlayerHolder], not in a screen, so it still fires with the
 * screen off or the player screen closed and audio carrying on from the notification. It pauses
 * rather than stops: the position is kept and the file can be resumed in the morning.
 */
@OptIn(markerClass = [UnstableApi::class])
class SleepTimer(private val player: ExoPlayer) {

    private val handler = Handler(Looper.getMainLooper())
    private val _state = MutableStateFlow(SleepTimerState())
    val state: StateFlow<SleepTimerState> = _state.asStateFlow()

    private val fire = Runnable {
        player.pause()
        clear()
    }

    private val listener = object : Player.Listener {
        override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
            // The player has paused itself at the end of the file: the timer has done its job.
            if (!playWhenReady && reason == Player.PLAY_WHEN_READY_CHANGE_REASON_END_OF_MEDIA_ITEM) {
                clear()
            }
        }
    }

    init {
        player.addListener(listener)
    }

    /** Pause [minutes] from now. Replaces any timer already set. */
    fun startIn(minutes: Int) = startInMs(minutes * 60_000L)

    /** Takes over a timer set while the other engine was playing. */
    fun carry(timer: SleepTimerState) = when {
        timer.atEndOfFile -> startAtEndOfFile()
        timer.endsAtMs >= 0 -> startInMs(timer.remainingMs(SystemClock.elapsedRealtime()))
        else -> clear()
    }

    private fun startInMs(delayMs: Long) {
        clear()
        handler.postDelayed(fire, delayMs)
        _state.value = SleepTimerState(endsAtMs = SystemClock.elapsedRealtime() + delayMs)
    }

    /** Pause when the file now playing ends, instead of carrying on to the next one. */
    fun startAtEndOfFile() {
        clear()
        player.pauseAtEndOfMediaItems = true
        _state.value = SleepTimerState(atEndOfFile = true)
    }

    fun cancel() = clear()

    private fun clear() {
        handler.removeCallbacks(fire)
        player.pauseAtEndOfMediaItems = false
        _state.value = SleepTimerState()
    }

    fun release() {
        clear()
        player.removeListener(listener)
    }
}
