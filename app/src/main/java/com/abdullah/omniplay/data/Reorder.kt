package com.abdullah.omniplay.data

/** A copy with the element at [from] moved to [to]. Indexes outside the list change nothing. */
internal fun <T> List<T>.moved(from: Int, to: Int): List<T> {
    if (from !in indices || to !in indices || from == to) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}
