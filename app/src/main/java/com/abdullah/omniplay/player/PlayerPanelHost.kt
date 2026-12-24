package com.abdullah.omniplay.player

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.abdullah.omniplay.R
import com.abdullah.omniplay.data.PlaybackPrefsStore
import com.abdullah.omniplay.data.SubtitleStore

/**
 * Opens the system picker for a subtitle file and adds what was picked to the current video.
 *
 * Call it from the screen itself, not from the panel: the panel is closed, and the player may be in PiP, by
 * the time the picker answers.
 */
@Composable
internal fun rememberSubtitlePicker(engine: PlaybackEngine, currentId: Long): () -> Unit {
    val context = LocalContext.current
    val notSubtitleMessage = stringResource(R.string.subtitle_not_supported, SubtitleStore.EXTENSIONS)
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val subtitle = SubtitleStore.describe(context, uri)
        if (subtitle == null) {
            Toast.makeText(context, notSubtitleMessage, Toast.LENGTH_LONG).show()
        } else {
            SubtitleStore.save(context, currentId, uri)
            engine.addSubtitle(subtitle)
        }
    }
    // Subtitle files have no reliable MIME type, so let the picker show everything.
    return { launcher.launch(arrayOf("*/*")) }
}

/** Connects an open [PlayerPanel] to the engine. */
@Composable
internal fun PlayerPanelHost(
    panel: Panel,
    engine: PlaybackEngine,
    state: PlaybackState,
    onClose: () -> Unit,
    onPickSubtitle: () -> Unit,
) {
    val context = LocalContext.current
    // Counts queue edits made here, so the list is read again.
    var queueEdits by remember { mutableIntStateOf(0) }
    PlayerPanel(
        panel = panel,
        state = state,
        onDismiss = onClose,
        onSpeed = { engine.setSpeed(it); PlaybackPrefsStore.speedPicked(context, it); onClose() },
        onSkipSilence = { engine.setSkipSilence(it) },
        onAudioTrack = { engine.selectAudioTrack(it); onClose() },
        onAudioDelay = { engine.setAudioDelay(it) },
        onTextTrack = { engine.selectTextTrack(it); onClose() },
        onSubtitleDelay = { engine.setSubtitleDelay(it) },
        onPickSubtitle = { onClose(); onPickSubtitle() },
        onSleepTimer = { engine.setSleepTimer(it); onClose() },
        onSleepAtEnd = { engine.setSleepAtEndOfFile(); onClose() },
        queue = remember(panel, state.currentId, queueEdits) {
            if (panel == Panel.QUEUE) engine.queue() else emptyList()
        },
        queueIndex = remember(panel, state.currentId, queueEdits) { engine.queueIndex() },
        onPlayAt = { engine.playAt(it); onClose() },
        onQueueMove = { from, to -> engine.moveInQueue(from, to); queueEdits++ },
        onQueueRemove = { engine.removeFromQueue(it); queueEdits++ },
    )
}
