package com.abdullah.omniplay.player

/**
 * Whether this device can run the bundled libmpv, judged from `Build.SUPPORTED_ABIS`.
 *
 * The libmpv AAR carries native libraries for arm64-v8a only, while the APK also holds x86 and
 * 32-bit ARM libraries for the FFmpeg audio decoder. The list is in the device's order of
 * preference and the app runs on its first entry, so that is the one that has to be arm64-v8a: an
 * x86_64 emulator that merely *translates* arm64 would list it later and still load x86_64 libraries.
 */
internal fun libmpvSupported(abis: Array<String>): Boolean = abis.firstOrNull() == LIBMPV_ABI

private const val LIBMPV_ABI = "arm64-v8a"
