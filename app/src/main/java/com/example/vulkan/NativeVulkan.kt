package com.example.vulkan

import android.util.Log
import android.view.Surface

/**
 * Thin JNI facade over the native C++17 / Vulkan 1.1 engine (libisla_engine.so).
 * All methods are safe to call even when the native library failed to load.
 */
object NativeVulkan {
    private const val TAG = "NativeVulkan"

    @Volatile
    var available: Boolean = false
        private set

    init {
        try {
            System.loadLibrary("isla_engine")
            available = true
        } catch (t: Throwable) {
            Log.e(TAG, "Unable to load libisla_engine.so", t)
            available = false
        }
    }

    fun surfaceCreated(surface: Surface, width: Int, height: Int) {
        if (!available) return
        try {
            nativeSurfaceCreated(surface, width, height)
        } catch (t: Throwable) {
            Log.e(TAG, "surfaceCreated failed", t)
        }
    }

    fun surfaceChanged(width: Int, height: Int) {
        if (!available) return
        try {
            nativeSurfaceChanged(width, height)
        } catch (t: Throwable) {
            Log.e(TAG, "surfaceChanged failed", t)
        }
    }

    fun surfaceDestroyed() {
        if (!available) return
        try {
            nativeSurfaceDestroyed()
        } catch (t: Throwable) {
            Log.e(TAG, "surfaceDestroyed failed", t)
        }
    }

    fun setWorld(data: FloatArray) {
        if (!available) return
        nativeSetWorld(data)
    }

    fun setFrame(data: FloatArray) {
        if (!available) return
        nativeSetFrame(data)
    }

    fun setJoystick(x: Float, y: Float) {
        if (!available) return
        nativeSetJoystick(x, y)
    }

    fun onTouch(action: Int, x: Float, y: Float) {
        if (!available) return
        nativeOnTouch(action, x, y)
    }

    fun setCamera(yawRadians: Float, orbitDelta: Float) {
        if (!available) return
        nativeSetCamera(yawRadians, orbitDelta)
    }

    fun getMetrics(out: FloatArray) {
        if (!available || out.size < 5) return
        nativeGetMetrics(out)
    }

    private external fun nativeSurfaceCreated(surface: Surface, width: Int, height: Int)
    private external fun nativeSurfaceChanged(width: Int, height: Int)
    private external fun nativeSurfaceDestroyed()
    private external fun nativeSetWorld(data: FloatArray)
    private external fun nativeSetFrame(data: FloatArray)
    private external fun nativeSetJoystick(x: Float, y: Float)
    private external fun nativeOnTouch(action: Int, x: Float, y: Float)
    private external fun nativeSetCamera(yawRadians: Float, orbitDelta: Float)
    private external fun nativeGetMetrics(out: FloatArray)
}
