package com.abdullah.omniplay.player

import android.content.Context
import android.media.audiofx.AudioEffect
import android.media.audiofx.Equalizer
import android.util.Log
import com.abdullah.omniplay.data.EqualiserBands
import com.abdullah.omniplay.data.EqualiserChoice
import com.abdullah.omniplay.data.EqualiserStore
import com.abdullah.omniplay.data.levelsFor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** [REFUSED] is a phone that will not give us the effect; the sound then plays unchanged. */
enum class EqualiserStatus { OFF, ON, REFUSED }

/**
 * The phone's equaliser effect on libmpv's audio session, following [EqualiserStore]. Media3 does
 * not use it: its sound goes through the app's own engine ([SoundProcessor]).
 *
 * It is tied to a player, not to a screen: [MpvHolder] makes one with its player and releases it
 * with the player. The effect itself exists only while
 * the equaliser is switched on, so when it is off nothing at all sits in the sound's way.
 *
 * [onAttached] is told of the session once the effect is on it. Main thread only.
 */
class SessionEqualiser(
    context: Context,
    private var sessionId: Int,
    private val onAttached: (Int) -> Unit = {},
) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var choice = EqualiserChoice()
    private var effect: Equalizer? = null

    private val _status = MutableStateFlow(EqualiserStatus.OFF)
    val status: StateFlow<EqualiserStatus> = _status.asStateFlow()

    init {
        val heard = EqualiserStore.heard(context)
        scope.launch {
            heard.collect {
                choice = it
                apply()
            }
        }
    }

    /** The player moved to another session: an effect on the old one is attached to nothing. */
    fun moveTo(sessionId: Int) {
        if (sessionId == this.sessionId) return
        detach()
        this.sessionId = sessionId
        apply()
    }

    private fun apply() {
        // No session yet; and 0 would be the sound of the whole phone.
        if (!choice.on || sessionId <= 0) {
            detach()
            _status.value = EqualiserStatus.OFF
            return
        }
        // An effect dies with the phone's audio service, so one that fails is made anew, once.
        val works = effect?.let(::configure) == true || attach()
        _status.value = if (works) EqualiserStatus.ON else EqualiserStatus.REFUSED
    }

    private fun attach(): Boolean {
        detach()
        val made = attempt { Equalizer(PRIORITY, sessionId) } ?: return false
        effect = made
        if (!configure(made)) {
            detach()
            return false
        }
        // Another app's equaliser can take the session over; ours is set again once it lets go.
        attempt { made.setControlStatusListener { _, ours -> if (ours && effect === made) configure(made) } }
        onAttached(sessionId)
        return true
    }

    private fun configure(equalizer: Equalizer): Boolean = attempt {
        val bands = equalizer.bands()
        check(bands.usable) { "no usable bands: $bands" }
        levelsFor(choice.curve, bands).forEachIndexed { band, level ->
            equalizer.setBandLevel(band.toShort(), level.toShort())
        }
        // The one call here that reports failure without throwing.
        equalizer.setEnabled(true) == AudioEffect.SUCCESS
    } == true

    private fun detach() {
        effect?.let { attempt { it.release() } }
        effect = null
    }

    fun release() {
        scope.cancel()
        detach()
        _status.value = EqualiserStatus.OFF
    }

    companion object {
        /** Above the 0 that equaliser apps use, so the levels set here are the ones that count. */
        private const val PRIORITY = 1_000

        /** The phone's bands, or null when it offers no equaliser. Leaves no effect behind. */
        fun bandsOfPhone(sessionId: Int): EqualiserBands? {
            if (sessionId <= 0) return null
            val equalizer = attempt { Equalizer(0, sessionId) } ?: return null
            return try {
                attempt { equalizer.bands() }?.takeIf { it.usable }
            } finally {
                attempt { equalizer.release() }
            }
        }

        private fun Equalizer.bands(): EqualiserBands {
            val range = bandLevelRange
            return EqualiserBands(
                // The phone answers in thousandths of a hertz.
                centresHz = List(numberOfBands.toInt()) { getCenterFreq(it.toShort()) / 1_000 },
                minMb = range[0].toInt(),
                maxMb = range[1].toInt(),
            )
        }

        /** Phones differ in what they throw here, and none of it is worth stopping the sound for. */
        private fun <T> attempt(block: () -> T): T? = runCatching(block)
            .onFailure { Log.w("SessionEqualiser", "the phone's equaliser effect failed", it) }
            .getOrNull()
    }
}
