package com.example.gl

import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin

/**
 * Non-overlapping feathered planar silhouette meshes projected dynamically by
 * PlanarShadowShaderProgram along the sun light direction.
 *
 * Attribute encoding inside standard ColorMesh (10 floats/vert):
 * - pos:    (localX, heightWeight, localZ)
 * - normal: (outwardNx, 0f, outwardNz)
 * - color:  (edgeAlpha, projectionMode [0=upright, 1=Minkowski], 0f, 1f)
 */
object ShadowMeshes {

    private data class SilhouettePt(
        val x: Float,
        val h: Float,
        val z: Float,
    )

    private fun buildFeatheredMesh(
        pts: List<SilhouettePt>,
        centerX: Float,
        centerH: Float,
        centerZ: Float,
        modeWeight: Float,
        feather: Float,
    ): ColorMesh {
        val n = pts.size
        val mb = MeshBuilder(n * 9 * 10 + 64)
        val coreColor = Color(1f, modeWeight, 0f, 1f)
        val edgeColor = Color(0f, modeWeight, 0f, 1f)
        val centerPos = Vec3(centerX, centerH, centerZ)

        // Compute smooth outward normals around the closed contour
        val nxArr = FloatArray(n)
        val nzArr = FloatArray(n)
        for (i in 0 until n) {
            val prev = pts[(i - 1 + n) % n]
            val cur = pts[i]
            val next = pts[(i + 1) % n]
            val tx = next.x - prev.x
            val tz = next.z - prev.z
            // Outward right-hand normal for CCW XZ loop (increasing angle from +Z through +X)
            var ox = tz
            var oz = -tx
            // Ensure normal points away from center
            val cx = cur.x - centerX
            val cz = cur.z - centerZ
            if (ox * cx + oz * cz < 0f) {
                ox = -ox
                oz = -oz
            }
            val len = hypot(ox.toDouble(), oz.toDouble()).toFloat()
            if (len > 1e-5f) {
                nxArr[i] = ox / len
                nzArr[i] = oz / len
            } else {
                nxArr[i] = 0f
                nzArr[i] = 1f
            }
        }

        val centerNorm = Vec3(0f, 0f, 1f)
        for (i in 0 until n) {
            val j = (i + 1) % n
            val p0 = pts[i]
            val p1 = pts[j]
            val n0 = Vec3(nxArr[i], 0f, nzArr[i])
            val n1 = Vec3(nxArr[j], 0f, nzArr[j])

            val i0 = Vec3(p0.x, p0.h, p0.z)
            val i1 = Vec3(p1.x, p1.h, p1.z)
            val o0 = Vec3(p0.x + n0.x * feather, p0.h, p0.z + n0.z * feather)
            val o1 = Vec3(p1.x + n1.x * feather, p1.h, p1.z + n1.z * feather)

            // Solid interior fan triangle
            mb.vertex(centerPos, centerNorm, coreColor)
            mb.vertex(i0, n0, coreColor)
            mb.vertex(i1, n1, coreColor)

            // Soft feathered outer edge quad
            mb.vertex(i0, n0, coreColor)
            mb.vertex(o0, n0, edgeColor)
            mb.vertex(o1, n1, edgeColor)

            mb.vertex(i0, n0, coreColor)
            mb.vertex(o1, n1, edgeColor)
            mb.vertex(i1, n1, coreColor)
        }
        return mb.build()
    }

