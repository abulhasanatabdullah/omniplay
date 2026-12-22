package com.abdullah.omniplay.ui

/** What the "time left" line of a Continue watching card should say. */
sealed interface RemainingText {
    /** Nothing: the duration is unknown, so no honest number exists. */
    data object None : RemainingText

    /** Under a minute left. */
    data object LessThanMinute : RemainingText

    data class Minutes(val minutes: Int) : RemainingText
}

/** Whole minutes left (rounded down), "under a minute" below 60 s, nothing when [durationMs] is unknown. */
fun remainingText(durationMs: Long, positionMs: Long): RemainingText {
    if (durationMs <= 0) return RemainingText.None
    val minutes = ((durationMs - positionMs).coerceAtLeast(0L) / 60_000L).toInt()
    return if (minutes < 1) RemainingText.LessThanMinute else RemainingText.Minutes(minutes)
}
