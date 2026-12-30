package com.example.gl

import android.content.Context
import android.graphics.SurfaceTexture
import android.opengl.GLSurfaceView
import android.util.Log
import android.view.TextureView
import javax.microedition.khronos.egl.EGL10
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.egl.EGLContext
import javax.microedition.khronos.egl.EGLDisplay
import javax.microedition.khronos.egl.EGLSurface
import javax.microedition.khronos.opengles.GL10

/**
 * Lightweight OpenGL ES 2.0 TextureView host that composites directly inside
 * Jetpack Compose without creating a separate SurfaceView layer (avoids
 * Android 14+ SurfaceSyncGroup 1000ms timeouts and fixes Compose z-ordering).
 */
class GLTextureView(context: Context) : TextureView(context), TextureView.SurfaceTextureListener {

    private var renderer: GLSurfaceView.Renderer? = null
    private var renderThread: RenderThread? = null
    private var paused = false

    init {
        isOpaque = true
        surfaceTextureListener = this
    }

    fun setRenderer(renderer: GLSurfaceView.Renderer) {
        this.renderer = renderer
    }

    fun onResume() {
        paused = false
        renderThread?.setPaused(false)
        val st = surfaceTexture
        if (st != null && renderThread == null && renderer != null) {
            startThread(st, width.coerceAtLeast(1), height.coerceAtLeast(1))
        }
    }

    fun onPause() {
        paused = true
        renderThread?.setPaused(true)
    }

    override fun onSurfaceTextureAvailable(surface: SurfaceTexture, width: Int, height: Int) {
        if (renderer != null) {
            startThread(surface, width.coerceAtLeast(1), height.coerceAtLeast(1))
        }
    }

    override fun onSurfaceTextureSizeChanged(surface: SurfaceTexture, width: Int, height: Int) {
        renderThread?.onResize(width.coerceAtLeast(1), height.coerceAtLeast(1))
    }

    override fun onSurfaceTextureDestroyed(surface: SurfaceTexture): Boolean {
        renderThread?.requestExit(wait = false)
        renderThread = null
        return true
    }

    override fun onSurfaceTextureUpdated(surface: SurfaceTexture) = Unit

    private fun startThread(surface: SurfaceTexture, width: Int, height: Int) {
        val r = renderer ?: return
        renderThread?.requestExit(wait = false)
        renderThread = RenderThread(surface, r, width, height, paused).apply {
            priority = (Thread.NORM_PRIORITY + 1).coerceAtMost(Thread.MAX_PRIORITY)
            start()
        }
    }

