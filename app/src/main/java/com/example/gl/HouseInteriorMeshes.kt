package com.example.gl

import androidx.compose.ui.graphics.Color

class HouseInterior3D(
    val opaque: ColorMesh,
    val glass: ColorMesh? = null,
)

/**
 * Spacious soft pastel isometric cutaway interior of Bahay ni Pinsan Miguel:
 * - Left side: Player's own cozy guest bedroom (rounded bed, lamp, aparador, woven rug)
 * - Right side: Warm Filipino sala (banig rug, sofa, coffee table, dining table, exit mat)
 * - Open front (+Z) & right (+X) walls for a clean Link's Awakening / Animal Crossing diorama view!
 */
object HouseInteriorMeshes {

    const val ROOM_MIN_X = -6.0f
    const val ROOM_MAX_X = 6.0f
    const val ROOM_MIN_Z = -4.0f
    const val ROOM_MAX_Z = 4.0f

    const val BED_X = -4.6f
    const val BED_Z = -2.1f
    const val EXIT_X = 1.9f
    const val EXIT_Z = 4.1f
    const val MIGUEL_X = 0.65f
    const val MIGUEL_Z = 0.85f

    data class SolidBox(val minX: Float, val maxX: Float, val minZ: Float, val maxZ: Float)

    // Simple interior AABB obstacles so player walks cleanly around furniture & divider
    val COLLIDERS = listOf(
        // Divider wall segments between bedroom and sala (leaves wide doorway gap z = -1.1..2.4)
        SolidBox(-1.15f, -0.55f, -5.0f, -1.1f),
        SolidBox(-1.15f, -0.55f, 2.4f, 5.0f),
        // Player's cozy bed + nightstand
        SolidBox(-6.3f, -3.1f, -3.7f, -0.7f),
        SolidBox(-2.9f, -1.9f, -4.1f, -2.9f),
        // Bedroom aparador / wardrobe
        SolidBox(-6.8f, -5.2f, 0.8f, 3.0f),
        // Sala sofa & coffee table
        SolidBox(0.9f, 4.3f, -4.1f, -2.5f),
        SolidBox(1.5f, 3.7f, -1.9f, -0.6f),
        // Dining table
        SolidBox(3.4f, 5.9f, 0.9f, 2.7f),
    )

