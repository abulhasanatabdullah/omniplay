package com.abdullah.omniplay.player

import com.abdullah.omniplay.player.dsp.BassCorner
import com.abdullah.omniplay.player.dsp.Reverb
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class MpvFiltersTest {

    private fun graph(
        settings: SoundSettings = SoundSettings(),
        boost: Float = 0f,
        channels: Int = 2,
        impulse: String? = "ir.wav",
    ) = mpvFilterGraph(settings, boost, channels, impulse)

    private fun bands(vararg set: Pair<Int, Float>) = FloatArray(10).also { for ((band, db) in set) it[band] = db }

    private val everything = SoundSettings(
        bandsDb = bands(0 to 6f, 9 to -3.5f),
        bassDb = 9f,
        bassCorner = BassCorner.HIGH,
        punch = 0.5f,
        trebleDb = -4f,
        reverb = Reverb.Preset.HALL,
        reverbAmount = 0.3f,
        width = 1.5f,
        balance = 0.5f,
    )

    @Test
    fun `nothing set means no filter at all`() {
        assertEquals("", graph())
        assertEquals("", mpvAudioFilter(graph()))
        // A room with no strength, and a corner with no bass, change nothing.
        assertEquals("", graph(SoundSettings(reverb = Reverb.Preset.ROOM, bassCorner = BassCorner.LOW)))
    }

    @Test
    fun `only the bands that are moved get a filter`() {
        val graph = graph(SoundSettings(bandsDb = bands(0 to 6f, 5 to -2.5f)))
        assertTrue("equalizer=f=31.25:t=q:w=1.414:g=6," in graph)
        assertTrue("equalizer=f=1000:t=q:w=1.414:g=-2.5," in graph)
        assertEquals(2, Regex("equalizer=").findAll(graph).count())
        assertFalse("shelf" in graph)
        assertFalse("pan=" in graph)
        assertFalse("afir" in graph)
    }

    @Test
    fun `every control appears, in the engine's order`() {
        val graph = graph(everything, boost = 1f)
        val order = listOf(
            "aformat=sample_fmts=dblp:sample_rates=48000",
            "equalizer=",
            "highpass=f=25:",
            "lowshelf=f=120:t=s:w=1:g=9",
            "[pd][ph]amix",
            "highshelf=f=6000:t=s:w=1:g=-4",
            "afir=",
            "pan=stereo|c0=0.625*c0-0.125*c1|c1=-0.25*c0+1.25*c1",
            "clip(val(ch),-1,1)",
            "val(ch)-ld(4)*ld(9)",
            "val(ch)*ld(2)",
            "volume=1.9952623",
            "alimiter=limit=0.8912509",
        )
        val places = order.map { graph.indexOf(it) }
        assertTrue("$places in $graph", places.all { it >= 0 } && places == places.sorted())
    }

    @Test
    fun `a boost alone is limited, without headroom`() {
        val graph = graph(boost = 0.5f)
        assertTrue("volume=1.4125375" in graph)
        assertTrue("alimiter=" in graph)
        assertFalse("val(ch)*ld(2)" in graph)
        // Too small to be a step.
        assertEquals("", graph(boost = 0.01f))
    }

    @Test
    fun `width, balance and echo follow the channels`() {
        val space = SoundSettings(reverb = Reverb.Preset.ROOM, reverbAmount = 1f, width = 2f)
        val mono = graph(space, channels = 1)
        assertTrue("[rw]anull[rs]" in mono)
        assertFalse("pan=" in mono)
        // Surround is left as it is.
        assertEquals("", graph(space, channels = 6))
        assertNull(mpvReverbPreset(space, 6))
        assertFalse("afir" in graph(space, impulse = null))
    }

    @Test
    fun `numbers do not follow the phone's language`() {
        val before = Locale.getDefault()
        try {
            val english = graph(everything, boost = 1f)
            Locale.setDefault(Locale.forLanguageTag("bn-BD-u-nu-beng"))
            assertEquals(english, graph(everything, boost = 1f))
            Locale.setDefault(Locale.GERMANY)
            assertEquals(english, graph(everything, boost = 1f))
        } finally {
            Locale.setDefault(before)
        }
    }

    @Test
    fun `mpv is told the length of the graph`() {
        assertEquals("lavfi=graph=%9%volume=é", mpvAudioFilter("volume=é"))
    }

    @Test
    fun `the impulse is what the reverb adds to one impulse`() {
        val impulse = reverbImpulse(Reverb.Preset.ROOM, 2)
        val reverb = Reverb().apply {
            preset = Reverb.Preset.ROOM
            amount = 1f
            configure(MPV_FILTER_RATE, 2)
        }
        // Fed to both sides, the reverb's input is twice that of the impulse's one side.
        val both = FloatArray(impulse.size).also { it[0] = 1f; it[1] = 1f }
        reverb.process(both, both.size / 2)
        for (i in 2 until 20_000) assertTrue("frame ${i / 2}", abs(both[i] - 2 * impulse[i]) < 1e-5f)
        // No dry part left in it.
        assertEquals(0f, impulse[0], 1e-6f)
    }

    @Test
    fun `the impulse file is a float wav`() {
        val file = floatWav(floatArrayOf(0.5f, -1f, 0.25f, 0f), 2)
        val bytes = ByteBuffer.wrap(file).order(ByteOrder.LITTLE_ENDIAN)
        assertEquals("RIFF", String(file, 0, 4))
        assertEquals(file.size - 8, bytes.getInt(4))
        assertEquals("WAVEfmt ", String(file, 8, 8))
        assertEquals(3, bytes.getShort(20).toInt())
        assertEquals(2, bytes.getShort(22).toInt())
        assertEquals(MPV_FILTER_RATE, bytes.getInt(24))
        assertEquals(16, bytes.getInt(40))
        assertEquals(-1f, bytes.getFloat(48), 0f)
    }
}
