package com.abdullah.omniplay.player

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * The one [MpvEngine] in the process, the libmpv counterpart of [PlayerHolder].
 *
 * It has to outlive the player screen so audio can carry on in the background, and
 * [PlaybackService] needs to learn when it appears so it can show it in the media notification
 * ([active]). Like the ExoPlayer, its lifetime belongs to the service: the activity never
 * releases it, [PlaybackService.onDestroy] does. Main thread only.
 */
object MpvHolder {

    private val _active = MutableStateFlow<MpvEngine?>(null)

    /** The running engine, or null when libmpv has not been needed (or was released). */
    val active: StateFlow<MpvEngine?> = _active.asStateFlow()

    fun peek(): MpvEngine? = _active.value

    /** Creates the engine on first use. Null if libmpv cannot start on this device. */
    fun get(context: Context): MpvEngine? =
        _active.value ?: runCatching { MpvEngine(context) }.getOrNull()?.also { _active.value = it }

    fun release() {
        val engine = _active.value ?: return
        _active.value = null
        engine.dispose()
    }
}
