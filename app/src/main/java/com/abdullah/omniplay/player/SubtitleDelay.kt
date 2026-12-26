package com.abdullah.omniplay.player

import android.content.Context
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ForwardingRenderer
import androidx.media3.exoplayer.Renderer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.exoplayer.text.TextOutput
import androidx.media3.exoplayer.text.TextRenderer

/**
 * Media3 has no subtitle-delay setting, so the delay is applied where subtitles are timed: the
 * text renderer is told a playback position that is [SubtitleDelay.ms] behind the real one, which
 * makes every cue appear that much later. A negative delay shows cues earlier.
 */
object SubtitleDelay {
    @Volatile
    var ms: Long = 0L
}

@OptIn(UnstableApi::class)
private class DelayedTextRenderer(delegate: Renderer) : ForwardingRenderer(delegate) {
    override fun render(positionUs: Long, elapsedRealtimeUs: Long) {
        super.render(positionUs - SubtitleDelay.ms * 1000L, elapsedRealtimeUs)
    }
}

/** A renderers factory whose subtitles honour [SubtitleDelay] and whose sound honours [AudioDelay]. */
@OptIn(UnstableApi::class)
internal class OmniRenderersFactory(
    context: Context,
    private val sound: SoundProcessor,
) : DefaultRenderersFactory(context) {
    override fun buildAudioSink(
        context: Context,
        enableFloatOutput: Boolean,
        enableAudioOutputPlaybackParams: Boolean,
    ): AudioSink =
        DelayedAudioSink(
            DefaultAudioSink.Builder(context)
                .setEnableFloatOutput(enableFloatOutput)
                .setEnableAudioOutputPlaybackParameters(enableAudioOutputPlaybackParams)
                .setAudioProcessorChain(HeardSilenceChain(sound))
                .build(),
        )

    override fun buildTextRenderers(
        context: Context,
        output: TextOutput,
        outputLooper: Looper,
        extensionRendererMode: Int,
        out: ArrayList<Renderer>,
    ) {
        val built = ArrayList<Renderer>()
        super.buildTextRenderers(context, output, outputLooper, extensionRendererMode, built)
        built.forEach { out.add(if (it is TextRenderer) DelayedTextRenderer(it) else it) }
    }
}

/** The most the delay can be set to, either way. */
const val MAX_SUBTITLE_DELAY_MS = 60_000L

/** Size of one step of the delay buttons. */
const val SUBTITLE_DELAY_STEP_MS = 100L
