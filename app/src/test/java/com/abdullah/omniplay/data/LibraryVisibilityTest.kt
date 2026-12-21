package com.abdullah.omniplay.data

import com.abdullah.omniplay.testVideo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class LibraryVisibilityTest {

    private val v1 = testVideo(1, folderKey = "a", folderName = "A")
    private val v2 = testVideo(2, folderKey = "b", folderName = "B")
    private val v3 = testVideo(3, folderKey = "a", folderName = "A")
    private val state = LibraryState(
        videos = listOf(v1, v2, v3),
        folders = listOf(
            VideoFolder("a", "A", 2, 3, v3),
            VideoFolder("b", "B", 1, 2, v2),
        ),
    )

    @Test
    fun nothingHiddenReturnsTheSameState() = assertSame(state, state.visibleWith(emptySet()))

    @Test
    fun hidingAFolderRemovesItAndItsVideos() {
        val visible = state.visibleWith(setOf("a"))
        assertEquals(listOf(2L), visible.videos.map { it.id })
        assertEquals(listOf("b"), visible.folders.map { it.key })
    }

    @Test
    fun hidingEverythingLeavesAnEmptyLibrary() {
        val visible = state.visibleWith(setOf("a", "b"))
        assertEquals(emptyList<VideoItem>(), visible.videos)
        assertEquals(emptyList<VideoFolder>(), visible.folders)
    }

    @Test
    fun hiddenKeysThatMatchNothingChangeNothing() {
        val visible = state.visibleWith(setOf("zzz"))
        assertEquals(state.videos, visible.videos)
        assertEquals(state.folders, visible.folders)
    }

    @Test
    fun otherStateFieldsSurvive() {
        val loading = state.copy(loading = true)
        assertEquals(true, loading.visibleWith(setOf("a")).loading)
    }
}
