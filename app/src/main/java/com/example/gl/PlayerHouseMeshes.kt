package com.example.gl

import androidx.compose.ui.graphics.Color
import com.example.game.YardHalamanStyle
import com.example.game.YardHarangStyle
import com.example.game.YardPosteStyle

/**
 * Modular, lazily cached 3D clay-style meshes for the upgradeable concrete player house
 * (Tier 1 -> Tier 2 -> Tier 3) and editable outdoor yard slots (poste, harang, halaman).
 * All meshes orient their front porch/doorway toward +Z so yawDeg = 0 faces south/plaza.
 */
object PlayerHouseMeshes {

    fun buildHouseMesh(tier: Int): ColorMesh {
        val mb = MeshBuilder(4096)
        val concretePlinth = Color(0xFFA8A29E)
        val wallColor = when (tier) {
            1 -> Color(0xFFE7E2D8) // Basic warm concrete
            2 -> Color(0xFFF2FAF3) // Fresh mint-cream paint
            else -> Color(0xFFFFFBF2) // Warm fiesta ivory
        }
        val skirtColor = when (tier) {
            1 -> Color(0xFFCBC4B8)
            2 -> Color(0xFF52B788)
            else -> Color(0xFF0EA5A5)
        }
        val roofColor = when (tier) {
            1 -> Color(0xFF8C9AAD) // Classic galvanized GI roof
            2 -> Color(0xFFD96B43) // Painted terracotta roof
            else -> Color(0xFFC8553D) // Rich deep terracotta gable
        }
        val trimColor = when (tier) {
            1 -> Color(0xFFB8C2CE)
            2 -> Color(0xFFFFF8E7)
            else -> Color(0xFFF4C95D)
        }
        val doorColor = when (tier) {
            1 -> Color(0xFF9C6644)
            2 -> Color(0xFF7F4F24)
            else -> Color(0xFF6B3F22)
        }

        // Foundation plinth & main concrete body
        mb.addBox(0f, 0.12f, -0.15f, 4.1f, 0.24f, 3.3f, concretePlinth)
        mb.addBox(0f, 0.50f, -0.15f, 3.85f, 0.56f, 3.05f, skirtColor)
        mb.addBox(0f, 1.56f, -0.15f, 3.8f, 1.62f, 3.0f, wallColor)

        // Cozy concrete corner pilasters on Tier 2 & 3
        if (tier >= 2) {
            val pilasterCol = if (tier >= 3) trimColor else Color(0xFF2D6A4F)
            listOf(-1.88f, 1.88f).forEach { ox ->
                listOf(-1.62f, 1.32f).forEach { oz ->
                    mb.addBox(ox, 1.28f, oz, 0.24f, 2.26f, 0.24f, pilasterCol)
                }
            }
        }

        // Front doorway facing +Z
        mb.addBox(0f, 1.06f, 1.37f, 0.96f, 1.68f, 0.12f, Color(0xFF5D4037)) // door frame
        mb.addBox(0f, 1.02f, 1.40f, 0.80f, 1.56f, 0.10f, doorColor) // door leaf
        mb.addSphere(0.26f, 0.98f, 1.48f, 0.06f, latBands = 4, lonBands = 6, color = Color(0xFFFACC15)) // doorknob

        // Front & side capiz/glass window frames with warm recessed interior backing (transparent glass rendered separately)
        val winInterior = if (tier >= 2) Color(0xFF475569) else Color(0xFF334155)
        val winWarmGlow = Color(0xFF6B5B45)
        val winFrame = if (tier >= 3) Color(0xFF5C3A21) else Color(0xFF8C5D34)
        listOf(-1.18f, 1.18f).forEach { wx ->
            mb.addBox(wx, 1.48f, 1.36f, 0.82f, 0.72f, 0.10f, winFrame)
            mb.addBox(wx, 1.48f, 1.375f, 0.66f, 0.56f, 0.05f, if (tier >= 2) winWarmGlow else winInterior)
            mb.addBox(wx, 1.48f, 1.43f, 0.06f, 0.56f, 0.06f, winFrame)
            mb.addBox(wx, 1.48f, 1.43f, 0.66f, 0.06f, 0.06f, winFrame)
        }
        // Side windows
        listOf(-1.92f, 1.92f).forEach { sx ->
            mb.addBox(sx, 1.48f, -0.15f, 0.10f, 0.70f, 0.94f, winFrame)
            mb.addBox(sx + (if (sx > 0) 0.01f else -0.01f), 1.48f, -0.15f, 0.05f, 0.54f, 0.78f, if (tier >= 2) winWarmGlow else winInterior)
        }

        // Front porch & steps scaled by tier!
        when (tier) {
            1 -> {
                mb.addBox(0f, 0.18f, 1.68f, 1.65f, 0.18f, 0.68f, Color(0xFFB5AEA3))
                mb.addBox(0f, 0.07f, 2.02f, 1.45f, 0.14f, 0.42f, Color(0xFF9E978B))
                // Simple concrete brow over doorway
                mb.addBox(0f, 2.02f, 1.65f, 1.45f, 0.14f, 0.62f, trimColor)
            }
            2 -> {
                // Tiled porch landing + welcome mat + coral/cream striped awning + flower boxes
                mb.addBox(0f, 0.20f, 1.78f, 2.45f, 0.20f, 0.92f, Color(0xFFE7D3B0))
                mb.addBox(0f, 0.08f, 2.28f, 1.85f, 0.16f, 0.44f, Color(0xFFD5C5A3))
                mb.addBox(0f, 0.31f, 1.82f, 0.92f, 0.04f, 0.46f, Color(0xFFF4A261))
                // Striped awning across the front facade
                for (i in -3..3) {
                    val col = if (i % 2 == 0) Color(0xFFEE6C4D) else Color(0xFFFFF8E7)
                    mb.addBox(i * 0.52f, 2.10f, 1.72f, 0.52f, 0.16f, 0.88f, col)
                }
                // Cute window flower boxes
                listOf(-1.18f, 1.18f).forEach { wx ->
                    mb.addBox(wx, 1.02f, 1.56f, 0.86f, 0.22f, 0.30f, Color(0xFF9C6644))
                    mb.addSphere(wx - 0.22f, 1.20f, 1.56f, 0.16f, latBands = 4, lonBands = 6, color = Color(0xFF4CAF50))
                    mb.addSphere(wx + 0.22f, 1.20f, 1.56f, 0.16f, latBands = 4, lonBands = 6, color = Color(0xFF52B788))
                    mb.addSphere(wx, 1.25f, 1.56f, 0.14f, latBands = 4, lonBands = 5, color = Color(0xFFFF5C8A))
                }
            }
            else -> {
                // Tier 3: Expanded raised wooden veranda porch with twin pillars, railings, warm lanterns & wide stairs
                mb.addBox(0f, 0.20f, 1.86f, 4.45f, 0.22f, 1.28f, Color(0xFFB07D4F))
                mb.addBox(0f, 0.32f, 1.86f, 4.35f, 0.06f, 1.18f, Color(0xFFD4A373))
                mb.addBox(0f, 0.10f, 2.58f, 1.85f, 0.16f, 0.42f, Color(0xFF9C6644))
                mb.addBox(0f, 0.36f, 1.88f, 1.02f, 0.04f, 0.50f, Color(0xFFEE6C4D))
                // Veranda railings leaving center stairs open
                listOf(-1.46f, 1.46f).forEach { rx ->
                    mb.addBox(rx, 0.78f, 2.38f, 1.32f, 0.10f, 0.12f, Color(0xFFFFF8E7))
                    mb.addBox(rx, 0.56f, 2.38f, 1.32f, 0.08f, 0.10f, Color(0xFF0EA5A5))
                }
                // Tall porch pillars & eaves beam
                listOf(-2.06f, -0.82f, 0.82f, 2.06f).forEach { px ->
                    mb.addBox(px, 1.32f, 2.36f, 0.20f, 2.04f, 0.20f, Color(0xFFFFF8E7))
                    mb.addBox(px, 0.44f, 2.36f, 0.28f, 0.26f, 0.28f, Color(0xFF0EA5A5))
                }
                // Warm veranda roof canopy + golden edge fascia
                mb.addBox(0f, 2.36f, 1.88f, 4.65f, 0.20f, 1.38f, roofColor)
                mb.addBox(0f, 2.28f, 2.54f, 4.72f, 0.12f, 0.12f, trimColor)
                // Warm glowing hanging capiz lanterns flanking the entrance
                listOf(-0.82f, 0.82f).forEach { lx ->
                    mb.addCylinder(lx, 2.06f, 2.18f, 0.04f, 0.04f, 0.24f, 5, Color(0xFF5D4037))
                    mb.addSphere(lx, 1.98f, 2.18f, 0.16f, latBands = 5, lonBands = 7, color = Color(0xFFFFF3B0))
                }
                // Cozy front-door arch accent
                mb.addBox(0f, 1.96f, 1.44f, 1.24f, 0.18f, 0.16f, trimColor)
            }
        }

        // Layered sloped-feel roof with overhang & ridge cap
        mb.addBox(0f, 2.48f, -0.15f, 4.55f, 0.22f, 3.72f, trimColor)
        mb.addBox(0f, 2.74f, -0.15f, 4.35f, 0.36f, 3.45f, roofColor)
        mb.addBox(0f, 3.06f, -0.15f, 3.35f, 0.32f, 2.55f, roofColor)
        mb.addBox(0f, 3.34f, -0.15f, 2.25f, 0.26f, 1.55f, roofColor)
        mb.addBox(0f, 3.52f, -0.15f, 2.38f, 0.12f, 0.24f, trimColor) // sunlit ridge beam

        // Tier 3 upper dormer / clerestory accent window
        if (tier >= 3) {
            mb.addBox(0f, 3.12f, 1.22f, 1.15f, 0.56f, 0.48f, Color(0xFFFFFBF2))
            mb.addBox(0f, 3.44f, 1.25f, 1.32f, 0.16f, 0.62f, trimColor)
            mb.addBox(0f, 3.12f, 1.45f, 0.64f, 0.32f, 0.05f, Color(0xFFFFE590))
        }

        return mb.build()
    }

