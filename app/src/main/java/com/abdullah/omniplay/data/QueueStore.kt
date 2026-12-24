package com.abdullah.omniplay.data

import android.content.Context
import androidx.core.content.edit

/** The songs that were queued, so that they can be put back after the app has been closed. */
data class SavedQueue(
    val ids: List<Long>,
    val currentId: Long,
    val positionMs: Long,
    /** The order that turning shuffle off goes back to. */
    val unshuffledIds: List<Long>,
    val shuffled: Boolean,
    /** The name of the repeat mode. */
    val repeat: String,
)

/** A [SavedQueue] cut down to the songs that are still there. */
data class RestoredQueue<T>(
    val items: List<T>,
    val index: Int,
    val positionMs: Long,
    val unshuffled: List<T>,
)

/**
 * Null when none of the saved songs is left. If the current one has gone, the next one that is
 * still there takes its place, from the start.
 */
fun <T> restoredQueue(saved: SavedQueue, available: Map<Long, T>): RestoredQueue<T>? {
    val ids = saved.ids.filter { it in available }
    if (ids.isEmpty()) return null
    val kept = saved.currentId in ids
    val current = if (kept) {
        saved.currentId
    } else {
        saved.ids.dropWhile { it != saved.currentId }.firstOrNull { it in available } ?: ids.last()
    }
    return RestoredQueue(
        items = ids.map { available.getValue(it) },
        index = ids.indexOf(current),
        positionMs = if (kept) saved.positionMs.coerceAtLeast(0L) else 0L,
        unshuffled = saved.unshuffledIds.mapNotNull { available[it] },
    )
}

/** The last song queue, in SharedPreferences. It is small and can be lost without harm. */
object QueueStore {

    fun save(context: Context, queue: SavedQueue) {
        prefs(context).edit {
            putString(KEY_IDS, queue.ids.joinToString(","))
            putLong(KEY_CURRENT, queue.currentId)
            putLong(KEY_POSITION, queue.positionMs)
            putString(KEY_UNSHUFFLED, queue.unshuffledIds.joinToString(","))
            putBoolean(KEY_SHUFFLED, queue.shuffled)
            putString(KEY_REPEAT, queue.repeat)
        }
    }

    fun load(context: Context): SavedQueue? {
        val prefs = prefs(context)
        val ids = ids(prefs.getString(KEY_IDS, null))
        if (ids.isEmpty()) return null
        return SavedQueue(
            ids = ids,
            currentId = prefs.getLong(KEY_CURRENT, -1L),
            positionMs = prefs.getLong(KEY_POSITION, 0L),
            unshuffledIds = ids(prefs.getString(KEY_UNSHUFFLED, null)),
            shuffled = prefs.getBoolean(KEY_SHUFFLED, false),
            repeat = prefs.getString(KEY_REPEAT, null).orEmpty(),
        )
    }

    fun clear(context: Context) = prefs(context).edit { clear() }

    private fun ids(text: String?): List<Long> =
        text?.split(',')?.mapNotNull { it.toLongOrNull() }.orEmpty()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences("song_queue", Context.MODE_PRIVATE)

    private const val KEY_IDS = "ids"
    private const val KEY_CURRENT = "current"
    private const val KEY_POSITION = "position"
    private const val KEY_UNSHUFFLED = "unshuffled"
    private const val KEY_SHUFFLED = "shuffled"
    private const val KEY_REPEAT = "repeat"
}
