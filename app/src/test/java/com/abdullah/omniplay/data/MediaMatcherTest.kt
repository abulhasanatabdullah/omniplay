package com.abdullah.omniplay.data

import com.abdullah.omniplay.testVideo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaMatcherTest {

    private fun video(id: Long, title: String, size: Long, duration: Long = 1_000L) =
        testVideo(id = id, title = title, sizeBytes = size, durationMs = duration)

    private fun ref(id: Long, name: String, size: Long, duration: Long = 1_000L) =
        MediaRef(id, MediaRef.VIDEO, name, size, duration)

    @Test
    fun sameIdMatchesAfterRename() {
        assertEquals(1L, MediaMatcher(listOf(video(1, "new.mp4", 10))).find(ref(1, "old.mp4", 10))?.id)
    }

    @Test
    fun sameIdAndNameMatchesAfterTheFileWasRewritten() {
        assertEquals(1L, MediaMatcher(listOf(video(1, "a.mp4", 99))).find(ref(1, "a.mp4", 10))?.id)
    }

    @Test
    fun movedFileIsFoundBySizeAndDuration() {
        assertEquals(7L, MediaMatcher(listOf(video(7, "a.mp4", 10))).find(ref(1, "a.mp4", 10))?.id)
    }

    @Test
    fun reusedIdIsNotTaken() {
        val matcher = MediaMatcher(listOf(video(1, "other.mp4", 55), video(7, "a.mp4", 10)))
        assertEquals(7L, matcher.find(ref(1, "a.mp4", 10))?.id)
    }

    @Test
    fun nameDecidesBetweenCopies() {
        val matcher = MediaMatcher(listOf(video(7, "a.mp4", 10), video(8, "b.mp4", 10)))
        assertEquals(8L, matcher.find(ref(1, "b.mp4", 10))?.id)
    }

    @Test
    fun twoEquallyGoodFilesMatchNeither() {
        val matcher = MediaMatcher(listOf(video(7, "a.mp4", 10), video(8, "a.mp4", 10)))
        assertNull(matcher.find(ref(1, "a.mp4", 10)))
    }

    @Test
    fun missingFileMatchesNothing() {
        assertNull(MediaMatcher(listOf(video(7, "a.mp4", 10, 2_000))).find(ref(1, "a.mp4", 10)))
    }
}
