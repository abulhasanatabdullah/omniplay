package com.abdullah.omniplay.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.abdullah.omniplay.player.FailoverEngine
import com.abdullah.omniplay.player.PlaybackController
import kotlinx.coroutines.delay

private const val POLL_MS = 500L

/** Time for the last queue to be put back after the app was killed with this screen open. */
private const val RESTORE_MS = 3_000L

/**
 * The engine while it holds a song, for a screen that has nothing to show without one: [onClose]
 * is called when there is none.
 *
 * Playback can be stopped from the notification, which tells no screen, so this looks. Only in
 * front, though: the system stops an idle service while the app is away, for instance behind a
 * file picker, and the queue is put back, on a new engine, as the app returns.
 */
@Composable
internal fun rememberSongEngine(onClose: () -> Unit): FailoverEngine? {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val close by rememberUpdatedState(onClose)
    val engine by produceState(PlaybackController.songEngine(), lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                value = PlaybackController.songEngine()
                delay(POLL_MS)
            }
        }
    }
    var seen by remember { mutableStateOf(false) }
    LaunchedEffect(engine == null) {
        if (engine != null) {
            seen = true
        } else {
            if (!seen) delay(RESTORE_MS)
            close()
        }
    }
    return engine
}
