package com.abdullah.omniplay.ui

import org.junit.Assert.assertEquals
import org.junit.Test

/** Rows of 100 px in a list 1000 px tall. */
class QueueDragTest {

    private fun speed(held: Float, pulled: Float) = edgeScroll(held, pulled, 100f, 1000f)

    @Test fun theMiddleOfTheListDoesNotScroll() {
        assertEquals(0f, speed(100f, -300f), 0f)
        assertEquals(0f, speed(800f, 300f), 0f)
    }

    @Test fun scrollsFasterCloserToAnEdge() {
        assertEquals(-0.5f, speed(50f, -300f), 0.001f)
        assertEquals(0.5f, speed(850f, 300f), 0.001f)
        assertEquals(-1f, speed(0f, -300f), 0f)
        assertEquals(1f, speed(900f, 300f), 0f)
    }

    @Test fun aFingerPastTheEdgeIsNoFasterThanAtIt() {
        assertEquals(-1f, speed(-500f, -600f), 0f)
        assertEquals(1f, speed(2000f, 600f), 0f)
    }

    @Test fun aRowPickedUpAtAnEdgeWaitsUntilItIsPulledThatWay() {
        assertEquals(0f, speed(0f, 0f), 0f)
        assertEquals(0f, speed(10f, 10f), 0f)
        assertEquals(0f, speed(890f, -10f), 0f)
    }

    @Test fun theRowStaysInsideTheList() {
        assertEquals(0f, shownTop(-40f, 100f, 1000f), 0f)
        assertEquals(900f, shownTop(1200f, 100f, 1000f), 0f)
        assertEquals(0f, shownTop(30f, 100f, 60f), 0f)
    }

    @Test fun dropsAtTheNearestPlaceCountingWhatIsScrolledAway() {
        assertEquals(3, dropIndex(340f, 0f, 100f, 20))
        assertEquals(4, dropIndex(360f, 0f, 100f, 20))
        assertEquals(14, dropIndex(360f, 1000f, 100f, 20))
    }

    @Test fun dropsNoFurtherThanTheLastRow() {
        assertEquals(2, dropIndex(800f, 0f, 100f, 2))
    }
}
