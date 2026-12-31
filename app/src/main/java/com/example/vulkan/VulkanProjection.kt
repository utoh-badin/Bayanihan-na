package com.example.vulkan

import android.opengl.Matrix
import com.example.game.GamePhase
import com.example.game.GameUiState
import com.example.gl.ScreenPoint
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.math.tan

/**
 * Pure-Kotlin mirror of the native Vulkan camera math (vulkan_engine.cpp computeCamera).
 * Used only for projecting 2D Compose tags onto the native 3D scene and for unprojecting
 * house-edit taps onto the ground plane. Matrices are column-major and target Vulkan clip
 * space (Y down, depth 0..1).
 */
object VulkanProjection {
    const val FOV_Y_DEG = 34f
    const val NEAR_Z = 1.0f
    const val FAR_Z = 140f

    private const val ISO_CAM_HEIGHT = 14.6f
    private const val ISO_CAM_OFFSET_Z = 20.6f
    private const val ISO_LOOK_HEIGHT = 0.55f
    private const val ISO_LOOK_OFFSET_Z = -0.8f

    private fun perspective(fovYDeg: Float, aspect: Float, nearZ: Float, farZ: Float): FloatArray {
        val f = 1f / tan(Math.toRadians((fovYDeg * 0.5f).toDouble())).toFloat()
        val m = FloatArray(16)
        m[0] = f / aspect
        m[5] = -f
        m[10] = farZ / (nearZ - farZ)
        m[11] = -1f
        m[14] = -(farZ * nearZ) / (farZ - nearZ)
        return m
    }

    private fun lookAt(
        ex: Float, ey: Float, ez: Float,
        tx: Float, ty: Float, tz: Float,
    ): FloatArray {
        var fx = tx - ex
        var fy = ty - ey
        var fz = tz - ez
        val fl = sqrt(fx * fx + fy * fy + fz * fz)
        if (fl > 1e-6f) { fx /= fl; fy /= fl; fz /= fl }
        var sx = fy * 0f - fz * 1f
        var sy = fz * 0f - fx * 0f
        var sz = fx * 1f - fy * 0f
        val sl = sqrt(sx * sx + sy * sy + sz * sz)
        if (sl > 1e-6f) { sx /= sl; sy /= sl; sz /= sl }
        val ux = sy * fz - sz * fy
        val uy = sz * fx - sx * fz
        val uz = sx * fy - sy * fx
        val m = FloatArray(16)
        m[0] = sx
        m[1] = ux
        m[2] = -fx
        m[3] = 0f
        m[4] = sy
        m[5] = uy
        m[6] = -fy
        m[7] = 0f
        m[8] = sz
        m[9] = uz
        m[10] = -fz
        m[11] = 0f
        m[12] = -(sx * ex + sy * ey + sz * ez)
        m[13] = -(ux * ex + uy * ey + uz * ez)
        m[14] = fx * ex + fy * ey + fz * ez
        m[15] = 1f
        return m
    }

    private fun mul(a: FloatArray, b: FloatArray): FloatArray {
        val r = FloatArray(16)
        for (col in 0..3) {
            for (row in 0..3) {
                var s = 0f
                for (k in 0..3) {
                    s += a[k * 4 + row] * b[col * 4 + k]
                }
                r[col * 4 + row] = s
            }
        }
        return r
    }

    fun viewProj(state: GameUiState, viewportW: Int, viewportH: Int): FloatArray {
        val view = when (state.phase) {
            GamePhase.INTRO -> lookAt(6.8f, 3.85f, 12.2f, -0.2f, 1.65f, -0.8f)
            GamePhase.CREATOR -> {
                val wide = viewportW > viewportH
                val offsetX = if (wide) 1.35f else 0.0f
                val targetY = if (wide) 1.02f else 0.25f
                val camZ = if (wide) 6.15f else 6.6f
                lookAt(offsetX, targetY + 0.92f, camZ, offsetX, targetY + 0.28f, 0f)
            }
            GamePhase.HOUSE_INTERIOR -> {
                val lookX = state.playerX * 0.22f
                val lookZ = state.playerZ * 0.14f - 0.15f
                lookAt(lookX + 1.8f, 12.2f, lookZ + 14.4f, lookX, 0.9f, lookZ)
            }
            GamePhase.TOWN_PLAZA -> {
                val lookX = state.playerX * 0.30f
                val lookZ = state.playerZ * 0.25f
                lookAt(lookX, 14.5f, lookZ + 17.6f, lookX, 0.7f, lookZ)
            }
            else -> lookAt(
                state.camX, ISO_CAM_HEIGHT, state.camZ + ISO_CAM_OFFSET_Z,
                state.camX, ISO_LOOK_HEIGHT, state.camZ + ISO_LOOK_OFFSET_Z,
            )
        }
        val aspect = viewportW.toFloat() / viewportH.coerceAtLeast(1).toFloat()
        return mul(perspective(FOV_Y_DEG, aspect, NEAR_Z, FAR_Z), view)
    }

    fun project(vp: FloatArray, wx: Float, wy: Float, wz: Float, viewportW: Int, viewportH: Int): ScreenPoint {
        val cx = vp[0] * wx + vp[4] * wy + vp[8] * wz + vp[12]
        val cy = vp[1] * wx + vp[5] * wy + vp[9] * wz + vp[13]
        val cz = vp[2] * wx + vp[6] * wy + vp[10] * wz + vp[14]
        val cw = vp[3] * wx + vp[7] * wy + vp[11] * wz + vp[15]
        if (cw <= 0.1f) return ScreenPoint(0f, 0f, false)
        val ndcX = cx / cw
        val ndcY = cy / cw
        val ndcZ = cz / cw
        if (ndcZ < 0f || ndcZ > 1f) return ScreenPoint(0f, 0f, false)
        val sx = (ndcX * 0.5f + 0.5f) * viewportW
        val sy = (ndcY * 0.5f + 0.5f) * viewportH
        val visible = sx >= -160f && sx <= viewportW + 160f && sy >= -120f && sy <= viewportH + 120f
        return ScreenPoint(sx, sy, visible)
    }

    /** Unprojects a screen tap onto the horizontal plane y = planeY (Vulkan clip space depth 0..1). */
    fun screenToGround(
        sx: Float,
        sy: Float,
        vp: FloatArray,
        viewportW: Int,
        viewportH: Int,
        planeY: Float = 0f,
    ): Pair<Float, Float>? {
        if (viewportW <= 0 || viewportH <= 0) return null
        val inv = FloatArray(16)
        if (!Matrix.invertM(inv, 0, vp, 0)) return null
        val ndcX = (sx / viewportW) * 2f - 1f
        val ndcY = (sy / viewportH) * 2f - 1f
        val near = FloatArray(4)
        val far = FloatArray(4)
        Matrix.multiplyMV(near, 0, inv, 0, floatArrayOf(ndcX, ndcY, 0f, 1f), 0)
        Matrix.multiplyMV(far, 0, inv, 0, floatArrayOf(ndcX, ndcY, 1f, 1f), 0)
        if (abs(near[3]) < 1e-6f || abs(far[3]) < 1e-6f) return null
        val nx = near[0] / near[3]
        val ny = near[1] / near[3]
        val nz = near[2] / near[3]
        val fx = far[0] / far[3]
        val fy = far[1] / far[3]
        val fz = far[2] / far[3]
        val dy = fy - ny
        if (abs(dy) < 1e-5f) return null
        val t = (planeY - ny) / dy
        if (t < 0f || t > 1.5f) return null
        return Pair(nx + (fx - nx) * t, nz + (fz - nz) * t)
    }
}