    /**
     * Star-convex upright silhouette oriented along +Z (feet at z = 0, head/accessories toward +Z).
     * Never self-intersects for any sun azimuth because height projects radially forward along +Z.
     */
    fun buildChibiPlanarShadow(
        species: FaceSpecies,
        hasSunhat: Boolean = false,
        hasTwinBuns: Boolean = false,
        hasLongHair: Boolean = false,
    ): ColorMesh {
        val pts = when (species) {
            FaceSpecies.TAMARAW -> listOf(
                // Feet & sturdy legs
                SilhouettePt(0.00f, 0.00f, -0.16f),
                SilhouettePt(0.18f, 0.05f, -0.12f),
                SilhouettePt(0.22f, 0.18f, 0.00f),
                // Arms & broad Barangay Captain torso
                SilhouettePt(0.42f, 0.45f, 0.08f),
                SilhouettePt(0.40f, 0.68f, 0.14f),
                // Neck pinch
                SilhouettePt(0.24f, 0.85f, 0.18f),
                // Head & iconic curved Tamaraw horns
                SilhouettePt(0.44f, 1.12f, 0.24f),
                SilhouettePt(0.64f, 1.40f, 0.31f),
                SilhouettePt(0.48f, 1.56f, 0.38f),
                SilhouettePt(0.28f, 1.42f, 0.34f),
                SilhouettePt(0.00f, 1.46f, 0.36f),
                SilhouettePt(-0.28f, 1.42f, 0.34f),
                SilhouettePt(-0.48f, 1.56f, 0.38f),
                SilhouettePt(-0.64f, 1.40f, 0.31f),
                SilhouettePt(-0.44f, 1.12f, 0.24f),
                // Mirror left side back down to feet
                SilhouettePt(-0.24f, 0.85f, 0.18f),
                SilhouettePt(-0.40f, 0.68f, 0.14f),
                SilhouettePt(-0.42f, 0.45f, 0.08f),
                SilhouettePt(-0.22f, 0.18f, 0.00f),
                SilhouettePt(-0.18f, 0.05f, -0.12f),
            )
            FaceSpecies.CHICKEN -> listOf(
                // Two cute little chicken feet
                SilhouettePt(0.00f, 0.00f, -0.14f),
                SilhouettePt(0.14f, 0.05f, -0.10f),
                SilhouettePt(0.20f, 0.20f, 0.02f),
                // Plump round sari-sari hen apron & wings
                SilhouettePt(0.46f, 0.50f, 0.10f),
                SilhouettePt(0.44f, 0.72f, 0.16f),
                SilhouettePt(0.24f, 0.88f, 0.20f),
                // Round hen head + side beak/comb flare
                SilhouettePt(0.36f, 1.12f, 0.26f),
                SilhouettePt(0.24f, 1.32f, 0.32f),
                SilhouettePt(0.06f, 1.46f, 0.38f),
                SilhouettePt(-0.08f, 1.44f, 0.37f),
                SilhouettePt(-0.24f, 1.32f, 0.32f),
                SilhouettePt(-0.36f, 1.12f, 0.26f),
                SilhouettePt(-0.24f, 0.88f, 0.20f),
                SilhouettePt(-0.44f, 0.72f, 0.16f),
                SilhouettePt(-0.46f, 0.50f, 0.10f),
                SilhouettePt(-0.20f, 0.20f, 0.02f),
                SilhouettePt(-0.14f, 0.05f, -0.10f),
            )
            FaceSpecies.ASKAL -> listOf(
                // Feet + subtle wagging tail silhouette on right side
                SilhouettePt(0.00f, 0.00f, -0.16f),
                SilhouettePt(0.18f, 0.05f, -0.12f),
                SilhouettePt(0.36f, 0.28f, -0.02f),
                // Torso & arms
                SilhouettePt(0.38f, 0.48f, 0.08f),
                SilhouettePt(0.36f, 0.68f, 0.14f),
                SilhouettePt(0.22f, 0.82f, 0.18f),
                // Big dog head + floppy askal ears
                SilhouettePt(0.50f, 1.05f, 0.23f),
                SilhouettePt(0.46f, 1.26f, 0.29f),
                SilhouettePt(0.26f, 1.38f, 0.34f),
                SilhouettePt(0.00f, 1.42f, 0.36f),
                SilhouettePt(-0.26f, 1.38f, 0.34f),
                SilhouettePt(-0.46f, 1.26f, 0.29f),
                SilhouettePt(-0.50f, 1.05f, 0.23f),
                SilhouettePt(-0.22f, 0.82f, 0.18f),
                SilhouettePt(-0.36f, 0.68f, 0.14f),
                SilhouettePt(-0.38f, 0.48f, 0.08f),
                SilhouettePt(-0.20f, 0.16f, 0.00f),
                SilhouettePt(-0.18f, 0.05f, -0.12f),
            )
            else -> {
                val hatScale = if (hasSunhat) 1.38f else 1.0f
                val bunBoost = if (hasTwinBuns) 0.14f else 0.0f
                val hairFlare = if (hasLongHair) 0.11f else 0.0f
                listOf(
                    SilhouettePt(0.00f, 0.00f, -0.16f),
                    SilhouettePt(0.17f, 0.05f, -0.12f),
                    SilhouettePt(0.24f, 0.18f, 0.00f),
                    // Arms & chibi torso (+ flowing hair/skirt silhouette)
                    SilhouettePt(0.41f + hairFlare * 0.4f, 0.46f, 0.08f),
                    SilhouettePt(0.39f + hairFlare * 0.7f, 0.68f, 0.14f),
                    SilhouettePt(0.24f + hairFlare, 0.84f, 0.18f),
                    // Big round Nintendo chibi head (+ optional sunhat brim or twin buns or long hair)
                    SilhouettePt((0.43f + hairFlare * 0.6f) * hatScale, 1.10f, 0.24f),
                    SilhouettePt((0.40f + bunBoost) * hatScale, 1.32f + bunBoost, 0.31f),
                    SilhouettePt(0.22f * hatScale, 1.44f, 0.35f),
                    SilhouettePt(0.00f, 1.48f, 0.37f),
                    SilhouettePt(-0.22f * hatScale, 1.44f, 0.35f),
                    SilhouettePt(-(0.40f + bunBoost) * hatScale, 1.32f + bunBoost, 0.31f),
                    SilhouettePt(-(0.43f + hairFlare * 0.6f) * hatScale, 1.10f, 0.24f),
                    SilhouettePt(-(0.24f + hairFlare), 0.84f, 0.18f),
                    SilhouettePt(-(0.39f + hairFlare * 0.7f), 0.68f, 0.14f),
                    SilhouettePt(-(0.41f + hairFlare * 0.4f), 0.46f, 0.08f),
                    SilhouettePt(-0.24f, 0.18f, 0.00f),
                    SilhouettePt(-0.17f, 0.05f, -0.12f),
                )
            }
        }
        return buildFeatheredMesh(
            pts = pts,
            centerX = 0f,
            centerH = 0.58f,
            centerZ = 0.12f,
            modeWeight = 0f,
            feather = 0.09f,
        )
    }

