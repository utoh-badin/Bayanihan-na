package com.example.gl

import android.opengl.GLES20
import androidx.compose.ui.graphics.Color
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Interleaved triangle mesh: (px, py, pz, nx, ny, nz, r, g, b, a) = 10 floats per vertex.
 * Lazily uploads geometry once into a GPU-resident VBO (GL_STATIC_DRAW) with safe client-buffer fallback.
 */
class ColorMesh(data: FloatArray, val vertexCount: Int) {
    val buffer: FloatBuffer = ByteBuffer.allocateDirect(data.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(data)
            position(0)
        }
    private val byteCount = data.size * 4
    private var vboId = 0
    private var vboAttempted = false

    private fun ensureVbo(): Int {
        if (!vboAttempted) {
            vboAttempted = true
            val ids = IntArray(1)
            GLES20.glGenBuffers(1, ids, 0)
            if (ids[0] != 0) {
                vboId = ids[0]
                buffer.position(0)
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
                GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, byteCount, buffer, GLES20.GL_STATIC_DRAW)
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
            }
        }
        return vboId
    }

    fun draw(posLoc: Int, normLoc: Int, colLoc: Int) {
        val stride = 10 * 4
        val vbo = ensureVbo()
        if (vbo != 0) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
            GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, stride, 0)
            GLES20.glEnableVertexAttribArray(posLoc)

            GLES20.glVertexAttribPointer(normLoc, 3, GLES20.GL_FLOAT, false, stride, 3 * 4)
            GLES20.glEnableVertexAttribArray(normLoc)

            GLES20.glVertexAttribPointer(colLoc, 4, GLES20.GL_FLOAT, false, stride, 6 * 4)
            GLES20.glEnableVertexAttribArray(colLoc)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        } else {
            buffer.position(0)
            GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, stride, buffer)
            GLES20.glEnableVertexAttribArray(posLoc)

            buffer.position(3)
            GLES20.glVertexAttribPointer(normLoc, 3, GLES20.GL_FLOAT, false, stride, buffer)
            GLES20.glEnableVertexAttribArray(normLoc)

            buffer.position(6)
            GLES20.glVertexAttribPointer(colLoc, 4, GLES20.GL_FLOAT, false, stride, buffer)
            GLES20.glEnableVertexAttribArray(colLoc)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
        }
    }

    fun drawPositionOnly(posLoc: Int) {
        val stride = 10 * 4
        val vbo = ensureVbo()
        if (vbo != 0) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
            GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, stride, 0)
            GLES20.glEnableVertexAttribArray(posLoc)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        } else {
            buffer.position(0)
            GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, stride, buffer)
            GLES20.glEnableVertexAttribArray(posLoc)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
        }
    }
}

/**
 * Simple textured quad mesh for crisp expressive 3D face decals and contact shadows.
 * Interleaved: (px, py, pz, u, v) = 5 floats per vertex.
 */
class TexturedQuad(halfW: Float, halfH: Float, zOffset: Float = 0f, horizontal: Boolean = false) {
    val buffer: FloatBuffer
    val vertexCount = 6
    private val byteCount = 6 * 5 * 4
    private var vboId = 0
    private var vboAttempted = false

    init {
        val data = if (horizontal) {
            floatArrayOf(
                -halfW, zOffset, -halfH, 0f, 0f,
                -halfW, zOffset, halfH, 0f, 1f,
                halfW, zOffset, halfH, 1f, 1f,
                -halfW, zOffset, -halfH, 0f, 0f,
                halfW, zOffset, halfH, 1f, 1f,
                halfW, zOffset, -halfH, 1f, 0f,
            )
        } else {
            floatArrayOf(
                -halfW, halfH, zOffset, 0f, 0f,
                -halfW, -halfH, zOffset, 0f, 1f,
                halfW, -halfH, zOffset, 1f, 1f,
                -halfW, halfH, zOffset, 0f, 0f,
                halfW, -halfH, zOffset, 1f, 1f,
                halfW, halfH, zOffset, 1f, 0f,
            )
        }
        buffer = ByteBuffer.allocateDirect(data.size * 4)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(data)
                position(0)
            }
    }

    private fun ensureVbo(): Int {
        if (!vboAttempted) {
            vboAttempted = true
            val ids = IntArray(1)
            GLES20.glGenBuffers(1, ids, 0)
            if (ids[0] != 0) {
                vboId = ids[0]
                buffer.position(0)
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
                GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, byteCount, buffer, GLES20.GL_STATIC_DRAW)
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
            }
        }
        return vboId
    }

    fun bindAttribs(posLoc: Int, uvLoc: Int) {
        val stride = 5 * 4
        val vbo = ensureVbo()
        if (vbo != 0) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
            GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, stride, 0)
            GLES20.glEnableVertexAttribArray(posLoc)

            GLES20.glVertexAttribPointer(uvLoc, 2, GLES20.GL_FLOAT, false, stride, 3 * 4)
            GLES20.glEnableVertexAttribArray(uvLoc)
        } else {
            buffer.position(0)
            GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, stride, buffer)
            GLES20.glEnableVertexAttribArray(posLoc)

            buffer.position(3)
            GLES20.glVertexAttribPointer(uvLoc, 2, GLES20.GL_FLOAT, false, stride, buffer)
            GLES20.glEnableVertexAttribArray(uvLoc)
        }
    }

    fun unbindAttribs() {
        if (vboId != 0) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        }
    }

    fun drawBoundOnly() {
        GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
    }

    fun draw(posLoc: Int, uvLoc: Int) {
        bindAttribs(posLoc, uvLoc)
        drawBoundOnly()
        unbindAttribs()
    }
}

