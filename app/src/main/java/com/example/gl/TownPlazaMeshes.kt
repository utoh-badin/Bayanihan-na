package com.example.gl

import androidx.compose.ui.graphics.Color
import kotlin.math.cos
import kotlin.math.sin

class TownPlaza3D(
    val opaque: ColorMesh,
    val glass: ColorMesh? = null,
)

/**
 * Lightweight Phase 1 / MVP cutaway diorama of Town Plaza (Bayan / Poblacion).
 * Soft pastel clay/vinyl-toy Spanish-era / Lumang Bayan style:
 * - Centerpiece: Human-scale José Rizal monument on a tiered pastel stone pedestal with planters
 * - Ground: Radial brick/cobblestone paths leading to the 3 placeholder gates + Paradahan return
 * - Props: Wrought-iron benches, vintage glass lamp posts, trimmed bushes
 */
object TownPlazaMeshes {

    const val PLAZA_MIN_X = -9.6f
    const val PLAZA_MAX_X = 9.6f
    const val PLAZA_MIN_Z = -7.6f
    const val PLAZA_MAX_Z = 7.6f

    const val MONUMENT_RADIUS = 1.95f

    const val GATE_MALL_X = -8.7f
    const val GATE_MALL_Z = 0f

    const val GATE_GILID_X = 0f
    const val GATE_GILID_Z = -6.7f

    const val GATE_UKAY_X = 8.7f
    const val GATE_UKAY_Z = 0f

    const val GATE_PARADAHAN_X = 0f
    const val GATE_PARADAHAN_Z = 6.7f

    const val NPC_ROSA_X = -3.8f
    const val NPC_ROSA_Z = 2.85f

    const val NPC_BERTING_X = 4.0f
    const val NPC_BERTING_Z = -2.55f

    data class SolidBox(val minX: Float, val maxX: Float, val minZ: Float, val maxZ: Float)

    // Lightweight AABBs matching benches, corner planters, and gate pillars
    val COLLIDERS = listOf(
        // 4 wrought-iron benches around the plaza ring
        SolidBox(-4.35f, -2.75f, -3.55f, -2.65f),
        SolidBox(2.75f, 4.35f, 2.65f, 3.55f),
        SolidBox(-4.85f, -3.25f, 3.85f, 4.75f),
        SolidBox(3.25f, 4.85f, -4.75f, -3.85f),
        // Corner Spanish-era planter boxes
        SolidBox(-9.8f, -7.2f, -8.2f, -5.8f),
        SolidBox(7.2f, 9.8f, -8.2f, -5.8f),
        SolidBox(-9.8f, -7.2f, 5.8f, 8.2f),
        SolidBox(7.2f, 9.8f, 5.8f, 8.2f),
    )

