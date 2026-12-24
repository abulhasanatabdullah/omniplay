package com.abdullah.omniplay.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FrameCropTest {

    private val portrait = Area(0f, 0f, 1080f, 2340f)
    private val landscape = Area(0f, 0f, 2340f, 1080f)
    private val black = 0xFF000000.toInt()
    private val white = 0xFFFFFFFF.toInt()

    @Test
    fun barsAboveAndBelowAWideVideoAreCut() {
        assertEquals(Area(0f, 866.25f, 1080f, 1473.75f), portrait.fitted(1920, 1080))
    }

    @Test
    fun barsBesideATallVideoAreCut() {
        assertEquals(Area(866.25f, 0f, 1473.75f, 1080f), landscape.fitted(360, 640))
    }

    @Test
    fun anUnknownVideoSizeCutsNothing() {
        assertEquals(portrait, portrait.fitted(0, 0))
    }

    @Test
    fun withoutZoomTheWholeViewIsVisible() {
        assertEquals(landscape, visibleArea(2340, 1080, 1f, 0f, 0f))
    }

    @Test
    fun zoomShowsTheMiddleAndMovingShiftsIt() {
        assertEquals(Area(250f, 125f, 750f, 375f), visibleArea(1000, 500, 2f, 0f, 0f))
        // Pushed as far right as it goes, the left edge of the picture is in view.
        assertEquals(Area(0f, 125f, 500f, 375f), visibleArea(1000, 500, 2f, 500f, 0f))
    }

    @Test
    fun aVideoLargerThanTheScreenKeepsOnlyWhatIsSeen() {
        val cropped = Area(-300f, 0f, 1300f, 900f)
        assertEquals(Area(0f, 0f, 1000f, 900f), cropped.intersect(Area(0f, 0f, 1000f, 900f)))
        assertNull(Area(0f, 0f, 10f, 10f).intersect(Area(10f, 0f, 20f, 10f)))
    }

    @Test
    fun thePictureKeepsItsShapeAndStaysWithinTheLimit() {
        val video = listOf(Area(0f, 0f, 1080f, 607.5f))
        assertEquals(PictureSize(1080, 608), pictureSize(video, 1f, 3840))
        assertEquals(PictureSize(3840, 2160), pictureSize(video, 3840 / 1080f, 3840))
        assertEquals(PictureSize(3840, 2160), pictureSize(video, 7680 / 1080f, 3840))
    }

    @Test
    fun aWholeFrameIsSavedInItsOwnSize() {
        val rounded = Area(0f, 866f, 1080f, 1473f)
        assertTrue(PictureSize(1920, 1080).isFullFrameOf(rounded))
        // Smaller than on the screen, where the subtitles are sharper; and not its own shape.
        assertFalse(PictureSize(640, 360).isFullFrameOf(rounded))
        assertFalse(PictureSize(1920, 1080).isFullFrameOf(portrait.copy(bottom = 1000f)))
    }

    @Test
    fun inkIsFoundByRowAndByColumn() {
        // Four wide, three high; one white pixel in column 2 of row 1, and one almost black.
        val pixels = IntArray(12) { black }
        assertNull(inkedLines(pixels, 4, Lines.ROWS))
        pixels[0] = 0xFF101010.toInt()
        pixels[6] = white
        assertEquals(1..1, inkedLines(pixels, 4, Lines.ROWS))
        assertEquals(2..2, inkedLines(pixels, 4, Lines.COLUMNS))
    }

    @Test
    fun emptyBarsLeaveOnlyTheVideo() {
        val video = Area(0f, 800f, 1000f, 1200f)
        val seen = Area(0f, 0f, 1000f, 2000f)
        assertEquals(listOf(video), keepText(video, null, null, null, null, seen))
        // One row of the video's soft edge on each side.
        assertEquals(listOf(video), keepText(video, null, null, 799..799, 0..0, seen))
    }

    @Test
    fun textInTheBarBelowIsKeptWithoutTheGap() {
        val video = Area(0f, 800f, 1000f, 1200f)
        val seen = Area(0f, 0f, 1000f, 2000f)
        assertEquals(
            listOf(video, Area(0f, 1888f, 1000f, 1962f)),
            keepText(video, null, null, null, 700..749, seen),
        )
    }

    @Test
    fun textInTheBarAboveComesFirst() {
        val video = Area(0f, 800f, 1000f, 1200f)
        val seen = Area(0f, 0f, 1000f, 2000f)
        assertEquals(
            listOf(Area(0f, 38f, 1000f, 112f), video),
            keepText(video, null, null, 50..99, null, seen),
        )
    }

    @Test
    fun textRunningIntoTheSideBarsWidensThePicture() {
        val video = Area(800f, 0f, 1200f, 1000f)
        val seen = Area(0f, 0f, 2000f, 1000f)
        assertEquals(
            listOf(Area(588f, 0f, 1412f, 1000f)),
            keepText(video, 600..799, 0..199, null, null, seen),
        )
    }

    @Test
    fun theNameHasTheTitleAndThePosition() {
        assertEquals("Film 1-02-03.jpg", pictureName("Film", 3_723_000L))
        assertEquals("OmniPlay 0-00.jpg", pictureName(" ", 0L))
        assertEquals("hidden 0-05.jpg", pictureName(".hidden", 5_000L))
    }
}