    fun build(): HouseInterior3D {
        val mb = MeshBuilder(8192)
        val gb = MeshBuilder(512)

        val plinthDark = Color(0xFF8C6239)
        val wallCream = Color(0xFFFFF6E5)
        val wallTrim = Color(0xFFBC8A5F)
        val woodLight = Color(0xFFE3C092)
        val woodAlt = Color(0xFFD5AD7B)
        val woodDark = Color(0xFF9C6644)
        val bamboo = Color(0xFFC89B5B)
        val windowSky = Color(0xFFCAE9FF)
        val glassTint = Color(red = 0.72f, green = 0.91f, blue = 1.0f, alpha = 0.62f)
        val mintSoft = Color(0xFF9FE0C3)
        val mintDeep = Color(0xFF6BC4A2)
        val coralSoft = Color(0xFFF5A39B)
        val creamSoft = Color(0xFFFFFBF2)
        val goldSoft = Color(0xFFFDE08D)

        // 1. Diorama plinth & thick cutaway walls
        mb.addBox(0f, -0.34f, 0f, 14.8f, 0.64f, 10.8f, plinthDark)
        // Alternating warm narra wood floor planks
        val plankCount = 10
        val plankDepth = 10.0f / plankCount
        for (i in 0 until plankCount) {
            val pz = -5.0f + plankDepth * (i + 0.5f)
            mb.addBox(0f, 0.0f, pz, 14.0f, 0.06f, plankDepth - 0.03f, if (i % 2 == 0) woodLight else woodAlt)
        }

        // Back wall (-Z) & left wall (-X) with cozy wood wainscoting
        mb.addBox(0f, 2.25f, -5.18f, 14.4f, 4.5f, 0.36f, wallCream)
        mb.addBox(0f, 0.58f, -4.96f, 14.0f, 1.1f, 0.08f, woodDark)
        mb.addBox(0f, 1.16f, -4.93f, 14.0f, 0.12f, 0.14f, wallTrim)

        mb.addBox(-7.18f, 2.25f, 0f, 0.36f, 4.5f, 10.4f, wallCream)
        mb.addBox(-6.96f, 0.58f, 0f, 0.08f, 1.1f, 10.0f, woodDark)
        mb.addBox(-6.93f, 1.16f, 0f, 0.14f, 0.12f, 10.0f, wallTrim)

        // Corner bamboo wall beams
        mb.addBox(-6.95f, 2.25f, -4.95f, 0.24f, 4.5f, 0.24f, woodDark)
        mb.addBox(6.95f, 2.25f, -4.95f, 0.24f, 4.5f, 0.24f, woodDark)
        mb.addBox(-6.95f, 2.25f, 4.95f, 0.24f, 4.5f, 0.24f, woodDark)
        // Subtle low floor border strip framing the open front & right cutaway edges
        mb.addBox(0f, 0.08f, 5.05f, 14.3f, 0.14f, 0.18f, woodDark)
        mb.addBox(7.05f, 0.08f, 0f, 0.18f, 0.14f, 10.2f, woodDark)

        // Capiz/Glass windows on back wall (bedroom + sala) and left wall
        fun addBackWindow(wx: Float, wy: Float, w: Float, h: Float) {
            mb.addBox(wx, wy, -4.98f, w + 0.24f, h + 0.24f, 0.12f, woodDark)
            mb.addBox(wx, wy, -5.01f, w, h, 0.04f, windowSky)
            // Capiz grid lattice
            mb.addBox(wx, wy, -4.94f, 0.06f, h, 0.04f, creamSoft)
            mb.addBox(wx, wy, -4.94f, w, 0.06f, 0.04f, creamSoft)
            gb.addBox(wx, wy, -4.90f, w, h, 0.03f, glassTint)
            mb.addBox(wx, wy - h * 0.5f - 0.10f, -4.86f, w + 0.36f, 0.10f, 0.24f, wallTrim)
        }
        addBackWindow(-4.2f, 2.65f, 2.2f, 1.45f)
        addBackWindow(2.6f, 2.65f, 2.8f, 1.45f)

        // Left wall window overlooking the yard
        mb.addBox(-6.98f, 2.65f, -0.9f, 0.12f, 1.45f + 0.24f, 2.1f + 0.24f, woodDark)
        mb.addBox(-7.01f, 2.65f, -0.9f, 0.04f, 1.45f, 2.1f, windowSky)
        mb.addBox(-6.94f, 2.65f, -0.9f, 0.04f, 1.45f, 0.06f, creamSoft)
        mb.addBox(-6.94f, 2.65f, -0.9f, 0.04f, 0.06f, 2.1f, creamSoft)
        gb.addBox(-6.90f, 2.65f, -0.9f, 0.03f, 1.45f, 2.1f, glassTint)

        // 2. Cute low bamboo/capiz room divider separating bedroom (left) and sala (right)
        // Leaves a spacious open doorway gap z ∈ [-1.1, 2.4]
        mb.addBox(-0.85f, 1.35f, -3.05f, 0.18f, 2.7f, 3.85f, wallCream)
        mb.addBox(-0.85f, 0.55f, -3.05f, 0.24f, 1.1f, 3.9f, woodDark)
        mb.addBox(-0.85f, 2.70f, -3.05f, 0.26f, 0.16f, 3.95f, bamboo)
        // Decorative upper capiz glass pane in divider
        gb.addBox(-0.85f, 1.95f, -3.05f, 0.04f, 1.0f, 2.8f, Color(0.95f, 0.96f, 0.92f, 0.55f))
        mb.addBox(-0.85f, 1.95f, -3.05f, 0.09f, 1.0f, 0.06f, bamboo)
        mb.addBox(-0.85f, 1.95f, -2.05f, 0.09f, 1.0f, 0.06f, bamboo)
        mb.addBox(-0.85f, 1.95f, -4.05f, 0.09f, 1.0f, 0.06f, bamboo)

        // Short front divider stub for balanced cozy framing
        mb.addBox(-0.85f, 0.95f, 3.7f, 0.22f, 1.9f, 2.55f, woodDark)
        mb.addBox(-0.85f, 1.92f, 3.7f, 0.28f, 0.14f, 2.65f, bamboo)

        // 3. PLAYER'S OWN BEDROOM (LEFT SIDE)
        // Soft round pastel rug beside bed
        mb.addCylinder(-3.8f, 0.03f, 0.6f, 1.55f, 1.55f, 0.04f, 20, mintSoft)
        mb.addCylinder(-3.8f, 0.04f, 0.6f, 1.20f, 1.20f, 0.04f, 18, creamSoft)

        // Cozy rounded wooden bed (headboard against left/back corner)
        mb.addSmoothRoundedBox(-4.65f, 0.36f, -2.15f, 2.85f, 0.52f, 2.25f, woodDark, latBands = 6, lonBands = 10)
        // Rounded wooden headboard
        mb.addSmoothRoundedBox(-6.0f, 0.92f, -2.15f, 0.26f, 1.45f, 2.38f, woodDark, latBands = 6, lonBands = 10)
        // Soft cream mattress + folded pastel mint blanket + fluffy pillow!
        mb.addSmoothRoundedBox(-4.58f, 0.72f, -2.15f, 2.62f, 0.36f, 2.04f, creamSoft, latBands = 7, lonBands = 12)
        mb.addSmoothRoundedBox(-4.10f, 0.80f, -2.15f, 1.72f, 0.32f, 2.12f, mintSoft, latBands = 7, lonBands = 12)
        mb.addSmoothRoundedBox(-4.92f, 0.90f, -2.15f, 0.36f, 0.20f, 2.12f, mintDeep, latBands = 5, lonBands = 10)
        // Fluffy twin pillow
        mb.addSmoothRoundedBox(-5.42f, 0.98f, -2.62f, 0.62f, 0.24f, 0.72f, Color.White, latBands = 6, lonBands = 10)
        mb.addSmoothRoundedBox(-5.42f, 0.98f, -1.68f, 0.62f, 0.24f, 0.72f, goldSoft, latBands = 6, lonBands = 10)

        // Bedside table + warm glowing table lamp
        mb.addSmoothRoundedBox(-2.45f, 0.42f, -3.55f, 0.88f, 0.84f, 0.82f, woodDark, latBands = 5, lonBands = 8)
        mb.addCylinder(-2.45f, 0.84f, -3.55f, 0.14f, 0.08f, 0.36f, 8, bamboo)
        mb.addSphere(-2.45f, 1.24f, -3.55f, 0.14f, latBands = 5, lonBands = 8, color = Color(0xFFFFF7B2))
        gb.addCylinder(-2.45f, 1.08f, -3.55f, 0.28f, 0.18f, 0.34f, 10, Color(1.0f, 0.96f, 0.78f, 0.72f))

        // Wooden aparador (wardrobe) on left wall
        mb.addSmoothRoundedBox(-6.0f, 1.15f, 1.95f, 1.15f, 2.25f, 1.95f, woodDark, latBands = 6, lonBands = 10)
        mb.addBox(-5.40f, 1.15f, 1.48f, 0.06f, 1.85f, 0.82f, wallTrim)
        mb.addBox(-5.40f, 1.15f, 2.42f, 0.06f, 1.85f, 0.82f, wallTrim)
        mb.addSphere(-5.34f, 1.15f, 1.84f, 0.06f, latBands = 4, lonBands = 6, color = goldSoft)
        mb.addSphere(-5.34f, 1.15f, 2.06f, 0.06f, latBands = 4, lonBands = 6, color = goldSoft)

        // Bedroom bayong woven basket & cute small plant
        mb.addSmoothRoundedBox(-5.8f, 0.32f, 3.65f, 0.75f, 0.62f, 0.65f, bamboo, latBands = 5, lonBands = 8)
        mb.addCylinder(-1.75f, 0.03f, -4.15f, 0.28f, 0.34f, 0.52f, 9, Color(0xFFD97757))
        mb.addSphere(-1.75f, 0.82f, -4.15f, 0.42f, 0.48f, 0.40f, latBands = 6, lonBands = 8, color = Color(0xFF4ADE80))

        // 4. SALA / LIVING AREA (RIGHT SIDE)
        // Colorful woven Filipino banig rug
        mb.addBox(2.6f, 0.04f, -1.6f, 5.2f, 0.04f, 4.0f, coralSoft)
        mb.addBox(2.6f, 0.05f, -1.6f, 4.6f, 0.04f, 3.4f, Color(0xFFF6DFB1))
        mb.addBox(2.6f, 0.06f, -1.6f, 3.2f, 0.04f, 2.1f, mintSoft)

        // Cozy rounded wooden sofa against back wall
        mb.addSmoothRoundedBox(2.6f, 0.42f, -3.3f, 3.15f, 0.56f, 1.18f, woodDark, latBands = 6, lonBands = 10)
        mb.addSmoothRoundedBox(2.6f, 0.66f, -3.2f, 2.85f, 0.34f, 0.96f, coralSoft, latBands = 6, lonBands = 10)
        mb.addSmoothRoundedBox(2.6f, 1.05f, -3.72f, 3.15f, 0.82f, 0.36f, coralSoft, latBands = 6, lonBands = 10)
        // Armrests + cute pastel pillows
        mb.addSmoothRoundedBox(1.12f, 0.72f, -3.25f, 0.30f, 0.58f, 1.12f, woodDark, latBands = 5, lonBands = 8)
        mb.addSmoothRoundedBox(4.08f, 0.72f, -3.25f, 0.30f, 0.58f, 1.12f, woodDark, latBands = 5, lonBands = 8)
        mb.addSmoothRoundedBox(1.62f, 0.92f, -3.40f, 0.56f, 0.46f, 0.24f, goldSoft, latBands = 5, lonBands = 8)
        mb.addSmoothRoundedBox(3.58f, 0.92f, -3.40f, 0.56f, 0.46f, 0.24f, mintSoft, latBands = 5, lonBands = 8)

        // Low coffee table with cups & little bowl of mangoes
        mb.addSmoothRoundedBox(2.6f, 0.46f, -1.25f, 1.95f, 0.14f, 1.02f, woodDark, latBands = 5, lonBands = 8)
        listOf(-0.78f, 0.78f).forEach { ox ->
            listOf(-0.34f, 0.34f).forEach { oz ->
                mb.addCylinder(2.6f + ox, 0.03f, -1.25f + oz, 0.07f, 0.08f, 0.42f, 6, wallTrim)
            }
        }
        mb.addCylinder(2.2f, 0.54f, -1.2f, 0.10f, 0.11f, 0.18f, 8, creamSoft)
        mb.addCylinder(2.5f, 0.54f, -1.35f, 0.10f, 0.11f, 0.18f, 8, mintSoft)
        mb.addCylinder(3.0f, 0.53f, -1.2f, 0.26f, 0.18f, 0.14f, 10, Color(0xFFD97757))
        mb.addSphere(2.94f, 0.68f, -1.22f, 0.11f, latBands = 5, lonBands = 6, color = Color(0xFFFBBF24))
        mb.addSphere(3.08f, 0.66f, -1.16f, 0.10f, latBands = 5, lonBands = 6, color = Color(0xFFFDE047))

        // Cute wooden dining table & 2 stools on the right
        mb.addSmoothRoundedBox(4.65f, 0.88f, 1.8f, 2.25f, 0.16f, 1.55f, wallTrim, latBands = 5, lonBands = 8)
        listOf(-0.92f, 0.92f).forEach { ox ->
            listOf(-0.56f, 0.56f).forEach { oz ->
                mb.addCylinder(4.65f + ox, 0.03f, 1.8f + oz, 0.08f, 0.09f, 0.84f, 6, woodDark)
            }
        }
        // Stools
        listOf(3.85f to 0.72f, 5.45f to 0.72f).forEach { (sx, sz) ->
            mb.addCylinder(sx, 0.44f, sz, 0.30f, 0.30f, 0.12f, 10, woodDark)
            mb.addCylinder(sx, 0.03f, sz, 0.12f, 0.14f, 0.42f, 8, bamboo)
        }
        // Rice pot centerpiece (kaldero)
        mb.addCylinder(4.65f, 0.96f, 1.8f, 0.24f, 0.26f, 0.28f, 10, Color(0xFFCBD5E1))
        mb.addSphere(4.65f, 1.24f, 1.8f, 0.24f, 0.10f, 0.24f, latBands = 4, lonBands = 8, color = Color(0xFFE2E8F0))

        // Corner indoor potted plant in sala
        mb.addCylinder(5.95f, 0.03f, -3.95f, 0.34f, 0.42f, 0.65f, 10, Color(0xFFD97757))
        mb.addSphere(5.95f, 1.05f, -3.95f, 0.52f, 0.62f, 0.48f, latBands = 6, lonBands = 8, color = Color(0xFF3FB86F))
        mb.addSphere(5.65f, 1.38f, -3.75f, 0.36f, 0.38f, 0.36f, latBands = 5, lonBands = 7, color = Color(0xFF66D17E))

        // Framed pastel artwork on back sala wall
        mb.addBox(0.35f, 2.75f, -4.94f, 1.15f, 1.35f, 0.08f, woodDark)
        mb.addBox(0.35f, 2.75f, -4.90f, 0.92f, 1.12f, 0.04f, Color(0xFFFFE5B8))
        mb.addSphere(0.35f, 2.86f, -4.87f, 0.22f, 0.22f, 0.04f, latBands = 5, lonBands = 7, color = Color(0xFFFF9AA2))
        mb.addBox(0.35f, 2.40f, -4.87f, 0.92f, 0.34f, 0.04f, mintSoft)

        // Welcome doormat & wooden doorway threshold marking Exit
        mb.addBox(EXIT_X, 0.045f, EXIT_Z + 0.15f, 1.65f, 0.04f, 0.92f, Color(0xFF0EA5A5))
        mb.addBox(EXIT_X, 0.055f, EXIT_Z + 0.15f, 1.40f, 0.04f, 0.68f, goldSoft)

        return HouseInterior3D(
            opaque = mb.build(),
            glass = gb.build(),
        )
    }
}
