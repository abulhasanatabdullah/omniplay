package com.abdullah.omniplay.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/** Records the code the app runs in everyday use. See docs/baseline-profile.md. */
@RunWith(AndroidJUnit4::class)
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    /** Only this part also goes into the startup profile, which orders the classes in the APK. */
    @Test
    fun startup() = rule.collect(packageName = targetAppId, includeInStartupProfile = true) {
        grantPermissions()
        openLibrary()
    }

    @Test
    fun journey() = rule.collect(packageName = targetAppId) {
        grantPermissions()
        openLibrary()
        scrollLibrary()

        find(By.text("Folders")).click()
        device.waitForIdle()
        find(By.text("Playlists")).click()
        device.waitForIdle()

        find(By.text("Videos")).click()
        find(By.textStartsWith(VIDEO)).click()
        find(By.pkg(packageName).clazz("android.view.SurfaceView"))
        Thread.sleep(PLAY_MS)
        device.pressBack()

        find(By.text("Music")).click()
        find(By.textStartsWith(SONG)).click()
        // The song starts in the mini player, below the list; that opens Now playing.
        find(By.desc("Play or pause"))
        device.findObjects(By.textStartsWith(SONG)).maxBy { it.visibleCenter.y }.click()
        // Now playing hides the library from accessibility, and so from this test.
        check(device.wait(Until.gone(By.text("Playlists")), 5_000)) { "Now playing did not open" }
        Thread.sleep(PLAY_MS)
        device.pressBack()
        find(By.text("Playlists"))
    }

    private companion object {
        const val PLAY_MS = 3_000L
    }
}
