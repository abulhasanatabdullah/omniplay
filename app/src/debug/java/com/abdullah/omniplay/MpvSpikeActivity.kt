package com.abdullah.omniplay

import android.app.Activity
import android.os.Bundle
import android.util.Log
import android.view.SurfaceHolder
import android.view.SurfaceView
import dev.jdtech.mpv.MPVLib

/**
 * Spike: plays one file through libmpv on a bare SurfaceView, to see whether the LGPL build
 * runs on a phone at all. `am start -n .../.MpvSpikeActivity --es path /sdcard/...`.
 */
class MpvSpikeActivity : Activity(), SurfaceHolder.Callback {

    private var mpv: MPVLib? = null
    private lateinit var path: String

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        path = intent.getStringExtra("path") ?: error("no path extra")
        val view = SurfaceView(this)
        setContentView(view)
        view.holder.addCallback(this)
    }

    override fun surfaceCreated(holder: SurfaceHolder) {
        val lib = MPVLib.create(this) ?: error("MPVLib.create returned null")
        mpv = lib
        lib.setOptionString("vo", "gpu")
        lib.setOptionString("gpu-context", "android")
        lib.setOptionString("opengl-es", "yes")
        lib.setOptionString("hwdec", "mediacodec,mediacodec-copy")
        lib.setOptionString("ao", "audiotrack,opensles")
        lib.setOptionString("tls-verify", "no")
        lib.init()
        lib.attachSurface(holder.surface)
        lib.setOptionString("force-window", "yes")
        lib.command(arrayOf("loadfile", path))
        Thread {
            repeat(8) {
                Thread.sleep(1000)
                Log.i(
                    "MpvSpike",
                    "pos=${lib.getPropertyDouble("time-pos")} dur=${lib.getPropertyDouble("duration")} " +
                        "vcodec=${lib.getPropertyString("video-codec")} hwdec=${lib.getPropertyString("hwdec-current")} " +
                        "acodec=${lib.getPropertyString("audio-codec-name")} paused=${lib.getPropertyBoolean("pause")}",
                )
            }
        }.start()
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {}

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        mpv?.detachSurface()
    }

    override fun onDestroy() {
        mpv?.destroy()
        mpv = null
        super.onDestroy()
    }
}
