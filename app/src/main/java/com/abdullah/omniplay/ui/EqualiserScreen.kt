package com.abdullah.omniplay.ui

import android.content.Context
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.abdullah.omniplay.R
import com.abdullah.omniplay.data.EqualiserBands
import com.abdullah.omniplay.data.EqualiserChoice
import com.abdullah.omniplay.data.EqualiserPreset
import com.abdullah.omniplay.data.EqualiserReverb
import com.abdullah.omniplay.data.EqualiserStore
import com.abdullah.omniplay.data.UserPreset
import com.abdullah.omniplay.data.levelsFor
import com.abdullah.omniplay.player.ENGINE_BANDS
import com.abdullah.omniplay.player.EqualiserStatus
import com.abdullah.omniplay.player.MpvHolder
import com.abdullah.omniplay.player.SessionEqualiser
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** One step of a slider: a decibel. */
private const val STEP_MB = 100

/** Above this much bass, in dB, the screen warns about hearing. */
private const val BASS_WARNING_DB = 9f

/** The echo strength a room starts with when none was set. */
private const val FIRST_REVERB_AMOUNT = 0.3f

private const val MAX_NAME = 40

/** [bands] is null when the phone offers none. */
private data class Offer(val bands: EqualiserBands?)

/** What the phone answered. It does not change while the app runs, so it is asked once. */
private var knownBands: EqualiserBands? = null

private suspend fun askPhone(context: Context): EqualiserBands? = knownBands ?: withContext(Dispatchers.IO) {
    // Asked on a session of its own: nothing plays there, so the question is never heard.
    val session = context.getSystemService(AudioManager::class.java).generateAudioSessionId()
    SessionEqualiser.bandsOfPhone(session)
}.also { knownBands = it }

/** The dialog that is open. */
private enum class Ask { SAVE, RESET }

