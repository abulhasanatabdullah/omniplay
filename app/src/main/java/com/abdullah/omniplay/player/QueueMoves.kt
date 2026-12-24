package com.abdullah.omniplay.player

/**
 * Where an item goes to play right after the one at [current]. [existing] is where it already is
 * in the queue, or -1: taking it out from before the current item shifts that one back by one.
 */
internal fun nextSlot(existing: Int, current: Int): Int = if (existing in 0 until current) current else current + 1

/** Where an item put into a queue of [size] ends up: right after the current one, or last. */
internal fun queueSlot(existing: Int, current: Int, size: Int, next: Boolean): Int = when {
    next -> nextSlot(existing, current)
    existing >= 0 -> size - 1
    else -> size
}