    /**
     * Minkowski-extruded Jeepney silhouette footprint (faces +X):
     * rear entry step -> rear wheel -> passenger cabin -> side mirrors -> tapered front hood -> bumper.
     */
    fun buildJeepneyPlanarShadow(): ColorMesh {
        val pts = listOf(
            // Front bumper (+X)
            SilhouettePt(2.14f, 0.90f, -0.45f),
            SilhouettePt(2.14f, 0.90f, 0.45f),
            SilhouettePt(1.98f, 1.05f, 0.74f),
            // Front wheel & hood side (+Z)
            SilhouettePt(1.28f, 1.15f, 0.88f),
            // Side mirror (+Z)
            SilhouettePt(1.02f, 1.50f, 0.98f),
            // Main passenger cabin (+Z)
            SilhouettePt(0.55f, 1.95f, 0.86f),
            SilhouettePt(-0.35f, 1.95f, 0.86f),
            // Rear wheel (+Z)
            SilhouettePt(-1.08f, 1.85f, 0.88f),
            SilhouettePt(-1.82f, 1.85f, 0.82f),
            // Rear entry step (-X)
            SilhouettePt(-2.06f, 0.65f, 0.52f),
            SilhouettePt(-2.06f, 0.65f, -0.52f),
            // Rear wheel (-Z)
            SilhouettePt(-1.82f, 1.85f, -0.82f),
            SilhouettePt(-1.08f, 1.85f, -0.88f),
            // Main passenger cabin (-Z)
            SilhouettePt(-0.35f, 1.95f, -0.86f),
            SilhouettePt(0.55f, 1.95f, -0.86f),
            // Side mirror (-Z)
            SilhouettePt(1.02f, 1.50f, -0.98f),
            // Front wheel & hood side (-Z)
            SilhouettePt(1.28f, 1.15f, -0.88f),
            SilhouettePt(1.98f, 1.05f, -0.74f),
        )
        return buildFeatheredMesh(
            pts = pts,
            centerX = -0.10f,
            centerH = 1.0f,
            centerZ = 0f,
            modeWeight = 1f,
            feather = 0.12f,
        )
    }

    /**
     * Minkowski-extruded Tricycle silhouette footprint (faces +X).
     */
    fun buildTricyclePlanarShadow(): ColorMesh {
        val pts = listOf(
            SilhouettePt(0.84f, 0.72f, -0.34f),
            SilhouettePt(0.84f, 0.72f, 0.34f),
            SilhouettePt(0.56f, 1.15f, 0.68f),
            SilhouettePt(-0.10f, 1.25f, 0.72f),
            SilhouettePt(-0.68f, 1.20f, 0.66f),
            SilhouettePt(-0.80f, 0.85f, 0.36f),
            SilhouettePt(-0.80f, 0.85f, -0.36f),
            SilhouettePt(-0.68f, 1.20f, -0.66f),
            SilhouettePt(-0.10f, 1.25f, -0.72f),
            SilhouettePt(0.56f, 1.15f, -0.68f),
        )
        return buildFeatheredMesh(
            pts = pts,
            centerX = 0f,
            centerH = 0.85f,
            centerZ = 0f,
            modeWeight = 1f,
            feather = 0.10f,
        )
    }

