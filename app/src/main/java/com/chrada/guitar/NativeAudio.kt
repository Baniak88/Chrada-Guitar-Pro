package com.chrada.guitar

internal object NativeAudio {
    init { System.loadLibrary("chrada") }
    external fun prepare(assets: android.content.res.AssetManager): Boolean
    external fun start(): Boolean
    external fun stop()
    external fun isRunning(): Boolean
    external fun pluck(string: Int, note: Int, velocity: Float, bank: Int = 0, technique: Int = 0)
    external fun release(string: Int)
    external fun tick(accent: Boolean)
    external fun setEffect(index: Int, amount: Float)
    /** The level the audio engine currently applies for an effect (for tests and diagnostics). */
    external fun effectLevel(index: Int): Float
    external fun setRenderEffect(handle: Long, index: Int, amount: Float)
    external fun createRender(): Long
    external fun renderEvent(handle: Long, string: Int, note: Int, velocity: Int, bank: Int, technique: Int)
    external fun renderFrames(handle: Long, output: ShortArray, frames: Int, rate: Int)
    external fun destroyRender(handle: Long)
}
