package com.abdullah.omniplay.player

import kotlin.random.Random

/** [current] first, so that it carries on, then everything else in a random order. */
internal fun <T> shuffledFrom(items: List<T>, current: Int, random: Random = Random.Default): List<T> =
    if (current !in items.indices) items
    else listOf(items[current]) + items.filterIndexed { i, _ -> i != current }.shuffled(random)

/**
 * [now] put back into the order of [original]: what has since been removed stays out, and what has
 * since been added goes to the end. The result holds [now]'s own entries.
 */
internal fun <T, K> restoredOrder(original: List<T>, now: List<T>, key: (T) -> K): List<T> {
    val left = now.associateBy(key).toMutableMap()
    val ordered = original.mapNotNull { left.remove(key(it)) }
    return ordered + now.filter { key(it) in left }
}