    fun buildHouseGlassMesh(tier: Int): ColorMesh {
        val gb = MeshBuilder(512)
        val glassTint = Color(red = 0.68f, green = 0.89f, blue = 1.0f, alpha = 0.82f)
        val dormerGlass = Color(red = 1.0f, green = 0.94f, blue = 0.76f, alpha = 0.76f)
        // Front transparent glass window panes slightly ahead of recessed interior backing
        listOf(-1.18f, 1.18f).forEach { wx ->
            gb.addBox(wx, 1.48f, 1.425f, 0.66f, 0.56f, 0.03f, glassTint)
        }
        // Side transparent glass window panes
        listOf(-1.92f, 1.92f).forEach { sx ->
            gb.addBox(sx + (if (sx > 0) 0.045f else -0.045f), 1.48f, -0.15f, 0.03f, 0.54f, 0.78f, glassTint)
        }
        if (tier >= 3) {
            gb.addBox(0f, 3.12f, 1.49f, 0.64f, 0.32f, 0.03f, dormerGlass)
        }
        return gb.build()
    }

    fun buildYardMesh(
        poste: YardPosteStyle,
        harang: YardHarangStyle,
        halaman: YardHalamanStyle,
    ): ColorMesh {
        val mb = MeshBuilder(2048)

        // 1. Harang (perimeter fence/barrier leaving center front doorway walkway open!)
        if (harang != YardHarangStyle.NONE) {
            val (postCol, railCol, height) = when (harang) {
                YardHarangStyle.BAMBOO_FENCE -> Triple(Color(0xFF9C6644), Color(0xFFD4A359), 0.72f)
                YardHarangStyle.WHITE_PICKET -> Triple(Color(0xFFFFFDF9), Color(0xFFF1F5F9), 0.68f)
                YardHarangStyle.HOLLOW_BLOCK -> Triple(Color(0xFFB8B2A6), Color(0xFFD6D3CD), 0.62f)
                YardHarangStyle.NONE -> Triple(Color.White, Color.White, 0f)
            }
            // Side fence rails
            listOf(-2.95f, 2.95f).forEach { sx ->
                if (harang == YardHarangStyle.HOLLOW_BLOCK) {
                    mb.addBox(sx, height * 0.5f, 0.0f, 0.28f, height, 4.7f, railCol)
                    mb.addBox(sx, height + 0.06f, 0.0f, 0.34f, 0.12f, 4.8f, Color(0xFFC8553D))
                } else {
                    for (z in listOf(-2.2f, -0.8f, 0.6f, 2.1f)) {
                        mb.addBox(sx, height * 0.5f, z, 0.14f, height, 0.14f, postCol)
                    }
                    mb.addBox(sx, height * 0.76f, -0.05f, 0.10f, 0.12f, 4.4f, railCol)
                    mb.addBox(sx, height * 0.36f, -0.05f, 0.10f, 0.12f, 4.4f, railCol)
                }
            }
            // Back fence
            if (harang == YardHarangStyle.HOLLOW_BLOCK) {
                mb.addBox(0f, height * 0.5f, -2.35f, 6.0f, height, 0.28f, railCol)
                mb.addBox(0f, height + 0.06f, -2.35f, 6.1f, 0.12f, 0.34f, Color(0xFFC8553D))
            } else {
                for (x in listOf(-2.0f, 0f, 2.0f)) {
                    mb.addBox(x, height * 0.5f, -2.35f, 0.14f, height, 0.14f, postCol)
                }
                mb.addBox(0f, height * 0.76f, -2.35f, 5.9f, 0.12f, 0.10f, railCol)
                mb.addBox(0f, height * 0.36f, -2.35f, 5.9f, 0.12f, 0.10f, railCol)
            }
            // Short front wings flanking the wide center doorway entrance (-1.35..1.35 open!)
            listOf(-2.15f, 2.15f).forEach { fx ->
                if (harang == YardHarangStyle.HOLLOW_BLOCK) {
                    mb.addBox(fx, height * 0.5f, 2.35f, 1.55f, height, 0.26f, railCol)
                    mb.addBox(fx, height + 0.06f, 2.35f, 1.65f, 0.12f, 0.32f, Color(0xFFC8553D))
                } else {
                    mb.addBox(fx, height * 0.76f, 2.35f, 1.55f, 0.12f, 0.10f, railCol)
                    mb.addBox(fx, height * 0.36f, 2.35f, 1.55f, 0.12f, 0.10f, railCol)
                    mb.addBox(fx + (if (fx < 0) 0.72f else -0.72f), height * 0.52f, 2.35f, 0.18f, height + 0.08f, 0.18f, postCol)
                }
            }
        }

        // 2. Poste (front-left & front-right outdoor lamps/posts flanking the walkway)
        if (poste != YardPosteStyle.NONE) {
            listOf(-1.55f, 1.55f).forEach { px ->
                val pz = 2.68f
                when (poste) {
                    YardPosteStyle.WOOD_LAMP -> {
                        mb.addCylinder(px, 0f, pz, 0.11f, 0.08f, 1.65f, 6, Color(0xFF7F4F24))
                        mb.addSphere(px, 1.78f, pz, 0.13f, latBands = 5, lonBands = 6, color = Color(0xFFFFF6C2))
                    }
                    YardPosteStyle.CAPIZ_POST -> {
                        mb.addBox(px, 0.12f, pz, 0.34f, 0.24f, 0.34f, Color(0xFFCBD5E1))
                        mb.addBox(px, 0.96f, pz, 0.16f, 1.56f, 0.16f, Color(0xFFFFF8E7))
                        mb.addBox(px, 1.88f, pz, 0.20f, 0.20f, 0.20f, Color(0xFFFFF3B0))
                        mb.addBox(px, 2.12f, pz, 0.46f, 0.12f, 0.46f, Color(0xFFC8553D))
                    }
                    YardPosteStyle.SOLAR_MODERN -> {
                        mb.addCylinder(px, 0f, pz, 0.14f, 0.12f, 1.05f, 8, Color(0xFF334155))
                        mb.addCylinder(px, 1.08f, pz, 0.08f, 0.08f, 0.16f, 7, Color(0xFFE0F2FE))
                        mb.addCylinder(px, 1.27f, pz, 0.18f, 0.08f, 0.08f, 8, Color(0xFF475569))
                    }
                    YardPosteStyle.NONE -> Unit
                }
            }
        }

        // 3. Halaman (modular potted plants, gumamela shrubs, or mini palm planters flanking yard)
        if (halaman != YardHalamanStyle.NONE) {
            listOf(-2.45f to 1.85f, 2.45f to 1.85f, -2.45f to -1.75f, 2.45f to -1.75f).forEachIndexed { idx, (hx, hz) ->
                when (halaman) {
                    YardHalamanStyle.SAMPAGUITA_POT -> {
                        mb.addCylinder(hx, 0f, hz, 0.26f, 0.32f, 0.38f, 7, Color(0xFFC2714F))
                        mb.addSphere(hx, 0.56f, hz, 0.34f, latBands = 5, lonBands = 7, color = Color(0xFF43A047))
                        mb.addSphere(hx + 0.16f, 0.72f, hz + 0.12f, 0.11f, latBands = 4, lonBands = 5, color = Color(0xFFFFFFFF))
                        mb.addSphere(hx - 0.14f, 0.68f, hz - 0.10f, 0.10f, latBands = 4, lonBands = 5, color = Color(0xFFFFFDF7))
                    }
                    YardHalamanStyle.GUMAMELA_BUSH -> {
                        val flowerCol = if (idx % 2 == 0) Color(0xFFFF5C8A) else Color(0xFFFACC15)
                        mb.addSphere(hx, 0.36f, hz, 0.44f, latBands = 5, lonBands = 7, color = Color(0xFF2E7D32))
                        mb.addSphere(hx + 0.20f, 0.44f, hz - 0.12f, 0.28f, latBands = 4, lonBands = 6, color = Color(0xFF4CAF50))
                        mb.addSphere(hx, 0.62f, hz + 0.14f, 0.15f, latBands = 4, lonBands = 5, color = flowerCol)
                        mb.addSphere(hx - 0.18f, 0.52f, hz - 0.12f, 0.12f, latBands = 4, lonBands = 5, color = flowerCol)
                    }
                    YardHalamanStyle.PALM_PLANTER -> {
                        mb.addBox(hx, 0.20f, hz, 0.56f, 0.40f, 0.56f, Color(0xFF9C6644))
                        mb.addCylinder(hx, 0.38f, hz, 0.10f, 0.08f, 0.68f, 6, Color(0xFF8C5B38))
                        for (k in 0..4) {
                            val a = k * 1.2566f
                            mb.addBeam(
                                Vec3(hx, 1.02f, hz),
                                Vec3(hx + kotlin.math.cos(a) * 0.62f, 1.18f, hz + kotlin.math.sin(a) * 0.62f),
                                0.09f,
                                Color(0xFF52B788),
                            )
                        }
                    }
                    YardHalamanStyle.NONE -> Unit
                }
            }
        }

        return mb.build()
    }

