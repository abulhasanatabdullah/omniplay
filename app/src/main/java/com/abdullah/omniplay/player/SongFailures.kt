package com.abdullah.omniplay.player

/**
 * Decides where a song queue goes when a song cannot be played, so that one bad file does not end
 * it and a queue of nothing but bad files does not go round for ever.
 *
 * Songs that failed are remembered until one really plays. Merely starting is not enough: a damaged
 * file can start and break off at once, every time.
 */
internal class SongFailures {

    private val failed = HashSet<Long>()

    /** Set when nothing was left to try, until the error is gone: the user tried again. */
    private var gaveUp = false

    private var id = NONE
    private var fromMs = 0L

    /** Whether the current song has sounded for a while since it was started. */
    private var played = false

    /** Told of every state the player goes through. */
    fun seen(currentId: Long, positionMs: Long, playing: Boolean, failed: Boolean) {
        if (!failed) gaveUp = false
        if (currentId != id) {
            id = currentId
            fromMs = positionMs
            played = false
        }
        // Taken back to an earlier place, it has to get going from there.
        if (positionMs < fromMs) fromMs = positionMs
        if (playing && !failed && positionMs - fromMs >= PLAYED_MS) {
            played = true
            this.failed.clear()
        }
    }

    /**
     * The song at [index] of [ids] reported an error: the index to play instead, or null to stop.
     * [wrap] is whether the queue starts over at its end.
     *
     * A song that had been playing is not itself counted as bad: Media3 blames the song it is
     * finishing when it is the next one that cannot be opened.
     */
    fun next(ids: List<Long>, index: Int, wrap: Boolean): Int? {
        if (gaveUp || index !in ids.indices) return null
        if (!played) failed += ids[index]
        // The same song coming up again starts from scratch.
        id = NONE
        played = false
        val order = (index + 1..ids.lastIndex) + if (wrap) (0 until index) else IntRange.EMPTY
        val next = order.firstOrNull { ids[it] !in failed }
        if (next == null) {
            gaveUp = true
            failed.clear()
        }
        return next
    }

    private companion object {
        const val PLAYED_MS = 1_000L

        /** No file has this id; -1 is one from outside the library. */
        const val NONE = Long.MIN_VALUE
    }
}
