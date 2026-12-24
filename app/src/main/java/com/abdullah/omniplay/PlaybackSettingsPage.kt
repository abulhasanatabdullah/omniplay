package com.abdullah.omniplay

import androidx.annotation.StringRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.abdullah.omniplay.data.PlaybackPrefs
import com.abdullah.omniplay.data.PlaybackPrefsStore
import com.abdullah.omniplay.data.SidecarSubtitles
import java.text.Collator
import java.util.Locale
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/** How every new video starts: its languages and its speed. */
@Composable
internal fun PlaybackSettingsPage() {
    val context = LocalContext.current
    val prefs by PlaybackPrefsStore.state(context).collectAsState()
    fun save(new: PlaybackPrefs) = PlaybackPrefsStore.save(context, new)

    LanguageRow(Icons.Rounded.Audiotrack, R.string.playback_audio_language, prefs.audioLanguage) {
        save(prefs.copy(audioLanguage = it))
    }
    LanguageRow(Icons.Rounded.Subtitles, R.string.playback_subtitle_language, prefs.subtitleLanguage) {
        save(prefs.copy(subtitleLanguage = it))
        // It also decides between several subtitle files next to one video. Not tied to this page,
        // which may be gone before it is done.
        CoroutineScope(Dispatchers.IO).launch { SidecarSubtitles.rematch(context.applicationContext) }
    }
    Text(
        stringResource(R.string.playback_languages_note),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
    )
    SwitchRow(
        Icons.Rounded.Speed,
        R.string.playback_remember_speed,
        stringResource(R.string.playback_remember_speed_summary),
        prefs.rememberSpeed,
    ) { save(prefs.withRememberSpeed(it)) }
}

@Composable
private fun LanguageRow(icon: ImageVector, @StringRes title: Int, selected: String?, onSelect: (String?) -> Unit) {
    var choosing by rememberSaveable { mutableStateOf(false) }
    val locale = LocalConfiguration.current.locales[0]
    val notSet = stringResource(R.string.playback_language_not_set)

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .clickable { choosing = true }
            .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
        IconTile(icon)
        Column(Modifier.padding(horizontal = 16.dp)) {
            Text(stringResource(title), style = MaterialTheme.typography.bodyLarge)
            Text(
                selected?.let { languageName(it, locale) } ?: notSet,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (choosing) {
        LanguageDialog(title, selected, locale, notSet, onDismiss = { choosing = false }) {
            choosing = false
            if (it != selected) onSelect(it)
        }
    }
}

@Composable
private fun LanguageDialog(
    @StringRes title: Int,
    selected: String?,
    locale: Locale,
    notSet: String,
    onDismiss: () -> Unit,
    onSelect: (String?) -> Unit,
) {
    val languages = remember(locale) {
        PlaybackPrefs.LANGUAGES.map { it to languageName(it, locale) }
            .sortedWith(compareBy(Collator.getInstance(locale)) { it.second })
    }
    val list = rememberLazyListState(languages.indexOfFirst { it.first == selected }.coerceAtLeast(0))
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(title)) },
        text = {
            Column(Modifier.selectableGroup()) {
                // Above the list, which opens at the language chosen, so that it is always in sight.
                LanguageOption(notSet, selected == null) { onSelect(null) }
                LazyColumn(state = list, modifier = Modifier.weight(1f, fill = false)) {
                    items(languages) { (code, name) ->
                        LanguageOption(name, code == selected) { onSelect(code) }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(android.R.string.cancel)) }
        },
    )
}

@Composable
private fun LanguageOption(name: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .selectable(selected, role = Role.RadioButton, onClick = onClick)
            .padding(vertical = 12.dp),
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 16.dp))
    }
}

private fun languageName(code: String, locale: Locale): String =
    Locale(code).getDisplayLanguage(locale).replaceFirstChar { it.titlecase(locale) }