    /**
     * Crisp teardrop mango + little stem leaf silhouette for floating mangoes.
     */
    fun buildMangoPlanarShadow(): ColorMesh {
        val pts = ArrayList<SilhouettePt>(16)
        val segs = 12
        for (i in 0 until segs) {
            val a = (i.toFloat() / segs) * (2f * PI.toFloat())
            // Tapered mango silhouette + leaf bump around a = 1.1 rad
            val isLeafArea = i == 2
            val rx = if (isLeafArea) 0.44f else 0.32f
            val rz = if (isLeafArea) 0.46f else 0.38f * (1f + 0.14f * cos(a))
            pts.add(SilhouettePt(sin(a) * rx, 0.34f + 0.12f * cos(a), cos(a) * rz))
        }
        return buildFeatheredMesh(
            pts = pts,
            centerX = 0f,
            centerH = 0.34f,
            centerZ = 0f,
            modeWeight = 0f,
            feather = 0.06f,
        )
    }

    /**
     * Minkowski-extruded Bahay Kubo nipa hut footprint + front bamboo ladder tab.
     */
    fun buildBahayKuboPlanarShadow(): ColorMesh {
        val pts = listOf(
            SilhouettePt(2.10f, 1.55f, -1.86f),
            SilhouettePt(2.10f, 1.55f, 1.86f),
            SilhouettePt(0.95f, 1.85f, 1.94f),
            // Bamboo ladder entrance tab on +Z
            SilhouettePt(-0.10f, 0.65f, 2.02f),
            SilhouettePt(-0.56f, 0.65f, 2.02f),
            SilhouettePt(-1.10f, 1.85f, 1.92f),
            SilhouettePt(-2.10f, 1.55f, 1.86f),
            SilhouettePt(-2.10f, 1.55f, -1.86f),
            SilhouettePt(0.00f, 2.15f, -1.94f),
        )
        return buildFeatheredMesh(
            pts = pts,
            centerX = 0f,
            centerH = 1.65f,
            centerZ = 0.05f,
            modeWeight = 1f,
            feather = 0.14f,
        )
    }

    /**
     * Minkowski-extruded Sari-Sari store with wider striped front awning (+Z).
     */
    fun buildSariSariPlanarShadow(): ColorMesh {
        val pts = listOf(
            SilhouettePt(1.94f, 2.15f, -1.52f),
            SilhouettePt(2.04f, 2.00f, 1.38f),
            // Front awning overhang
            SilhouettePt(2.08f, 1.75f, 2.60f),
            SilhouettePt(-2.08f, 1.75f, 2.60f),
            SilhouettePt(-2.04f, 2.00f, 1.38f),
            SilhouettePt(-1.94f, 2.15f, -1.52f),
        )
        return buildFeatheredMesh(
            pts = pts,
            centerX = 0f,
            centerH = 1.95f,
            centerZ = 0.45f,
            modeWeight = 1f,
            feather = 0.14f,
        )
    }

    /**
     * Minkowski-extruded concrete barangay house with eave gable overhang and front step.
     */
    fun buildConcreteHousePlanarShadow(): ColorMesh {
        val pts = listOf(
            SilhouettePt(2.14f, 2.25f, -1.82f),
            SilhouettePt(2.14f, 2.25f, 1.82f),
            SilhouettePt(0.85f, 2.15f, 1.92f),
            // Front concrete doorway step
            SilhouettePt(0.62f, 1.55f, 2.08f),
            SilhouettePt(-0.62f, 1.55f, 2.08f),
            SilhouettePt(-0.85f, 2.15f, 1.92f),
            SilhouettePt(-2.14f, 2.25f, 1.82f),
            SilhouettePt(-2.14f, 2.25f, -1.82f),
        )
        return buildFeatheredMesh(
            pts = pts,
            centerX = 0f,
            centerH = 2.15f,
            centerZ = 0.05f,
            modeWeight = 1f,
            feather = 0.14f,
        )
    }

