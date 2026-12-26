package com.abdullah.omniplay.player.dsp

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FilterStagesTest {
    @Test
    fun equaliserGivesEachBandItsGainAtItsCentre() {
        Equaliser.FREQUENCIES.forEachIndexed { band, frequency ->
            for (gain in listOf(12f, -12f, 5f)) {
                val eq = Equaliser().apply { setBandGain(band, gain) }
                assertEquals("$frequency Hz", gain.toDouble(), eq.gainDbAt(frequency), 0.1)
            }
        }
    }

    @Test
    fun equaliserBandLeavesFarFrequenciesAlone() {
        val eq = Equaliser().apply { setBandGain(5, 12f) }
        assertEquals(0.0, eq.gainDbAt(60.0), 0.2)
        assertEquals(0.0, eq.gainDbAt(16000.0), 0.3)
    }

    @Test
    fun bassBoostIsHalfWayAtTheCornerAndFlatAbove() {
        for (corner in BassCorner.entries) {
            val bass = BassBoost().apply {
                setCorner(corner)
                setGain(12f)
            }
            // The 25 Hz high-pass takes a little off the lowest corner.
            val expected = if (corner == BassCorner.LOW) 5.74 else 6.0
            assertEquals(corner.name, expected, bass.gainDbAt(corner.frequency), 0.15)
            assertEquals(corner.name, 0.0, bass.gainDbAt(2000.0), 0.2)
        }
    }

    @Test
    fun bassBoostReachesItsGainAndCutsSubsonics() {
        val bass = BassBoost().apply {
            setCorner(BassCorner.HIGH)
            setGain(12f)
        }
        assertTrue(bass.gainDbAt(45.0) > 10.0)
        assertTrue(bass.gainDbAt(8.0) < 0.0)
    }

    @Test
    fun trebleShelfBoostsAndCutsTheTop() {
        for (gain in listOf(9f, -9f)) {
            val treble = TrebleShelf().apply { setGain(gain) }
            assertEquals(gain / 2.0, treble.gainDbAt(TrebleShelf.CORNER_HZ), 0.1)
            assertEquals(gain.toDouble(), treble.gainDbAt(20000.0), 0.3)
            assertEquals(0.0, treble.gainDbAt(200.0), 0.1)
        }
    }

    @Test
    fun gainsHoldAtOtherSampleRates() {
        for (rate in listOf(22050, 44100, 96000, 192000)) {
            val eq = Equaliser().apply {
                setBandGain(0, 9f)
                setBandGain(6, -9f)
            }
            assertEquals("$rate", 9.0, eq.gainDbAt(31.25, rate), 0.2)
            assertEquals("$rate", -9.0, eq.gainDbAt(2000.0, rate), 0.2)
        }
    }

    @Test
    fun bandAboveTheSampleRateDoesNothing() {
        val eq = Equaliser().apply {
            configure(22050, 2)
            setBandGain(9, 12f)
        }
        val input = noise(22050, 2, 0.5f)
        assertArrayEquals(input, eq.run(input, 2), 0f)
    }

    @Test
    fun aChangeOfGainDoesNotClick() {
        val rate = 48000
        val bass = BassBoost().apply { configure(rate, 1) }
        val input = sine(100.0, rate, rate, 1, 0.2f)
        val first = bass.run(input.copyOfRange(0, rate / 2), 1)
        bass.setGain(12f)
        bass.setCorner(BassCorner.HIGH)
        val second = bass.run(input.copyOfRange(rate / 2, rate), 1)
        // A 100 Hz sine at the boosted level moves at most this far between two samples.
        assertTrue(largestStep(first + second) < 0.2f * 4f * 0.0131f * 1.2f)
    }
}
