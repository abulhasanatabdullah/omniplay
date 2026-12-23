package com.abdullah.omniplay.data

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Remembers where each file was left off so reopening resumes instead of restarting.
 *
 * A position within the last 5 s or final 15 s of a file is treated as "finished" and cleared,
 * which is what stops a completed video from resuming one frame before its end.
 *
 * Every saved position also gets the time it was saved, which is what the library's
 * "Continue watching" row sorts by. Positions saved before that was added have no time and
 * sort last.
 */
object ResumeStore {

    private const val PREFS = "resume_positions"
    private const val PREFS_TIMES = "resume_times"
    private const val PREFS_WATCHED = "watched"
    private const val MIN_POSITION_MS = 5_000L
    private const val END_SLACK_MS = 15_000L

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun times(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_TIMES, Context.MODE_PRIVATE)

    private fun watchedPrefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_WATCHED, Context.MODE_PRIVATE)

    private val _changes = MutableStateFlow(0)

    /** Ticks whenever a position is saved or cleared, so screens showing resume data can redraw. */
    val changes: StateFlow<Int> = _changes.asStateFlow()

    /**
     * Whether a position is worth resuming from: not in the first 5 s, and (when the duration is
     * known) not within the last 15 s, where the file counts as finished.
     */
    internal fun shouldKeep(positionMs: Long, durationMs: Long): Boolean {
        val finished = durationMs > 0 && positionMs >= durationMs - END_SLACK_MS
        return !(positionMs < MIN_POSITION_MS || finished)
    }

    /**
     * Whether playback got to the end. A short clip must also be 90 % through, or the 15 s
     * slack would count its first seconds as the end.
     */
    internal fun isFinished(positionMs: Long, durationMs: Long): Boolean =
        durationMs > 0 && positionMs >= maxOf(durationMs - END_SLACK_MS, durationMs * 9 / 10)

    fun save(context: Context, id: Long, positionMs: Long, durationMs: Long) {
        val key = id.toString()
        // Never unset: the saved position goes away once a file is finished, so this is the
        // only record that it was seen.
        if (isFinished(positionMs, durationMs)) watchedPrefs(context).edit { putBoolean(key, true) }
        if (!shouldKeep(positionMs, durationMs)) {
            prefs(context).edit { remove(key) }
            times(context).edit { remove(key) }
        } else {
            prefs(context).edit { putLong(key, positionMs) }
            times(context).edit { putLong(key, System.currentTimeMillis()) }
        }
        _changes.value++
    }

    fun position(context: Context, id: Long): Long = prefs(context).getLong(id.toString(), 0L)

    fun clear(context: Context, id: Long) {
        prefs(context).edit { remove(id.toString()) }
        times(context).edit { remove(id.toString()) }
        _changes.value++
    }

    /** Every saved position, as id -> position. Read once per [changes] tick, not per item. */
    fun positions(context: Context): Map<Long, Long> =
        prefs(context).all.mapNotNull { (key, value) ->
            val id = key.toLongOrNull() ?: return@mapNotNull null
            val pos = value as? Long ?: return@mapNotNull null
            id to pos
        }.toMap()

    /** Files played to the end at least once (only since this was first recorded). */
    fun watched(context: Context): Set<Long> =
        watchedPrefs(context).all.keys.mapNotNull { it.toLongOrNull() }.toSet()

    /** Files with a saved position, as (id, position), most recently watched first. */
    fun inProgress(context: Context): List<Pair<Long, Long>> {
        val t = times(context)
        return prefs(context).all.mapNotNull { (key, value) ->
            val id = key.toLongOrNull() ?: return@mapNotNull null
            val pos = value as? Long ?: return@mapNotNull null
            Triple(id, pos, t.getLong(key, 0L))
        }.sortedByDescending { it.third }.map { it.first to it.second }
    }
}
