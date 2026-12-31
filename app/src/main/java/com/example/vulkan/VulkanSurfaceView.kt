package com.example.vulkan

import android.content.Context
import android.graphics.PixelFormat
import android.view.SurfaceHolder
import android.view.SurfaceView

/**
 * SurfaceView that hands its ANativeWindow straight to the native Vulkan engine and
 * reports surface size changes back to Compose (for Kotlin-side label projection).
 */
class VulkanSurfaceView(context: Context) : SurfaceView(context), SurfaceHolder.Callback {
    var onSurfaceReady: ((Int, Int) -> Unit)? = null
    var onSurfaceResized: ((Int, Int) -> Unit)? = null
    var onSurfaceDestroyedCallback: (() -> Unit)? = null

    init {
        holder.addCallback(this)
        holder.setFormat(PixelFormat.OPAQUE)
    }

    private fun currentWidth(): Int = width.coerceAtLeast(1)
    private fun currentHeight(): Int = height.coerceAtLeast(1)

    override fun surfaceCreated(holder: SurfaceHolder) {
        val w = currentWidth()
        val h = currentHeight()
        NativeVulkan.surfaceCreated(holder.surface, w, h)
        onSurfaceReady?.invoke(w, h)
    }

    override fun surfaceChanged(holder: SurfaceHolder, format: Int, width: Int, height: Int) {
        val w = width.coerceAtLeast(1)
        val h = height.coerceAtLeast(1)
        NativeVulkan.surfaceChanged(w, h)
        onSurfaceResized?.invoke(w, h)
    }

    override fun surfaceDestroyed(holder: SurfaceHolder) {
        NativeVulkan.surfaceDestroyed()
        onSurfaceDestroyedCallback?.invoke()
    }

    fun releaseNative() {
        // Ensure the render thread is joined even if surfaceDestroyed never fires.
        NativeVulkan.surfaceDestroyed()
        onSurfaceReady = null
        onSurfaceResized = null
        onSurfaceDestroyedCallback = null
    }
}
