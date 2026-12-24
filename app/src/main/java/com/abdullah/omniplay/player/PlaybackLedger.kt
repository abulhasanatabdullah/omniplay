package com.abdullah.omniplay.player

/** A place in a file worth handing to the resume store. */
internal data class Banked(val id: Long, val positionMs: Long, val durationMs: Long)

/** What one state change calls for: a position to save, a file that has just started, or neither. */
internal data class LedgerStep(val save: Banked? = null, val started: Long? = null)

/**
 * Follows playback from one state to the next. A file being left is already gone from the player
 * by the time that is reported, so the last position seen is kept here.
 */
internal class PlaybackLedger {

    private var id = -1L
    private var positionMs = 0L
    private var durationMs = 0L
    private var wasPlaying = false

    fun next(currentId: Long, position: Long, duration: Long, playing: Boolean): LedgerStep {
        var save: Banked? = null
        var started: Long? = null
        if (currentId != id) {
            save = banked()
            id = currentId
            // Nothing of the file just left may be saved under this one.
            positionMs = 0L
            durationMs = 0L
            wasPlaying = false
            started = currentId.takeIf { it >= 0 }
        }
        if (position > 0) positionMs = position
        if (duration > 0) durationMs = duration
        // A pause, or the end of the queue: there may be no screen left to save it later.
        if (wasPlaying && !playing) save = banked()
        wasPlaying = playing
        return LedgerStep(save, started)
    }

    /** Null for a file from outside the library, or one with no position seen yet. */
    private fun banked(): Banked? =
        if (id >= 0 && positionMs > 0) Banked(id, positionMs, durationMs) else null
}
