package com.abdullah.omniplay.baselineprofile

import android.os.Build
import androidx.benchmark.macro.MacrobenchmarkScope
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.uiautomator.By
import androidx.test.uiautomator.BySelector
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.UiObject2
import androidx.test.uiautomator.Until

/** The app id of the build under test, which the Gradle plugin passes in. */
val targetAppId: String
    get() = InstrumentationRegistry.getArguments().getString("targetAppId") ?: "com.abdullah.omniplay.benchmark"

private const val WAIT_MS = 10_000L

/** Fails instead of returning null, so a changed screen cannot quietly shorten the journey. */
fun MacrobenchmarkScope.find(selector: BySelector): UiObject2 =
    checkNotNull(device.wait(Until.findObject(selector), WAIT_MS)) { "Not on the screen: $selector" }

/** Without these the app stops at its permission screen. */
fun MacrobenchmarkScope.grantPermissions() {
    val names = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        listOf("READ_MEDIA_VIDEO", "READ_MEDIA_AUDIO", "POST_NOTIFICATIONS")
    } else {
        listOf("READ_EXTERNAL_STORAGE")
    }
    names.forEach { device.executeShellCommand("pm grant $packageName android.permission.$it") }
}

/** Cold start up to the videos being on the screen. */
fun MacrobenchmarkScope.openLibrary() {
    startActivityAndWait()
    find(By.textStartsWith(VIDEO))
}

fun MacrobenchmarkScope.scrollLibrary() {
    find(By.scrollable(true))
    // The row of filters scrolls too, sideways; the grid is the tall one.
    val list = device.findObjects(By.scrollable(true)).maxBy { it.visibleBounds.height() }
    // Away from the edges, where a swipe is the system's Back or Home gesture.
    list.setGestureMargin(device.displayWidth / 5)
    list.fling(Direction.DOWN)
    device.waitForIdle()
    list.fling(Direction.UP)
    device.waitForIdle()
}

/** Titles of the files that scripts/make-profile-media.sh makes. */
const val VIDEO = "Profile clip"
const val SONG = "Profile song"
