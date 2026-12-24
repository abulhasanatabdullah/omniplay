package com.abdullah.omniplay.data

import java.text.Collator
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SongTagsTest {

    @Test fun missingTagsAreNull() {
        assertNull(cleanTag(null))
        assertNull(cleanTag("   "))
        assertNull(cleanTag("<unknown>"))
        assertEquals("Mitali Sen", cleanTag(" Mitali Sen "))
    }

    @Test fun titlesSortWithoutRegardToCase() {
        val sorted = sortedByTitle(listOf("harbour", "Green", "apple"), Collator.getInstance(Locale.US)) { it }
        assertEquals(listOf("apple", "Green", "harbour"), sorted)
    }
}