    /**
     * Minkowski-extruded Barangay Hall with grand front veranda stairs (+Z) & left flagpole bulge (-X,+Z).
     */
    fun buildBarangayHallPlanarShadow(): ColorMesh {
        val pts = listOf(
            SilhouettePt(3.32f, 2.50f, -2.30f),
            SilhouettePt(3.32f, 2.50f, 2.60f),
            // Grand entrance stairs projection
            SilhouettePt(1.50f, 2.20f, 2.78f),
            SilhouettePt(1.42f, 1.45f, 3.14f),
            SilhouettePt(-1.42f, 1.45f, 3.14f),
            SilhouettePt(-1.50f, 2.20f, 2.78f),
            SilhouettePt(-3.10f, 2.50f, 2.60f),
            // Civic flagpole pedestal & tall mast silhouette at (-3.65, +2.35)
            SilhouettePt(-3.68f, 2.80f, 2.52f),
            SilhouettePt(-3.76f, 2.80f, 2.22f),
            SilhouettePt(-3.32f, 2.50f, 1.75f),
            SilhouettePt(-3.32f, 2.50f, -2.30f),
        )
        return buildFeatheredMesh(
            pts = pts,
            centerX = -0.10f,
            centerH = 2.35f,
            centerZ = 0.30f,
            modeWeight = 1f,
            feather = 0.16f,
        )
    }

    /**
     * Minkowski-extruded Player House shadow tailored per upgrade tier (Tier 1 brow, Tier 2 awning, Tier 3 veranda).
     */
    fun buildPlayerHousePlanarShadow(tier: Int): ColorMesh {
        val pts = when (tier) {
            1 -> listOf(
                SilhouettePt(2.20f, 2.15f, -1.96f),
                SilhouettePt(2.20f, 2.15f, 1.72f),
                SilhouettePt(0.90f, 1.85f, 1.84f),
                SilhouettePt(0.76f, 1.40f, 2.18f),
                SilhouettePt(-0.76f, 1.40f, 2.18f),
                SilhouettePt(-0.90f, 1.85f, 1.84f),
                SilhouettePt(-2.20f, 2.15f, 1.72f),
                SilhouettePt(-2.20f, 2.15f, -1.96f),
            )
            2 -> listOf(
                SilhouettePt(2.22f, 2.25f, -1.96f),
                SilhouettePt(2.22f, 2.25f, 1.66f),
                // Striped awning & tiled landing
                SilhouettePt(1.88f, 1.88f, 2.16f),
                SilhouettePt(0.96f, 1.45f, 2.46f),
                SilhouettePt(-0.96f, 1.45f, 2.46f),
                SilhouettePt(-1.88f, 1.88f, 2.16f),
                SilhouettePt(-2.22f, 2.25f, 1.66f),
                SilhouettePt(-2.22f, 2.25f, -1.96f),
            )
            else -> listOf(
                SilhouettePt(2.26f, 2.40f, -1.96f),
                SilhouettePt(2.34f, 2.10f, 1.56f),
                // Full-width veranda canopy & stairs
                SilhouettePt(2.32f, 1.92f, 2.54f),
                SilhouettePt(0.96f, 1.50f, 2.76f),
                SilhouettePt(-0.96f, 1.50f, 2.76f),
                SilhouettePt(-2.32f, 1.92f, 2.54f),
                SilhouettePt(-2.34f, 2.10f, 1.56f),
                SilhouettePt(-2.26f, 2.40f, -1.96f),
            )
        }
        return buildFeatheredMesh(
            pts = pts,
            centerX = 0f,
            centerH = 2.05f,
            centerZ = 0.05f,
            modeWeight = 1f,
            feather = 0.14f,
        )
    }

    fun buildMiniStallPlanarShadow(): ColorMesh {
        val pts = listOf(
            SilhouettePt(1.44f, 1.95f, -0.90f),
            SilhouettePt(1.44f, 1.95f, 0.90f),
            SilhouettePt(-1.44f, 1.95f, 0.90f),
            SilhouettePt(-1.44f, 1.95f, -0.90f),
        )
        return buildFeatheredMesh(pts, centerX = 0f, centerH = 1.65f, centerZ = 0f, modeWeight = 1f, feather = 0.11f)
    }

    fun buildFishballCartPlanarShadow(): ColorMesh {
        val pts = listOf(
            SilhouettePt(1.06f, 1.55f, -0.66f),
            SilhouettePt(1.06f, 1.55f, 0.66f),
            SilhouettePt(-1.06f, 1.55f, 0.66f),
            SilhouettePt(-1.06f, 1.55f, -0.66f),
        )
        return buildFeatheredMesh(pts, centerX = 0f, centerH = 1.35f, centerZ = 0f, modeWeight = 1f, feather = 0.10f)
    }

