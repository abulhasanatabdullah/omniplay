package com.abdullah.omniplay.player

import org.junit.Assert.assertEquals
import org.junit.Test

class SkipLedgerTest {

    /** 100 frames of speech, a pause of 100 cut to 20, then 100 of speech. */
    private fun ledger() = SkipLedger().apply {
        add(60, 0)
        add(40, 0)
        add(20, 80)
        add(70, 80)
        add(30, 80)
    }

    @Test
    fun `nothing counts while the sound before a pause still plays`() {
        assertEquals(0L, ledger().skippedAt(0))
        assertEquals(0L, ledger().skippedAt(100))
    }

    @Test
    fun `a skip is spread over the pause that is left`() {
        assertEquals(40L, ledger().skippedAt(110))
        assertEquals(80L, ledger().skippedAt(120))
    }

    @Test
    fun `all of it counts from then on, also past what was written`() {
        val ledger = ledger()
        assertEquals(80L, ledger.skippedAt(121))
        assertEquals(80L, ledger.skippedAt(220))
        assertEquals(80L, ledger.skippedAt(500))
    }

    @Test
    fun `pauses add up while asked again and again`() {
        val ledger = ledger()
        ledger.skippedAt(150)
        ledger.add(10, 120)
        ledger.add(50, 120)
        assertEquals(80L, ledger.skippedAt(220))
        assertEquals(100L, ledger.skippedAt(225))
        assertEquals(120L, ledger.skippedAt(240))
    }

    @Test
    fun `clearing starts from nothing`() {
        val ledger = ledger()
        ledger.skippedAt(150)
        ledger.clear()
        ledger.add(100, 0)
        assertEquals(0L, ledger.skippedAt(50))
    }
}
