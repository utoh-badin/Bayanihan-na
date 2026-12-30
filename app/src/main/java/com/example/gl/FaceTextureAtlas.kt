package com.example.gl

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.opengl.GLES20
import android.opengl.GLUtils
import com.example.game.Expression

enum class FaceSpecies {
    CHIBI_BABAE,
    CHIBI_LALAKI,
    TAMARAW,
    CHICKEN,
    ASKAL,
    MIGUEL,
}

enum class FaceFrame {
    NEUTRAL,
    HAPPY,
    JOY,
    SKEPTICAL,
    SURPRISED,
    BLINK,
    TALK,
}

/**
 * Generates crisp, expressive Nintendo/Animal-Crossing-style face decal textures
 * and soft radial contact shadow textures uploaded directly to OpenGL ES.
 */
class FaceTextureAtlas {
    private val cache = mutableMapOf<Pair<FaceSpecies, FaceFrame>, Int>()
    var shadowTexId: Int = 0
        private set
    var shadowChibiTexId: Int = 0
        private set
    var shadowTamarawTexId: Int = 0
        private set
    var shadowChickenTexId: Int = 0
        private set
    var shadowAskalTexId: Int = 0
        private set
    var shadowJeepTexId: Int = 0
        private set
    var shadowTricycleTexId: Int = 0
        private set
    var shadowMangoTexId: Int = 0
        private set
    var shadowTrashTexId: Int = 0
        private set
    var shadowHouseTexId: Int = 0
        private set
    var shadowNipaHutTexId: Int = 0
        private set
    var shadowHallTexId: Int = 0
        private set
    var shadowStallTexId: Int = 0
        private set
    var shadowBenchTexId: Int = 0
        private set
    var shadowCoconutTexId: Int = 0
        private set
    var shadowLeafTreeTexId: Int = 0
        private set
    var shadowBambooTexId: Int = 0
        private set
    var shadowBushTexId: Int = 0
        private set
    var shadowLampPostTexId: Int = 0
        private set
    var shadowSignpostTexId: Int = 0
        private set
    var shadowPoleFinialTexId: Int = 0
        private set

    fun initialize() {
        cache.clear()
        shadowTexId = uploadBitmap(createContactShadowBitmap())
        shadowChibiTexId = uploadBitmap(createChibiSilhouetteBitmap(FaceSpecies.CHIBI_BABAE))
        shadowTamarawTexId = uploadBitmap(createChibiSilhouetteBitmap(FaceSpecies.TAMARAW))
        shadowChickenTexId = uploadBitmap(createChibiSilhouetteBitmap(FaceSpecies.CHICKEN))
        shadowAskalTexId = uploadBitmap(createChibiSilhouetteBitmap(FaceSpecies.ASKAL))
        shadowJeepTexId = uploadBitmap(createJeepSilhouetteBitmap())
        shadowTricycleTexId = uploadBitmap(createTricycleSilhouetteBitmap())
        shadowMangoTexId = uploadBitmap(createMangoSilhouetteBitmap())
        shadowTrashTexId = uploadBitmap(createTrashSilhouetteBitmap())
        shadowHouseTexId = uploadBitmap(createHouseSilhouetteBitmap())
        shadowNipaHutTexId = uploadBitmap(createNipaHutSilhouetteBitmap())
        shadowHallTexId = uploadBitmap(createHallSilhouetteBitmap())
        shadowStallTexId = uploadBitmap(createStallSilhouetteBitmap())
        shadowBenchTexId = uploadBitmap(createBenchSilhouetteBitmap())
        shadowCoconutTexId = uploadBitmap(createCoconutSilhouetteBitmap())
        shadowLeafTreeTexId = uploadBitmap(createLeafTreeSilhouetteBitmap())
        shadowBambooTexId = uploadBitmap(createBambooSilhouetteBitmap())
        shadowBushTexId = uploadBitmap(createBushSilhouetteBitmap())
        shadowLampPostTexId = uploadBitmap(createLampPostSilhouetteBitmap())
        shadowSignpostTexId = uploadBitmap(createSignpostSilhouetteBitmap())
        shadowPoleFinialTexId = uploadBitmap(createPoleFinialSilhouetteBitmap())
    }

    fun getSilhouetteShadowTexture(species: FaceSpecies): Int = when (species) {
        FaceSpecies.TAMARAW -> shadowTamarawTexId
        FaceSpecies.CHICKEN -> shadowChickenTexId
        FaceSpecies.ASKAL -> shadowAskalTexId
        else -> shadowChibiTexId
    }