    /**
     * Crisp snap-to-grid placement outline + front-door orientation chevron shown during Edit Placement mode.
     */
    fun buildEditGridPad(): ColorMesh {
        val mb = MeshBuilder(512)
        val emerald = Color(0xFF2BB673).copy(alpha = 0.85f)
        val gold = Color(0xFFFACC15)
        // Outer perimeter frame
        mb.addBox(0f, 0.055f, 2.65f, 6.2f, 0.04f, 0.14f, emerald)
        mb.addBox(0f, 0.055f, -2.55f, 6.2f, 0.04f, 0.14f, emerald)
        mb.addBox(-3.08f, 0.055f, 0.05f, 0.14f, 0.04f, 5.3f, emerald)
        mb.addBox(3.08f, 0.055f, 0.05f, 0.14f, 0.04f, 5.3f, emerald)
        // Orientation chevron pointing straight out of the front doorway (+Z)
        mb.addBox(0f, 0.065f, 3.10f, 0.24f, 0.05f, 0.72f, gold)
        mb.addBox(-0.28f, 0.065f, 3.22f, 0.56f, 0.05f, 0.18f, gold)
        mb.addBox(0.28f, 0.065f, 3.22f, 0.56f, 0.05f, 0.18f, gold)
        return mb.build()
    }

    fun buildYardGlassMesh(poste: YardPosteStyle): ColorMesh? {
        if (poste == YardPosteStyle.NONE) return null
        val gb = MeshBuilder(384)
        val warmGlass = Color(red = 1.0f, green = 0.96f, blue = 0.80f, alpha = 0.68f)
        val clearGlass = Color(red = 0.78f, green = 0.93f, blue = 1.0f, alpha = 0.72f)
        listOf(-1.55f, 1.55f).forEach { px ->
            val pz = 2.68f
            when (poste) {
                YardPosteStyle.WOOD_LAMP -> {
                    gb.addSphere(px, 1.78f, pz, 0.24f, latBands = 6, lonBands = 9, color = warmGlass)
                }
                YardPosteStyle.CAPIZ_POST -> {
                    gb.addBox(px, 1.88f, pz, 0.40f, 0.34f, 0.40f, warmGlass)
                }
                YardPosteStyle.SOLAR_MODERN -> {
                    gb.addCylinder(px, 1.05f, pz, 0.165f, 0.165f, 0.22f, 10, clearGlass)
                }
                YardPosteStyle.NONE -> Unit
            }
        }
        return gb.build()
    }
}
