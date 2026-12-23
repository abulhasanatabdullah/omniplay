package com.abdullah.omniplay.data

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

internal const val HISTORY_DAYS = 30L

/** Anything played before this is dropped from history. */
internal fun historyCutoffMs(nowMs: Long): Long = nowMs - HISTORY_DAYS * 24 * 60 * 60 * 1000

/** The calendar day a history entry belongs under. */
internal fun dayOf(timeMs: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(timeMs).atZone(zone).toLocalDate()
