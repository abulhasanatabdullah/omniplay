package com.abdullah.omniplay.data

import android.content.Context
import androidx.core.content.edit

/** How subtitles are drawn. Colours are ARGB ints; [sizePercent] scales the default text size. */
data class SubtitleStyle(
    val sizePercent: Int = DEFAULT_SIZE_PERCENT,
    val textColor: Int = DEFAULT_TEXT_COLOR,
    val backgroundColor: Int = DEFAULT_BACKGROUND_COLOR,
) {
    companion object {
        const val MIN_SIZE_PERCENT = 50
        const val MAX_SIZE_PERCENT = 200
        const val DEFAULT_SIZE_PERCENT = 100
        const val DEFAULT_TEXT_COLOR = 0xFFFFFFFF.toInt()
        const val DEFAULT_BACKGROUND_COLOR = 0x00000000
    }
}

/** Remembers the subtitle style across launches. Applies to every video. */
object SubtitleStyleStore {

    private const val PREFS = "subtitle_style"
    private const val KEY_SIZE = "size_percent"
    private const val KEY_TEXT = "text_color"
    private const val KEY_BACKGROUND = "background_color"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun get(context: Context): SubtitleStyle {
        val p = prefs(context)
        return SubtitleStyle(
            sizePercent = p.getInt(KEY_SIZE, SubtitleStyle.DEFAULT_SIZE_PERCENT)
                .coerceIn(SubtitleStyle.MIN_SIZE_PERCENT, SubtitleStyle.MAX_SIZE_PERCENT),
            textColor = p.getInt(KEY_TEXT, SubtitleStyle.DEFAULT_TEXT_COLOR),
            backgroundColor = p.getInt(KEY_BACKGROUND, SubtitleStyle.DEFAULT_BACKGROUND_COLOR),
        )
    }

    fun save(context: Context, style: SubtitleStyle) {
        prefs(context).edit {
            putInt(KEY_SIZE, style.sizePercent)
            putInt(KEY_TEXT, style.textColor)
            putInt(KEY_BACKGROUND, style.backgroundColor)
        }
    }
}
