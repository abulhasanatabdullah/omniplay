package com.abdullah.omniplay

import com.abdullah.omniplay.ui.ClearHistoryDialog
import com.abdullah.omniplay.data.History
import androidx.compose.material3.OutlinedButton
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import android.net.Uri
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.annotation.OptIn
import androidx.annotation.StringRes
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
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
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
import com.abdullah.omniplay.ui.ChoiceChips
import com.abdullah.omniplay.ui.centredListSpace
import com.abdullah.omniplay.ui.theme.OmniPlayTheme

/** The pages of the settings; [ROOT] is the list of the others. */
enum class SettingsPage(@StringRes val title: Int) {
    ROOT(R.string.settings_title),
    PLAYBACK(R.string.settings_playback),
    GESTURES(R.string.settings_gestures),
    SUBTITLES(R.string.settings_subtitles),
    LIBRARY(R.string.settings_library),
    APPEARANCE(R.string.settings_appearance),
    PRIVACY(R.string.settings_privacy),
}

/** App settings: how videos start, what the gestures do, how subtitles look, which folders are hidden, the theme and what is stored. */
class SettingsActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val start = SettingsPage.entries.firstOrNull { it.name == intent.getStringExtra(EXTRA_PAGE) }
            ?: SettingsPage.ROOT
        setContent {
            OmniPlayTheme {
                SettingsScreen(start, onExit = { finish() })
            }
        }
    }

    companion object {
        /** A [SettingsPage] name to open on, instead of the list. */
        const val EXTRA_PAGE = "page"
    }
}

/** Opened in the browser; the app has no internet permission and never reads it itself. */
private const val RELEASES_URL = "https://github.com/abulhasanatabdullah/omniplay-releases/releases/latest"

// Swatches and chips carry their names, for TalkBack as much as for the eye.
private val TEXT_COLORS = listOf(
    0xFFFFFFFF.toInt() to R.string.color_white,
    0xFFFFEB3B.toInt() to R.string.color_yellow,
    0xFF69F0AE.toInt() to R.string.color_green,
    0xFF40C4FF.toInt() to R.string.color_cyan,
)

private val BACKGROUND_COLORS = listOf(
    0x00000000 to R.string.background_none,
    0x99000000.toInt() to R.string.background_shade,
    0xFF000000.toInt() to R.string.background_black,
    0xFFFFFFFF.toInt() to R.string.background_white,
)

@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SettingsScreen(start: SettingsPage, onExit: () -> Unit) {
    var page by rememberSaveable { mutableStateOf(start) }
    fun back() {
        if (page == SettingsPage.ROOT) onExit() else page = SettingsPage.ROOT
    }
    BackHandler(enabled = page != SettingsPage.ROOT) { page = SettingsPage.ROOT }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(stringResource(page.title)) },
                navigationIcon = {
                    IconButton(onClick = ::back) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = stringResource(R.string.player_back))
                    }
                },
            )
        },
    ) { padding ->
        // Each page starts at its own top.
        key(page) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .verticalScroll(rememberScrollState())
                    // Inside the scrolling part, so a thumb at the edge of a tablet still scrolls it.
                    .padding(horizontal = centredListSpace(), vertical = 8.dp),
            ) {
                when (page) {
                    SettingsPage.ROOT -> RootPage { page = it }
                    SettingsPage.PLAYBACK -> PlaybackSettingsPage()
                    SettingsPage.GESTURES -> GestureSettingsPage()
                    SettingsPage.SUBTITLES -> SubtitlePage()
                    SettingsPage.LIBRARY -> HiddenFoldersSection()
                    SettingsPage.APPEARANCE -> AppearanceSection()
                    SettingsPage.PRIVACY -> PrivacyPage()
                }
            }
        }
    }
}

@Composable
private fun RootPage(onOpen: (SettingsPage) -> Unit) {
    val context = LocalContext.current
    CategoryRow(Icons.Rounded.PlayCircle, R.string.settings_playback, stringResource(R.string.settings_playback_summary)) {
        onOpen(SettingsPage.PLAYBACK)
    }
    CategoryRow(Icons.Rounded.TouchApp, R.string.settings_gestures, stringResource(R.string.settings_gestures_summary)) {
        onOpen(SettingsPage.GESTURES)
    }
    CategoryRow(Icons.Rounded.Subtitles, R.string.settings_subtitles, stringResource(R.string.settings_subtitles_summary)) {
        onOpen(SettingsPage.SUBTITLES)
    }
    CategoryRow(Icons.Rounded.Folder, R.string.settings_library, stringResource(R.string.settings_hidden_folders)) {
        onOpen(SettingsPage.LIBRARY)
    }
    CategoryRow(Icons.Rounded.LightMode, R.string.settings_appearance, stringResource(R.string.settings_appearance_summary)) {
        onOpen(SettingsPage.APPEARANCE)
    }
    CategoryRow(Icons.Rounded.Shield, R.string.settings_privacy, stringResource(R.string.settings_privacy_summary)) {
        onOpen(SettingsPage.PRIVACY)
    }
    CategoryRow(Icons.Rounded.Info, R.string.about_title, stringResource(R.string.about_version, BuildConfig.VERSION_NAME)) {
        context.startActivity(Intent(context, AboutActivity::class.java))
    }
    CategoryRow(
        Icons.Rounded.SystemUpdate,
        R.string.settings_check_updates,
        stringResource(R.string.settings_check_updates_summary, BuildConfig.VERSION_NAME),
        trailing = Icons.AutoMirrored.Rounded.OpenInNew,
    ) {
        openReleasesPage(context)
    }
}

