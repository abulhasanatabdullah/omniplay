package com.abdullah.omniplay.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LicenceListTest {
    @Test fun everyEntryHasAHttpsUrlAndALicence() {
        for (c in LicenceList.all()) {
            assertTrue(c.name, c.url.startsWith("https://"))
            assertTrue(c.name, c.licence.isNotBlank())
        }
    }

    @Test fun namesAreUnique() {
        val names = LicenceList.all().map { it.name }
        assertEquals(names.size, names.toSet().size)
    }

    @Test fun listIsSortedIgnoringCaseWithAndroidLibrariesLast() {
        val all = LicenceList.all()
        assertEquals(LicenceList.androidLibraries, all.last())
        val names = all.dropLast(1).map { it.name.lowercase() }
        assertEquals(names.sorted(), names)
    }

    @Test fun listsEveryComponentFromNotice() {
        val names = LicenceList.all().map { it.name }
        for (n in listOf("AndroidX Media3", "FFmpeg", "mpv", "libass", "libplacebo", "dav1d", "FriBidi",
            "HarfBuzz", "FreeType", "Fontconfig", "libunibreak", "libxml2", "Lua", "curl", "Mbed TLS")) {
            assertTrue(n, n in names)
        }
    }
}
