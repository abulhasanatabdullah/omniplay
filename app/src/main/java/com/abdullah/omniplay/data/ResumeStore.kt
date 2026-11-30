package com.abdullah.omniplay.data

import android.content.Context
import androidx.core.content.edit

/**
 * Remembers where each file was left off so reopening resumes instead of restarting.
 *
 * A position within the last 5 s or final 15 s of a file is treated as "finished" and cleared,
 * which is what stops a completed video from resuming one frame before its end.
 */
object ResumeStore {

    private const val PREFS = "resume_positions"
    private const val MIN_POSITION_MS = 5_000L
    private const val END_SLACK_MS = 15_000L

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun save(context: Context, id: Long, positionMs: Long, durationMs: Long) {
        val finished = durationMs > 0 && positionMs >= durationMs - END_SLACK_MS
        prefs(context).edit {
            if (positionMs < MIN_POSITION_MS || finished) remove(id.toString())
            else putLong(id.toString(), positionMs)
        }
    }

    fun position(context: Context, id: Long): Long = prefs(context).getLong(id.toString(), 0L)

    fun clear(context: Context, id: Long) = prefs(context).edit { remove(id.toString()) }
}
