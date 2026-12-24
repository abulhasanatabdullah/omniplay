package com.abdullah.omniplay.data

import android.content.Context
import androidx.core.content.edit
import java.util.Locale
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * How every new video starts. Languages are two-letter codes; null means not set, and the player
 * then chooses as it would without this setting. None of this is for songs.
 */
data class PlaybackPrefs(
    val audioLanguage: String? = null,
    val subtitleLanguage: String? = null,
    val rememberSpeed: Boolean = false,
    /** The last speed picked while [rememberSpeed] was on. */
    val speed: Float = NORMAL_SPEED,
) {
    /** The speed a new video starts at, or null to leave the player's speed alone. */
    val startSpeed: Float? get() = speed.takeIf { rememberSpeed }

    /** Turned off, the speed is forgotten, so turning it on again starts from normal. */
    fun withRememberSpeed(on: Boolean) = copy(rememberSpeed = on, speed = if (on) speed else NORMAL_SPEED)

    fun withPickedSpeed(picked: Float) = if (rememberSpeed) copy(speed = speedFrom(picked)) else this

    companion object {
        const val NORMAL_SPEED = 1f

        /** Offered in the settings. The codes are the current ones (`he` and `id`, not `iw` and `in`). */
        val LANGUAGES = listOf(
            "ar", "as", "bn", "cs", "da", "de", "el", "en", "es", "fa", "fi", "fr", "gu", "he", "hi", "hu",
            "id", "it", "ja", "kn", "ko", "ml", "mr", "ms", "ne", "nl", "no", "pa", "pl", "pt", "ro", "ru",
            "si", "sv", "sw", "ta", "te", "th", "tr", "uk", "ur", "vi", "zh",
        )

        fun languageFrom(stored: String?): String? = stored?.takeIf { it in LANGUAGES }

        /** A speed that makes no sense is taken as normal. */
        fun speedFrom(stored: Float): Float = if (stored in 0.1f..8f) stored else NORMAL_SPEED
    }
}

/** The three-letter codes files use besides the ISO 639-2/T one, for [PlaybackPrefs.LANGUAGES]. */
private val OTHER_CODES = mapOf(
    "cs" to "cze", "de" to "ger", "el" to "gre", "fa" to "per", "fr" to "fre", "ms" to "may",
    "nl" to "dut", "no" to "nob", "ro" to "rum", "zh" to "chi",
)

/** Every code a file may carry for [language]: `de` gives `de`, `deu` and `ger`. */
internal fun trackLanguageCodes(language: String): List<String> = listOfNotNull(
    language,
    runCatching { Locale(language).isO3Language }.getOrNull()?.takeIf { it.isNotEmpty() },
    OTHER_CODES[language],
).distinct()

/** Stores [PlaybackPrefs]. The speed is saved where the user picks one, never from the engines. */
object PlaybackPrefsStore {

    private const val PREFS = "playback"
    private const val KEY_AUDIO = "audio_language"
    private const val KEY_SUBTITLE = "subtitle_language"
    private const val KEY_REMEMBER_SPEED = "remember_speed"
    private const val KEY_SPEED = "speed"

    private var flow: MutableStateFlow<PlaybackPrefs>? = null

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    /** Also asked for off the main thread, by the subtitle lookup after a scan. */
    @Synchronized
    private fun mutable(context: Context): MutableStateFlow<PlaybackPrefs> =
        flow ?: MutableStateFlow(read(context)).also { flow = it }

    private fun read(context: Context): PlaybackPrefs {
        val p = prefs(context)
        return PlaybackPrefs(
            audioLanguage = PlaybackPrefs.languageFrom(p.getString(KEY_AUDIO, null)),
            subtitleLanguage = PlaybackPrefs.languageFrom(p.getString(KEY_SUBTITLE, null)),
            rememberSpeed = p.getBoolean(KEY_REMEMBER_SPEED, false),
            speed = PlaybackPrefs.speedFrom(p.getFloat(KEY_SPEED, PlaybackPrefs.NORMAL_SPEED)),
        )
    }

    fun state(context: Context): StateFlow<PlaybackPrefs> = mutable(context).asStateFlow()

    fun get(context: Context): PlaybackPrefs = mutable(context).value

    fun save(context: Context, new: PlaybackPrefs) {
        prefs(context).edit {
            putString(KEY_AUDIO, new.audioLanguage)
            putString(KEY_SUBTITLE, new.subtitleLanguage)
            putBoolean(KEY_REMEMBER_SPEED, new.rememberSpeed)
            putFloat(KEY_SPEED, new.speed)
        }
        mutable(context).value = new
    }

    /** The user picked [speed] in the player. The 2x of a long press must not come here. */
    fun speedPicked(context: Context, speed: Float) {
        val before = get(context)
        val after = before.withPickedSpeed(speed)
        if (after != before) save(context, after)
    }
}
