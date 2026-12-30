package com.example.gl

import android.opengl.Matrix
import androidx.compose.ui.graphics.Color
import kotlin.math.sqrt

data class Vec3(val x: Float, val y: Float, val z: Float) {
    operator fun plus(o: Vec3) = Vec3(x + o.x, y + o.y, z + o.z)
    operator fun minus(o: Vec3) = Vec3(x - o.x, y - o.y, z - o.z)
    operator fun times(s: Float) = Vec3(x * s, y * s, z * s)
    fun cross(o: Vec3) = Vec3(
        y * o.z - z * o.y,
        z * o.x - x * o.z,
        x * o.y - y * o.x,
    )
    fun normalized(): Vec3 {
        val len = sqrt(x * x + y * y + z * z)
        return if (len > 1e-6f) Vec3(x / len, y / len, z / len) else Vec3(0f, 1f, 0f)
    }
}

data class ScreenPoint(val x: Float, val y: Float, val visible: Boolean)

object Math3D {
    fun projectWorldToScreen(
        wx: Float,
        wy: Float,
        wz: Float,
        vpMatrix: FloatArray,
        viewportW: Int,
        viewportH: Int,
    ): ScreenPoint {
        val inVec = floatArrayOf(wx, wy, wz, 1f)
        val outVec = FloatArray(4)
        Matrix.multiplyMV(outVec, 0, vpMatrix, 0, inVec, 0)
        val w = outVec[3]
        if (w <= 0.1f) return ScreenPoint(0f, 0f, false)
        val ndcX = outVec[0] / w
        val ndcY = outVec[1] / w
        val ndcZ = outVec[2] / w
        if (ndcZ < -1f || ndcZ > 1f) return ScreenPoint(0f, 0f, false)
        val sx = (ndcX * 0.5f + 0.5f) * viewportW
        val sy = (1f - (ndcY * 0.5f + 0.5f)) * viewportH
        val visible = sx in -160f..(viewportW + 160f) && sy in -120f..(viewportH + 120f)
        return ScreenPoint(sx, sy, visible)
    }

    /**
     * Zero-allocation projection writing [sx, sy, visibleFlag (1f or 0f)] into [outXyzVis].
     */
    fun projectWorldToArray(
        wx: Float,
        wy: Float,
        wz: Float,
        vpMatrix: FloatArray,
        viewportW: Int,
        viewportH: Int,
        tmpIn: FloatArray,
        tmpOut: FloatArray,
        outXyzVis: FloatArray,
    ): Boolean {
        tmpIn[0] = wx
        tmpIn[1] = wy
        tmpIn[2] = wz
        tmpIn[3] = 1f
        Matrix.multiplyMV(tmpOut, 0, vpMatrix, 0, tmpIn, 0)
        val w = tmpOut[3]
        if (w <= 0.1f) {
            outXyzVis[0] = 0f
            outXyzVis[1] = 0f
            outXyzVis[2] = 0f
            return false
        }
        val ndcX = tmpOut[0] / w
        val ndcY = tmpOut[1] / w
        val ndcZ = tmpOut[2] / w
        if (ndcZ < -1f || ndcZ > 1f) {
            outXyzVis[0] = 0f
            outXyzVis[1] = 0f
            outXyzVis[2] = 0f
            return false
        }
        val sx = (ndcX * 0.5f + 0.5f) * viewportW
        val sy = (1f - (ndcY * 0.5f + 0.5f)) * viewportH
        val visible = sx >= -160f && sx <= viewportW + 160f && sy >= -120f && sy <= viewportH + 120f
        outXyzVis[0] = sx
        outXyzVis[1] = sy
        outXyzVis[2] = if (visible) 1f else 0f
        return visible
    }

    /**
     * Intersects a touch screen coordinate with the horizontal ground plane y = planeY.
     */
    fun unprojectToGround(
        sx: Float,
        sy: Float,
        vpMatrix: FloatArray,
        viewportW: Int,
        viewportH: Int,
        planeY: Float = 0f,
    ): Pair<Float, Float>? {
        val inv = FloatArray(16)
        if (!Matrix.invertM(inv, 0, vpMatrix, 0)) return null
        val ndcX = (sx / viewportW) * 2f - 1f
        val ndcY = 1f - (sy / viewportH) * 2f

        val near = FloatArray(4)
        val far = FloatArray(4)
        Matrix.multiplyMV(near, 0, inv, 0, floatArrayOf(ndcX, ndcY, -1f, 1f), 0)
        Matrix.multiplyMV(far, 0, inv, 0, floatArrayOf(ndcX, ndcY, 1f, 1f), 0)
        if (kotlin.math.abs(near[3]) < 1e-6f || kotlin.math.abs(far[3]) < 1e-6f) return null

        val nx = near[0] / near[3]
        val ny = near[1] / near[3]
        val nz = near[2] / near[3]
        val fx = far[0] / far[3]
        val fy = far[1] / far[3]
        val fz = far[2] / far[3]

        val dy = fy - ny
        if (kotlin.math.abs(dy) < 1e-5f) return null
        val t = (planeY - ny) / dy
        if (t < 0f || t > 1.5f) return null
        return Pair(nx + (fx - nx) * t, nz + (fz - nz) * t)
    }

    fun Color.toFloatRgba(out: FloatArray = FloatArray(4)): FloatArray {
        out[0] = red
        out[1] = green
        out[2] = blue
        out[3] = alpha
        return out
    }
}