    fun buildBenchPlanarShadow(): ColorMesh {
        val pts = listOf(
            SilhouettePt(1.12f, 0.85f, -0.38f),
            SilhouettePt(1.12f, 0.72f, 0.36f),
            SilhouettePt(-1.12f, 0.72f, 0.36f),
            SilhouettePt(-1.12f, 0.85f, -0.38f),
        )
        return buildFeatheredMesh(pts, centerX = 0f, centerH = 0.72f, centerZ = 0f, modeWeight = 1f, feather = 0.08f)
    }

    /**
     * Wide Paradahan welcome arch pillar-and-overhead-beam footprint.
     */
    fun buildParadahanArchPlanarShadow(): ColorMesh {
        val pts = listOf(
            SilhouettePt(3.88f, 2.55f, -0.26f),
            SilhouettePt(3.88f, 2.55f, 0.26f),
            SilhouettePt(3.40f, 2.55f, 0.30f),
            SilhouettePt(-3.40f, 2.55f, 0.30f),
            SilhouettePt(-3.88f, 2.55f, 0.26f),
            SilhouettePt(-3.88f, 2.55f, -0.26f),
            SilhouettePt(-3.40f, 2.55f, -0.30f),
            SilhouettePt(3.40f, 2.55f, -0.30f),
        )
        return buildFeatheredMesh(pts, centerX = 0f, centerH = 2.45f, centerZ = 0f, modeWeight = 1f, feather = 0.14f)
    }

    /**
     * Star-convex coconut palm tree silhouette (trunk base at z=-0.16 rising into 7-frond spiky palm crown).
     */
    fun buildCoconutPlanarShadow(): ColorMesh {
        val pts = listOf(
            SilhouettePt(0.00f, 0.00f, -0.16f),
            SilhouettePt(0.15f, 0.10f, -0.12f),
            SilhouettePt(0.17f, 0.75f, 0.18f),
            SilhouettePt(0.22f, 1.35f, 0.42f),
            // 7 radiating palm fronds around crown center (0, 0.72)
            SilhouettePt(1.12f, 1.85f, 0.28f),
            SilhouettePt(0.48f, 1.95f, 0.56f),
            SilhouettePt(1.36f, 2.15f, 0.74f),
            SilhouettePt(0.52f, 2.15f, 0.88f),
            SilhouettePt(1.06f, 2.38f, 1.38f),
            SilhouettePt(0.34f, 2.30f, 1.06f),
            SilhouettePt(0.00f, 2.52f, 1.62f),
            SilhouettePt(-0.34f, 2.30f, 1.06f),
            SilhouettePt(-1.06f, 2.38f, 1.38f),
            SilhouettePt(-0.52f, 2.15f, 0.88f),
            SilhouettePt(-1.36f, 2.15f, 0.74f),
            SilhouettePt(-0.48f, 1.95f, 0.56f),
            SilhouettePt(-1.12f, 1.85f, 0.28f),
            SilhouettePt(-0.22f, 1.35f, 0.42f),
            SilhouettePt(-0.17f, 0.75f, 0.18f),
            SilhouettePt(-0.15f, 0.10f, -0.12f),
        )
        return buildFeatheredMesh(
            pts = pts,
            centerX = 0f,
            centerH = 1.95f,
            centerZ = 0.72f,
            modeWeight = 0f,
            feather = 0.12f,
        )
    }

    /**
     * Star-convex Mango tree (sturdy trunk rising into lush multi-lobe scalloped canopy).
     */
    fun buildMangoTreePlanarShadow(): ColorMesh {
        val pts = listOf(
            SilhouettePt(0.00f, 0.00f, -0.22f),
            SilhouettePt(0.24f, 0.12f, -0.18f),
            SilhouettePt(0.26f, 0.60f, 0.02f),
            SilhouettePt(1.18f, 1.45f, 0.16f),
            SilhouettePt(1.42f, 1.75f, 0.58f),
            SilhouettePt(1.16f, 1.95f, 1.06f),
            SilhouettePt(0.56f, 2.08f, 1.36f),
            SilhouettePt(0.00f, 2.15f, 1.48f),
            SilhouettePt(-0.56f, 2.08f, 1.36f),
            SilhouettePt(-1.16f, 1.95f, 1.06f),
            SilhouettePt(-1.42f, 1.75f, 0.58f),
            SilhouettePt(-1.18f, 1.45f, 0.16f),
            SilhouettePt(-0.26f, 0.60f, 0.02f),
            SilhouettePt(-0.24f, 0.12f, -0.18f),
        )
        return buildFeatheredMesh(pts, centerX = 0f, centerH = 1.55f, centerZ = 0.58f, modeWeight = 0f, feather = 0.15f)
    }

