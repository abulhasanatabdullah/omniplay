package com.abdullah.omniplay.ui

import android.content.Context
import android.media.AudioManager
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.abdullah.omniplay.R
import com.abdullah.omniplay.data.EqualiserBands
import com.abdullah.omniplay.data.EqualiserChoice
import com.abdullah.omniplay.data.EqualiserPreset
import com.abdullah.omniplay.data.EqualiserStore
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

/** [bands] is null when the phone offers none. */
private data class Offer(val bands: EqualiserBands?)

/** What the phone answered. It does not change while the app runs, so it is asked once. */
private var knownBands: EqualiserBands? = null

private suspend fun askPhone(context: Context): EqualiserBands? = knownBands ?: withContext(Dispatchers.IO) {
    // Asked on a session of its own: nothing plays there, so the question is never heard.
    val session = context.getSystemService(AudioManager::class.java).generateAudioSessionId()
    SessionEqualiser.bandsOfPhone(session)
}.also { knownBands = it }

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
    val side = centredListSpace()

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
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = side)
                    .padding(vertical = 8.dp),
            ) {
                // The engine's own bands for Media3. libmpv has the phone's: nothing until it has
                // answered, which takes a moment only.
                val asked = offer
                val bands = if (libmpv) asked?.bands else ENGINE_BANDS
                if (bands != null) {
                    OnOff(choice.on) { EqualiserStore.save(context, choice.copy(on = it)) }
                    if (libmpv && refused()) {
                        Note(stringResource(R.string.equaliser_refused), MaterialTheme.colorScheme.error)
                    }
                    Column {
                        Heading(stringResource(R.string.equaliser_presets))
                        ChoiceChips(
                            EqualiserPreset.entries.map { it to presetName(it) },
                            selected = choice.preset,
                            onSelect = { EqualiserStore.save(context, choice.copy(on = true, preset = it)) },
                            wrap = true,
                        )
                    }
                    Column {
                        Heading(stringResource(R.string.equaliser_bands))
                        levelsFor(choice.curve, bands).forEachIndexed { index, level ->
                            LevelSlider(
                                frequencyName(bands.centresHz[index]),
                                level,
                                bands.minMb,
                                bands.maxMb,
                                enabled = choice.on,
                            ) { EqualiserStore.save(context, choice.withBand(bands, index, it)) }
                        }
                    }
                    Bass(choice, applies = !libmpv) { EqualiserStore.save(context, it) }
                } else if (asked != null) {
                    Note(stringResource(R.string.equaliser_none), MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                ) {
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
        }
    }
}

/** The app's own bass lift and where it ends. [applies] is false for a file libmpv plays. */
@Composable
private fun Bass(choice: EqualiserChoice, applies: Boolean, save: (EqualiserChoice) -> Unit) {
    Column {
        Heading(stringResource(R.string.equaliser_bass))
        if (!applies) Note(stringResource(R.string.equaliser_bass_not_here), MaterialTheme.colorScheme.onSurfaceVariant)
        LevelSlider(
            stringResource(R.string.equaliser_bass),
            (choice.bassDb * 100).roundToInt(),
            (EqualiserChoice.BASS_DB.start * 100).toInt(),
            (EqualiserChoice.BASS_DB.endInclusive * 100).toInt(),
            enabled = choice.on && applies,
        ) { save(choice.copy(bassDb = it / 100f)) }
        Text(
            stringResource(R.string.equaliser_bass_corner),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp),
        )
        ChoiceChips(
            EqualiserChoice.BASS_CORNERS_HZ.map { it to frequencyName(it) },
            selected = choice.bassHz,
            onSelect = { save(choice.copy(bassHz = it)) },
            wrap = true,
        )
    }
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
private fun Heading(text: String) = Text(
    text,
    style = MaterialTheme.typography.titleSmall,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = Modifier.padding(horizontal = 16.dp).semantics { heading() },
)

@Composable
private fun Note(text: String, color: Color) = Text(
    text,
    style = MaterialTheme.typography.bodyMedium,
    color = color,
    modifier = Modifier.padding(horizontal = 16.dp),
)

/**
 * One band, or the bass. The sliders lie down, one under the other, so that any number of them fits
 * a narrow or a low screen; the names beside a slider are part of what it says to a screen reader.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LevelSlider(
    name: String,
    level: Int,
    minMb: Int,
    maxMb: Int,
    enabled: Boolean,
    onChange: (Int) -> Unit,
) {
    val amount = stringResource(R.string.equaliser_db, decibels(level))
    val accent = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline
    val base = MaterialTheme.colorScheme.outlineVariant
    val textColor = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(horizontal = 16.dp)) {
        Text(
            name,
            style = MaterialTheme.typography.labelLarge,
            color = textColor,
            modifier = Modifier.widthIn(min = 64.dp).clearAndSetSemantics {},
        )
        Slider(
            value = level.toFloat(),
            onValueChange = { value ->
                val snapped = (value / STEP_MB).roundToInt() * STEP_MB
                if (snapped != level) onChange(snapped)
            },
            enabled = enabled,
            valueRange = minMb.toFloat()..maxMb.toFloat(),
            steps = ((maxMb - minMb) / STEP_MB - 1).coerceAtLeast(0),
            modifier = Modifier.weight(1f).padding(horizontal = 8.dp).semantics {
                contentDescription = name
                stateDescription = amount
            },
            thumb = {
                Box(Modifier.size(width = 16.dp, height = 40.dp), contentAlignment = Alignment.Center) {
                    Box(Modifier.size(16.dp).background(accent, CircleShape))
                }
            },
            // Filled from the middle, where nothing is changed, not from the left end.
            track = {
                Canvas(Modifier.fillMaxWidth().height(12.dp)) {
                    val thick = 3.dp.toPx()
                    fun at(millibels: Int) =
                        size.width * (millibels - minMb) / (maxMb - minMb).toFloat()
                    fun bar(from: Float, to: Float, color: Color) = drawRoundRect(
                        color,
                        topLeft = Offset(minOf(from, to), (size.height - thick) / 2),
                        size = Size(abs(to - from), thick),
                        cornerRadius = CornerRadius(thick / 2),
                    )
                    bar(0f, size.width, base)
                    bar(at(0), at(level), accent)
                    val mark = 2.dp.toPx()
                    drawRect(accent, Offset(at(0) - mark / 2, 0f), Size(mark, size.height))
                }
            },
        )
        Text(
            amount,
            style = MaterialTheme.typography.labelLarge,
            color = textColor,
            textAlign = TextAlign.End,
            modifier = Modifier.widthIn(min = 56.dp).clearAndSetSemantics {},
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
