package com.abdullah.omniplay.player

import org.junit.Assert.assertEquals
import org.junit.Test

class PlaybackLedgerTest {

    private val ledger = PlaybackLedger()

    @Test fun firstFileStartsWithNothingToSave() {
        assertEquals(LedgerStep(started = 1L), ledger.next(1L, 0L, 0L, false))
    }

    @Test fun leavingAFileSavesWhereItWas() {
        ledger.next(1L, 0L, 0L, true)
        ledger.next(1L, 40_000L, 60_000L, true)
        assertEquals(
            LedgerStep(save = Banked(1L, 40_000L, 60_000L), started = 2L),
            ledger.next(2L, 0L, 0L, true),
        )
    }

    @Test fun aFileLeftBeforeItReportsAnythingIsNotSaved() {
        ledger.next(1L, 40_000L, 60_000L, true)
        ledger.next(2L, 0L, 0L, true)
        assertEquals(LedgerStep(started = 3L), ledger.next(3L, 0L, 0L, true))
    }

    @Test fun pausingSavesOnce() {
        ledger.next(1L, 10_000L, 60_000L, true)
        assertEquals(LedgerStep(save = Banked(1L, 10_000L, 60_000L)), ledger.next(1L, 10_000L, 60_000L, false))
        assertEquals(LedgerStep(), ledger.next(1L, 10_000L, 60_000L, false))
    }

    @Test fun anEmptiedPlayerSavesTheFileAndStartsNothing() {
        ledger.next(1L, 10_000L, 60_000L, false)
        assertEquals(LedgerStep(save = Banked(1L, 10_000L, 60_000L)), ledger.next(-1L, 0L, 0L, false))
    }

    @Test fun aFileFromOutsideTheLibraryIsNeverSaved() {
        ledger.next(-1L, 10_000L, 60_000L, true)
        assertEquals(LedgerStep(), ledger.next(-1L, 12_000L, 60_000L, false))
    }
}
