package com.abdullah.omniplay.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.util.UnstableApi
import com.abdullah.omniplay.data.PlaybackPrefsStore
import com.abdullah.omniplay.data.trackLanguageCodes

/** The languages set in the settings; null where none is. */
data class PreferredLanguages(val audio: String? = null, val text: String? = null) {

    /**
     * What to look for in a file. A subtitle file that comes with the video, picked by hand or found
     * next to it, is shown whatever language the tracks inside the video have.
     */
    fun forFile(hasSubtitleFile: Boolean) = if (hasSubtitleFile) copy(text = null) else this
}

/** The preferred languages for the file [id]; none for a song. */
internal fun preferredLanguages(context: Context, id: Long): PreferredLanguages {
    if (PlaybackController.isSong(id)) return PreferredLanguages()
    val prefs = PlaybackPrefsStore.get(context)
    return PreferredLanguages(prefs.audioLanguage, prefs.subtitleLanguage)
}

/**
 * Keeps the shared player's track selection in line with the preferred languages.
 *
 * With a language set, a new file starts without the tracks picked by hand (or subtitles turned
 * off) in the one before it. With none set nothing is touched, and those carry over as before.
 */
@OptIn(UnstableApi::class)
internal class PreferredTracks(
    private val player: Player,
    private val languagesFor: (Long) -> PreferredLanguages,
) {
    /** Before any language was set, to go back to when it is no longer. */
    private val original = player.trackSelectionParameters
    private var audioSet = false
    private var textSet = false

    private var file: Uri? = null

    /** The audio track picked by hand for [file]: which audio group, and which track in it. */
    private var pickedAudio: Pair<Int, Int>? = null

    /** The user opened [item], even if it is the file that was playing. */
    fun opened(item: MediaItem) = apply(item, newFile = true)

    /** The player is on [item] now, which may be the same file with a subtitle added to it. */
    fun movedTo(item: MediaItem?) {
        if (item != null) apply(item, newFile = item.localConfiguration?.uri != file)
    }

    fun audioPicked(group: Tracks.Group, track: Int) {
        pickedAudio = audioGroups(player.currentTracks).indexOf(group) to track
    }

    /**
     * Adding a subtitle file to a video renames its tracks, and the pick no longer fits any of them.
     * Without a preferred language the player's own choice stands then, as it always did.
     */
    fun tracksChanged(tracks: Tracks) {
        val (group, track) = pickedAudio?.takeIf { audioSet } ?: return
        val groups = audioGroups(tracks)
        val overrides = player.trackSelectionParameters.overrides
        if (groups.any { it.mediaTrackGroup in overrides }) return
        val again = groups.getOrNull(group)?.takeIf { track < it.length } ?: return
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setOverrideForType(TrackSelectionOverride(again.mediaTrackGroup, track))
            .build()
    }

    private fun audioGroups(tracks: Tracks) = tracks.groups.filter { it.type == C.TRACK_TYPE_AUDIO }

    private fun apply(item: MediaItem, newFile: Boolean) {
        file = item.localConfiguration?.uri
        if (newFile) pickedAudio = null
        val wanted = languagesFor(item.mediaId.toLongOrNull() ?: -1L)
        val here = wanted.forFile(!item.localConfiguration?.subtitleConfigurations.isNullOrEmpty())
        val builder = player.trackSelectionParameters.buildUpon()

        if (here.audio != null) {
            builder.setPreferredAudioLanguage(here.audio)
        } else if (audioSet) {
            builder.setPreferredAudioLanguages(*original.preferredAudioLanguages.toTypedArray())
        }
        audioSet = here.audio != null
        if (newFile && wanted.audio != null) builder.clearOverridesOfType(C.TRACK_TYPE_AUDIO)

        if (here.text != null) {
            builder.setPreferredTextLanguage(here.text)
        } else if (textSet) {
            if (original.usePreferredTextLanguagesAndRoleFlagsFromCaptioningManager) {
                builder.setPreferredTextLanguageAndRoleFlagsToCaptioningManagerSettings()
            } else {
                builder.setPreferredTextLanguages(*original.preferredTextLanguages.toTypedArray())
            }
        }
        textSet = here.text != null
        if (newFile && wanted.text != null) {
            builder.clearOverridesOfType(C.TRACK_TYPE_TEXT).setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
        }

        player.trackSelectionParameters = builder.build()
    }
}

/** The preferred languages for libmpv, whose lists match the codes in a file as they stand. */
internal fun mpvLanguageList(language: String?): String =
    language?.let { trackLanguageCodes(it).joinToString(",") }.orEmpty()

/**
 * The tracks a file starts with, as options for libmpv's `loadfile`; it would otherwise carry those
 * picked by hand from file to file. Null with no language set, where that is left as it was.
 */
internal fun mpvTrackOptions(wanted: PreferredLanguages, pickedAudio: String?, pickedText: String?): String? =
    listOfNotNull(
        wanted.audio?.let { "aid=${pickedAudio ?: "auto"}" },
        wanted.text?.let { "sid=${pickedText ?: "auto"}" },
    ).joinToString(",").ifEmpty { null }
