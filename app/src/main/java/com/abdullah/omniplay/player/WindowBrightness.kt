package com.abdullah.omniplay.player



/**
 * The brightness the screen is at right now, as 0..1, so the first swipe continues from it
 * instead of jumping. A window override wins; otherwise (`-1`, "follow the system") it is the
 * system setting, which is 0..255. Falls back to the middle if neither can be read.
 */
internal fun currentBrightness(context: android.content.Context): Float {
    val window = (context as? android.app.Activity)?.window
    val override = window?.attributes?.screenBrightness ?: -1f
    if (override >= 0f) return override.coerceIn(0.01f, 1f)
    val system = runCatching {
        android.provider.Settings.System.getInt(
            context.contentResolver,
            android.provider.Settings.System.SCREEN_BRIGHTNESS,
        )
    }.getOrNull() ?: return 0.5f
    return (system / 255f).coerceIn(0.01f, 1f)
}

internal fun setWindowBrightness(context: android.content.Context, value: Float) {
    val activity = context as? android.app.Activity ?: return
    val params = activity.window.attributes
    params.screenBrightness = value
    activity.window.attributes = params
}