private fun openReleasesPage(context: Context) {
    try {
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(RELEASES_URL)))
    } catch (_: ActivityNotFoundException) {
        Toast.makeText(context, R.string.no_app_for_link, Toast.LENGTH_LONG).show()
    }
}

@Composable
private fun CategoryRow(
    icon: ImageVector,
    @StringRes title: Int,
    summary: String,
    trailing: ImageVector = Icons.Rounded.ChevronRight,
    onClick: () -> Unit,
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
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
        Icon(trailing, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
internal fun IconTile(icon: ImageVector) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(44.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh, RoundedCornerShape(12.dp)),
    ) {
        Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
    }
}

@Composable
private fun SubtitlePage() {
    val context = LocalContext.current
    var style by remember { mutableStateOf(SubtitleStyleStore.get(context)) }

    fun update(new: SubtitleStyle) {
        style = new
        SubtitleStyleStore.save(context, new)
    }

    Column(
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = Modifier.padding(horizontal = 16.dp),
    ) {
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
                // Still snaps to tens; the dots only cluttered the track.
                colors = SliderDefaults.colors(activeTickColor = Color.Transparent, inactiveTickColor = Color.Transparent),
            )
        }

        ColorRow(
            label = stringResource(R.string.settings_text_color),
            colors = TEXT_COLORS,
            selected = style.textColor,
            onSelect = { update(style.copy(textColor = it)) },
        )

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.settings_background_color), style = MaterialTheme.typography.bodyLarge)
            ChoiceChips(
                BACKGROUND_COLORS.map { (argb, name) -> argb to stringResource(name) },
                selected = style.backgroundColor,
                onSelect = { update(style.copy(backgroundColor = it)) },
                horizontalPadding = 0.dp,
            )
        }

        TextButton(onClick = { update(SubtitleStyle()) }) {
            Text(stringResource(R.string.settings_reset))
        }
    }
}

/** What the app keeps and what it cannot do. Every line here has to stay true. */
@Composable
private fun PrivacyPage() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(32.dp),
    ) {
        IconTile(Icons.Rounded.Shield)
        Text(
            stringResource(R.string.privacy_title),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.semantics { heading() },
        )
        Text(
            stringResource(R.string.privacy_body),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        HistorySettings()
    }
}

@Composable
private fun HistorySettings() {
    val context = LocalContext.current
    val history = remember { History.get(context) }
    val on by history.enabled.collectAsState()
    var clearing by rememberSaveable { mutableStateOf(false) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = on, role = Role.Switch, onValueChange = history::setEnabled)
            .padding(vertical = 8.dp),
    ) {
        Text(
            stringResource(R.string.history_keep),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.weight(1f),
        )
        Switch(checked = on, onCheckedChange = null)
    }
    OutlinedButton(onClick = { clearing = true }) { Text(stringResource(R.string.history_clear)) }
    if (clearing) {
        ClearHistoryDialog(onDismiss = { clearing = false }, onClear = { clearing = false; history.clear() })
    }
}

/** Theme, and on Android 12+ whether to take colours from the wallpaper. */
@kotlin.OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AppearanceSection() {
    val context = LocalContext.current
    val choice by ThemeStore.state(context).collectAsState()

    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.padding(horizontal = 16.dp),
    ) {
        Text(
            stringResource(R.string.settings_theme),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.primary,
        )
        ChoiceChips(
            listOf(
                ThemeMode.DARK to stringResource(R.string.settings_theme_dark),
                ThemeMode.LIGHT to stringResource(R.string.settings_theme_light),
                ThemeMode.SYSTEM to stringResource(R.string.settings_theme_system),
            ),
            selected = choice.mode,
            onSelect = { ThemeStore.save(context, choice.copy(mode = it)) },
            horizontalPadding = 0.dp,
        )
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

    Column(
        verticalArrangement = Arrangement.spacedBy(4.dp),
        modifier = Modifier.padding(horizontal = 16.dp),
    ) {
        Text(
            stringResource(R.string.settings_hidden_folders),
            style = MaterialTheme.typography.titleMedium,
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
                IconTile(Icons.Rounded.FolderOff)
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
private fun ColorRow(label: String, colors: List<Pair<Int, Int>>, selected: Int, onSelect: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.bodyLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            colors.forEach { (argb, name) ->
                val isSelected = argb == selected
                val description = stringResource(name)
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .selectable(selected = isSelected, role = Role.RadioButton, onClick = { onSelect(argb) })
                        .semantics { contentDescription = description }
                        .border(
                            BorderStroke(
                                if (isSelected) 3.dp else 1.dp,
                                if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline,
                            ),
                            CircleShape,
                        )
                        .padding(5.dp)
                        .background(Color(argb), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    if (isSelected) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.Black)
                }
            }
        }
    }
}
