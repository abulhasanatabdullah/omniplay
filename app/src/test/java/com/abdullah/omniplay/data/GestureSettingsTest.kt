package com.abdullah.omniplay.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GestureSettingsTest {

    private val default = GestureSettings()

    @Test
    fun `untouched settings are how the gestures always worked`() {
        assertEquals(DragLevel.BRIGHTNESS, default.levelAt(leftHalf = true))
        assertEquals(DragLevel.VOLUME, default.levelAt(leftHalf = false))
        assertEquals(10_000L, default.doubleTapSeekMs(forward = true))
        assertEquals(-10_000L, default.doubleTapSeekMs(forward = false))
        assertEquals(1f, default.sensitivity.factor, 0f)
        assertTrue(default.dragSeek && default.longPress && default.pinchZoom)
    }

    @Test
    fun `swapping changes the sides, not what is switched on`() {
        val swapped = default.copy(swapSides = true)
        assertEquals(DragLevel.VOLUME, swapped.levelAt(leftHalf = true))
        assertEquals(DragLevel.BRIGHTNESS, swapped.levelAt(leftHalf = false))
        assertNull(swapped.copy(volume = false).levelAt(leftHalf = true))
        assertEquals(DragLevel.BRIGHTNESS, swapped.copy(volume = false).levelAt(leftHalf = false))
        // Double tap keeps forward on the right.
        assertEquals(10_000L, swapped.doubleTapSeekMs(forward = true))
    }

    @Test
    fun `a level that is off leaves the other one alone`() {
        assertNull(default.copy(brightness = false).levelAt(leftHalf = true))
        assertEquals(DragLevel.VOLUME, default.copy(brightness = false).levelAt(leftHalf = false))
    }

    @Test
    fun `double tap follows its step and its switch`() {
        assertEquals(30_000L, default.copy(doubleTapSeconds = 30).doubleTapSeekMs(forward = true))
        assertEquals(-5_000L, default.copy(doubleTapSeconds = 5).doubleTapSeekMs(forward = false))
        assertEquals(0L, default.copy(doubleTap = false).doubleTapSeekMs(forward = true))
    }

    @Test
    fun `unknown stored values fall back to the default`() {
        assertEquals(10, GestureSettings.stepFrom(7))
        assertEquals(15, GestureSettings.stepFrom(15))
        assertEquals(GestureSensitivity.NORMAL, GestureSensitivity.from(null))
        assertEquals(GestureSensitivity.NORMAL, GestureSensitivity.from("EXTREME"))
        assertEquals(GestureSensitivity.HIGH, GestureSensitivity.from("HIGH"))
    }
}
