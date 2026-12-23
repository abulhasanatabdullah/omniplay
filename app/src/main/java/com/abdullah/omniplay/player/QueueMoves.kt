package com.abdullah.omniplay.player

/**
 * Where an item goes to play right after the one at [current]. [existing] is where it already is
 * in the queue, or -1: taking it out from before the current item shifts that one back by one.
 */
internal fun nextSlot(existing: Int, current: Int): Int = if (existing in 0 until current) current else current + 1