/**
 * Curved ellipsoid patch that hugs the front surface of a 3D chibi/animal head
 * so expressive eyes, lashes, blush, and mouths wrap seamlessly from every angle.
 */
class CurvedFacePatch(
    rx: Float,
    ry: Float,
    rz: Float,
    lonHalfRad: Float = 0.72f,
    latTopRad: Float = 0.56f,
    latBottomRad: Float = -0.58f,
    segX: Int = 16,
    segY: Int = 14,
) {
    val buffer: FloatBuffer
    val vertexCount: Int
    private val byteCount: Int
    private var vboId = 0
    private var vboAttempted = false

    init {
        val data = FloatArray(segX * segY * 6 * 5)
        var idx = 0

        fun putVert(u: Float, v: Float) {
            val lon = -lonHalfRad + u * (2f * lonHalfRad)
            val lat = latTopRad + v * (latBottomRad - latTopRad)
            val cosLat = cos(lat)
            data[idx++] = rx * cosLat * sin(lon)
            data[idx++] = ry * sin(lat)
            data[idx++] = rz * cosLat * cos(lon)
            data[idx++] = u
            data[idx++] = v
        }

        for (iy in 0 until segY) {
            val v0 = iy.toFloat() / segY
            val v1 = (iy + 1).toFloat() / segY
            for (ix in 0 until segX) {
                val u0 = ix.toFloat() / segX
                val u1 = (ix + 1).toFloat() / segX
                // Front-facing CCW winding (+Z outward)
                putVert(u0, v0)
                putVert(u0, v1)
                putVert(u1, v1)
                putVert(u0, v0)
                putVert(u1, v1)
                putVert(u1, v0)
            }
        }
        vertexCount = segX * segY * 6
        byteCount = data.size * 4
        buffer = ByteBuffer.allocateDirect(byteCount)
            .order(ByteOrder.nativeOrder())
            .asFloatBuffer()
            .apply {
                put(data)
                position(0)
            }
    }

    private fun ensureVbo(): Int {
        if (!vboAttempted) {
            vboAttempted = true
            val ids = IntArray(1)
            GLES20.glGenBuffers(1, ids, 0)
            if (ids[0] != 0) {
                vboId = ids[0]
                buffer.position(0)
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
                GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, byteCount, buffer, GLES20.GL_STATIC_DRAW)
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
            }
        }
        return vboId
    }

    fun draw(posLoc: Int, uvLoc: Int) {
        val stride = 5 * 4
        val vbo = ensureVbo()
        if (vbo != 0) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
            GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, stride, 0)
            GLES20.glEnableVertexAttribArray(posLoc)

            GLES20.glVertexAttribPointer(uvLoc, 2, GLES20.GL_FLOAT, false, stride, 3 * 4)
            GLES20.glEnableVertexAttribArray(uvLoc)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        } else {
            buffer.position(0)
            GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, stride, buffer)
            GLES20.glEnableVertexAttribArray(posLoc)

            buffer.position(3)
            GLES20.glVertexAttribPointer(uvLoc, 2, GLES20.GL_FLOAT, false, stride, buffer)
            GLES20.glEnableVertexAttribArray(uvLoc)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
        }
    }
}

/**
 * Simple horizontal UV-mapped triangle mesh used by WaterShaderProgram for animated shoreline foam & ripples.
 * Interleaved: (px, py, pz, u, v) = 5 floats per vertex.
 */
class WaterUvMesh(data: FloatArray, val vertexCount: Int) {
    val buffer: FloatBuffer = ByteBuffer.allocateDirect(data.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(data)
            position(0)
        }
    private val byteCount = data.size * 4
    private var vboId = 0
    private var vboAttempted = false

