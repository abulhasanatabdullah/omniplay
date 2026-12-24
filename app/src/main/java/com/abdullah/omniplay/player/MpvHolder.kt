package com.abdullah.omniplay.player

import android.content.Context
import android.media.AudioManager
import android.os.Build
import android.util.Log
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

    private var equaliser: SessionEqualiser? = null

    /** Our own equaliser on libmpv's sound, or null when libmpv is not running. */
    fun equaliser(): SessionEqualiser? = equaliser

    private val _inUse = MutableStateFlow(false)

    /**
     * Whether playback is libmpv's just now. The engine stays alive when the app goes back to
     * Media3, so the media session has to be told which of the two to show.
     */
    val inUse: StateFlow<Boolean> = _inUse.asStateFlow()

    fun setInUse(inUse: Boolean) {
        _inUse.value = inUse
    }

    /** Set when libmpv failed to start once, so nothing tries again for the rest of the process. */
    private var failed = false

    /**
     * Whether libmpv can be used here at all: the device runs the one ABI its libraries are built
     * for ([libmpvSupported]) and starting it has not already failed in this process.
     */
    fun isAvailable(): Boolean = !failed && libmpvSupported(Build.SUPPORTED_ABIS)

    /**
     * Creates the engine on first use. Null if libmpv cannot start on this device. A missing native
     * library is an [Error] ([UnsatisfiedLinkError]), not an [Exception], so this catches
     * [Throwable]: the caller then keeps showing the original Media3 error instead of crashing.
     */
    fun get(context: Context): MpvEngine? {
        _active.value?.let { return it }
        if (!isAvailable()) return null
        val engine = try {
            MpvEngine(context)
        } catch (t: Throwable) {
            failed = true
            Log.w(TAG, "libmpv could not start; not trying again in this process", t)
            return null
        }
        // Its own session, not the ExoPlayer's: that one also carries [LoudnessBooster], and libmpv
        // does its own boost. libmpv is moved to it only once the equaliser is on.
        val session = context.getSystemService(AudioManager::class.java).generateAudioSessionId()
        equaliser = SessionEqualiser(context, session, onAttached = engine::useAudioSession)
        _active.value = engine
        return engine
    }

    private const val TAG = "MpvHolder"

    fun release() {
        val engine = _active.value ?: return
        _active.value = null
        _inUse.value = false
        engine.dispose()
        equaliser?.release()
        equaliser = null
    }
}