    /**
     * Star-convex broad umbrella Narra/Acacia tree silhouette.
     */
    fun buildNarraPlanarShadow(): ColorMesh {
        val pts = listOf(
            SilhouettePt(0.00f, 0.00f, -0.24f),
            SilhouettePt(0.26f, 0.14f, -0.20f),
            SilhouettePt(0.28f, 0.72f, 0.05f),
            SilhouettePt(1.64f, 1.65f, 0.18f),
            SilhouettePt(1.96f, 1.95f, 0.66f),
            SilhouettePt(1.52f, 2.10f, 1.24f),
            SilhouettePt(0.76f, 2.22f, 1.62f),
            SilhouettePt(0.00f, 2.28f, 1.74f),
            SilhouettePt(-0.76f, 2.22f, 1.62f),
            SilhouettePt(-1.52f, 2.10f, 1.24f),
            SilhouettePt(-1.96f, 1.95f, 0.66f),
            SilhouettePt(-1.64f, 1.65f, 0.18f),
            SilhouettePt(-0.28f, 0.72f, 0.05f),
            SilhouettePt(-0.26f, 0.14f, -0.20f),
        )
        return buildFeatheredMesh(pts, centerX = 0f, centerH = 1.70f, centerZ = 0.68f, modeWeight = 0f, feather = 0.18f)
    }

    /**
     * Star-convex Banana (Saging) clump with radiating paddle leaf silhouettes.
     */
    fun buildBananaPlanarShadow(): ColorMesh {
        val pts = listOf(
            SilhouettePt(0.00f, 0.00f, -0.18f),
            SilhouettePt(0.32f, 0.16f, -0.10f),
            SilhouettePt(1.12f, 1.05f, 0.10f),
            SilhouettePt(0.62f, 1.10f, 0.34f),
            SilhouettePt(1.18f, 1.25f, 0.68f),
            SilhouettePt(0.42f, 1.28f, 0.80f),
            SilhouettePt(0.00f, 1.40f, 1.24f),
            SilhouettePt(-0.42f, 1.28f, 0.80f),
            SilhouettePt(-1.18f, 1.25f, 0.68f),
            SilhouettePt(-0.62f, 1.10f, 0.34f),
            SilhouettePt(-1.12f, 1.05f, 0.10f),
            SilhouettePt(-0.32f, 0.16f, -0.10f),
        )
        return buildFeatheredMesh(pts, centerX = 0f, centerH = 1.05f, centerZ = 0.45f, modeWeight = 0f, feather = 0.12f)
    }

    /**
     * Star-convex slender Bamboo grove (Kawayan) silhouette.
     */
    fun buildBambooPlanarShadow(): ColorMesh {
        val pts = listOf(
            SilhouettePt(0.00f, 0.00f, -0.16f),
            SilhouettePt(0.24f, 0.14f, -0.10f),
            SilhouettePt(0.22f, 0.85f, 0.18f),
            SilhouettePt(0.66f, 1.55f, 0.36f),
            SilhouettePt(0.76f, 1.80f, 0.68f),
            SilhouettePt(0.32f, 1.95f, 0.96f),
            SilhouettePt(0.00f, 2.02f, 1.08f),
            SilhouettePt(-0.32f, 1.95f, 0.96f),
            SilhouettePt(-0.76f, 1.80f, 0.68f),
            SilhouettePt(-0.66f, 1.55f, 0.36f),
            SilhouettePt(-0.22f, 0.85f, 0.18f),
            SilhouettePt(-0.24f, 0.14f, -0.10f),
        )
        return buildFeatheredMesh(pts, centerX = 0f, centerH = 1.35f, centerZ = 0.44f, modeWeight = 0f, feather = 0.11f)
    }

    fun buildBushPlanarShadow(): ColorMesh {
        val pts = listOf(
            SilhouettePt(0.92f, 0.58f, 0.00f),
            SilhouettePt(0.86f, 0.58f, 0.46f),
            SilhouettePt(0.42f, 0.68f, 0.72f),
            SilhouettePt(-0.36f, 0.66f, 0.68f),
            SilhouettePt(-0.82f, 0.56f, 0.28f),
            SilhouettePt(-0.74f, 0.52f, -0.34f),
            SilhouettePt(-0.20f, 0.62f, -0.68f),
            SilhouettePt(0.48f, 0.62f, -0.58f),
        )
        return buildFeatheredMesh(pts, centerX = 0f, centerH = 0.52f, centerZ = 0.05f, modeWeight = 1f, feather = 0.10f)
    }