    private fun ensureVbo(): Int {
        if (!vboAttempted) {
            vboAttempted = true
            val ids = IntArray(1)
            GLES20.glGenBuffers(1, ids, 0)
            if (ids[0] != 0) {
                vboId = ids[0]
                buffer.position(0)
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
                GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, byteCount, buffer, GLES20.GL_STATIC_DRAW)
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
            }
        }
        return vboId
    }

    fun draw(posLoc: Int, uvLoc: Int) {
        val stride = 5 * 4
        val vbo = ensureVbo()
        if (vbo != 0) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vbo)
            GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, stride, 0)
            GLES20.glEnableVertexAttribArray(posLoc)

            GLES20.glVertexAttribPointer(uvLoc, 2, GLES20.GL_FLOAT, false, stride, 3 * 4)
            GLES20.glEnableVertexAttribArray(uvLoc)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        } else {
            buffer.position(0)
            GLES20.glVertexAttribPointer(posLoc, 3, GLES20.GL_FLOAT, false, stride, buffer)
            GLES20.glEnableVertexAttribArray(posLoc)

            buffer.position(3)
            GLES20.glVertexAttribPointer(uvLoc, 2, GLES20.GL_FLOAT, false, stride, buffer)
            GLES20.glEnableVertexAttribArray(uvLoc)

            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, vertexCount)
        }
    }
}

/**
 * Fullscreen NDC quad for dynamic resolution upscaling and optional lightweight FXAA post-process.
 */
class FullscreenQuad {
    private val data = floatArrayOf(
        -1f, -1f, 0f, 0f,
         1f, -1f, 1f, 0f,
         1f,  1f, 1f, 1f,
        -1f, -1f, 0f, 0f,
         1f,  1f, 1f, 1f,
        -1f,  1f, 0f, 1f,
    )
    private val buffer: FloatBuffer = ByteBuffer.allocateDirect(data.size * 4)
        .order(ByteOrder.nativeOrder())
        .asFloatBuffer()
        .apply {
            put(data)
            position(0)
        }
    private var vboId = 0
    private var vboAttempted = false

    fun draw(posLoc: Int, uvLoc: Int) {
        if (!vboAttempted) {
            vboAttempted = true
            val ids = IntArray(1)
            GLES20.glGenBuffers(1, ids, 0)
            if (ids[0] != 0) {
                vboId = ids[0]
                buffer.position(0)
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
                GLES20.glBufferData(GLES20.GL_ARRAY_BUFFER, data.size * 4, buffer, GLES20.GL_STATIC_DRAW)
                GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
            }
        }
        val stride = 4 * 4
        if (vboId != 0) {
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, vboId)
            GLES20.glVertexAttribPointer(posLoc, 2, GLES20.GL_FLOAT, false, stride, 0)
            GLES20.glEnableVertexAttribArray(posLoc)
            GLES20.glVertexAttribPointer(uvLoc, 2, GLES20.GL_FLOAT, false, stride, 2 * 4)
            GLES20.glEnableVertexAttribArray(uvLoc)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
            GLES20.glBindBuffer(GLES20.GL_ARRAY_BUFFER, 0)
        } else {
            buffer.position(0)
            GLES20.glVertexAttribPointer(posLoc, 2, GLES20.GL_FLOAT, false, stride, buffer)
            GLES20.glEnableVertexAttribArray(posLoc)
            buffer.position(2)
            GLES20.glVertexAttribPointer(uvLoc, 2, GLES20.GL_FLOAT, false, stride, buffer)
            GLES20.glEnableVertexAttribArray(uvLoc)
            GLES20.glDrawArrays(GLES20.GL_TRIANGLES, 0, 6)
        }
    }
}

/**
 * Procedural low-poly toy-clay mesh builder with flat facet normals for Nintendo miniature crispness.
 */
class MeshBuilder(initialCap: Int = 2048) {
    private var data = FloatArray(initialCap)
    private var size = 0

    private fun ensure(extra: Int) {
        if (size + extra > data.size) {
            val newCap = maxOf(data.size * 2, size + extra + 1024)
            data = data.copyOf(newCap)
        }
    }

    fun vertex(p: Vec3, n: Vec3, c: Color) {
        ensure(10)
        data[size++] = p.x
        data[size++] = p.y
        data[size++] = p.z
        data[size++] = n.x
        data[size++] = n.y
        data[size++] = n.z
        data[size++] = c.red
        data[size++] = c.green
        data[size++] = c.blue
        data[size++] = c.alpha
    }

    fun tri(a: Vec3, b: Vec3, c: Vec3, color: Color, smoothNormals: Boolean = false, center: Vec3 = Vec3(0f, 0f, 0f)) {
        if (smoothNormals) {
            vertex(a, (a - center).normalized(), color)
            vertex(b, (b - center).normalized(), color)
            vertex(c, (c - center).normalized(), color)
        } else {
            val n = (b - a).cross(c - a).normalized()
            vertex(a, n, color)
            vertex(b, n, color)
            vertex(c, n, color)
        }
    }

