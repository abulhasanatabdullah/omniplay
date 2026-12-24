package com.abdullah.omniplay.player

import android.content.Context
import com.abdullah.omniplay.data.History
import com.abdullah.omniplay.data.ResumeStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * The process's one [FailoverEngine], with the bookkeeping that has to happen whether or not a
 * player screen exists: resume positions, history and the move to libmpv.
 *
 * Like the players, it lives as long as [PlaybackService]. Main thread only.
 */
object PlaybackController {

    private var engine: FailoverEngine? = null
    private var scope: CoroutineScope? = null

    fun engine(context: Context): FailoverEngine = engine ?: create(context.applicationContext)

    private fun create(app: Context): FailoverEngine {
        val created = FailoverEngine(app, Media3Engine(PlayerHolder.get(app)))
        engine = created
        val ledger = PlaybackLedger()
        scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate).also {
            it.launch {
                created.state.collect { s ->
                    val step = ledger.next(s.currentId, s.positionMs, s.durationMs, s.playing)
                    step.save?.let { at -> ResumeStore.save(app, at.id, at.positionMs, at.durationMs) }
                    step.started?.let { id -> History.get(app).record(id) }
                }
            }
        }
        return created
    }

    /** Before the players are released. Only [PlaybackService] calls this. */
    fun release() {
        scope?.cancel()
        scope = null
        engine?.dispose()
        engine = null
    }
}
