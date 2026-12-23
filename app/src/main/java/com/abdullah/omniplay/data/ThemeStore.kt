package com.abdullah.omniplay.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class ThemeMode {
    DARK, LIGHT, SYSTEM;

    fun isDark(systemDark: Boolean): Boolean = when (this) {
        DARK -> true
        LIGHT -> false
        SYSTEM -> systemDark
    }

    companion object {
        /** Dark for anything not recognised, including a fresh install. */
        fun from(name: String?): ThemeMode = entries.firstOrNull { it.name == name } ?: DARK
    }
}

data class ThemeChoice(val mode: ThemeMode = ThemeMode.DARK, val wallpaperColors: Boolean = false)

/** Remembers how the app should look. A flow, so every open screen follows a change. */
object ThemeStore {

    private const val PREFS = "theme"
    private const val KEY_MODE = "mode"
    private const val KEY_WALLPAPER = "wallpaper_colors"

    private var flow: MutableStateFlow<ThemeChoice>? = null

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun mutable(context: Context): MutableStateFlow<ThemeChoice> = flow ?: run {
        val p = prefs(context)
        MutableStateFlow(
            ThemeChoice(ThemeMode.from(p.getString(KEY_MODE, null)), p.getBoolean(KEY_WALLPAPER, false)),
        ).also { flow = it }
    }

    fun state(context: Context): StateFlow<ThemeChoice> = mutable(context).asStateFlow()

    fun save(context: Context, choice: ThemeChoice) {
        prefs(context).edit {
            putString(KEY_MODE, choice.mode.name)
            putBoolean(KEY_WALLPAPER, choice.wallpaperColors)
        }
        mutable(context).value = choice
    }
}
