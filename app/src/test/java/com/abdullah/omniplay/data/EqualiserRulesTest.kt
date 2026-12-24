package com.abdullah.omniplay.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EqualiserRulesTest {

    /** What most phones have. */
    private val five = EqualiserBands(listOf(60, 230, 910, 3_600, 14_000), -1_500, 1_500)
    private val ten = EqualiserBands(
        listOf(31, 62, 125, 250, 500, 1_000, 2_000, 4_000, 8_000, 16_000), -1_200, 1_200,
    )

    @Test
    fun `it is off and flat on a fresh install`() {
        val fresh = EqualiserChoice()
        assertFalse(fresh.on)
        assertEquals(List(5) { 0 }, levelsFor(fresh.curve, five))
    }

    @Test
    fun `a preset keeps its own points on the usual five bands`() {
        assertEquals(listOf(600, 300, 0, 0, 0), levelsFor(EqualiserPreset.BASS.curve, five))
        assertEquals(listOf(500, 200, -200, 200, 500), levelsFor(EqualiserPreset.ROCK.curve, five))
    }

    @Test
    fun `a preset fits other numbers of bands`() {
        val levels = levelsFor(EqualiserPreset.BASS.curve, ten)
        assertEquals(10, levels.size)
        assertEquals(600, levels.first())
        assertEquals(levels.sortedDescending(), levels)
        assertEquals(listOf(0, 0, 0, 0, 0), levels.takeLast(5))
        assertEquals(listOf(300), levelsFor(EqualiserPreset.VOICE.curve, five.copy(centresHz = listOf(910))))
        assertEquals(emptyList<Int>(), levelsFor(EqualiserPreset.ROCK.curve, five.copy(centresHz = emptyList())))
    }

    @Test
    fun `between two points it goes by octaves and past the ends it holds`() {
        val curve = listOf(CurvePoint(100, 0), CurvePoint(400, 600))
        val bands = five.copy(centresHz = listOf(20, 100, 200, 400, 9_000))
        assertEquals(listOf(0, 0, 300, 600, 600), levelsFor(curve, bands))
        assertEquals(levelsFor(curve, bands), levelsFor(curve.reversed(), bands))
    }

    @Test
    fun `a band the phone gives no frequency for is not a crash`() {
        assertEquals(listOf(600, 600), levelsFor(EqualiserPreset.BASS.curve, five.copy(centresHz = listOf(0, 0))))
    }

    @Test
    fun `no level leaves the phone's range`() {
        val narrow = five.copy(minMb = -100, maxMb = 250)
        assertEquals(listOf(250, 200, -100, 200, 250), levelsFor(EqualiserPreset.ROCK.curve, narrow))
    }

    @Test
    fun `moving a band keeps the others and makes the sound the user's own`() {
        val moved = EqualiserChoice(on = true, preset = EqualiserPreset.ROCK).withBand(five, 2, 400)
        assertTrue(moved.on)
        assertEquals(EqualiserPreset.CUSTOM, moved.preset)
        assertEquals(listOf(500, 200, 400, 200, 500), levelsFor(moved.curve, five))
        assertEquals(1_500, levelsFor(moved.withBand(five, 0, 9_000).curve, five).first())
        assertEquals(moved, moved.withBand(five, 5, 0))
    }

    @Test
    fun `the user's own sound outlives a try of a preset`() {
        val own = EqualiserChoice().withBand(five, 0, 700)
        val back = own.copy(preset = EqualiserPreset.TREBLE).copy(preset = EqualiserPreset.CUSTOM)
        assertEquals(own, back)
    }

    @Test
    fun `a stored curve comes back as it was`() {
        val curve = listOf(CurvePoint(60, -300), CurvePoint(14_000, 1_500))
        assertEquals("60:-300,14000:1500", encodeCurve(curve))
        assertEquals(curve, decodeCurve(encodeCurve(curve)))
        assertEquals(emptyList<CurvePoint>(), decodeCurve(encodeCurve(emptyList())))
    }

    @Test
    fun `stored values that make no sense are left out`() {
        assertEquals(emptyList<CurvePoint>(), decodeCurve(null))
        assertEquals(emptyList<CurvePoint>(), decodeCurve("rubbish"))
        assertEquals(listOf(CurvePoint(230, 100)), decodeCurve("60:,x:1,0:5,1:2:3,230:100,"))
        assertEquals(EqualiserPreset.VOICE, EqualiserPreset.from("VOICE"))
        assertEquals(EqualiserPreset.FLAT, EqualiserPreset.from("GONE"))
        assertEquals(EqualiserPreset.FLAT, EqualiserPreset.from(null))
    }

    @Test
    fun `bands that cannot move are no bands`() {
        assertTrue(five.usable)
        assertFalse(five.copy(centresHz = emptyList()).usable)
        assertFalse(five.copy(minMb = 0, maxMb = 0).usable)
        assertFalse(five.copy(minMb = 100).usable)
    }
}