/** OmniPlay's own equaliser, over Now playing. A change is heard at once. */
@Composable
fun EqualiserScreen(onClose: () -> Unit) {
    BackHandler(onBack = onClose)
    val context = LocalContext.current
    val choice by remember(context) { EqualiserStore.state(context) }.collectAsState()
    val offer by produceState(knownBands?.let { Offer(it) }) { value = Offer(askPhone(context)) }
    val openPhones = rememberPhoneEqualiser()
    // Media3 goes through the app's own engine; libmpv has only the phone's equaliser effect.
    val libmpv by MpvHolder.inUse.collectAsState()
    var ask by rememberSaveable { mutableStateOf<Ask?>(null) }
    var deleting by rememberSaveable { mutableStateOf<String?>(null) }
    val side = centredListSpace()
    val save: (EqualiserChoice) -> Unit = { EqualiserStore.save(context, it) }

    // The engine's own bands for Media3. libmpv has the phone's: nothing until it has answered,
    // which takes a moment only.
    val asked = offer
    val bands = if (libmpv) asked?.bands else ENGINE_BANDS

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Column(Modifier.systemBarsPadding()) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 4.dp)) {
                IconButton(onClick = onClose) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.action_back))
                }
                Text(
                    stringResource(R.string.equaliser_open),
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(start = 8.dp).semantics { heading() },
                )
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = side)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                if (bands != null) {
                    Group { OnOff(choice.on) { save(choice.copy(on = it)) } }
                    if (libmpv) {
                        if (refused()) Note(stringResource(R.string.equaliser_refused), color = MaterialTheme.colorScheme.error)
                        Note(stringResource(R.string.equaliser_libmpv), color = MaterialTheme.colorScheme.primary)
                    }
                    if (!choice.on) Note(stringResource(R.string.equaliser_off_hint))
                    Group(stringResource(R.string.equaliser_presets)) {
                        ChoiceChips(
                            EqualiserPreset.entries.map { it to presetName(it) },
                            selected = choice.preset,
                            onSelect = { save(choice.copy(on = true, preset = it)) },
                            wrap = true,
                        )
                    }
                    SavedPresets(choice, save, onSave = { ask = Ask.SAVE }, onDelete = { deleting = it })
                    BassAndTreble(choice, applies = !libmpv, save)
                    SoundSpace(choice, applies = !libmpv, save)
                    Group(stringResource(R.string.equaliser_bands)) {
                        levelsFor(choice.curve, bands).forEachIndexed { index, level ->
                            DecibelSlider(
                                frequencyName(bands.centresHz[index]),
                                level,
                                bands.minMb..bands.maxMb,
                                enabled = choice.on,
                            ) { save(choice.withBand(bands, index, it)) }
                        }
                    }
                } else if (asked != null) {
                    Note(stringResource(R.string.equaliser_none))
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
                    if (bands != null) {
                        OutlinedButton(onClick = { ask = Ask.RESET }) {
                            Text(stringResource(R.string.equaliser_reset))
                        }
                    }
                    OutlinedButton(onClick = openPhones) { Text(stringResource(R.string.equaliser_phone_open)) }
                    if (choice.on) {
                        Text(
                            stringResource(R.string.equaliser_phone_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            // Outside the scrolling part, so it is at hand while any slider is being set.
            if (bands != null && choice.on) Compare(Modifier.padding(horizontal = side))
        }
    }

    when (ask) {
        Ask.SAVE -> SaveDialog(choice, onDismiss = { ask = null }) { save(choice.savePreset(it)); ask = null }
        Ask.RESET -> Confirm(
            title = stringResource(R.string.equaliser_reset_title),
            body = stringResource(R.string.equaliser_reset_body),
            confirm = stringResource(R.string.equaliser_reset_confirm),
            onDismiss = { ask = null },
        ) { save(choice.reset()); ask = null }
        null -> {}
    }
    deleting?.let { name ->
        Confirm(
            title = stringResource(R.string.equaliser_delete_title),
            body = stringResource(R.string.equaliser_delete_body, name),
            confirm = stringResource(R.string.equaliser_delete_confirm),
            onDismiss = { deleting = null },
        ) { save(choice.deletePreset(name)); deleting = null }
    }
}

/** A card holding one kind of setting. */
@Composable
private fun Group(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(Modifier.padding(vertical = if (title == null) 4.dp else 12.dp)) {
            if (title != null) {
                Text(
                    title,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = Modifier.padding(horizontal = 16.dp).padding(bottom = 4.dp).semantics { heading() },
                )
            }
            content()
        }
    }
}

@Composable
private fun SavedPresets(
    choice: EqualiserChoice,
    save: (EqualiserChoice) -> Unit,
    onSave: () -> Unit,
    onDelete: (String) -> Unit,
) {
    Group(stringResource(R.string.equaliser_saved)) {
        Note(stringResource(R.string.equaliser_saved_note))
        if (choice.userPresets.isEmpty()) Note(stringResource(R.string.equaliser_saved_none))
        Column(Modifier.selectableGroup()) {
            choice.userPresets.forEach { preset ->
                SavedRow(
                    preset,
                    selected = choice.preset == EqualiserPreset.CUSTOM && choice.custom == preset.curve,
                    onUse = { save(choice.usePreset(preset.name)) },
                    onDelete = { onDelete(preset.name) },
                )
            }
        }
        OutlinedButton(onClick = onSave, modifier = Modifier.padding(horizontal = 16.dp)) {
            Text(stringResource(R.string.equaliser_save))
        }
    }
}

