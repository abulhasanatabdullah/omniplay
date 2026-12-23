package com.abdullah.omniplay

import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.text.Cue
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.SubtitleView
import com.abdullah.omniplay.data.HiddenFolders
import com.abdullah.omniplay.data.SubtitleStyle
import com.abdullah.omniplay.data.SubtitleStyleStore
import com.abdullah.omniplay.data.ThemeMode
import com.abdullah.omniplay.data.ThemeStore
import com.abdullah.omniplay.player.applyStyle
import com.abdullah.omniplay.ui.theme.OmniPlayTheme

/** App settings: how subtitles look, and which folders are hidden from the library. */
class SettingsActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            OmniPlayTheme {
                SettingsScreen(onBack = { finish() })
            }
        }
    }
}

private val TEXT_COLORS = listOf(
    0xFFFFFFFF.toInt(), // white
    0xFFFFEB3B.toInt(), // yellow
    0xFF69F0AE.toInt(), // green
    0xFF40C4FF.toInt(), // cyan
)

private val BACKGROUND_COLORS = listOf(
    0x00000000, // none
    0x99000000.toInt(), // translucent black
    0xFF000000.toInt(), // black
    0xFFFFFFFF.toInt(), // white
)

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreen(onBack: () -> Unit) {
    val context = LocalContext.current
    var style by remember { mutableStateOf(SubtitleStyleStore.get(context)) }

    fun update(new: SubtitleStyle) {
        style = new
        SubtitleStyleStore.save(context, new)
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.settings_title)) },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                    }
                },
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            AppearanceSection()

            Text(
                stringResource(R.string.settings_subtitles),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )

            Preview(style)

            Column {
                Text(
                    stringResource(R.string.settings_size, style.sizePercent),
                    style = MaterialTheme.typography.bodyLarge,
                )
                Slider(
                    value = style.sizePercent.toFloat(),
                    onValueChange = { update(style.copy(sizePercent = (it / 10).toInt() * 10)) },
                    valueRange = SubtitleStyle.MIN_SIZE_PERCENT.toFloat()..SubtitleStyle.MAX_SIZE_PERCENT.toFloat(),
                    steps = (SubtitleStyle.MAX_SIZE_PERCENT - SubtitleStyle.MIN_SIZE_PERCENT) / 10 - 1,
                )
            }

            ColorRow(
                label = stringResource(R.string.settings_text_color),
                colors = TEXT_COLORS,
                selected = style.textColor,
                onSelect = { update(style.copy(textColor = it)) },
            )
            ColorRow(
                label = stringResource(R.string.settings_background_color),
                colors = BACKGROUND_COLORS,
                selected = style.backgroundColor,
                onSelect = { update(style.copy(backgroundColor = it)) },
            )

            TextButton(onClick = { update(SubtitleStyle()) }) {
                Text(stringResource(R.string.settings_reset))
            }

            HiddenFoldersSection()

            Text(
                stringResource(R.string.settings_about),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                stringResource(R.string.about_title),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { context.startActivity(Intent(context, AboutActivity::class.java)) }
                    .padding(vertical = 12.dp),
            )
        }
    }
}

/** Theme, and on Android 12+ whether to take colours from the wallpaper. */
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppearanceSection() {
    val context = LocalContext.current
    val choice by ThemeStore.state(context).collectAsState()

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            stringResource(R.string.settings_appearance),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(
                ThemeMode.DARK to R.string.settings_theme_dark,
                ThemeMode.LIGHT to R.string.settings_theme_light,
                ThemeMode.SYSTEM to R.string.settings_theme_system,
            ).forEach { (mode, label) ->
                FilterChip(
                    selected = choice.mode == mode,
                    onClick = { ThemeStore.save(context, choice.copy(mode = mode)) },
                    label = { Text(stringResource(label)) },
                )
            }
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(
                        value = choice.wallpaperColors,
                        role = Role.Switch,
                        onValueChange = { ThemeStore.save(context, choice.copy(wallpaperColors = it)) },
                    )
                    .padding(vertical = 8.dp),
            ) {
                Text(
                    stringResource(R.string.settings_wallpaper_colors),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.weight(1f),
                )
                Switch(checked = choice.wallpaperColors, onCheckedChange = null)
            }
        }
    }
}

/** Folders hidden from the library, each with a way to bring it back. */
@Composable
private fun HiddenFoldersSection() {
    val context = LocalContext.current
    val hidden by HiddenFolders.state(context).collectAsState()
    val entries = remember(hidden) { hidden.entries.sortedBy { it.value.lowercase() } }

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(
            stringResource(R.string.settings_hidden_folders),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        if (entries.isEmpty()) {
            Text(
                stringResource(R.string.settings_hidden_folders_empty),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp),
            )
        }
        entries.forEach { (key, name) ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    Icons.Rounded.FolderOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    name,
                    style = MaterialTheme.typography.bodyLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(horizontal = 12.dp),
                )
                TextButton(onClick = { HiddenFolders.show(context, key) }) {
                    Text(stringResource(R.string.settings_show_folder))
                }
            }
        }
    }
}

@OptIn(markerClass = [UnstableApi::class])
/** A real [SubtitleView], so the sample looks exactly like it will over a video. */
@Composable
private fun Preview(style: SubtitleStyle) {
    val sample = stringResource(R.string.settings_preview_text)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
            .background(Color(0xFF2B3A4A), RoundedCornerShape(12.dp)),
    ) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { ctx -> SubtitleView(ctx) },
            update = { view ->
                view.applyStyle(style)
                view.setCues(listOf(Cue.Builder().setText(sample).build()))
            },
        )
    }
}

@Composable
private fun ColorRow(label: String, colors: List<Int>, selected: Int, onSelect: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            colors.forEach { argb ->
                val isSelected = argb == selected
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clickable { onSelect(argb) }
                        .border(
                            BorderStroke(
                                if (isSelected) 3.dp else 1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            ),
                            CircleShape,
                        )
                        .padding(5.dp)
                        // A "no background" swatch is fully transparent; the checkerboard stand-in
                        // is a plain dark fill with a slash-free outline, labelled by the check.
                        .background(Color(if (argb ushr 24 == 0) 0xFF555555.toInt() else argb), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) {
                        val tint = if (argb ushr 24 == 0 || argb == 0xFF000000.toInt() || argb == 0x99000000.toInt()) Color.White else Color.Black
                        Icon(Icons.Rounded.Check, contentDescription = null, tint = tint)
                    }
                }
            }
        }
    }
}
