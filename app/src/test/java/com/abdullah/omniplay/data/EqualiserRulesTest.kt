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

    @Test
    fun `every default changes nothing`() {
        val fresh = choiceFrom(emptyMap<String, Any>())
        assertEquals(EqualiserChoice(), fresh)
        assertEquals(0f, fresh.bassDb)
        assertEquals(80, fresh.bassHz)
        assertEquals(0f, fresh.punch)
        assertEquals(0f, fresh.trebleDb)
        assertEquals(EqualiserReverb.OFF, fresh.reverb)
        assertEquals(0f, fresh.reverbAmount)
        assertEquals(1f, fresh.width)
        assertEquals(0f, fresh.balance)
        assertEquals(emptyList<UserPreset>(), fresh.userPresets)
    }

    @Test
    fun `what was saved before the update comes back unchanged`() {
        val old = mapOf("on" to true, "preset" to "CUSTOM", "custom" to "60:-1500,230:0,14000:1500")
        val curve = listOf(CurvePoint(60, -1_500), CurvePoint(230, 0), CurvePoint(14_000, 1_500))
        assertEquals(EqualiserChoice(on = true, preset = EqualiserPreset.CUSTOM, custom = curve), choiceFrom(old))
        old.forEach { (key, value) -> assertEquals(value, storedForm(choiceFrom(old))[key]) }
    }

    @Test
    fun `every setting survives being stored, at both ends of its range`() {
        val low = EqualiserChoice(
            bassDb = 0f, bassHz = 50, punch = 0f, trebleDb = -12f, reverb = EqualiserReverb.ROOM,
            reverbAmount = 0f, width = 0f, balance = -1f,
        )
        val high = EqualiserChoice(
            on = true, preset = EqualiserPreset.ROCK, bassDb = 12f, bassHz = 120, punch = 1f, trebleDb = 12f,
            reverb = EqualiserReverb.HALL, reverbAmount = 1f, width = 2f, balance = 1f,
        ).savePreset("Mine")
        assertEquals(low, choiceFrom(storedForm(low)))
        assertEquals(high, choiceFrom(storedForm(high)))
    }

    @Test
    fun `values out of range or unreadable are the default`() {
        val numbers = listOf("bass_db", "punch", "treble_db", "reverb_amount", "width", "balance")
        listOf<Any>(-13f, 13f, Float.NaN, Float.POSITIVE_INFINITY, "1", 1, true).forEach { bad ->
            assertEquals("$bad", EqualiserChoice(), choiceFrom(numbers.associateWith { bad }))
        }
        assertEquals(EqualiserChoice(), choiceFrom(mapOf("bass_db" to -0.5f, "reverb_amount" to 1.5f, "width" to 2.5f)))
        assertEquals(EqualiserChoice(), choiceFrom(mapOf("bass_hz" to 100, "reverb" to "CAVE")))
        assertEquals(
            EqualiserChoice(),
            choiceFrom(mapOf("on" to "yes", "preset" to 3, "custom" to true, "bass_hz" to "50", "user_presets" to 1)),
        )
    }

    @Test
    fun `the user's presets are saved, replaced and deleted by name`() {
        val rock = EqualiserChoice(preset = EqualiserPreset.ROCK).savePreset("  Loud ")
        assertEquals(listOf(UserPreset("Loud", EqualiserPreset.ROCK.curve)), rock.userPresets)
        val two = rock.copy(preset = EqualiserPreset.BASS).savePreset("Deep")
        assertEquals(listOf("Loud", "Deep"), two.userPresets.map { it.name })
        val replaced = two.savePreset("Loud")
        assertEquals(listOf("Loud", "Deep"), replaced.userPresets.map { it.name })
        assertEquals(EqualiserPreset.BASS.curve, replaced.userPresets.first().curve)
        assertEquals(two, two.savePreset("  "))
        assertEquals(two, two.deletePreset("Gone"))
        assertEquals(listOf("Deep"), two.deletePreset("Loud").userPresets.map { it.name })
        assertEquals(EqualiserPreset.BASS, two.deletePreset("Deep").preset)
    }

    @Test
    fun `stored presets keep any name and drop what cannot be read`() {
        val presets = listOf(
            UserPreset("a|b: 1,2", listOf(CurvePoint(60, -300))),
            UserPreset("সমতল", emptyList()),
        )
        assertEquals(presets, decodeUserPresets(encodeUserPresets(presets)))
        assertEquals("two lines", EqualiserChoice().savePreset("two\nlines").userPresets.single().name)
        assertEquals(emptyList<UserPreset>(), decodeUserPresets(null))
        assertEquals(emptyList<UserPreset>(), decodeUserPresets(""))
        assertEquals(
            listOf(UserPreset("x", emptyList())),
            decodeUserPresets("rubbish\n60:1|\nbad|x\n60:5|x"),
        )
    }

    @Test
    fun `a curve from other bands is read at ten`() {
        val own = EqualiserChoice().withBand(five, 0, 600)
        val levels = levelsFor(own.savePreset("Mine").userPresets.single().curve, ten)
        assertEquals(10, levels.size)
        assertEquals(600, levels.first())
        assertEquals(0, levels.last())
    }

    @Test
    fun `using a saved preset puts its curve in use and leaves the rest`() {
        val saved = EqualiserChoice(preset = EqualiserPreset.ROCK, bassDb = 4f).savePreset("Mine")
        val used = saved.copy(preset = EqualiserPreset.FLAT).usePreset("Mine")
        assertEquals(true, used.on)
        assertEquals(EqualiserPreset.ROCK.curve, used.curve)
        assertEquals(4f, used.bassDb)
        assertEquals(saved, saved.usePreset("Gone"))
    }

    @Test
    fun `reset keeps the switch and the saved presets, the original only the switch`() {
        val set = EqualiserChoice(on = true, preset = EqualiserPreset.ROCK, bassDb = 8f, punch = 1f, width = 2f).savePreset("Mine")
        assertEquals(EqualiserChoice(on = true, userPresets = set.userPresets), set.reset())
        assertEquals(EqualiserChoice(on = true), set.asOriginal())
    }
}