    fun build(): TownPlaza3D {
        val mb = MeshBuilder(12288)
        val gb = MeshBuilder(768)

        val plinthStone = Color(0xFFA89984)
        val lawnPastel = Color(0xFF9EDB8C)
        val lawnTrim = Color(0xFF88CA76)
        val cobbleBase = Color(0xFFE7DAC6)
        val cobbleRing = Color(0xFFD9C7AE)
        val brickPath = Color(0xFFDCA68A)
        val brickEdge = Color(0xFFC98B6F)
        val creamStucco = Color(0xFFFFF4E0)
        val terracotta = Color(0xFFE07A5F)
        val warmStone = Color(0xFFEDE2D0)
        val warmStoneDark = Color(0xFFC8BA9F)
        val wroughtIron = Color(0xFF3A434C)
        val benchWood = Color(0xFFA86F48)
        val bushGreen = Color(0xFF56B870)
        val bushLight = Color(0xFF7AD284)
        val flowerCoral = Color(0xFFF59CA9)
        val flowerGold = Color(0xFFFDE08D)
        val bronzeRizal = Color(0xFF756051)
        val bronzeLight = Color(0xFF8E7766)
        val lampGlass = Color(red = 1.0f, green = 0.95f, blue = 0.74f, alpha = 0.68f)

        // 1. Cutaway floating plinth & manicured pastel plaza lawn
        mb.addBox(0f, -0.44f, 0f, 22.8f, 0.78f, 18.4f, plinthStone)
        mb.addBox(0f, -0.02f, 0f, 22.0f, 0.10f, 17.6f, lawnTrim)
        mb.addBox(0f, 0.02f, 0f, 21.2f, 0.08f, 16.8f, lawnPastel)

        // Subtle stone curb framing the cutaway edges
        mb.addBox(0f, 0.10f, -8.3f, 21.6f, 0.18f, 0.28f, warmStoneDark)
        mb.addBox(0f, 0.10f, 8.3f, 21.6f, 0.18f, 0.28f, warmStoneDark)
        mb.addBox(-10.7f, 0.10f, 0f, 0.28f, 0.18f, 16.8f, warmStoneDark)
        mb.addBox(10.7f, 0.10f, 0f, 0.28f, 0.18f, 16.8f, warmStoneDark)

        // 2. Radial brick / cobblestone paths pointing cleanly to the 3 gates + Paradahan return
        // West path -> Gate Pa-Mall
        mb.addBox(-5.2f, 0.055f, 0f, 8.8f, 0.05f, 2.7f, brickEdge)
        mb.addBox(-5.2f, 0.068f, 0f, 8.6f, 0.04f, 2.25f, brickPath)
        // East path -> Gate Pa-Ukay-Ukay & Agri Yard
        mb.addBox(5.2f, 0.055f, 0f, 8.8f, 0.05f, 2.7f, brickEdge)
        mb.addBox(5.2f, 0.068f, 0f, 8.6f, 0.04f, 2.25f, brickPath)
        // North path -> Gate Pa-Gilid-Gilid Shops
        mb.addBox(0f, 0.055f, -4.4f, 2.7f, 0.05f, 6.8f, brickEdge)
        mb.addBox(0f, 0.068f, -4.4f, 2.25f, 0.04f, 6.6f, brickPath)
        // South path -> Balik sa Paradahan
        mb.addBox(0f, 0.055f, 4.4f, 2.7f, 0.05f, 6.8f, brickEdge)
        mb.addBox(0f, 0.068f, 4.4f, 2.25f, 0.04f, 6.6f, brickPath)

        // Central circular cobblestone apron & stepped brick mosaic ring
        mb.addCylinder(0f, 0.04f, 0f, 4.85f, 4.85f, 0.05f, 24, brickEdge)
        mb.addCylinder(0f, 0.055f, 0f, 4.55f, 4.55f, 0.05f, 24, cobbleBase)
        mb.addCylinder(0f, 0.068f, 0f, 3.65f, 3.65f, 0.05f, 20, cobbleRing)
        mb.addCylinder(0f, 0.078f, 0f, 2.75f, 2.75f, 0.05f, 20, cobbleBase)

        // Decorative pastel stepping bricks along radial paths
        for (i in 1..4) {
            val d = 3.8f + i * 1.15f
            if (d < 8.4f) {
                mb.addBox(-d, 0.078f, 0f, 0.55f, 0.03f, 0.9f, cobbleBase)
                mb.addBox(d, 0.078f, 0f, 0.55f, 0.03f, 0.9f, cobbleBase)
            }
            if (d < 6.4f) {
                mb.addBox(0f, 0.078f, -d, 0.9f, 0.03f, 0.55f, cobbleBase)
                mb.addBox(0f, 0.078f, d, 0.9f, 0.03f, 0.55f, cobbleBase)
            }
        }

        // 3. Centerpiece: HUMAN-SIZE José Rizal Monument / Bust on pastel stone pedestal + planters
        // Tiered octagonal/rounded pastel stone pedestal
        mb.addCylinder(0f, 0.09f, 0f, 1.85f, 1.75f, 0.20f, 16, warmStoneDark)
        mb.addCylinder(0f, 0.29f, 0f, 1.48f, 1.40f, 0.22f, 16, warmStone)
        mb.addSmoothRoundedBox(0f, 0.95f, 0f, 1.42f, 0.95f, 1.42f, creamStucco, latBands = 5, lonBands = 8)
        mb.addSmoothRoundedBox(0f, 1.46f, 0f, 1.60f, 0.16f, 1.60f, warmStoneDark, latBands = 4, lonBands = 8)
        // Subtle brass commemorative plaque on the south (+Z) face
        mb.addBox(0f, 0.98f, 0.72f, 0.72f, 0.44f, 0.05f, Color(0xFFD9B26F))

        // Low planters + pastel flowers hugging pedestal base (N, S, E, W)
        for (i in 0 until 8) {
            val ang = i * (Math.PI * 2.0 / 8.0)
            val px = (cos(ang) * 1.68).toFloat()
            val pz = (sin(ang) * 1.68).toFloat()
            if (i % 2 == 1) {
                mb.addSphere(px, 0.34f, pz, 0.34f, 0.24f, 0.34f, latBands = 5, lonBands = 8, color = bushGreen)
                mb.addSphere(px * 0.97f, 0.50f, pz * 0.97f, 0.11f, latBands = 4, lonBands = 6, color = if (i % 4 == 1) flowerCoral else flowerGold)
            }
        }

        // Human-size José Rizal sculpted figure (total figure height ~1.72m atop 1.54m pedestal)
        val figBaseY = 1.54f
        // Rounded plinth shoe base
        mb.addCylinder(0f, figBaseY, 0f, 0.46f, 0.42f, 0.08f, 14, bronzeRizal)
        // Legs / trousers
        mb.addCylinder(-0.12f, figBaseY + 0.08f, 0f, 0.095f, 0.105f, 0.58f, 10, bronzeRizal)
        mb.addCylinder(0.12f, figBaseY + 0.08f, 0f, 0.095f, 0.105f, 0.58f, 10, bronzeRizal)
        // Long European overcoat torso (soft rounded clay proportions)
        mb.addSmoothRoundedBox(0f, figBaseY + 0.96f, 0f, 0.48f, 0.72f, 0.30f, bronzeLight, latBands = 6, lonBands = 10)
        // Coat hem flare
        mb.addCylinder(0f, figBaseY + 0.44f, 0f, 0.30f, 0.24f, 0.28f, 12, bronzeRizal)
        // Left arm holding Noli Me Tangere book gently
        mb.addCylinder(-0.29f, figBaseY + 0.74f, 0.05f, 0.085f, 0.09f, 0.46f, 8, bronzeRizal)
        mb.addSmoothRoundedBox(-0.24f, figBaseY + 0.92f, 0.20f, 0.24f, 0.30f, 0.09f, Color(0xFF9F846E), latBands = 4, lonBands = 6)
        // Right arm resting by coat lapel
        mb.addCylinder(0.28f, figBaseY + 0.72f, 0.03f, 0.085f, 0.09f, 0.46f, 8, bronzeRizal)
        // Collar & softly sculpted clay head + side-parted hair silhouette
        mb.addCylinder(0f, figBaseY + 1.32f, 0f, 0.11f, 0.12f, 0.12f, 10, bronzeRizal)
        mb.addSphere(0f, figBaseY + 1.56f, 0f, 0.185f, 0.21f, 0.19f, latBands = 7, lonBands = 10, color = bronzeLight)
        mb.addSphere(0f, figBaseY + 1.65f, -0.02f, 0.19f, 0.14f, 0.19f, latBands = 6, lonBands = 10, color = Color(0xFF5D4A3D))

        // 4. Helper for wrought-iron benches
        fun addBench(bx: Float, bz: Float, rotYDeg: Float = 0f) {
            val legOffset = 0.60f
            // Bench shadow-friendly iron legs
            mb.addBox(bx - legOffset, 0.24f, bz, 0.10f, 0.42f, 0.56f, wroughtIron)
            mb.addBox(bx + legOffset, 0.24f, bz, 0.10f, 0.42f, 0.56f, wroughtIron)
            // Slatted warm wood seat & backrest
            val backZ = if (rotYDeg == 0f) bz - 0.24f else bz + 0.24f
            mb.addSmoothRoundedBox(bx, 0.46f, bz, 1.48f, 0.10f, 0.52f, benchWood, latBands = 4, lonBands = 8)
            mb.addSmoothRoundedBox(bx, 0.80f, backZ, 1.48f, 0.36f, 0.10f, benchWood, latBands = 4, lonBands = 8)
            // Decorative iron armrests
            mb.addBox(bx - 0.68f, 0.60f, bz, 0.07f, 0.28f, 0.48f, wroughtIron)
            mb.addBox(bx + 0.68f, 0.60f, bz, 0.07f, 0.28f, 0.48f, wroughtIron)
        }
        addBench(-3.55f, -3.1f, 0f)
        addBench(3.55f, 3.1f, 180f)
        addBench(-4.05f, 4.3f, 180f)
        addBench(4.05f, -4.3f, 0f)

        // 5. Vintage Spanish-era lamp posts with transparent glass lantern panes!
        fun addVintageLamp(lx: Float, lz: Float) {
            mb.addCylinder(lx, 0.05f, lz, 0.26f, 0.16f, 0.36f, 10, wroughtIron)
            mb.addCylinder(lx, 0.41f, lz, 0.08f, 0.06f, 2.55f, 10, wroughtIron)
            // Lantern base & cap
            mb.addCylinder(lx, 2.94f, lz, 0.18f, 0.24f, 0.12f, 8, wroughtIron)
            mb.addSphere(lx, 3.24f, lz, 0.11f, latBands = 5, lonBands = 8, color = Color(0xFFFFF5C0))
            gb.addCylinder(lx, 3.06f, lz, 0.22f, 0.26f, 0.40f, 8, lampGlass)
            mb.addCylinder(lx, 3.46f, lz, 0.30f, 0.06f, 0.22f, 8, wroughtIron)
            mb.addSphere(lx, 3.70f, lz, 0.06f, latBands = 4, lonBands = 6, color = wroughtIron)
        }
        addVintageLamp(-5.2f, -1.85f)
        addVintageLamp(5.2f, 1.85f)
        addVintageLamp(-1.95f, 4.3f)
        addVintageLamp(1.95f, -4.3f)

        // 6. Corner manicured planters & trimmed pastel bushes
        fun addPlanterCorner(cx: Float, cz: Float, flowerColor: Color) {
            mb.addSmoothRoundedBox(cx, 0.30f, cz, 2.3f, 0.48f, 1.9f, creamStucco, latBands = 4, lonBands = 8)
            mb.addSmoothRoundedBox(cx, 0.56f, cz, 2.45f, 0.12f, 2.05f, terracotta, latBands = 4, lonBands = 8)
            mb.addSphere(cx - 0.45f, 0.96f, cz, 0.72f, 0.56f, 0.68f, latBands = 6, lonBands = 9, color = bushGreen)
            mb.addSphere(cx + 0.45f, 1.08f, cz - 0.1f, 0.78f, 0.68f, 0.72f, latBands = 6, lonBands = 9, color = bushLight)
            mb.addSphere(cx, 0.88f, cz + 0.35f, 0.18f, latBands = 4, lonBands = 6, color = flowerColor)
            mb.addSphere(cx - 0.68f, 1.16f, cz + 0.22f, 0.15f, latBands = 4, lonBands = 6, color = flowerGold)
        }
        addPlanterCorner(-8.5f, -6.9f, flowerCoral)
        addPlanterCorner(8.5f, -6.9f, flowerGold)
        addPlanterCorner(-8.5f, 6.9f, flowerCoral)
        addPlanterCorner(8.5f, 6.9f, flowerGold)

        // 7. Three Spanish-era placeholder archway gates + south Paradahan return mat
        fun addGateAlongX(gx: Float, plaqueColor: Color) {
            // Left & right stucco pillars flanking the west/east path
            mb.addSmoothRoundedBox(gx, 1.48f, -1.85f, 0.72f, 2.95f, 0.72f, creamStucco, latBands = 5, lonBands = 8)
            mb.addSmoothRoundedBox(gx, 1.48f, 1.85f, 0.72f, 2.95f, 0.72f, creamStucco, latBands = 5, lonBands = 8)
            // Pillar caps
            mb.addBox(gx, 3.00f, -1.85f, 0.92f, 0.22f, 0.92f, terracotta)
            mb.addBox(gx, 3.00f, 1.85f, 0.92f, 0.22f, 0.92f, terracotta)
            // Overhead Spanish-era arch lintel & pastel terracotta crest
            mb.addSmoothRoundedBox(gx, 3.26f, 0f, 0.62f, 0.64f, 4.45f, creamStucco, latBands = 5, lonBands = 8)
            mb.addSmoothRoundedBox(gx, 3.68f, 0f, 0.76f, 0.24f, 4.75f, terracotta, latBands = 4, lonBands = 8)
            // Signboard plaque facing inward
            val signX = if (gx < 0f) gx + 0.36f else gx - 0.36f
            mb.addBox(signX, 3.26f, 0f, 0.08f, 0.56f, 2.55f, plaqueColor)
            // Subtle threshold mat
            mb.addBox(gx, 0.085f, 0f, 1.25f, 0.04f, 2.2f, plaqueColor)
        }

        fun addGateAlongZ(gz: Float, plaqueColor: Color) {
            mb.addSmoothRoundedBox(-1.85f, 1.48f, gz, 0.72f, 2.95f, 0.72f, creamStucco, latBands = 5, lonBands = 8)
            mb.addSmoothRoundedBox(1.85f, 1.48f, gz, 0.72f, 2.95f, 0.72f, creamStucco, latBands = 5, lonBands = 8)
            mb.addBox(-1.85f, 3.00f, gz, 0.92f, 0.22f, 0.92f, terracotta)
            mb.addBox(1.85f, 3.00f, gz, 0.92f, 0.22f, 0.92f, terracotta)
            mb.addSmoothRoundedBox(0f, 3.26f, gz, 4.45f, 0.64f, 0.62f, creamStucco, latBands = 5, lonBands = 8)
            mb.addSmoothRoundedBox(0f, 3.68f, gz, 4.75f, 0.24f, 0.76f, terracotta, latBands = 4, lonBands = 8)
            val signZ = if (gz < 0f) gz + 0.36f else gz - 0.36f
            mb.addBox(0f, 3.26f, signZ, 2.55f, 0.56f, 0.08f, plaqueColor)
            mb.addBox(0f, 0.085f, gz, 2.2f, 0.04f, 1.25f, plaqueColor)
        }

        // West: Gate Pa-Mall
        addGateAlongX(-9.5f, Color(0xFFE07A5F))
        // North: Gate Pa-Gilid-Gilid Shops
        addGateAlongZ(-7.45f, Color(0xFF0EA5A5))
        // East: Gate Pa-Ukay-Ukay & Agri Yard
        addGateAlongX(9.5f, Color(0xFF5A9A6F))

        // South: Clean low return welcome mat + twin lamp bollards -> Balik sa Paradahan
        mb.addBox(0f, 0.085f, 7.2f, 2.8f, 0.05f, 1.4f, Color(0xFF0EA5A5))
        mb.addBox(0f, 0.095f, 7.2f, 2.3f, 0.04f, 1.0f, flowerGold)
        mb.addCylinder(-1.75f, 0.05f, 7.25f, 0.22f, 0.16f, 0.95f, 10, creamStucco)
        mb.addSphere(-1.75f, 1.05f, 7.25f, 0.18f, latBands = 5, lonBands = 8, color = terracotta)
        mb.addCylinder(1.75f, 0.05f, 7.25f, 0.22f, 0.16f, 0.95f, 10, creamStucco)
        mb.addSphere(1.75f, 1.05f, 7.25f, 0.18f, latBands = 5, lonBands = 8, color = terracotta)

        return TownPlaza3D(
            opaque = mb.build(),
            glass = gb.build(),
        )
    }
}
