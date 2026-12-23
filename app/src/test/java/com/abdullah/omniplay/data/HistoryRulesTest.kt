package com.abdullah.omniplay.data

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class HistoryRulesTest {

    @Test
    fun keepsThirtyDays() {
        val now = 100L * 24 * 60 * 60 * 1000
        assertEquals(70L * 24 * 60 * 60 * 1000, historyCutoffMs(now))
    }

    @Test
    fun dayFollowsTheTimeZone() {
        val lateEvening = 23L * 60 * 60 * 1000
        assertEquals(LocalDate.of(1970, 1, 1), dayOf(lateEvening, ZoneOffset.UTC))
        assertEquals(LocalDate.of(1970, 1, 2), dayOf(lateEvening, ZoneId.of("+06:00")))
    }
}