    fun quad(a: Vec3, b: Vec3, c: Vec3, d: Vec3, color: Color) {
        tri(a, b, c, color)
        tri(a, c, d, color)
    }

    fun addBox(cx: Float, cy: Float, cz: Float, sx: Float, sy: Float, sz: Float, color: Color) {
        val hx = sx * 0.5f
        val hy = sy * 0.5f
        val hz = sz * 0.5f
        val p000 = Vec3(cx - hx, cy - hy, cz - hz)
        val p100 = Vec3(cx + hx, cy - hy, cz - hz)
        val p110 = Vec3(cx + hx, cy + hy, cz - hz)
        val p010 = Vec3(cx - hx, cy + hy, cz - hz)
        val p001 = Vec3(cx - hx, cy - hy, cz + hz)
        val p101 = Vec3(cx + hx, cy - hy, cz + hz)
        val p111 = Vec3(cx + hx, cy + hy, cz + hz)
        val p011 = Vec3(cx - hx, cy + hy, cz + hz)

        // Front (+Z)
        quad(p001, p101, p111, p011, color)
        // Back (-Z)
        quad(p100, p000, p010, p110, color)
        // Left (-X)
        quad(p000, p001, p011, p010, color)
        // Right (+X)
        quad(p101, p100, p110, p111, color)
        // Top (+Y)
        quad(p011, p111, p110, p010, color)
        // Bottom (-Y)
        quad(p000, p100, p101, p001, color)
    }

    fun addCylinder(
        cx: Float,
        yBottom: Float,
        cz: Float,
        rBottom: Float,
        rTop: Float,
        height: Float,
        segments: Int,
        color: Color,
        capTop: Boolean = true,
        capBottom: Boolean = false,
        leanX: Float = 0f,
        leanZ: Float = 0f,
    ) {
        val topCenter = Vec3(cx + leanX, yBottom + height, cz + leanZ)
        val botCenter = Vec3(cx, yBottom, cz)
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / segments) * (2f * PI.toFloat())
            val c0 = cos(a0)
            val s0 = sin(a0)
            val c1 = cos(a1)
            val s1 = sin(a1)

            val b0 = Vec3(cx + c0 * rBottom, yBottom, cz + s0 * rBottom)
            val b1 = Vec3(cx + c1 * rBottom, yBottom, cz + s1 * rBottom)
            val t0 = Vec3(cx + leanX + c0 * rTop, yBottom + height, cz + leanZ + s0 * rTop)
            val t1 = Vec3(cx + leanX + c1 * rTop, yBottom + height, cz + leanZ + s1 * rTop)