    fun buildFlowerPotPlanarShadow(): ColorMesh {
        val pts = ArrayList<SilhouettePt>(10)
        val segs = 10
        for (i in 0 until segs) {
            val a = (i.toFloat() / segs) * (2f * PI.toFloat())
            val r = if (i % 2 == 0) 0.42f else 0.36f
            pts.add(SilhouettePt(sin(a) * r, 0.72f, cos(a) * r))
        }
        return buildFeatheredMesh(pts, centerX = 0f, centerH = 0.62f, centerZ = 0f, modeWeight = 1f, feather = 0.07f)
    }

    /**
     * Star-convex Street Lamp Post silhouette oriented along +Z (slender post -> curved side arm -> glowing globe tip).
     */
    fun buildLampPostPlanarShadow(): ColorMesh {
        val pts = listOf(
            SilhouettePt(0.00f, 0.00f, -0.12f),
            SilhouettePt(0.08f, 0.08f, -0.08f),
            SilhouettePt(0.08f, 0.85f, 0.08f),
            SilhouettePt(0.08f, 1.55f, 0.20f),
            SilhouettePt(0.32f, 1.92f, 0.25f),
            SilhouettePt(0.48f, 1.95f, 0.30f),
            SilhouettePt(0.46f, 2.02f, 0.44f),
            SilhouettePt(0.26f, 2.00f, 0.44f),
            SilhouettePt(0.10f, 1.96f, 0.36f),
            SilhouettePt(0.00f, 1.98f, 0.38f),
            SilhouettePt(-0.08f, 1.75f, 0.30f),
            SilhouettePt(-0.08f, 0.85f, 0.08f),
            SilhouettePt(-0.08f, 0.08f, -0.08f),
        )
        return buildFeatheredMesh(pts, centerX = 0f, centerH = 1.25f, centerZ = 0.18f, modeWeight = 0f, feather = 0.07f)
    }

    /**
     * Star-convex directional Street Signpost silhouette oriented along +Z (post -> rectangular sign blade).
     */
    fun buildSignpostPlanarShadow(): ColorMesh {
        val pts = listOf(
            SilhouettePt(0.00f, 0.00f, -0.12f),
            SilhouettePt(0.09f, 0.08f, -0.08f),
            SilhouettePt(0.09f, 0.90f, 0.08f),
            SilhouettePt(0.76f, 1.26f, 0.16f),
            SilhouettePt(0.78f, 1.56f, 0.26f),
            SilhouettePt(0.32f, 1.60f, 0.30f),
            SilhouettePt(0.00f, 1.64f, 0.32f),
            SilhouettePt(-0.28f, 1.56f, 0.28f),
            SilhouettePt(-0.28f, 1.26f, 0.20f),
            SilhouettePt(-0.09f, 0.90f, 0.08f),
            SilhouettePt(-0.09f, 0.08f, -0.08f),
        )
        return buildFeatheredMesh(pts, centerX = 0.10f, centerH = 1.15f, centerZ = 0.15f, modeWeight = 0f, feather = 0.07f)
    }

    /**
     * Star-convex tall Pole + Orb/Capiz Lantern finial silhouette (Banderitas poles & Yard Poste lamps).
     */
    fun buildPoleFinialPlanarShadow(squareLantern: Boolean): ColorMesh {
        val tipW = if (squareLantern) 0.24f else 0.19f
        val topH = if (squareLantern) 1.75f else 2.25f
        val pts = listOf(
            SilhouettePt(0.00f, 0.00f, -0.13f),
            SilhouettePt(0.11f, 0.08f, -0.09f),
            SilhouettePt(0.09f, topH * 0.45f, 0.08f),
            SilhouettePt(0.08f, topH * 0.85f, 0.18f),
            SilhouettePt(tipW, topH * 0.94f, 0.24f),
            SilhouettePt(tipW * 0.90f, topH, 0.36f),
            SilhouettePt(0.00f, topH * 1.04f, 0.40f),
            SilhouettePt(-tipW * 0.90f, topH, 0.36f),
            SilhouettePt(-tipW, topH * 0.94f, 0.24f),
            SilhouettePt(-0.08f, topH * 0.85f, 0.18f),
            SilhouettePt(-0.09f, topH * 0.45f, 0.08f),
            SilhouettePt(-0.11f, 0.08f, -0.09f),
        )
        return buildFeatheredMesh(pts, centerX = 0f, centerH = topH * 0.55f, centerZ = 0.16f, modeWeight = 0f, feather = 0.07f)
    }
}