    private class RenderThread(
        private val surfaceTexture: SurfaceTexture,
        private val renderer: GLSurfaceView.Renderer,
        initialWidth: Int,
        initialHeight: Int,
        initialPaused: Boolean,
    ) : Thread("IslaGLThread") {

        private val lock = Object()
        @Volatile
        private var shouldExit = false
        @Volatile
        private var paused = initialPaused
        @Volatile
        private var pendingWidth = initialWidth
        @Volatile
        private var pendingHeight = initialHeight
        @Volatile
        private var sizeChanged = true

        fun setPaused(value: Boolean) {
            synchronized(lock) {
                paused = value
                lock.notifyAll()
            }
        }

        fun onResize(width: Int, height: Int) {
            synchronized(lock) {
                pendingWidth = width
                pendingHeight = height
                sizeChanged = true
                lock.notifyAll()
            }
        }

        fun requestExit(wait: Boolean = false) {
            synchronized(lock) {
                shouldExit = true
                paused = false
                lock.notifyAll()
            }
            if (wait) {
                try {
                    join(120)
                } catch (_: InterruptedException) {
                    currentThread().interrupt()
                }
            }
        }

        override fun run() {
            val egl = EGLContext.getEGL() as EGL10
            var eglDisplay: EGLDisplay = EGL10.EGL_NO_DISPLAY
            var eglContext: EGLContext = EGL10.EGL_NO_CONTEXT
            var eglSurface: EGLSurface = EGL10.EGL_NO_SURFACE

            try {
                eglDisplay = egl.eglGetDisplay(EGL10.EGL_DEFAULT_DISPLAY)
                if (eglDisplay == EGL10.EGL_NO_DISPLAY) {
                    Log.e(TAG, "eglGetDisplay failed")
                    return
                }
                val version = IntArray(2)
                if (!egl.eglInitialize(eglDisplay, version)) {
                    Log.e(TAG, "eglInitialize failed")
                    return
                }

                val eglConfig = chooseConfig(egl, eglDisplay) ?: run {
                    Log.e(TAG, "No compatible OpenGL ES 2.0 EGLConfig found")
                    return
                }

                val contextAttribs = intArrayOf(EGL_CONTEXT_CLIENT_VERSION, 2, EGL10.EGL_NONE)
                eglContext = egl.eglCreateContext(eglDisplay, eglConfig, EGL10.EGL_NO_CONTEXT, contextAttribs)
                if (eglContext == null || eglContext == EGL10.EGL_NO_CONTEXT) {
                    Log.e(TAG, "eglCreateContext failed")
                    return
                }

                eglSurface = egl.eglCreateWindowSurface(eglDisplay, eglConfig, surfaceTexture, null)
                if (eglSurface == null || eglSurface == EGL10.EGL_NO_SURFACE) {
                    Log.e(TAG, "eglCreateWindowSurface failed")
                    return
                }

                if (!egl.eglMakeCurrent(eglDisplay, eglSurface, eglSurface, eglContext)) {
                    Log.e(TAG, "eglMakeCurrent failed")
                    return
                }

                // Yield briefly so the Activity's initial SurfaceSyncGroup frame commits first
                try {
                    sleep(32L)
                } catch (_: InterruptedException) {
                    return
                }
                if (shouldExit) return

                val gl = eglContext.gl as GL10
                renderer.onSurfaceCreated(gl, eglConfig)

                while (true) {
                    var w: Int
                    var h: Int
                    var resized: Boolean
                    synchronized(lock) {
                        while (paused && !shouldExit) {
                            try {
                                lock.wait()
                            } catch (_: InterruptedException) {
                                shouldExit = true
                            }
                        }
                        if (shouldExit) break
                        w = pendingWidth
                        h = pendingHeight
                        resized = sizeChanged
                        sizeChanged = false
                    }

                    if (resized) {
                        renderer.onSurfaceChanged(gl, w, h)
                    }

                    val frameStart = System.nanoTime()
                    renderer.onDrawFrame(gl)
                    egl.eglSwapBuffers(eglDisplay, eglSurface)

                    // Only sleep on unthrottled software drivers (<4ms frame+swap); VSync-locked GPUs
                    // already block inside eglSwapBuffers so sleeping afterwards causes missed VSyncs.
                    val elapsedMs = (System.nanoTime() - frameStart) / 1_000_000L
                    if (elapsedMs < 4L) {
                        try {
                            sleep((12L - elapsedMs).coerceAtLeast(1L))
                        } catch (_: InterruptedException) {
                            if (shouldExit) break
                        }
                    }
                }
            } catch (t: Throwable) {
                Log.e(TAG, "GLTextureView render error", t)
            } finally {
                if (eglDisplay != EGL10.EGL_NO_DISPLAY) {
                    egl.eglMakeCurrent(eglDisplay, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_SURFACE, EGL10.EGL_NO_CONTEXT)
                    if (eglSurface != EGL10.EGL_NO_SURFACE) {
                        egl.eglDestroySurface(eglDisplay, eglSurface)
                    }
                    if (eglContext != EGL10.EGL_NO_CONTEXT) {
                        egl.eglDestroyContext(eglDisplay, eglContext)
                    }
                    egl.eglTerminate(eglDisplay)
                }
            }
        }

        private fun chooseConfig(egl: EGL10, display: EGLDisplay): EGLConfig? {
            val preferred = intArrayOf(
                EGL10.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES2_BIT,
                EGL10.EGL_SURFACE_TYPE, EGL10.EGL_WINDOW_BIT,
                EGL10.EGL_RED_SIZE, 8,
                EGL10.EGL_GREEN_SIZE, 8,
                EGL10.EGL_BLUE_SIZE, 8,
                EGL10.EGL_ALPHA_SIZE, 0,
                EGL10.EGL_DEPTH_SIZE, 16,
                EGL10.EGL_NONE,
            )
            val fallback = intArrayOf(
                EGL10.EGL_RENDERABLE_TYPE, EGL_OPENGL_ES2_BIT,
                EGL10.EGL_SURFACE_TYPE, EGL10.EGL_WINDOW_BIT,
                EGL10.EGL_DEPTH_SIZE, 16,
                EGL10.EGL_NONE,
            )
            val numConfig = IntArray(1)
            val configs = arrayOfNulls<EGLConfig>(1)
            if (egl.eglChooseConfig(display, preferred, configs, 1, numConfig) && numConfig[0] > 0) {
                return configs[0]
            }
            if (egl.eglChooseConfig(display, fallback, configs, 1, numConfig) && numConfig[0] > 0) {
                return configs[0]
            }
            return null
        }

        companion object {
            private const val TAG = "GLTextureView"
            private const val EGL_CONTEXT_CLIENT_VERSION = 0x3098
            private const val EGL_OPENGL_ES2_BIT = 0x0004
        }
    }
}
