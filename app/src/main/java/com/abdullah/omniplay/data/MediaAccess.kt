package com.abdullah.omniplay.data

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.content.ContextCompat

/** How much of the device's video the app may read. */
enum class MediaAccess {
    FULL,

    /** Android 14+: only the videos the user picked. */
    PARTIAL,
    NONE;

    companion object {
        fun of(fullGranted: Boolean, selectedGranted: Boolean): MediaAccess = when {
            fullGranted -> FULL
            selectedGranted -> PARTIAL
            else -> NONE
        }

        /** The permissions to ask for together, so the system can offer "Select videos". */
        fun permissions(): Array<String> = when {
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE -> arrayOf(
                Manifest.permission.READ_MEDIA_VIDEO,
                Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED,
            )
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU -> arrayOf(Manifest.permission.READ_MEDIA_VIDEO)
            else -> arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE)
        }

        fun current(context: Context): MediaAccess {
            fun granted(permission: String) =
                ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
            return of(
                fullGranted = granted(permissions().first()),
                selectedGranted = Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
                    granted(Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED),
            )
        }
    }
}