            if (rTop > 0.001f) {
                quad(b1, b0, t0, t1, color)
            } else {
                tri(b1, b0, topCenter, color)
            }
            if (capTop && rTop > 0.001f) {
                tri(topCenter, t1, t0, color)
            }
            if (capBottom && rBottom > 0.001f) {
                tri(botCenter, b0, b1, color)
            }
        }
    }

    /**
     * Adds a chunky vehicle wheel whose axle aligns along the Z axis (for +X facing vehicles).
     */
    fun addWheelZ(cx: Float, cy: Float, cz: Float, radius: Float, width: Float, segments: Int, color: Color) {
        val hz = width * 0.5f
        val frontCenter = Vec3(cx, cy, cz + hz)
        val backCenter = Vec3(cx, cy, cz - hz)
        for (i in 0 until segments) {
            val a0 = (i.toFloat() / segments) * (2f * PI.toFloat())
            val a1 = ((i + 1).toFloat() / segments) * (2f * PI.toFloat())
            val c0 = cos(a0) * radius
            val s0 = sin(a0) * radius
            val c1 = cos(a1) * radius
            val s1 = sin(a1) * radius
            val f0 = Vec3(cx + c0, cy + s0, cz + hz)
            val f1 = Vec3(cx + c1, cy + s1, cz + hz)
            val b0 = Vec3(cx + c0, cy + s0, cz - hz)
            val b1 = Vec3(cx + c1, cy + s1, cz - hz)
            quad(b0, b1, f1, f0, color)
            tri(frontCenter, f0, f1, color)
            tri(backCenter, b1, b0, color)
        }
    }

    /**
     * Adds a sculpted palm/banana leaf segment blade from a -> b with gentle V-fold width.
     */
    fun addLeafBlade(a: Vec3, b: Vec3, halfWidthStart: Float, halfWidthEnd: Float, droop: Float, color: Color, darkColor: Color) {
        val dir = (b - a).normalized()
        val side = dir.cross(Vec3(0f, 1f, 0f)).let {
            if (it.x * it.x + it.y * it.y + it.z * it.z < 0.0001f) Vec3(1f, 0f, 0f) else it.normalized()
        }
        val aL = a - side * halfWidthStart - Vec3(0f, droop * 0.35f, 0f)
        val aR = a + side * halfWidthStart - Vec3(0f, droop * 0.35f, 0f)
        val bL = b - side * halfWidthEnd - Vec3(0f, droop, 0f)
        val bR = b + side * halfWidthEnd - Vec3(0f, droop, 0f)
        // Top lush faces
        quad(aL, bL, b, a, color)
        quad(a, b, bR, aR, color)
        // Underside faces so fronds look thick from low angles too
        quad(a, b, bL, aL, darkColor)
        quad(aR, bR, b, a, darkColor)
    }

    fun addSphere(
        cx: Float,
        cy: Float,
        cz: Float,
        rx: Float,
        ry: Float = rx,
        rz: Float = rx,
        latBands: Int = 8,
        lonBands: Int = 12,
        color: Color,
        smooth: Boolean = true,
    ) {
        val center = Vec3(cx, cy, cz)
        for (lat in 0 until latBands) {
            val t0 = (lat.toFloat() / latBands) * PI.toFloat()
            val t1 = ((lat + 1).toFloat() / latBands) * PI.toFloat()
            val sin0 = sin(t0)
            val cos0 = cos(t0)
            val sin1 = sin(t1)
            val cos1 = cos(t1)

            for (lon in 0 until lonBands) {
                val p0 = (lon.toFloat() / lonBands) * 2f * PI.toFloat()
                val p1 = ((lon + 1).toFloat() / lonBands) * 2f * PI.toFloat()

                val v00 = Vec3(cx + rx * sin0 * cos(p0), cy + ry * cos0, cz + rz * sin0 * sin(p0))
                val v01 = Vec3(cx + rx * sin0 * cos(p1), cy + ry * cos0, cz + rz * sin0 * sin(p1))
                val v10 = Vec3(cx + rx * sin1 * cos(p0), cy + ry * cos1, cz + rz * sin1 * sin(p0))
                val v11 = Vec3(cx + rx * sin1 * cos(p1), cy + ry * cos1, cz + rz * sin1 * sin(p1))

                if (lat != 0) tri(v00, v01, v11, color, smooth, center)
                if (lat != latBands - 1) tri(v00, v11, v10, color, smooth, center)
            }
        }
    }

    fun addPyramidRoof(cx: Float, yBase: Float, cz: Float, sx: Float, sz: Float, height: Float, color: Color) {
        val hx = sx * 0.5f
        val hz = sz * 0.5f
        val apex = Vec3(cx, yBase + height, cz)
        val p00 = Vec3(cx - hx, yBase, cz - hz)
        val p10 = Vec3(cx + hx, yBase, cz - hz)
        val p11 = Vec3(cx + hx, yBase, cz + hz)
        val p01 = Vec3(cx - hx, yBase, cz + hz)
        tri(p01, p11, apex, color)
        tri(p11, p10, apex, color)
        tri(p10, p00, apex, color)
        tri(p00, p01, apex, color)
    }

    fun addGableRoof(cx: Float, yBase: Float, cz: Float, sx: Float, sz: Float, height: Float, color: Color) {
        val hx = sx * 0.5f
        val hz = sz * 0.5f
        val rL = Vec3(cx - hx, yBase + height, cz)
        val rR = Vec3(cx + hx, yBase + height, cz)
        val p00 = Vec3(cx - hx, yBase, cz - hz)
        val p10 = Vec3(cx + hx, yBase, cz - hz)
        val p11 = Vec3(cx + hx, yBase, cz + hz)
        val p01 = Vec3(cx - hx, yBase, cz + hz)
        quad(p01, p11, rR, rL, color)
        quad(p10, p00, rL, rR, color)
        tri(p00, p01, rL, color)
        tri(p11, p10, rR, color)
    }

    /**
     * Adds an oriented box (useful for leaning palm fronds, diagonal straps, horns, boat outriggers).
     */
    fun addBeam(a: Vec3, b: Vec3, thickness: Float, color: Color) {
        val dir = (b - a).normalized()
        val ref = if (kotlin.math.abs(dir.y) > 0.9f) Vec3(1f, 0f, 0f) else Vec3(0f, 1f, 0f)
        val side = dir.cross(ref).normalized() * (thickness * 0.5f)
        val up = side.cross(dir).normalized() * (thickness * 0.5f)
        val a0 = a - side - up
        val a1 = a + side - up
        val a2 = a + side + up
        val a3 = a - side + up
        val b0 = b - side - up
        val b1 = b + side - up
        val b2 = b + side + up
        val b3 = b - side + up
        quad(a0, a1, b1, b0, color)
        quad(a1, a2, b2, b1, color)
        quad(a2, a3, b3, b2, color)
        quad(a3, a0, b0, b3, color)
        quad(b0, b1, b2, b3, color)
        quad(a3, a2, a1, a0, color)
    }

    /**
     * Smooth-shaded surface of revolution around Y with optional elliptical scaling,
     * center lean, and soft skirt/ruffle pleat waves. Produces seamless light-to-shadow
     * gradients ideal for sculpted clay/vinyl-toy torsos, puff sleeves, limbs, and skirts.
     */
    fun addSmoothLathe(
        profile: List<Pair<Float, Float>>, // (radius, y) from bottom to top
        segments: Int = 18,
        color: Color,
        scaleX: Float = 1f,
        scaleZ: Float = 1f,
        offsetX: Float = 0f,
        offsetZ: Float = 0f,
        capBottom: Boolean = true,
        capTop: Boolean = true,
        pleatAmp: Float = 0f,
        pleatFreq: Int = 0,
        bottomColor: Color = color,
        topColor: Color = color,
    ) {
        if (profile.size < 2) return
        val m = profile.size
        val twoPi = 2f * PI.toFloat()

        // Precompute radial slope normals (nr, ny) per profile ring
        val nrArr = FloatArray(m)
        val nyArr = FloatArray(m)
        for (j in 0 until m) {
            val prev = profile[maxOf(0, j - 1)]
            val next = profile[minOf(m - 1, j + 1)]
            val dr = next.first - prev.first
            val dy = next.second - prev.second
            val len = kotlin.math.sqrt(dr * dr + dy * dy).coerceAtLeast(1e-5f)
            nrArr[j] = dy / len
            nyArr[j] = -dr / len
        }

        val invSx = 1f / scaleX.coerceAtLeast(1e-3f)
        val invSz = 1f / scaleZ.coerceAtLeast(1e-3f)

        fun ringColor(j: Int): Color {
            val t = j.toFloat() / (m - 1).coerceAtLeast(1)
            return if (t <= 0.5f) {
                val u = t * 2f
                Color(
                    bottomColor.red + (color.red - bottomColor.red) * u,
                    bottomColor.green + (color.green - bottomColor.green) * u,
                    bottomColor.blue + (color.blue - bottomColor.blue) * u,
                    bottomColor.alpha + (color.alpha - bottomColor.alpha) * u,
                )
            } else {
                val u = (t - 0.5f) * 2f
                Color(
                    color.red + (topColor.red - color.red) * u,
                    color.green + (topColor.green - color.green) * u,
                    color.blue + (topColor.blue - color.blue) * u,
                    color.alpha + (topColor.alpha - color.alpha) * u,
                )
            }
        }

        fun posAt(j: Int, a: Float): Vec3 {
            val (baseR, y) = profile[j]
            val t = j.toFloat() / (m - 1).coerceAtLeast(1)
            val pleatFade = 1f - t * t * 0.85f
            val r = (baseR + pleatAmp * pleatFade * cos(a * pleatFreq)).coerceAtLeast(0f)
            return Vec3(
                offsetX + cos(a) * r * scaleX,
                y,
                offsetZ + sin(a) * r * scaleZ,
            )
        }

        fun normAt(j: Int, a: Float): Vec3 {
            val nr = nrArr[j]
            val ny = nyArr[j]
            val nx = cos(a) * nr * invSx
            val nz = sin(a) * nr * invSz
            return Vec3(nx, ny, nz).normalized()
        }

        for (j in 0 until m - 1) {
            val c0 = ringColor(j)
            val c1 = ringColor(j + 1)
            for (i in 0 until segments) {
                val a0 = (i.toFloat() / segments) * twoPi
                val a1 = ((i + 1).toFloat() / segments) * twoPi

                val b0 = posAt(j, a0)
                val b1 = posAt(j, a1)
                val t0 = posAt(j + 1, a0)
                val t1 = posAt(j + 1, a1)

                val nb0 = normAt(j, a0)
                val nb1 = normAt(j, a1)
                val nt0 = normAt(j + 1, a0)
                val nt1 = normAt(j + 1, a1)

                vertex(b1, nb1, c0)
                vertex(b0, nb0, c0)
                vertex(t0, nt0, c1)

                vertex(b1, nb1, c0)
                vertex(t0, nt0, c1)
                vertex(t1, nt1, c1)
            }
        }

        if (capBottom && profile.first().first > 0.002f) {
            val botCenter = Vec3(offsetX, profile.first().second, offsetZ)
            val nDown = Vec3(0f, -1f, 0f)
            for (i in 0 until segments) {
                val a0 = (i.toFloat() / segments) * twoPi
                val a1 = ((i + 1).toFloat() / segments) * twoPi
                vertex(botCenter, nDown, bottomColor)
                vertex(posAt(0, a0), nDown, bottomColor)
                vertex(posAt(0, a1), nDown, bottomColor)
            }
        }
        if (capTop && profile.last().first > 0.002f) {
            val topCenter = Vec3(offsetX, profile.last().second, offsetZ)
            val nUp = Vec3(0f, 1f, 0f)
            val last = m - 1
            for (i in 0 until segments) {
                val a0 = (i.toFloat() / segments) * twoPi
                val a1 = ((i + 1).toFloat() / segments) * twoPi
                vertex(topCenter, nUp, topColor)
                vertex(posAt(last, a1), nUp, topColor)
                vertex(posAt(last, a0), nUp, topColor)
            }
        }
    }

    /**
     * Smooth 3D torus/oval ring with optional yaw orientation—ideal for nerd eyeglass frames,
     * hair bands, collars, and round vinyl trim.
     */
    fun addTorusRing(
        cx: Float,
        cy: Float,
        cz: Float,
        majorRx: Float,
        majorRy: Float,
        tubeR: Float,
        yawDeg: Float = 0f,
        majorSegs: Int = 20,
        minorSegs: Int = 8,
        color: Color,
    ) {
        val twoPi = 2f * PI.toFloat()
        val yawRad = yawDeg * PI.toFloat() / 180f
        val cosY = cos(yawRad)
        val sinY = sin(yawRad)

        fun rotateY(v: Vec3): Vec3 = Vec3(
            v.x * cosY + v.z * sinY,
            v.y,
            -v.x * sinY + v.z * cosY,
        )

        fun vertAndNorm(u: Float, v: Float): Pair<Vec3, Vec3> {
            val cu = cos(u)
            val su = sin(u)
            val cv = cos(v)
            val sv = sin(v)
            // Center on ellipse in local XY plane
            val mx = majorRx * cu
            val my = majorRy * su
            // Radial direction in XY plane
            val localNorm = Vec3(cu * cv, su * cv, sv).normalized()
            val localPos = Vec3(mx + localNorm.x * tubeR, my + localNorm.y * tubeR, localNorm.z * tubeR)
            val worldPos = rotateY(localPos) + Vec3(cx, cy, cz)
            val worldNorm = rotateY(localNorm).normalized()
            return worldPos to worldNorm
        }

        for (i in 0 until majorSegs) {
            val u0 = (i.toFloat() / majorSegs) * twoPi
            val u1 = ((i + 1).toFloat() / majorSegs) * twoPi
            for (j in 0 until minorSegs) {
                val v0 = (j.toFloat() / minorSegs) * twoPi
                val v1 = ((j + 1).toFloat() / minorSegs) * twoPi

                val (p00, n00) = vertAndNorm(u0, v0)
                val (p10, n10) = vertAndNorm(u1, v0)
                val (p11, n11) = vertAndNorm(u1, v1)
                val (p01, n01) = vertAndNorm(u0, v1)

                vertex(p00, n00, color)
                vertex(p10, n10, color)
                vertex(p11, n11, color)

                vertex(p00, n00, color)
                vertex(p11, n11, color)
                vertex(p01, n01, color)
            }
        }
    }

    /**
     * Smooth sculpted variable-radius curved tube along a spline of (position, radius, scaleXZ)
     * control points—perfect for flowing feminine hair locks, bangs, curved horns, tails, and eyeglass temples.
     */
    fun addSmoothCurvedTube(
        points: List<Pair<Vec3, Float>>,
        segments: Int = 10,
        color: Color,
        scaleX: Float = 1f,
        scaleZ: Float = 1f,
        capEnds: Boolean = true,
    ) {
        if (points.size < 2) return
        val nPts = points.size
        val twoPi = 2f * PI.toFloat()

        // Compute tangent and stable orthonormal frame at each control point
        val tangents = Array(nPts) { Vec3(0f, 1f, 0f) }
        val normals = Array(nPts) { Vec3(1f, 0f, 0f) }
        val binormals = Array(nPts) { Vec3(0f, 0f, 1f) }

        for (k in 0 until nPts) {
            val prev = points[maxOf(0, k - 1)].first
            val next = points[minOf(nPts - 1, k + 1)].first
            val tan = (next - prev).normalized()
            tangents[k] = tan
            val ref = if (kotlin.math.abs(tan.y) < 0.88f) Vec3(0f, 1f, 0f) else Vec3(0f, 0f, 1f)
            val b = tan.cross(ref).normalized()
            val n = b.cross(tan).normalized()
            normals[k] = n
            binormals[k] = b
        }

        fun ringVertex(k: Int, a: Float): Pair<Vec3, Vec3> {
            val (center, rad) = points[k]
            val ca = cos(a)
            val sa = sin(a)
            val dir = (normals[k] * (ca * scaleX) + binormals[k] * (sa * scaleZ))
            val normDir = dir.normalized()
            return (center + dir * rad) to normDir
        }

        for (k in 0 until nPts - 1) {
            for (i in 0 until segments) {
                val a0 = (i.toFloat() / segments) * twoPi
                val a1 = ((i + 1).toFloat() / segments) * twoPi
                val (p00, n00) = ringVertex(k, a0)
                val (p01, n01) = ringVertex(k, a1)
                val (p10, n10) = ringVertex(k + 1, a0)
                val (p11, n11) = ringVertex(k + 1, a1)

                vertex(p00, n00, color)
                vertex(p01, n01, color)
                vertex(p11, n11, color)

                vertex(p00, n00, color)
                vertex(p11, n11, color)
                vertex(p10, n10, color)
            }
        }

        if (capEnds) {
            val (startP, startR) = points.first()
            if (startR > 0.002f) {
                val nStart = (tangents.first() * -1f).normalized()
                for (i in 0 until segments) {
                    val a0 = (i.toFloat() / segments) * twoPi
                    val a1 = ((i + 1).toFloat() / segments) * twoPi
                    vertex(startP, nStart, color)
                    vertex(ringVertex(0, a1).first, nStart, color)
                    vertex(ringVertex(0, a0).first, nStart, color)
                }
            }
            val last = nPts - 1
            val (endP, endR) = points[last]
            if (endR > 0.002f) {
                val nEnd = tangents[last]
                for (i in 0 until segments) {
                    val a0 = (i.toFloat() / segments) * twoPi
                    val a1 = ((i + 1).toFloat() / segments) * twoPi
                    vertex(endP, nEnd, color)
                    vertex(ringVertex(last, a0).first, nEnd, color)
                    vertex(ringVertex(last, a1).first, nEnd, color)
                }
            }
        }
    }

    /**
     * Smooth pillowed rounded-clay capsule/loaf box with soft normals (no sharp cube edges).
     */
    fun addSmoothRoundedBox(
        cx: Float,
        cy: Float,
        cz: Float,
        sx: Float,
        sy: Float,
        sz: Float,
        color: Color,
        latBands: Int = 8,
        lonBands: Int = 12,
    ) {
        val rx = sx * 0.5f
        val ry = sy * 0.5f
        val rz = sz * 0.5f
        val center = Vec3(cx, cy, cz)
        fun superPow(v: Float, p: Float): Float =
            if (v >= 0f) Math.pow(v.toDouble(), p.toDouble()).toFloat()
            else -Math.pow((-v).toDouble(), p.toDouble()).toFloat()

        val exp = 0.62f // Soft squircle / rounded toy cushion
        for (lat in 0 until latBands) {
            val t0 = (lat.toFloat() / latBands) * PI.toFloat()
            val t1 = ((lat + 1).toFloat() / latBands) * PI.toFloat()
            val sin0 = sin(t0)
            val cos0 = cos(t0)
            val sin1 = sin(t1)
            val cos1 = cos(t1)

            for (lon in 0 until lonBands) {
                val p0 = (lon.toFloat() / lonBands) * 2f * PI.toFloat()
                val p1 = ((lon + 1).toFloat() / lonBands) * 2f * PI.toFloat()

                val v00 = Vec3(cx + rx * superPow(sin0 * cos(p0), exp), cy + ry * superPow(cos0, exp), cz + rz * superPow(sin0 * sin(p0), exp))
                val v01 = Vec3(cx + rx * superPow(sin0 * cos(p1), exp), cy + ry * superPow(cos0, exp), cz + rz * superPow(sin0 * sin(p1), exp))
                val v10 = Vec3(cx + rx * superPow(sin1 * cos(p0), exp), cy + ry * superPow(cos1, exp), cz + rz * superPow(sin1 * sin(p0), exp))
                val v11 = Vec3(cx + rx * superPow(sin1 * cos(p1), exp), cy + ry * superPow(cos1, exp), cz + rz * superPow(sin1 * sin(p1), exp))

                if (lat != 0) tri(v00, v01, v11, color, true, center)
                if (lat != latBands - 1) tri(v00, v11, v10, color, true, center)
            }
        }
    }

    val isEmpty: Boolean get() = size == 0

    fun build(): ColorMesh = ColorMesh(data.copyOf(size), size / 10)
}
