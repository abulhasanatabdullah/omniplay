package com.abdullah.omniplay.ui

import android.content.ActivityNotFoundException
import android.media.audiofx.AudioEffect
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.OptIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import com.abdullah.omniplay.R
import com.abdullah.omniplay.data.EqualiserStore
import com.abdullah.omniplay.player.MpvHolder
import com.abdullah.omniplay.player.PlayerHolder
import com.abdullah.omniplay.player.equaliserIntent

/** Opens [EqualiserScreen]; lit while the equaliser is on. */
@Composable
fun EqualiserButton(onOpen: () -> Unit) {
    val context = LocalContext.current
    val choice by remember(context) { EqualiserStore.state(context) }.collectAsState()
    IconButton(onClick = onOpen) {
        Icon(
            Icons.Rounded.Equalizer,
            contentDescription = stringResource(R.string.equaliser_open),
            tint = if (choice.on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

/**
 * Opens the phone's own equaliser on our sound, or says why it cannot. Once it is open ours is
 * switched off: the two would add up, or fight over the same effect.
 */
@OptIn(UnstableApi::class)
@Composable
internal fun rememberPhoneEqualiser(): () -> Unit {
    val context = LocalContext.current
    // Started for a result, though none is used: that is how the panel learns who called it.
    val panel = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) {}
    fun toast(message: Int) = Toast.makeText(context, message, Toast.LENGTH_LONG).show()

    fun open() {
        // libmpv is what is heard then, and the ExoPlayer's session is silent.
        if (MpvHolder.inUse.value) return toast(R.string.equaliser_not_for_this_song)
        val sessionId = PlayerHolder.peek()?.audioSessionId ?: C.AUDIO_SESSION_ID_UNSET
        // An unset id is 0, which to an equaliser means the sound of the whole phone.
        if (sessionId == C.AUDIO_SESSION_ID_UNSET) return toast(R.string.equaliser_not_ready)
        // Tried rather than looked up first: Android 11+ hides other apps from a lookup.
        try {
            panel.launch(
                equaliserIntent(context, AudioEffect.ACTION_DISPLAY_AUDIO_EFFECT_CONTROL_PANEL, sessionId),
            )
        } catch (_: ActivityNotFoundException) {
            return toast(R.string.equaliser_missing)
        } catch (_: SecurityException) {
            // The phone has one, but keeps it to itself.
            return toast(R.string.equaliser_missing)
        }
        val choice = EqualiserStore.state(context).value
        if (choice.on) EqualiserStore.save(context, choice.copy(on = false))
    }
    return ::open
}
