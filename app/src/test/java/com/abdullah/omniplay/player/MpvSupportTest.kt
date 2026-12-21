package com.abdullah.omniplay.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MpvSupportTest {

    @Test
    fun typicalArm64PhoneIsSupported() =
        assertTrue(libmpvSupported(arrayOf("arm64-v8a", "armeabi-v7a", "armeabi")))

    @Test
    fun arm64OnlyIsSupported() = assertTrue(libmpvSupported(arrayOf("arm64-v8a")))

    @Test
    fun thirtyTwoBitArmIsNotSupported() =
        assertFalse(libmpvSupported(arrayOf("armeabi-v7a", "armeabi")))

    @Test
    fun x86DevicesAreNotSupported() {
        assertFalse(libmpvSupported(arrayOf("x86_64", "x86")))
        assertFalse(libmpvSupported(arrayOf("x86")))
    }

    @Test
    fun x86WithArmTranslationIsNotSupported() {
        // The app runs on the first ABI, so a translated arm64 later in the list does not count.
        assertFalse(libmpvSupported(arrayOf("x86_64", "x86", "arm64-v8a", "armeabi-v7a", "armeabi")))
    }

    @Test
    fun noAbisIsNotSupported() = assertFalse(libmpvSupported(emptyArray()))
}