@Composable
private fun SavedRow(preset: UserPreset, selected: Boolean, onUse: () -> Unit, onDelete: () -> Unit) {
    val color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(end = 4.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .weight(1f)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onUse)
                .heightIn(min = 48.dp)
                .padding(horizontal = 16.dp, vertical = 8.dp),
        ) {
            Text(preset.name, style = MaterialTheme.typography.bodyLarge, color = color, modifier = Modifier.weight(1f))
            if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = color)
        }
        IconButton(onClick = onDelete) {
            Icon(
                Icons.Rounded.Delete,
                contentDescription = stringResource(R.string.equaliser_delete, preset.name),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

/** The app's own bass lift, punch and treble. [applies] is false for a file libmpv plays. */
@Composable
private fun BassAndTreble(choice: EqualiserChoice, applies: Boolean, save: (EqualiserChoice) -> Unit) {
    val enabled = choice.on && applies
    Group(stringResource(R.string.equaliser_group_bass)) {
        DecibelSlider(
            stringResource(R.string.equaliser_bass),
            (choice.bassDb * 100).roundToInt(),
            millibels(EqualiserChoice.BASS_DB),
            enabled,
        ) { save(choice.copy(bassDb = it / 100f)) }
        if (enabled && choice.bassDb > BASS_WARNING_DB) {
            Note(
                stringResource(R.string.equaliser_bass_warning),
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            )
        }
        PercentSlider(
            stringResource(R.string.equaliser_punch),
            choice.punch,
            EqualiserChoice.PUNCH,
            stepPercent = 5,
            originPercent = 0,
            enabled = enabled,
        ) { save(choice.copy(punch = it)) }
        Note(stringResource(R.string.equaliser_punch_note))
        Note(stringResource(R.string.equaliser_bass_corner))
        ChoiceChips(
            EqualiserChoice.BASS_CORNERS_HZ.map { it to cornerName(it) },
            selected = choice.bassHz,
            onSelect = { save(choice.copy(on = true, bassHz = it)) },
            wrap = true,
            enabled = applies,
        )
        DecibelSlider(
            stringResource(R.string.equaliser_treble),
            (choice.trebleDb * 100).roundToInt(),
            millibels(EqualiserChoice.TREBLE_DB),
            enabled,
        ) { save(choice.copy(trebleDb = it / 100f)) }
    }
}

private fun millibels(db: ClosedFloatingPointRange<Float>): IntRange =
    (db.start * 100).roundToInt()..(db.endInclusive * 100).roundToInt()

@Composable
private fun cornerName(hz: Int): String {
    val name = stringResource(
        when (hz) {
            EqualiserChoice.BASS_CORNERS_HZ.first() -> R.string.equaliser_corner_deep
            EqualiserChoice.BASS_CORNERS_HZ.last() -> R.string.equaliser_corner_wide
            else -> R.string.equaliser_corner_middle
        },
    )
    return "$name (${frequencyName(hz)})"
}

/** Echo, stereo width and balance: all of the app's own engine, none of libmpv's. */
@Composable
private fun SoundSpace(choice: EqualiserChoice, applies: Boolean, save: (EqualiserChoice) -> Unit) {
    val enabled = choice.on && applies
    Group(stringResource(R.string.equaliser_space)) {
        Note(stringResource(R.string.equaliser_reverb))
        ChoiceChips(
            listOf(
                EqualiserReverb.OFF to stringResource(R.string.equaliser_reverb_off),
                EqualiserReverb.ROOM to stringResource(R.string.equaliser_reverb_room),
                EqualiserReverb.HALL to stringResource(R.string.equaliser_reverb_hall),
            ),
            selected = choice.reverb,
            onSelect = {
                // A room with no strength would change nothing, which looks broken.
                val amount = if (it != EqualiserReverb.OFF && choice.reverbAmount == 0f) {
                    FIRST_REVERB_AMOUNT
                } else {
                    choice.reverbAmount
                }
                save(choice.copy(on = true, reverb = it, reverbAmount = amount))
            },
            wrap = true,
            enabled = applies,
        )
        PercentSlider(
            stringResource(R.string.equaliser_reverb_amount),
            choice.reverbAmount,
            EqualiserChoice.REVERB_AMOUNT,
            stepPercent = 5,
            originPercent = 0,
            enabled = enabled && choice.reverb != EqualiserReverb.OFF,
        ) { save(choice.copy(reverbAmount = it)) }
        PercentSlider(
            stringResource(R.string.equaliser_width),
            choice.width,
            EqualiserChoice.WIDTH,
            stepPercent = 10,
            originPercent = 100,
            enabled = enabled,
        ) { save(choice.copy(width = it)) }
        Note(stringResource(R.string.equaliser_width_note))
        val balance = (choice.balance * 100).roundToInt()
        LevelSlider(
            stringResource(R.string.equaliser_balance),
            balance,
            -100..100,
            step = 10,
            origin = 0,
            amount = when {
                balance < 0 -> stringResource(R.string.equaliser_balance_left, -balance)
                balance > 0 -> stringResource(R.string.equaliser_balance_right, balance)
                else -> stringResource(R.string.equaliser_balance_centre)
            },
            enabled = enabled,
        ) { save(choice.copy(balance = it / 100f)) }
    }
}

/**
 * Plays the sound unchanged for as long as it is held. A screen reader cannot hold, so for it one
 * press switches to the original and the next one back.
 */
@Composable
private fun Compare(modifier: Modifier) {
    val original by EqualiserStore.comparing.collectAsState()
    // Never left on: not by closing the screen, nor by leaving the app.
    LifecycleResumeEffect(Unit) { onPauseOrDispose { EqualiserStore.comparing.value = false } }
    val label = stringResource(if (original) R.string.equaliser_comparing else R.string.equaliser_compare)
    val toggle = stringResource(R.string.equaliser_compare_toggle)
    Surface(
        color = if (original) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (original) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
        shape = CircleShape,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        EqualiserStore.comparing.value = true
                        tryAwaitRelease()
                        EqualiserStore.comparing.value = false
                    },
                )
            }
            .semantics(mergeDescendants = true) {
                role = Role.Button
                onClick(toggle) {
                    EqualiserStore.comparing.value = !EqualiserStore.comparing.value
                    true
                }
            },
    ) {
        Box(Modifier.heightIn(min = 48.dp).padding(horizontal = 16.dp, vertical = 8.dp), Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
        }
    }
}

