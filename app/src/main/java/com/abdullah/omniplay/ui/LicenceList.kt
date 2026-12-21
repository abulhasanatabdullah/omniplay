package com.abdullah.omniplay.ui

/** One third-party component shown on the About screen. Names, licence ids and URLs are not translated. */
data class Component(val name: String, val licence: String, val url: String)

/**
 * The single list behind the About screen. NOTICE is the reference: when a component is added or
 * its licence changes, change both. Versions of the libmpv dependencies are in
 * app/libs/libmpv-lgpl-arm64.build-info.txt.
 */
object LicenceList {
    val components: List<Component> = listOf(
        Component("AndroidX Media3", "Apache-2.0", "https://github.com/androidx/media"),
        Component("FFmpeg", "LGPL-2.1-or-later", "https://ffmpeg.org"),
        Component("FFmpeg (inside libmpv)", "LGPL-3.0-or-later", "https://ffmpeg.org"),
        Component("mpv", "LGPL-2.1-or-later", "https://mpv.io"),
        Component("libass", "ISC", "https://github.com/libass/libass"),
        Component("libplacebo", "LGPL-2.1-or-later", "https://code.videolan.org/videolan/libplacebo"),
        Component("dav1d", "BSD-2-Clause", "https://code.videolan.org/videolan/dav1d"),
        Component("FriBidi", "LGPL-2.1-or-later", "https://github.com/fribidi/fribidi"),
        Component("HarfBuzz", "MIT", "https://github.com/harfbuzz/harfbuzz"),
        Component("FreeType", "FTL", "https://freetype.org"),
        Component("Fontconfig", "HPND-sell-variant", "https://www.fontconfig.org"),
        Component("libunibreak", "Zlib", "https://github.com/adah1972/libunibreak"),
        Component("libxml2", "MIT", "https://gitlab.gnome.org/GNOME/libxml2"),
        Component("Lua", "MIT", "https://www.lua.org"),
        Component("curl", "curl", "https://curl.se"),
        Component("Mbed TLS", "Apache-2.0", "https://github.com/Mbed-TLS/mbedtls"),
    )

    /** Jetpack Compose, AndroidX, Room and the Kotlin libraries, shown as one entry. */
    val androidLibraries = Component(
        "Jetpack Compose, AndroidX, Room, Kotlin and kotlinx.coroutines",
        "Apache-2.0",
        "https://developer.android.com/jetpack",
    )

    /** Everything shown, sorted by name (case-insensitive), the grouped Android libraries last. */
    fun all(): List<Component> = sortedByName(components) + androidLibraries

    internal fun sortedByName(list: List<Component>): List<Component> =
        list.sortedBy { it.name.lowercase() }
}