    fun getFaceTexture(species: FaceSpecies, expression: Expression, blinking: Boolean, talking: Boolean): Int {
        val frame = when {
            blinking -> FaceFrame.BLINK
            talking -> FaceFrame.TALK
            expression == Expression.JOY -> FaceFrame.JOY
            expression == Expression.SKEPTICAL -> FaceFrame.SKEPTICAL
            expression == Expression.SURPRISED -> FaceFrame.SURPRISED
            expression == Expression.HAPPY -> FaceFrame.HAPPY
            else -> FaceFrame.NEUTRAL
        }
        val key = species to frame
        return cache.getOrPut(key) { uploadBitmap(createFaceBitmap(species, frame)) }
    }

    private fun uploadBitmap(bmp: Bitmap): Int {
        val tex = IntArray(1)
        GLES20.glGenTextures(1, tex, 0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, tex[0])
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bmp, 0)
        bmp.recycle()
        return tex[0]
    }

    private fun createContactShadowBitmap(): Bitmap {
        val size = 128
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        val r = size * 0.49f
        p.shader = android.graphics.RadialGradient(
            size / 2f,
            size / 2f,
            r,
            intArrayOf(
                Color.argb(96, 62, 82, 126),
                Color.argb(60, 78, 98, 142),
                Color.argb(22, 94, 114, 156),
                Color.argb(0, 94, 114, 156),
            ),
            floatArrayOf(0f, 0.34f, 0.70f, 1f),
            android.graphics.Shader.TileMode.CLAMP,
        )
        c.drawCircle(size / 2f, size / 2f, r, p)
        return bmp
    }

    private fun shadowFillPaint(blurRadius: Float = 2.6f): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.FILL
        color = Color.argb(118, 60, 78, 122)
        maskFilter = android.graphics.BlurMaskFilter(blurRadius, android.graphics.BlurMaskFilter.Blur.NORMAL)
    }

    private fun createChibiSilhouetteBitmap(species: FaceSpecies): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = shadowFillPaint(2.8f)

        // Feet at bottom (+Y in bitmap = bottom = feet anchor, top = head)
        c.drawOval(RectF(42f, 102f, 59f, 119f), p)
        c.drawOval(RectF(69f, 102f, 86f, 119f), p)
        // Legs & Torso + Arms
        c.drawRoundRect(RectF(46f, 82f, 58f, 112f), 5f, 5f, p)
        c.drawRoundRect(RectF(70f, 82f, 82f, 112f), 5f, 5f, p)
        if (species == FaceSpecies.CHICKEN) {
            c.drawOval(RectF(36f, 54f, 92f, 100f), p)
            // Wing silhouettes
            c.drawOval(RectF(28f, 62f, 46f, 88f), p)
            c.drawOval(RectF(82f, 62f, 100f, 88f), p)
            // Head + cute comb bump on top
            c.drawOval(RectF(42f, 20f, 86f, 62f), p)
            c.drawOval(RectF(56f, 9f, 72f, 26f), p)
        } else {
            c.drawRoundRect(RectF(43f, 56f, 85f, 94f), 14f, 14f, p)
            // Outstretched chibi arms
            c.drawOval(RectF(29f, 62f, 47f, 86f), p)
            c.drawOval(RectF(81f, 62f, 99f, 86f), p)
            // Big Nintendo chibi head
            c.drawOval(RectF(35f, 18f, 93f, 68f), p)
            if (species == FaceSpecies.TAMARAW) {
                val hornPath = Path().apply {
                    moveTo(39f, 34f)
                    quadTo(18f, 24f, 26f, 8f)
                    lineTo(35f, 16f)
                    quadTo(33f, 26f, 44f, 30f)
                    close()
                    moveTo(89f, 34f)
                    quadTo(110f, 24f, 102f, 8f)
                    lineTo(93f, 16f)
                    quadTo(95f, 26f, 84f, 30f)
                    close()
                }
                c.drawPath(hornPath, p)
            } else if (species == FaceSpecies.ASKAL) {
                // Floppy askal ears + side wagging tail
                c.drawOval(RectF(26f, 26f, 42f, 52f), p)
                c.drawOval(RectF(86f, 26f, 102f, 52f), p)
                c.drawOval(RectF(82f, 82f, 102f, 96f), p)
            }
        }
        return bmp
    }

    private fun createJeepSilhouetteBitmap(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = shadowFillPaint(3.0f)

        // Jeepney silhouette facing +X (right side of bitmap)
        // Main passenger cabin + slightly shifted roof shadow
        c.drawRoundRect(RectF(14f, 32f, 88f, 96f), 10f, 10f, p)
        // Tapered front hood + chrome bumper
        c.drawRoundRect(RectF(82f, 38f, 114f, 90f), 8f, 8f, p)
        c.drawRoundRect(RectF(110f, 36f, 119f, 92f), 4f, 4f, p)
        // Rear passenger entry step
        c.drawRoundRect(RectF(8f, 46f, 18f, 82f), 4f, 4f, p)
        // Four chunky wheel arches
        c.drawRoundRect(RectF(26f, 26f, 46f, 36f), 4f, 4f, p)
        c.drawRoundRect(RectF(26f, 92f, 46f, 102f), 4f, 4f, p)
        c.drawRoundRect(RectF(82f, 27f, 100f, 38f), 4f, 4f, p)
        c.drawRoundRect(RectF(82f, 90f, 100f, 101f), 4f, 4f, p)
        // Iconic side mirrors
        c.drawOval(RectF(77f, 22f, 89f, 34f), p)
        c.drawOval(RectF(77f, 94f, 89f, 106f), p)
        return bmp
    }

    private fun createTricycleSilhouetteBitmap(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = shadowFillPaint(2.8f)

        // Compact tricycle cab + sidecar + nose facing +X
        c.drawRoundRect(RectF(22f, 26f, 94f, 102f), 14f, 14f, p)
        c.drawRoundRect(RectF(86f, 42f, 110f, 86f), 9f, 9f, p)
        // Wheels
        c.drawRoundRect(RectF(30f, 20f, 50f, 32f), 4f, 4f, p)
        c.drawRoundRect(RectF(30f, 96f, 50f, 108f), 4f, 4f, p)
        c.drawRoundRect(RectF(76f, 22f, 94f, 34f), 4f, 4f, p)
        c.drawRoundRect(RectF(76f, 94f, 94f, 106f), 4f, 4f, p)
        return bmp
    }

    private fun createMangoSilhouetteBitmap(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = shadowFillPaint(2.6f)

        // Crisp teardrop mango + little stem leaf
        val mango = Path().apply {
            moveTo(64f, 26f)
            cubicTo(94f, 30f, 98f, 76f, 72f, 102f)
            cubicTo(54f, 114f, 32f, 92f, 34f, 62f)
            cubicTo(36f, 38f, 48f, 24f, 64f, 26f)
            close()
        }
        c.drawPath(mango, p)
        c.save()
        c.rotate(28f, 76f, 28f)
        c.drawOval(RectF(66f, 14f, 94f, 34f), p)
        c.restore()
        return bmp
    }

    private fun createTrashSilhouetteBitmap(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = shadowFillPaint(2.6f)

        c.drawOval(RectF(26f, 42f, 78f, 96f), p)
        c.drawRoundRect(RectF(64f, 28f, 94f, 84f), 10f, 10f, p)
        c.drawOval(RectF(42f, 64f, 88f, 104f), p)
        return bmp
    }

    private fun createHouseSilhouetteBitmap(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = shadowFillPaint(3.2f)
        // Roof body & overhanging eaves (+Z front facing bitmap bottom)
        c.drawRoundRect(RectF(18f, 20f, 110f, 94f), 9f, 9f, p)
        // Front porch canopy / stoop step projection
        c.drawRoundRect(RectF(42f, 88f, 86f, 112f), 6f, 6f, p)
        return bmp
    }

    private fun createNipaHutSilhouetteBitmap(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = shadowFillPaint(3.2f)
        // Pyramidal nipa roof bevel silhouette
        c.drawRoundRect(RectF(20f, 22f, 108f, 96f), 12f, 12f, p)
        // Front bamboo ladder tab on bottom-left
        c.drawRoundRect(RectF(44f, 90f, 62f, 114f), 4f, 4f, p)
        return bmp
    }

    private fun createHallSilhouetteBitmap(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = shadowFillPaint(3.4f)
        // Wide civic hall roof
        c.drawRoundRect(RectF(16f, 22f, 118f, 92f), 9f, 9f, p)
        // Grand front veranda stairs
        c.drawRoundRect(RectF(44f, 86f, 90f, 112f), 5f, 5f, p)
        // Left flagpole silhouette
        c.drawCircle(12f, 88f, 7f, p)
        return bmp
    }

    private fun createStallSilhouetteBitmap(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = shadowFillPaint(2.8f)
        c.drawRoundRect(RectF(16f, 34f, 112f, 96f), 9f, 9f, p)
        return bmp
    }

    private fun createBenchSilhouetteBitmap(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = shadowFillPaint(2.6f)
        c.drawRoundRect(RectF(14f, 44f, 114f, 84f), 8f, 8f, p)
        return bmp
    }

    private fun createCoconutSilhouetteBitmap(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = shadowFillPaint(2.6f)
        // Trunk rising from bottom center (y=118) to crown (y=52)
        val trunk = Path().apply {
            moveTo(57f, 118f)
            quadTo(58f, 84f, 59f, 52f)
            lineTo(69f, 52f)
            quadTo(68f, 84f, 71f, 118f)
            close()
        }
        c.drawPath(trunk, p)
        // 7-frond spiky palm-star crown at top
        val fronds = Path().apply {
            moveTo(64f, 48f)
            lineTo(64f, 8f)
            lineTo(74f, 32f)
            lineTo(106f, 16f)
            lineTo(82f, 44f)
            lineTo(118f, 52f)
            lineTo(80f, 58f)
            lineTo(104f, 78f)
            lineTo(68f, 62f)
            lineTo(24f, 78f)
            lineTo(48f, 58f)
            lineTo(10f, 52f)
            lineTo(46f, 44f)
            lineTo(22f, 16f)
            lineTo(54f, 32f)
            close()
        }
        c.drawPath(fronds, p)
        c.drawCircle(64f, 48f, 14f, p)
        return bmp
    }

    private fun createLeafTreeSilhouetteBitmap(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = shadowFillPaint(3.0f)
        // Sturdy trunk at bottom
        c.drawRoundRect(RectF(54f, 72f, 74f, 118f), 6f, 6f, p)
        // Multi-lobe scalloped canopy
        c.drawCircle(64f, 48f, 32f, p)
        c.drawCircle(36f, 54f, 22f, p)
        c.drawCircle(92f, 54f, 22f, p)
        c.drawCircle(46f, 28f, 20f, p)
        c.drawCircle(82f, 28f, 20f, p)
        return bmp
    }

    private fun createBambooSilhouetteBitmap(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = shadowFillPaint(2.6f)
        c.drawRoundRect(RectF(55f, 44f, 63f, 116f), 4f, 4f, p)
        c.drawRoundRect(RectF(65f, 50f, 73f, 116f), 4f, 4f, p)
        c.drawOval(RectF(36f, 20f, 92f, 62f), p)
        c.drawOval(RectF(28f, 34f, 68f, 66f), p)
        c.drawOval(RectF(60f, 32f, 100f, 64f), p)
        return bmp
    }

    private fun createBushSilhouetteBitmap(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = shadowFillPaint(3.0f)
        c.drawOval(RectF(22f, 30f, 94f, 98f), p)
        c.drawOval(RectF(56f, 40f, 108f, 92f), p)
        c.drawOval(RectF(18f, 44f, 64f, 92f), p)
        return bmp
    }

    private fun createLampPostSilhouetteBitmap(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = shadowFillPaint(2.4f)
        // Slender pole rising from bottom center + bent lamp arm + glowing bulb silhouette
        c.drawRoundRect(RectF(56f, 26f, 66f, 118f), 4f, 4f, p)
        c.drawRoundRect(RectF(58f, 22f, 92f, 32f), 4f, 4f, p)
        c.drawCircle(92f, 32f, 12f, p)
        return bmp
    }

    private fun createSignpostSilhouetteBitmap(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = shadowFillPaint(2.4f)
        c.drawRoundRect(RectF(54f, 24f, 64f, 118f), 4f, 4f, p)
        c.drawRoundRect(RectF(36f, 22f, 102f, 48f), 5f, 5f, p)
        return bmp
    }

    private fun createPoleFinialSilhouetteBitmap(): Bitmap {
        val s = 128
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val p = shadowFillPaint(2.4f)
        c.drawRoundRect(RectF(58f, 24f, 70f, 118f), 5f, 5f, p)
        c.drawCircle(64f, 22f, 12f, p)
        return bmp
    }

    private fun createFaceBitmap(species: FaceSpecies, frame: FaceFrame): Bitmap {
        val s = 256
        val bmp = Bitmap.createBitmap(s, s, Bitmap.Config.ARGB_8888)
        val c = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        val eyeY = if (species == FaceSpecies.CHICKEN) 108f else 118f
        val eyeSep = if (species == FaceSpecies.TAMARAW) 60f else 54f
        val leftX = 128f - eyeSep
        val rightX = 128f + eyeSep

        // Rosy Nintendo blush cheeks
        val blushColor = when (species) {
            FaceSpecies.CHIBI_BABAE, FaceSpecies.CHICKEN -> Color.argb(145, 255, 118, 138)
            FaceSpecies.TAMARAW -> Color.argb(115, 238, 132, 120)
            else -> Color.argb(120, 248, 122, 130)
        }
        paint.style = Paint.Style.FILL
        paint.color = blushColor
        c.drawOval(RectF(leftX - 30f, eyeY + 28f, leftX + 22f, eyeY + 56f), paint)
        c.drawOval(RectF(rightX - 22f, eyeY + 28f, rightX + 30f, eyeY + 56f), paint)

        // Animal muzzle / nose patch accents
        if (species == FaceSpecies.TAMARAW) {
            paint.color = Color.rgb(184, 152, 128)
            c.drawOval(RectF(66f, 138f, 190f, 214f), paint)
            paint.color = Color.rgb(52, 38, 34)
            c.drawOval(RectF(96f, 162f, 112f, 178f), paint)
            c.drawOval(RectF(144f, 162f, 160f, 178f), paint)
        } else if (species == FaceSpecies.ASKAL) {
            paint.color = Color.rgb(248, 229, 204)
            c.drawOval(RectF(72f, 136f, 184f, 214f), paint)
            paint.color = Color.rgb(34, 30, 30)
            c.drawOval(RectF(108f, 146f, 148f, 174f), paint)
            paint.color = Color.argb(160, 255, 255, 255)
            c.drawOval(RectF(114f, 150f, 128f, 158f), paint)
        }

        // Expressive Eyebrows
        paint.style = Paint.Style.STROKE
        paint.strokeCap = Paint.Cap.ROUND
        paint.strokeWidth = 9f
        paint.color = when (species) {
            FaceSpecies.TAMARAW -> Color.rgb(48, 35, 30)
            FaceSpecies.ASKAL -> Color.rgb(108, 70, 38)
            FaceSpecies.CHICKEN -> Color.rgb(180, 62, 54)
            else -> Color.rgb(56, 38, 32)
        }
        when (frame) {
            FaceFrame.SKEPTICAL -> {
                c.drawLine(leftX - 18f, eyeY - 36f, leftX + 18f, eyeY - 26f, paint)
                c.drawLine(rightX - 18f, eyeY - 28f, rightX + 18f, eyeY - 40f, paint)
            }
            FaceFrame.SURPRISED -> {
                c.drawArc(RectF(leftX - 18f, eyeY - 56f, leftX + 18f, eyeY - 30f), 195f, 150f, false, paint)
                c.drawArc(RectF(rightX - 18f, eyeY - 56f, rightX + 18f, eyeY - 30f), 195f, 150f, false, paint)
            }
            FaceFrame.JOY -> {
                c.drawArc(RectF(leftX - 18f, eyeY - 48f, leftX + 18f, eyeY - 24f), 195f, 150f, false, paint)
                c.drawArc(RectF(rightX - 18f, eyeY - 48f, rightX + 18f, eyeY - 24f), 195f, 150f, false, paint)
            }
            else -> {
                c.drawArc(RectF(leftX - 16f, eyeY - 42f, leftX + 16f, eyeY - 22f), 200f, 140f, false, paint)
                c.drawArc(RectF(rightX - 16f, eyeY - 42f, rightX + 16f, eyeY - 22f), 200f, 140f, false, paint)
            }
        }

        // Eyes
        val ink = Color.rgb(30, 26, 28)
        when (frame) {
            FaceFrame.BLINK -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 11f
                paint.color = ink
                c.drawLine(leftX - 20f, eyeY + 6f, leftX + 20f, eyeY + 6f, paint)
                c.drawLine(rightX - 20f, eyeY + 6f, rightX + 20f, eyeY + 6f, paint)
            }
            FaceFrame.JOY -> {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 12f
                paint.color = ink
                c.drawArc(RectF(leftX - 22f, eyeY - 12f, leftX + 22f, eyeY + 26f), 195f, 150f, false, paint)
                c.drawArc(RectF(rightX - 22f, eyeY - 12f, rightX + 22f, eyeY + 26f), 195f, 150f, false, paint)
            }
            FaceFrame.SKEPTICAL -> {
                paint.style = Paint.Style.FILL
                paint.color = ink
                c.drawOval(RectF(leftX - 18f, eyeY - 6f, leftX + 18f, eyeY + 22f), paint)
                c.drawOval(RectF(rightX - 18f, eyeY - 6f, rightX + 18f, eyeY + 22f), paint)
                paint.color = Color.WHITE
                c.drawCircle(leftX - 5f, eyeY + 2f, 6f, paint)
                c.drawCircle(rightX - 5f, eyeY + 2f, 6f, paint)
                // Half-closed eyelid line
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 10f
                paint.color = ink
                c.drawLine(leftX - 22f, eyeY - 8f, leftX + 22f, eyeY - 4f, paint)
                c.drawLine(rightX - 22f, eyeY - 4f, rightX + 22f, eyeY - 8f, paint)
            }
            else -> {
                // Big glossy Animal Crossing / Nintendo eyes with double sparkle catchlights!
                val r = if (frame == FaceFrame.SURPRISED) 24f else 22f
                paint.style = Paint.Style.FILL
                paint.color = ink
                c.drawOval(RectF(leftX - r * 0.9f, eyeY - r, leftX + r * 0.9f, eyeY + r), paint)
                c.drawOval(RectF(rightX - r * 0.9f, eyeY - r, rightX + r * 0.9f, eyeY + r), paint)
                // Big upper sparkle
                paint.color = Color.WHITE
                c.drawCircle(leftX - 6f, eyeY - 8f, 8.5f, paint)
                c.drawCircle(rightX - 6f, eyeY - 8f, 8.5f, paint)
                // Tiny lower sparkle
                c.drawCircle(leftX + 7f, eyeY + 9f, 4.2f, paint)
                c.drawCircle(rightX + 7f, eyeY + 9f, 4.2f, paint)
                // Eyelashes for Babae & Aling Bebang
                if (species == FaceSpecies.CHIBI_BABAE || species == FaceSpecies.CHICKEN) {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 7f
                    paint.color = ink
                    c.drawLine(leftX - 17f, eyeY - 14f, leftX - 28f, eyeY - 22f, paint)
                    c.drawLine(rightX + 17f, eyeY - 14f, rightX + 28f, eyeY - 22f, paint)
                }
            }
        }

        // Cute Expressive Mouth (skip for chicken since she has a 3D beak!)
        if (species != FaceSpecies.CHICKEN) {
            val my = if (species == FaceSpecies.TAMARAW || species == FaceSpecies.ASKAL) 184f else 172f
            when (frame) {
                FaceFrame.JOY, FaceFrame.TALK -> {
                    val mPath = Path().apply {
                        moveTo(104f, my - 6f)
                        lineTo(152f, my - 6f)
                        quadTo(152f, my + 26f, 128f, my + 26f)
                        quadTo(104f, my + 26f, 104f, my - 6f)
                        close()
                    }
                    paint.style = Paint.Style.FILL
                    paint.color = Color.rgb(186, 54, 68)
                    c.drawPath(mPath, paint)
                    // Little pink tongue
                    paint.color = Color.rgb(255, 134, 148)
                    c.drawOval(RectF(114f, my + 8f, 142f, my + 25f), paint)
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 7f
                    paint.color = Color.rgb(74, 42, 42)
                    c.drawPath(mPath, paint)
                }
                FaceFrame.SURPRISED -> {
                    paint.style = Paint.Style.FILL
                    paint.color = Color.rgb(168, 56, 68)
                    c.drawOval(RectF(116f, my - 10f, 140f, my + 18f), paint)
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 6f
                    paint.color = Color.rgb(74, 42, 42)
                    c.drawOval(RectF(116f, my - 10f, 140f, my + 18f), paint)
                }
                FaceFrame.SKEPTICAL -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 8.5f
                    paint.color = Color.rgb(74, 42, 42)
                    c.drawLine(112f, my + 4f, 144f, my - 2f, paint)
                }
                else -> {
                    paint.style = Paint.Style.STROKE
                    paint.strokeWidth = 8.5f
                    paint.color = Color.rgb(74, 42, 42)
                    c.drawArc(RectF(108f, my - 18f, 148f, my + 12f), 18f, 144f, false, paint)
                }
            }
        }
        return bmp
    }
}