@Composable
private fun SaveDialog(choice: EqualiserChoice, onDismiss: () -> Unit, onSave: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    val replaces = choice.userPresets.any { it.name == name.trim() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.equaliser_save)) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(MAX_NAME) },
                    label = { Text(stringResource(R.string.equaliser_save_name)) },
                    supportingText = {
                        Text(
                            stringResource(
                                if (replaces) R.string.equaliser_save_exists else R.string.equaliser_saved_note,
                            ),
                        )
                    },
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                    singleLine = true,
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onSave(name) }, enabled = name.isNotBlank()) {
                Text(
                    stringResource(
                        if (replaces) R.string.equaliser_save_replace else R.string.equaliser_save_confirm,
                    ),
                )
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

@Composable
private fun Confirm(title: String, body: String, confirm: String, onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body, Modifier.verticalScroll(rememberScrollState())) },
        confirmButton = { TextButton(onClick = onConfirm) { Text(confirm) } },
        dismissButton = { TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) } },
    )
}

/** Whether the phone turned the effect down for libmpv's sound. */
@Composable
private fun refused(): Boolean {
    val equaliser = MpvHolder.equaliser() ?: return false
    val status by equaliser.status.collectAsState()
    return status == EqualiserStatus.REFUSED
}

@Composable
private fun OnOff(on: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = on, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Column(Modifier.weight(1f).padding(end = 16.dp)) {
            Text(stringResource(R.string.equaliser_use), style = MaterialTheme.typography.bodyLarge)
            Text(
                stringResource(R.string.equaliser_scope),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(checked = on, onCheckedChange = null)
    }
}

@Composable
private fun Note(text: String, modifier: Modifier = Modifier, color: Color = Color.Unspecified) = Text(
    text,
    style = MaterialTheme.typography.bodyMedium,
    color = if (color == Color.Unspecified) MaterialTheme.colorScheme.onSurfaceVariant else color,
    modifier = modifier.padding(horizontal = 16.dp, vertical = 4.dp),
)

/** A slider in whole decibels, kept in millibels. */
@Composable
private fun DecibelSlider(name: String, level: Int, range: IntRange, enabled: Boolean, onChange: (Int) -> Unit) =
    LevelSlider(
        name,
        level,
        range,
        step = STEP_MB,
        origin = 0,
        amount = stringResource(R.string.equaliser_db, decibels(level)),
        enabled = enabled,
        onChange = onChange,
    )

@Composable
private fun PercentSlider(
    name: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    stepPercent: Int,
    originPercent: Int,
    enabled: Boolean,
    onChange: (Float) -> Unit,
) {
    val percent = (value * 100).roundToInt()
    LevelSlider(
        name,
        percent,
        (range.start * 100).roundToInt()..(range.endInclusive * 100).roundToInt(),
        step = stepPercent,
        origin = originPercent,
        amount = stringResource(R.string.equaliser_percent, percent),
        enabled = enabled,
    ) { onChange(it / 100f) }
}

/**
 * One setting: its name and value on a line, the slider under them, so that a long name or a large
 * font never squeezes the slider. The line is part of what the slider says to a screen reader.
 * The track is filled from [origin], where nothing is changed.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LevelSlider(
    name: String,
    level: Int,
    range: IntRange,
    step: Int,
    origin: Int,
    amount: String,
    enabled: Boolean,
    onChange: (Int) -> Unit,
) {
    val accent = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    val base = MaterialTheme.colorScheme.outlineVariant
    val textColor = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.padding(horizontal = 16.dp)) {
        Row(Modifier.fillMaxWidth().clearAndSetSemantics {}) {
            Text(name, style = MaterialTheme.typography.labelLarge, color = textColor, modifier = Modifier.weight(1f))
            Text(
                amount,
                style = MaterialTheme.typography.labelLarge,
                color = textColor,
                modifier = Modifier.padding(start = 8.dp),
            )
        }
        Slider(
            value = level.toFloat(),
            onValueChange = { value ->
                val snapped = (value / step).roundToInt() * step
                if (snapped != level) onChange(snapped)
            },
            enabled = enabled,
            valueRange = range.first.toFloat()..range.last.toFloat(),
            steps = ((range.last - range.first) / step - 1).coerceAtLeast(0),
            modifier = Modifier.fillMaxWidth().semantics {
                contentDescription = name
                stateDescription = amount
            },
            thumb = {
                Box(Modifier.size(width = 16.dp, height = 40.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(16.dp).background(accent, CircleShape))
                }
            },
            track = {
                Canvas(Modifier.fillMaxWidth().height(12.dp)) {
                    val thick = 3.dp.toPx()
                    fun at(value: Int) = size.width * (value - range.first) / (range.last - range.first).toFloat()
                    fun bar(from: Float, to: Float, color: Color) = drawRoundRect(
                        color,
                        topLeft = Offset(minOf(from, to), (size.height - thick) / 2),
                        size = Size(abs(to - from), thick),
                        cornerRadius = CornerRadius(thick / 2),
                    )
                    bar(0f, size.width, base)
                    bar(at(origin), at(level), accent)
                    val mark = 2.dp.toPx()
                    drawRect(accent, Offset(at(origin) - mark / 2, 0f), Size(mark, size.height))
                }
            },
        )
    }
}

@Composable
private fun presetName(preset: EqualiserPreset): String = stringResource(
    when (preset) {
        EqualiserPreset.FLAT -> R.string.equaliser_preset_flat
        EqualiserPreset.BASS -> R.string.equaliser_preset_bass
        EqualiserPreset.TREBLE -> R.string.equaliser_preset_treble
        EqualiserPreset.VOICE -> R.string.equaliser_preset_voice
        EqualiserPreset.ROCK -> R.string.equaliser_preset_rock
        EqualiserPreset.CUSTOM -> R.string.equaliser_preset_custom
    },
)

@Composable
private fun frequencyName(hz: Int): String =
    if (hz < 1_000) stringResource(R.string.equaliser_hz, hz.toString())
    else stringResource(R.string.equaliser_khz, kilohertz(hz))

/** "3.6", and "14" rather than "14.0". */
internal fun kilohertz(hz: Int): String = String.format(Locale.US, "%.1f", hz / 1_000f).removeSuffix(".0")

/** "+3", "-2", "0"; a tenth only where a curve falls between two steps. */
internal fun decibels(millibels: Int): String {
    val text = String.format(Locale.US, "%+.1f", millibels / 100f).removeSuffix(".0")
    return if (text == "+0" || text == "-0") "0" else text
}
