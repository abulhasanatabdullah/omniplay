package com.abdullah.omniplay.data

import java.text.Collator

/** MediaStore writes "<unknown>" for a tag a file does not have. */
internal fun cleanTag(value: String?): String? =
    value?.trim()?.takeIf { it.isNotEmpty() && it != "<unknown>" }

/** By title, in the order the phone's language puts them, Bangla included. */
internal fun <T> sortedByTitle(items: List<T>, collator: Collator = Collator.getInstance(), title: (T) -> String): List<T> =
    items.sortedWith { a, b -> collator.compare(title(a), title(b)) }
