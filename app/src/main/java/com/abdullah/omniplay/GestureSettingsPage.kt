package com.abdullah.omniplay

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Brightness6
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Swipe
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.abdullah.omniplay.data.GestureSensitivity
import com.abdullah.omniplay.data.GestureSettings
import com.abdullah.omniplay.data.GestureStore
import com.abdullah.omniplay.ui.ChoiceChips

/** Which of the player's gestures work, and how. */
@Composable
internal fun GestureSettingsPage() {
    val context = LocalContext.current
    val settings by GestureStore.state(context).collectAsState()
    fun save(new: GestureSettings) = GestureStore.save(context, new)

    val left = stringResource(R.string.gesture_side_left)
    val right = stringResource(R.string.gesture_side_right)
    SwitchRow(
        Icons.Rounded.Brightness6,
        R.string.gesture_brightness,
        if (settings.swapSides) right else left,
        settings.brightness,
    ) { save(settings.copy(brightness = it)) }
    SwitchRow(
        Icons.AutoMirrored.Rounded.VolumeUp,
        R.string.gesture_volume,
        if (settings.swapSides) left else right,
        settings.volume,
    ) { save(settings.copy(volume = it)) }
    SwitchRow(
        Icons.Rounded.SwapHoriz,
        R.string.gesture_swap,
        stringResource(R.string.gesture_swap_summary),
        settings.swapSides,
    ) { save(settings.copy(swapSides = it)) }
    SwitchRow(
        Icons.Rounded.Swipe,
        R.string.gesture_drag_seek,
        stringResource(R.string.gesture_drag_seek_summary),
        settings.dragSeek,
    ) { save(settings.copy(dragSeek = it)) }
    Choices(R.string.gesture_sensitivity) {
        ChoiceChips(
            listOf(
                GestureSensitivity.LOW to stringResource(R.string.gesture_sensitivity_low),
                GestureSensitivity.NORMAL to stringResource(R.string.gesture_sensitivity_normal),
                GestureSensitivity.HIGH to stringResource(R.string.gesture_sensitivity_high),
            ),
            selected = settings.sensitivity,
            onSelect = { save(settings.copy(sensitivity = it)) },
        )
    }
    SwitchRow(
        Icons.Rounded.FastForward,
        R.string.gesture_double_tap,
        stringResource(R.string.gesture_double_tap_summary),
        settings.doubleTap,
    ) { save(settings.copy(doubleTap = it)) }
    if (settings.doubleTap) {
        Choices(R.string.gesture_step) {
            ChoiceChips(
                GestureSettings.STEP_SECONDS.map { it to stringResource(R.string.gesture_step_seconds, it) },
                selected = settings.doubleTapSeconds,
                onSelect = { save(settings.copy(doubleTapSeconds = it)) },
            )
        }
    }
    SwitchRow(
        Icons.Rounded.Speed,
        R.string.gesture_long_press,
        stringResource(R.string.gesture_long_press_summary),
        settings.longPress,
    ) { save(settings.copy(longPress = it)) }
    SwitchRow(
        Icons.Rounded.ZoomIn,
        R.string.gesture_pinch_zoom,
        stringResource(R.string.gesture_pinch_zoom_summary),
        settings.pinchZoom,
    ) { save(settings.copy(pinchZoom = it)) }
    TextButton(onClick = { save(GestureSettings()) }, modifier = Modifier.padding(horizontal = 4.dp)) {
        Text(stringResource(R.string.settings_reset))
    }
}

@Composable
private fun Choices(@StringRes title: Int, chips: @Composable () -> Unit) {
    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.padding(vertical = 8.dp),
    ) {
        Text(
            stringResource(title),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        chips()
    }
}

@Composable
internal fun SwitchRow(
    icon: ImageVector,
    @StringRes title: Int,
    summary: String,
    checked: Boolean,
    onChange: (Boolean) -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        IconTile(icon)
        Column(
            Modifier
                .weight(1f)
                .padding(horizontal = 16.dp),
        ) {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
            Text(
                summary,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}
