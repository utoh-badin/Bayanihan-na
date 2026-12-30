package com.example.gl

import androidx.compose.ui.graphics.Color
import com.example.game.BarangayKey
import com.example.game.BarangayWorld
import com.example.game.BuildingKind
import com.example.game.CharacterPreset
import com.example.game.NpcId
import com.example.game.PlayerGender
import com.example.game.TreeKind
import com.example.game.WorldBuilding
import com.example.game.WorldTree
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

class ChibiRig3D(
    val head: ColorMesh,
    val torso: ColorMesh,
    val leftArm: ColorMesh,
    val rightArm: ColorMesh,
    val leftLeg: ColorMesh,
    val rightLeg: ColorMesh,
    val species: FaceSpecies,
)

class JeepneyMesh3D(
    val body: ColorMesh,
    val primary: Color,
    val glass: ColorMesh? = null,
    val occupants: ColorMesh? = null,
)

class IntroBackdrop3D(
    val nearPeriod: Float,
    val nearOpaque: ColorMesh,
    val nearGlass: ColorMesh? = null,
    val midPeriod: Float,
    val midHills: ColorMesh,
    val farPeriod: Float,
    val farHills: ColorMesh,
)

class TricycleMesh3D(
    val body: ColorMesh,
    val glass: ColorMesh? = null,
)

class WorldChunk(
    val centerX: Float,
    val centerZ: Float,
    val halfExtentX: Float,
    val halfExtentZ: Float,
    val mesh: ColorMesh,
    val glassMesh: ColorMesh? = null,
)

enum class SmallPropCategory {
    FLOWER_POT,
    BUSH,
    BAMBOO,
    LAMP_POST,
    SIGNPOST,
    BENCH,
    FISHBALL_CART,
}

class SmallPropInstance(
    val x: Float,
    val z: Float,
    val scale: Float,
    val boundingRadius: Float,
    val shadowScaleX: Float,
    val shadowScaleZ: Float,
    val shadowAlpha: Float,
    val mesh: ColorMesh,
    val category: SmallPropCategory,
    val glassMesh: ColorMesh? = null,
)

class WorldStaticGeometry(
    val terrainMesh: ColorMesh,
    val chunks: List<WorldChunk>,
    val smallProps: List<SmallPropInstance>,
)

object WorldMeshes {

    private fun shade(c: Color, mult: Float): Color = Color(
        red = (c.red * mult).coerceIn(0f, 1f),
        green = (c.green * mult).coerceIn(0f, 1f),
        blue = (c.blue * mult).coerceIn(0f, 1f),
        alpha = c.alpha,
    )

    private fun tintColor(c: Color, amount: Float): Color = Color(
        red = (c.red + (1f - c.red) * amount).coerceIn(0f, 1f),
        green = (c.green + (1f - c.green) * amount).coerceIn(0f, 1f),
        blue = (c.blue + (1f - c.blue) * amount).coerceIn(0f, 1f),
        alpha = c.alpha,
    )

    private class ChunkBucket {
        val mb = MeshBuilder(2048)
        val glassMb = MeshBuilder(256)
        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var minZ = Float.POSITIVE_INFINITY
        var maxZ = Float.NEGATIVE_INFINITY
        var count = 0

        fun expand(x: Float, z: Float, pad: Float) {
            minX = minOf(minX, x - pad)
            maxX = maxOf(maxX, x + pad)
            minZ = minOf(minZ, z - pad)
            maxZ = maxOf(maxZ, z + pad)
            count++
        }
    }

    fun buildStaticWorld(world: BarangayWorld): WorldStaticGeometry {
        val terrainMb = MeshBuilder(8192)
        val bk = world.key

        // 1. Spacious flat modular expandable toy-diorama clay base (zero hills/bumps!)
        terrainMb.addBox(0f, -2.1f, 2.0f, 98f, 3.8f, 74f, Color(0xFFB5946B))
        terrainMb.addBox(0f, -0.35f, 2.0f, 96f, 0.7f, 72f, bk.grassColor)

        // Modular flat TerrainPlot tiles (12x12 plots — expandable outer zones softly bordered!)
        if (world.plots.isNotEmpty()) {
            for (plot in world.plots) {
                val px = plot.gridX * plot.size
                val pz = plot.gridZ * plot.size + 2.0f
                val isAlt = (plot.gridX + plot.gridZ) % 2 == 0
                val tileCol = when {
                    !plot.unlocked -> shade(bk.grassAltColor, 0.96f)
                    isAlt -> bk.grassAltColor
                    else -> bk.grassColor
                }
                terrainMb.addBox(px, 0.008f, pz, plot.size - 0.18f, 0.02f, plot.size - 0.18f, tileCol)
                // Subtle corner plot wooden marker pegs on expandable future lots
                if (!plot.unlocked && plot.zoneTag.startsWith("expansion")) {
                    val hs = plot.size * 0.5f - 0.6f
                    listOf(-hs to -hs, hs to -hs, -hs to hs, hs to hs).forEach { (ox, oz) ->
                        terrainMb.addCylinder(px + ox, 0f, pz + oz, 0.10f, 0.09f, 0.36f, 6, Color(0xFFB07D4F))
                    }
                }
            }
        } else {
            for (gx in -36..36 step 12) {
                for (gz in -22..26 step 12) {
                    if ((gx + gz) % 24 == 0) {
                        terrainMb.addBox(gx.toFloat(), 0.008f, gz.toFloat(), 11.8f, 0.02f, 11.8f, bk.grassAltColor)
                    }
                }
            }
        }

        // 2. Open Central Plaza cobblestone circle + purposeful village footpaths linking every district!
        val pathCol = Color(0xFFE7D3B0)
        terrainMb.addCylinder(0f, -0.002f, -0.8f, 6.72f, 6.62f, 0.036f, 22, shade(bk.grassColor, 0.84f))
        terrainMb.addCylinder(0f, 0.0f, -0.8f, 6.4f, 6.3f, 0.042f, 22, Color(0xFFEDE2CB))
        terrainMb.addCylinder(0f, 0.0f, -0.8f, 5.4f, 5.4f, 0.054f, 18, Color(0xFFF6EFE0))
        terrainMb.addCylinder(0f, 0.0f, -0.8f, 1.45f, 1.4f, 0.14f, 14, Color(0xFFD5C5A3))
        // North approach (Paradahan -> Plaza)
        terrainMb.addBox(0f, 0.02f, -8.5f, 4.4f, 0.044f, 12.6f, pathCol)
        for (z in -13..-4 step 2) {
            terrainMb.addCylinder((if (z % 4 == 0) -0.5f else 0.5f), 0.02f, z.toFloat(), 0.55f, 0.52f, 0.036f, 8, Color(0xFFF4EAD6))
        }
        // South river promenade leading straight from Plaza to the wide wooden bridge & Timog Meadow
        terrainMb.addBox(0f, 0.02f, 8.8f, 3.8f, 0.042f, 7.6f, pathCol)
        terrainMb.addBox(0f, 0.02f, 23.6f, 3.8f, 0.042f, 6.8f, pathCol)
        // Riverside lateral walkway running east–west along the north bank of Malaking Sapa
        terrainMb.addBox(-11.5f, 0.019f, 9.2f, 25.0f, 0.040f, 2.2f, pathCol)
        terrainMb.addBox(12.5f, 0.019f, 9.2f, 23.0f, 0.040f, 2.2f, pathCol)
        // East Civic Walkway (Plaza -> Barangay Hall front apron & lawn)
        terrainMb.addBox(12.2f, 0.02f, -1.8f, 13.8f, 0.042f, 2.6f, pathCol)
        terrainMb.addBox(18.2f, 0.02f, -3.8f, 6.8f, 0.044f, 4.2f, Color(0xFFEDE2CB))
        // West Kanto & Residential Lane (Plaza -> Sari-Sari corner -> Player House -> Miguel -> Taniman)
        terrainMb.addBox(-9.5f, 0.02f, -2.4f, 7.4f, 0.042f, 2.6f, pathCol)
        terrainMb.addBox(-12.5f, 0.02f, -3.6f, 5.2f, 0.044f, 3.4f, Color(0xFFEDE2CB))
        terrainMb.addBox(-19.5f, 0.02f, 8.0f, 19.0f, 0.041f, 2.4f, pathCol)

        // 3. Widened North Coastal Highway with safe parked-jeepney loading bay & spacious dual traffic lanes
        terrainMb.addBox(0f, 0.06f, -18.8f, 98f, 0.14f, 8.6f, Color(0xFF5D6B7A))
        terrainMb.addBox(0f, 0.09f, -14.4f, 98f, 0.18f, 0.55f, Color(0xFFCBD5E1)) // south curb
        terrainMb.addBox(0f, 0.09f, -23.1f, 98f, 0.18f, 0.55f, Color(0xFFCBD5E1)) // north curb
        terrainMb.addBox(0f, 0.012f, -14.05f, 98f, 0.024f, 0.34f, shade(bk.grassColor, 0.84f)) // baked south curb AO
        terrainMb.addBox(0f, 0.012f, -23.45f, 98f, 0.024f, 0.34f, shade(bk.grassColor, 0.84f)) // baked north curb AO
        // Subtle dashed bay divider separating parked jeepneys (z = -15.5) from active traffic lanes
        for (x in -42..42 step 4) {
            terrainMb.addBox(x.toFloat(), 0.14f, -16.6f, 1.9f, 0.028f, 0.18f, Color(0xFFE2E8F0))
        }
        // Double yellow center median dividing westbound (z = -17.9) and eastbound (z = -21.1) lanes
        terrainMb.addBox(0f, 0.14f, -19.42f, 96f, 0.028f, 0.16f, Color(0xFFFDE047))
        terrainMb.addBox(0f, 0.14f, -19.66f, 96f, 0.028f, 0.16f, Color(0xFFFDE047))
        // Wooden highway roadside fence (open across Paradahan bay -10.8..10.8 so players can board all 3 parked jeepneys)
        for (x in listOf(-36f, -30f, -24f, -18f, -11.4f, 11.4f, 18f, 24f, 30f, 36f)) {
            terrainMb.addBox(x, 0.45f, -14.0f, 0.22f, 0.9f, 0.22f, Color(0xFF8C5D34))
        }
        terrainMb.addBox(-24.2f, 0.65f, -14.0f, 25.4f, 0.14f, 0.14f, Color(0xFFB07D4F))
        terrainMb.addBox(-24.2f, 0.35f, -14.0f, 25.4f, 0.12f, 0.12f, Color(0xFFB07D4F))
        terrainMb.addBox(24.2f, 0.65f, -14.0f, 25.4f, 0.14f, 0.14f, Color(0xFFB07D4F))
        terrainMb.addBox(24.2f, 0.35f, -14.0f, 25.4f, 0.12f, 0.12f, Color(0xFFB07D4F))

        // 4. Flat-banked sandy/pebble shoreline rims & deep river bed layered cleanly on the flat terrain
        for (wz in world.waterZones) {
            val wcx = (wz.minX + wz.maxX) * 0.5f
            val wcz = (wz.minZ + wz.maxZ) * 0.5f
            val wsx = wz.maxX - wz.minX
            val wsz = wz.maxZ - wz.minZ
            // Gentle flat sand/pebble banks along both north and south shorelines
            terrainMb.addBox(wcx, 0.014f, wz.minZ - 0.55f, wsx, 0.045f, 1.35f, bk.shoreColor)
            terrainMb.addBox(wcx, 0.014f, wz.maxZ + 0.55f, wsx, 0.045f, 1.35f, bk.shoreColor)
            // Rich deep water bed beneath the translucent animated water sheet
            terrainMb.addBox(wcx, 0.025f, wcz, wsx, 0.036f, wsz, bk.waterDeepColor)
        }

        // Spatial 4x3 chunk buckets for buildings, trees & banderita poles so off-screen geometry
        // and shadow casters are skipped in both main and real-time shadow passes.
        val buckets = Array(12) { ChunkBucket() }
        fun bucketFor(x: Float, z: Float): ChunkBucket {
            val col = ((x + 52f) / 26f).toInt().coerceIn(0, 3)
            val row = ((z + 40f) / 28f).toInt().coerceIn(0, 2)
            return buckets[row * 4 + col]
        }

        val smallProps = ArrayList<SmallPropInstance>(world.buildings.size + world.trees.size)
        val buildingProtoCache = HashMap<Long, Pair<ColorMesh, ColorMesh?>>()
        val treeProtoCache = HashMap<Long, ColorMesh>()

        // 5. Landmark Buildings stay in spatial chunks; small props become individually culled instances
        for (b in world.buildings) {
            val cat = when (b.kind) {
                BuildingKind.FISHBALL_CART -> SmallPropCategory.FISHBALL_CART
                BuildingKind.BENCH -> SmallPropCategory.BENCH
                BuildingKind.SIGNPOST -> SmallPropCategory.SIGNPOST
                BuildingKind.LAMP_POST -> SmallPropCategory.LAMP_POST
                else -> null
            }
            if (cat != null) {
                val key = (b.kind.ordinal.toLong() shl 48) xor
                    (b.primaryColor.value.toLong() and 0xFFFFFFL shl 24) xor
                    (b.accentColor.value.toLong() and 0xFFFFFFL)
                val (proto, protoGlass) = buildingProtoCache.getOrPut(key) {
                    val mb = MeshBuilder(256)
                    val gmb = MeshBuilder(128)
                    addBuilding(mb, gmb, b.copy(x = 0f, z = 0f, scale = 1f))
                    mb.build() to (if (gmb.isEmpty) null else gmb.build())
                }
                val (sX, sZ, sA, rad) = when (cat) {
                    SmallPropCategory.FISHBALL_CART -> listOf(1.90f, 1.40f, 0.64f, 1.45f)
                    SmallPropCategory.BENCH -> listOf(2.10f, 1.10f, 0.58f, 1.35f)
                    SmallPropCategory.SIGNPOST -> listOf(0.75f, 0.75f, 0.52f, 1.25f)
                    SmallPropCategory.LAMP_POST -> listOf(0.78f, 0.78f, 0.52f, 1.65f)
                    else -> listOf(1.0f, 1.0f, 0.5f, 1.2f)
                }
                smallProps.add(
                    SmallPropInstance(
                        x = b.x,
                        z = b.z,
                        scale = b.scale,
                        boundingRadius = rad * b.scale,
                        shadowScaleX = sX * b.scale,
                        shadowScaleZ = sZ * b.scale,
                        shadowAlpha = sA,
                        mesh = proto,
                        category = cat,
                        glassMesh = protoGlass,
                    )
                )
            } else {
                val bucket = bucketFor(b.x, b.z)
                addBuilding(bucket.mb, bucket.glassMb, b)
                bucket.expand(b.x, b.z, (b.radius + 2.5f) * b.scale)
            }
        }

        // 6. Large Trees stay in spatial chunks; bushes, bamboo & flower pots are distance/frustum culled
        for (tr in world.trees) {
            val cat = when (tr.kind) {
                TreeKind.BAMBOO -> SmallPropCategory.BAMBOO
                TreeKind.BUSH -> SmallPropCategory.BUSH
                TreeKind.FLOWER_POT -> SmallPropCategory.FLOWER_POT
                else -> null
            }
            if (cat != null) {
                val key = (tr.kind.ordinal.toLong() shl 32) xor (tr.color.value.toLong() and 0xFFFFFFFFL)
                val proto = treeProtoCache.getOrPut(key) {
                    val mb = MeshBuilder(256)
                    addTree(mb, tr.copy(x = 0f, z = 0f, scale = 1f))
                    mb.build()
                }
                val sX: Float
                val sA: Float
                val rad: Float
                when (cat) {
                    SmallPropCategory.BAMBOO -> { sX = 1.75f; sA = 0.58f; rad = 1.85f }
                    SmallPropCategory.BUSH -> { sX = 1.40f; sA = 0.54f; rad = 1.20f }
                    SmallPropCategory.FLOWER_POT -> { sX = 0.76f; sA = 0.48f; rad = 0.85f }
                    else -> { sX = 1.0f; sA = 0.5f; rad = 1.0f }
                }
                smallProps.add(
                    SmallPropInstance(
                        x = tr.x,
                        z = tr.z,
                        scale = tr.scale,
                        boundingRadius = rad * tr.scale,
                        shadowScaleX = sX * tr.scale,
                        shadowScaleZ = sX * tr.scale,
                        shadowAlpha = sA,
                        mesh = proto,
                        category = cat,
                    )
                )
            } else {
                val bucket = bucketFor(tr.x, tr.z)
                addTree(bucket.mb, tr)
                bucket.expand(tr.x, tr.z, 2.6f * tr.scale)
            }
        }

        // 7. Clean festive Banderitas wooden corner poles (flanking the north road & open plaza — clear of sari-sari & camera!)
        listOf(-8.2f to -13.9f, 8.2f to -13.9f, -7.8f to -6.4f, 7.8f to -6.4f).forEach { (px, pz) ->
            val bucket = bucketFor(px, pz)
            bucket.mb.addCylinder(px, 0f, pz, 0.15f, 0.11f, 5.0f, 8, Color(0xFF7F4F24))
            bucket.mb.addCylinder(px, 0f, pz, 0.22f, 0.18f, 0.28f, 8, Color(0xFF6B4423))
            bucket.mb.addSphere(px, 5.10f, pz, 0.20f, latBands = 5, lonBands = 7, color = Color(0xFFFBBF24))
            bucket.expand(px, pz, 0.8f)
        }

        val chunks = buckets.mapNotNull { bkBucket ->
            if (bkBucket.count == 0) null
            else WorldChunk(
                centerX = (bkBucket.minX + bkBucket.maxX) * 0.5f,
                centerZ = (bkBucket.minZ + bkBucket.maxZ) * 0.5f,
                halfExtentX = (bkBucket.maxX - bkBucket.minX) * 0.5f,
                halfExtentZ = (bkBucket.maxZ - bkBucket.minZ) * 0.5f,
                mesh = bkBucket.mb.build(),
                glassMesh = if (bkBucket.glassMb.isEmpty) null else bkBucket.glassMb.build(),
            )
        }

        return WorldStaticGeometry(terrainMesh = terrainMb.build(), chunks = chunks, smallProps = smallProps)
    }

    fun buildWaterUvMesh(world: BarangayWorld): WaterUvMesh {
        val data = FloatArray(world.waterZones.size * 6 * 5)
        var idx = 0
        for (wz in world.waterZones) {
            val x0 = wz.minX
            val x1 = wz.maxX
            val z0 = wz.minZ
            val z1 = wz.maxZ
            val y = 0.115f
            fun put(px: Float, pz: Float, u: Float, v: Float) {
                data[idx++] = px
                data[idx++] = y
                data[idx++] = pz
                data[idx++] = u
                data[idx++] = v
            }
            put(x0, z0, 0f, 0f)
            put(x0, z1, 0f, 1f)
            put(x1, z1, 1f, 1f)
            put(x0, z0, 0f, 0f)
            put(x1, z1, 1f, 1f)
            put(x1, z0, 1f, 0f)
        }
        return WaterUvMesh(data, world.waterZones.size * 6)
    }

    fun buildBanderitas(bayanihan: Int): ColorMesh {
        val mb = MeshBuilder(2048)
        val sag = if (bayanihan <= 30) 1.05f else if (bayanihan >= 70) 0.38f else 0.62f
        val colors = if (bayanihan <= 30) {
            listOf(Color(0xFF94A3B8), Color(0xFFCBD5E1), Color(0xFF7C8A99))
        } else {
            listOf(Color(0xFFE63946), Color(0xFFFACC15), Color(0xFF2BB673), Color(0xFF38BDF8), Color(0xFFFF758F))
        }
        // Strung high across the Paradahan road & flanking the north plaza — zero camera obstruction!
        val pairs = listOf(
            Vec3(-8.2f, 4.88f, -13.9f) to Vec3(8.2f, 4.88f, -13.9f),
            Vec3(-7.8f, 4.88f, -6.4f) to Vec3(7.8f, 4.88f, -6.4f),
            Vec3(-8.2f, 4.88f, -13.9f) to Vec3(-7.8f, 4.88f, -6.4f),
            Vec3(8.2f, 4.88f, -13.9f) to Vec3(7.8f, 4.88f, -6.4f),
        )
        for ((a, b) in pairs) {
            val segs = 14
            var prev = a
            for (i in 1..segs) {
                val u = i.toFloat() / segs
                val p = Vec3(
                    a.x + (b.x - a.x) * u,
                    a.y + (b.y - a.y) * u - 4f * sag * u * (1f - u),
                    a.z + (b.z - a.z) * u,
                )
                mb.addBeam(prev, p, 0.04f, Color(0xFF475569))
                val c = colors[i % colors.size]
                val tip = Vec3((prev.x + p.x) * 0.5f, (prev.y + p.y) * 0.5f - 0.44f, (prev.z + p.z) * 0.5f)
                mb.tri(prev, p, tip, c)
                mb.tri(p, prev, tip, shade(c, 0.88f))
                prev = p
            }
        }
        return mb.build()
    }

    private fun addBuilding(mb: MeshBuilder, glassMb: MeshBuilder, b: WorldBuilding) {
        val x = b.x
        val z = b.z
        val s = b.scale
        val windowGlassTint = Color(red = 0.68f, green = 0.89f, blue = 1.0f, alpha = 0.82f)
        val warmLampGlassTint = Color(red = 1.0f, green = 0.96f, blue = 0.78f, alpha = 0.66f)
        when (b.kind) {
            BuildingKind.BAHAY_KUBO -> {
                val roofPalette = listOf(Color(0xFFC89B5B), Color(0xFFD18B54), Color(0xFFB98B56))
                val roofCol = roofPalette[kotlin.math.abs((x * 3 + z * 5).toInt()) % roofPalette.size]
                // Stilts + stone footing pads
                listOf(-1.3f, 1.3f).forEach { ox ->
                    listOf(-1.1f, 1.1f).forEach { oz ->
                        mb.addBox(x + ox * s, 0.1f * s, z + oz * s, 0.42f * s, 0.2f * s, 0.42f * s, Color(0xFFCBD5E1))
                        mb.addBox(x + ox * s, 0.68f * s, z + oz * s, 0.26f * s, 1.24f * s, 0.26f * s, Color(0xFF7F4F24))
                    }
                }
                // Woven nipa platform & walls
                mb.addBox(x, 1.25f * s, z, 3.38f * s, 0.24f * s, 2.98f * s, Color(0xFF9C6644))
                mb.addBox(x, 2.15f * s, z, 2.8f * s, 1.75f * s, 2.4f * s, Color(0xFFE9CFA3))
                // Corner bamboo trim posts
                listOf(-1.38f, 1.38f).forEach { ox ->
                    mb.addBox(x + ox * s, 2.15f * s, z + 1.18f * s, 0.14f * s, 1.8f * s, 0.14f * s, Color(0xFF9C6644))
                    mb.addBox(x + ox * s, 2.15f * s, z - 1.18f * s, 0.14f * s, 1.8f * s, 0.14f * s, Color(0xFF9C6644))
                }
                // Door & framed window shutter with warm dark interior + transparent glass pane
                mb.addBox(x - 0.4f * s, 1.95f * s, z + 1.22f * s, 0.74f * s, 1.22f * s, 0.08f * s, Color(0xFF6B4423))
                mb.addBox(x + 0.68f * s, 2.25f * s, z + 1.22f * s, 0.84f * s, 0.76f * s, 0.09f * s, Color(0xFF8C5D34))
                mb.addBox(x + 0.68f * s, 2.25f * s, z + 1.235f * s, 0.66f * s, 0.58f * s, 0.04f * s, Color(0xFF47372B))
                glassMb.addBox(x + 0.68f * s, 2.25f * s, z + 1.275f * s, 0.66f * s, 0.58f * s, 0.03f * s, windowGlassTint)
                // Thick pyramidal thatched nipa roof with eaves & cap
                mb.addPyramidRoof(x, 2.88f * s, z, 4.45f * s, 3.95f * s, 2.08f * s, roofCol)
                mb.addBox(x, 4.92f * s, z, 0.36f * s, 0.22f * s, 0.36f * s, shade(roofCol, 0.82f))
                // Bamboo ladder
                mb.addBeam(Vec3(x - 0.5f * s, 0f, z + 1.92f * s), Vec3(x - 0.5f * s, 1.25f * s, z + 1.32f * s), 0.1f * s, Color(0xFF8D5A36))
                mb.addBeam(Vec3(x - 0.1f * s, 0f, z + 1.92f * s), Vec3(x - 0.1f * s, 1.25f * s, z + 1.32f * s), 0.1f * s, Color(0xFF8D5A36))
                mb.addBeam(Vec3(x - 0.5f * s, 0.45f * s, z + 1.72f * s), Vec3(x - 0.1f * s, 0.45f * s, z + 1.72f * s), 0.07f * s, Color(0xFFB07D4F))
                mb.addBeam(Vec3(x - 0.5f * s, 0.85f * s, z + 1.52f * s), Vec3(x - 0.1f * s, 0.85f * s, z + 1.52f * s), 0.07f * s, Color(0xFFB07D4F))
            }
            BuildingKind.SARI_SARI -> {
                // Grounded stone plinth
                mb.addBox(x, 0.12f * s, z, 4.02f * s, 0.24f * s, 3.12f * s, Color(0xFFD6CEBE))
                mb.addBox(x, 1.58f * s, z, 3.8f * s, 3.04f * s, 2.9f * s, Color(0xFFFFF8EE))
                mb.addBox(x, 0.68f * s, z, 3.86f * s, 1.2f * s, 2.96f * s, b.primaryColor)
                // Open window counter + colorful snack jars
                mb.addBox(x, 1.88f * s, z + 1.46f * s, 2.46f * s, 1.12f * s, 0.14f * s, Color(0xFF334155))
                mb.addBox(x, 1.28f * s, z + 1.62f * s, 2.88f * s, 0.18f * s, 0.48f * s, Color(0xFFE7D3B0))
                listOf(Color(0xFFE63946), Color(0xFFFBBF24), Color(0xFF38BDF8), Color(0xFF4ADE80)).forEachIndexed { i, c ->
                    mb.addCylinder(x - 0.8f * s + i * 0.52f * s, 1.37f * s, z + 1.58f * s, 0.105f * s, 0.105f * s, 0.30f * s, 7, c)
                    mb.addCylinder(x - 0.8f * s + i * 0.52f * s, 1.72f * s, z + 1.58f * s, 0.11f * s, 0.11f * s, 0.06f * s, 7, Color(0xFFFFFBEB))
                    glassMb.addCylinder(x - 0.8f * s + i * 0.52f * s, 1.37f * s, z + 1.58f * s, 0.145f * s, 0.145f * s, 0.36f * s, 9, Color(0.84f, 0.96f, 1.0f, 0.65f))
                }
                // Transparent sliding glass counter display screen
                glassMb.addBox(x, 1.88f * s, z + 1.535f * s, 2.38f * s, 1.04f * s, 0.03f * s, windowGlassTint)
                // Striped awning roof + wooden side supports
                mb.addBox(x, 2.58f * s, z + 1.98f * s, 4.18f * s, 0.22f * s, 1.3f * s, b.primaryColor)
                for (i in -2..2) {
                    if (i % 2 == 0) {
                        mb.addBox(x + i * 0.78f * s, 2.61f * s, z + 1.98f * s, 0.58f * s, 0.24f * s, 1.32f * s, b.accentColor)
                    }
                }
                mb.addBox(x - 1.88f * s, 1.28f * s, z + 2.48f * s, 0.12f * s, 2.56f * s, 0.12f * s, Color(0xFF7F4F24))
                mb.addBox(x + 1.88f * s, 1.28f * s, z + 2.48f * s, 0.12f * s, 2.56f * s, 0.12f * s, Color(0xFF7F4F24))
                // Flat cozy parapet roof
                mb.addBox(x, 3.24f * s, z, 4.16f * s, 0.34f * s, 3.26f * s, shade(b.primaryColor, 0.86f))
            }
            BuildingKind.CONCRETE_HOUSE -> {
                // Warm terracotta & pastel roof variety across the barangay!
                val terracottaRoofs = listOf(
                    Color(0xFFD96B43), // Warm terracotta
                    Color(0xFFE2856E), // Pastel coral clay
                    Color(0xFFE09F4F), // Honey ochre tile
                    Color(0xFF5A9E8F), // Seafoam pastel tin
                    Color(0xFF6B8EAE), // Soft sky slate
                )
                val roofColor = terracottaRoofs[kotlin.math.abs((x * 7 + z * 3).toInt()) % terracottaRoofs.size]
                // Grounded concrete foundation plinth + front step
                mb.addBox(x, 0.15f * s, z, 4.02f * s, 0.3f * s, 3.22f * s, Color(0xFFDAD3C6))
                mb.addBox(x, 0.1f * s, z + 1.82f * s, 1.3f * s, 0.2f * s, 0.52f * s, Color(0xFFE6DEC8))
                // Main pastel stucco body
                mb.addBox(x, 1.62f * s, z, 3.8f * s, 2.98f * s, 3.0f * s, b.primaryColor)
                // Framed front door & window shutters
                mb.addBox(x, 0.96f * s, z + 1.52f * s, 0.96f * s, 1.72f * s, 0.12f * s, Color(0xFFFFFBF2))
                mb.addBox(x, 0.92f * s, z + 1.56f * s, 0.78f * s, 1.62f * s, 0.10f * s, Color(0xFF7F4F24))
                listOf(-1.15f, 1.15f).forEach { wx ->
                    mb.addBox(x + wx * s, 1.86f * s, z + 1.52f * s, 0.94f * s, 0.84f * s, 0.10f * s, Color(0xFFFFFBF2))
                    mb.addBox(x + wx * s, 1.86f * s, z + 1.535f * s, 0.74f * s, 0.66f * s, 0.05f * s, Color(0xFF4A4B58))
                    mb.addBox(x + wx * s, 1.86f * s, z + 1.565f * s, 0.05f * s, 0.66f * s, 0.04f * s, Color(0xFFFFFBF2))
                    mb.addBox(x + wx * s, 1.86f * s, z + 1.565f * s, 0.74f * s, 0.05f * s, 0.04f * s, Color(0xFFFFFBF2))
                    glassMb.addBox(x + wx * s, 1.86f * s, z + 1.58f * s, 0.74f * s, 0.66f * s, 0.03f * s, windowGlassTint)
                    // Cute planter sill
                    mb.addBox(x + wx * s, 1.40f * s, z + 1.62f * s, 0.98f * s, 0.14f * s, 0.22f * s, Color(0xFFD97757))
                }
                // Warm terracotta/pastel gable roof with ridge cap & eave trim
                mb.addBox(x, 3.08f * s, z, 4.42f * s, 0.14f * s, 3.68f * s, Color(0xFFFFF8EE))
                mb.addGableRoof(x, 3.12f * s, z, 4.48f * s, 3.68f * s, 1.46f * s, roofColor)
                mb.addBox(x, 4.60f * s, z, 4.54f * s, 0.16f * s, 0.26f * s, shade(roofColor, 0.80f))
            }
            BuildingKind.BARANGAY_HALL -> {
                val trim = Color(0xFFFFFBF2)
                val roof = b.accentColor
                // Wide raised civic concrete foundation & veranda porch + front grand steps
                mb.addBox(x, 0.18f * s, z, 6.4f * s, 0.36f * s, 4.4f * s, Color(0xFFDBD4C7))
                mb.addBox(x, 0.12f * s, z + 2.48f * s, 2.8f * s, 0.24f * s, 0.72f * s, Color(0xFFE7DFCF))
                mb.addBox(x, 0.06f * s, z + 2.98f * s, 3.0f * s, 0.12f * s, 0.44f * s, Color(0xFFD5CCBA))
                // Main civic hall walls + warm wood wainscoting
                mb.addBox(x, 1.82f * s, z - 0.25f * s, 5.6f * s, 3.0f * s, 3.2f * s, b.primaryColor)
                mb.addBox(x, 0.72f * s, z - 0.25f * s, 5.68f * s, 0.86f * s, 3.28f * s, Color(0xFF9C6644))
                // Grand wooden double doors & framed civic capiz windows
                mb.addBox(x, 1.24f * s, z + 1.38f * s, 1.54f * s, 1.98f * s, 0.14f * s, trim)
                mb.addBox(x - 0.36f * s, 1.20f * s, z + 1.42f * s, 0.64f * s, 1.82f * s, 0.10f * s, Color(0xFF6B4423))
                mb.addBox(x + 0.36f * s, 1.20f * s, z + 1.42f * s, 0.64f * s, 1.82f * s, 0.10f * s, Color(0xFF6B4423))
                listOf(-1.85f, 1.85f).forEach { wx ->
                    mb.addBox(x + wx * s, 2.02f * s, z + 1.38f * s, 1.18f * s, 1.02f * s, 0.12f * s, trim)
                    mb.addBox(x + wx * s, 2.02f * s, z + 1.395f * s, 0.96f * s, 0.82f * s, 0.05f * s, Color(0xFF5A5248))
                    mb.addBox(x + wx * s, 2.02f * s, z + 1.425f * s, 0.05f * s, 0.82f * s, 0.04f * s, trim)
                    mb.addBox(x + wx * s, 2.02f * s, z + 1.425f * s, 0.96f * s, 0.05f * s, 0.04f * s, trim)
                    glassMb.addBox(x + wx * s, 2.02f * s, z + 1.44f * s, 0.96f * s, 0.82f * s, 0.03f * s, windowGlassTint)
                }
                // Covered veranda porch pillars + fascia signboard beam
                listOf(-2.55f, -1.35f, 1.35f, 2.55f).forEach { px ->
                    mb.addBox(x + px * s, 1.72f * s, z + 1.98f * s, 0.22f * s, 2.75f * s, 0.22f * s, trim)
                    mb.addBox(x + px * s, 0.44f * s, z + 1.98f * s, 0.36f * s, 0.22f * s, 0.36f * s, Color(0xFFCBD5E1))
                }
                // Painted Barangay Hall signboard plaque above entrance
                mb.addBox(x, 3.06f * s, z + 2.12f * s, 3.1f * s, 0.54f * s, 0.16f * s, Color(0xFFFBBF24))
                mb.addBox(x, 3.06f * s, z + 2.20f * s, 2.72f * s, 0.34f * s, 0.08f * s, trim)
                // Clean overhanging gable roof with fascia trim & ridge cap
                mb.addBox(x, 3.32f * s, z + 0.18f * s, 6.65f * s, 0.18f * s, 4.95f * s, trim)
                mb.addGableRoof(x, 3.36f * s, z + 0.18f * s, 6.72f * s, 5.05f * s, 1.92f * s, roof)
                mb.addBox(x, 5.30f * s, z + 0.18f * s, 6.78f * s, 0.20f * s, 0.30f * s, shade(roof, 0.78f))
                // Silver civic flagpole flying a cute Philippine-inspired tricolor flag!
                val fx = x - 3.65f * s
                val fz = z + 2.35f * s
                mb.addCylinder(fx, 0f, fz, 0.24f * s, 0.20f * s, 0.22f * s, 8, Color(0xFFCBD5E1))
                mb.addCylinder(fx, 0.18f * s, fz, 0.07f * s, 0.055f * s, 4.8f * s, 8, Color(0xFFE2E8F0))
                mb.addSphere(fx, 5.04f * s, fz, 0.11f * s, latBands = 5, lonBands = 6, color = Color(0xFFFBBF24))
                // Flag stripes (blue top, red bottom, white hoist + golden sun)
                mb.addBox(fx + 0.72f * s, 4.58f * s, fz, 1.32f * s, 0.30f * s, 0.05f * s, Color(0xFF1D4ED8))
                mb.addBox(fx + 0.72f * s, 4.28f * s, fz, 1.32f * s, 0.30f * s, 0.05f * s, Color(0xFFDC2626))
                mb.addBox(fx + 0.24f * s, 4.43f * s, fz, 0.36f * s, 0.60f * s, 0.06f * s, Color.White)
                mb.addSphere(fx + 0.20f * s, 4.43f * s, fz + 0.04f * s, 0.08f * s, latBands = 4, lonBands = 6, color = Color(0xFFFACC15))
            }
            BuildingKind.GARDEN_PLOT -> {
                // Cozy fenced community garden (taniman) with raised soil beds & crop rows!
                val wood = Color(0xFF8C5D34)
                val rail = Color(0xFFB07D4F)
                val soil = Color(0xFF6B4423)
                // Flat compact dirt courtyard floor inside the garden
                mb.addBox(x, 0.015f * s, z, 6.2f * s, 0.03f * s, 4.8f * s, Color(0xFFDEC39B))
                // Corner fence posts & perimeter rails (open front entry gate on the +X east side!)
                listOf(-3.1f, -1.0f, 1.0f, 3.1f).forEach { ox ->
                    mb.addBox(x + ox * s, 0.45f * s, z - 2.4f * s, 0.16f * s, 0.9f * s, 0.16f * s, wood)
                    mb.addBox(x + ox * s, 0.45f * s, z + 2.4f * s, 0.16f * s, 0.9f * s, 0.16f * s, wood)
                }
                mb.addBox(x - 3.1f * s, 0.45f * s, z, 0.16f * s, 0.9f * s, 0.16f * s, wood)
                mb.addBox(x, 0.62f * s, z - 2.4f * s, 6.2f * s, 0.10f * s, 0.10f * s, rail)
                mb.addBox(x, 0.34f * s, z - 2.4f * s, 6.2f * s, 0.10f * s, 0.10f * s, rail)
                mb.addBox(x, 0.62f * s, z + 2.4f * s, 6.2f * s, 0.10f * s, 0.10f * s, rail)
                mb.addBox(x, 0.34f * s, z + 2.4f * s, 6.2f * s, 0.10f * s, 0.10f * s, rail)
                mb.addBox(x - 3.1f * s, 0.62f * s, z, 0.10f * s, 0.10f * s, 4.8f * s, rail)
                mb.addBox(x - 3.1f * s, 0.34f * s, z, 0.10f * s, 0.10f * s, 4.8f * s, rail)

                // 3 neat raised soil beds packed with leafy pechay, tomatoes & eggplant!
                listOf(-1.35f, 0.0f, 1.35f).forEachIndexed { rowIdx, rz ->
                    mb.addBox(x - 0.3f * s, 0.16f * s, z + rz * s, 4.4f * s, 0.28f * s, 0.98f * s, Color(0xFF9C6644))
                    mb.addBox(x - 0.3f * s, 0.28f * s, z + rz * s, 4.1f * s, 0.10f * s, 0.78f * s, soil)
                    for (cxIdx in -3..3) {
                        val cxPos = x - 0.3f * s + cxIdx * 0.56f * s
                        val leafCol = when (rowIdx) {
                            0 -> Color(0xFF4ADE80)
                            1 -> Color(0xFF22C55E)
                            else -> Color(0xFF65A30D)
                        }
                        mb.addSphere(cxPos, 0.44f * s, z + rz * s, 0.22f * s, 0.16f * s, 0.22f * s, 5, 6, leafCol)
                        if (rowIdx == 1 && cxIdx % 2 == 0) {
                            mb.addSphere(cxPos + 0.08f * s, 0.56f * s, z + rz * s + 0.06f * s, 0.09f * s, latBands = 4, lonBands = 6, color = Color(0xFFEF4444))
                        } else if (rowIdx == 2 && cxIdx % 2 != 0) {
                            mb.addSphere(cxPos - 0.06f * s, 0.54f * s, z + rz * s - 0.05f * s, 0.08f * s, 0.12f * s, 0.08f * s, 4, 6, Color(0xFF7E22CE))
                        }
                    }
                }
                // Cute bamboo trellis poles + painted wooden garden sign by the entry
                mb.addCylinder(x + 2.5f * s, 0f, z + 1.8f * s, 0.09f * s, 0.08f * s, 1.3f * s, 6, wood)
                mb.addBox(x + 2.5f * s, 1.2f * s, z + 1.8f * s, 0.75f * s, 0.36f * s, 0.10f * s, Color(0xFF4ADE80))
                // Watering can prop
                mb.addCylinder(x + 2.35f * s, 0.02f * s, z - 1.5f * s, 0.22f * s, 0.20f * s, 0.34f * s, 7, Color(0xFF0EA5E9))
            }
            BuildingKind.MINI_STALL -> {
                mb.addBox(x, 0.55f * s, z, 2.5f * s, 1.1f * s, 1.4f * s, b.accentColor)
                listOf(-1.1f, 1.1f).forEach { ox ->
                    mb.addBox(x + ox * s, 1.5f * s, z - 0.55f * s, 0.16f * s, 2.0f * s, 0.16f * s, Color(0xFF7F4F24))
                    mb.addBox(x + ox * s, 1.5f * s, z + 0.55f * s, 0.16f * s, 2.0f * s, 0.16f * s, Color(0xFF7F4F24))
                }
                mb.addBox(x, 2.55f * s, z, 2.95f * s, 0.36f * s, 1.85f * s, b.primaryColor)
                listOf(Color(0xFFFBBF24), Color(0xFF4ADE80), Color(0xFFFF758F)).forEachIndexed { i, c ->
                    mb.addSphere(x - 0.65f * s + i * 0.65f * s, 1.25f * s, z + 0.15f * s, 0.2f * s, latBands = 5, lonBands = 7, color = c)
                }
            }
            BuildingKind.FISHBALL_CART -> {
                mb.addBox(x, 0.75f * s, z, 1.8f * s, 0.9f * s, 1.0f * s, b.accentColor)
                mb.addBox(x, 1.95f * s, z, 2.15f * s, 0.2f * s, 1.35f * s, b.primaryColor)
                mb.addCylinder(x - 0.6f * s, 0f, z, 0.28f * s, 0.28f * s, 0.18f * s, 8, Color(0xFF1F2937))
                mb.addCylinder(x + 0.6f * s, 0f, z, 0.28f * s, 0.28f * s, 0.18f * s, 8, Color(0xFF1F2937))
            }
            BuildingKind.BENCH -> {
                mb.addBox(x, 0.5f * s, z, 2.3f * s, 0.16f * s, 0.75f * s, Color(0xFFB07D4F))
                mb.addBox(x, 0.88f * s, z - 0.32f * s, 2.3f * s, 0.52f * s, 0.14f * s, Color(0xFF9C6644))
                mb.addBox(x - 0.9f * s, 0.25f * s, z, 0.18f * s, 0.5f * s, 0.65f * s, Color(0xFF6B4423))
                mb.addBox(x + 0.9f * s, 0.25f * s, z, 0.18f * s, 0.5f * s, 0.65f * s, Color(0xFF6B4423))
            }
            BuildingKind.PARADAHAN_ARCH -> {
                mb.addBox(x - 3.6f * s, 1.85f * s, z, 0.42f * s, 3.7f * s, 0.42f * s, Color(0xFF0EA5A5))
                mb.addBox(x + 3.6f * s, 1.85f * s, z, 0.42f * s, 3.7f * s, 0.42f * s, Color(0xFF0EA5A5))
                mb.addBox(x, 3.8f * s, z, 7.9f * s, 0.75f * s, 0.52f * s, Color(0xFFFBBF24))
                mb.addBox(x, 4.25f * s, z, 7.2f * s, 0.18f * s, 0.44f * s, Color(0xFFEE6C4D))
            }
            BuildingKind.SIGNPOST -> {
                mb.addCylinder(x, 0f, z, 0.12f * s, 0.1f * s, 2.1f * s, 6, Color(0xFF7F4F24))
                mb.addBox(x + 0.35f * s, 1.85f * s, z, 1.6f * s, 0.52f * s, 0.14f * s, b.primaryColor)
            }
            BuildingKind.WOODEN_BRIDGE -> {
                // Wide flat-banked Pinoy wooden footbridge spanning the full 8-unit Malaking Sapa river!
                val bridgeLen = 9.8f * s
                val bridgeW = 4.8f * s
                mb.addBox(x, 0.22f * s, z, bridgeW, 0.26f * s, bridgeLen, Color(0xFF8C5D34))
                // Alternating wooden deck planks
                for (i in -5..5) {
                    val plankCol = if (i % 2 == 0) Color(0xFFB07D4F) else Color(0xFFA06E41)
                    mb.addBox(x, 0.36f * s, z + i * 0.82f * s, bridgeW - 0.12f * s, 0.06f * s, 0.72f * s, plankCol)
                }
                // Sturdy wooden side railings + posts + cute warm corner capiz lamps
                listOf(-2.28f, 2.28f).forEach { ox ->
                    mb.addBox(x + ox * s, 0.90f * s, z, 0.18f * s, 0.14f * s, bridgeLen, Color(0xFF6B4423))
                    mb.addBox(x + ox * s, 0.58f * s, z, 0.14f * s, 0.10f * s, bridgeLen, Color(0xFF7F4F24))
                    listOf(-4.5f, -1.5f, 1.5f, 4.5f).forEach { oz ->
                        mb.addBox(x + ox * s, 0.58f * s, z + oz * s, 0.22f * s, 1.05f * s, 0.22f * s, Color(0xFF6B4423))
                    }
                    // Warm glowing finials at both ends of the bridge
                    listOf(-4.5f, 4.5f).forEach { oz ->
                        mb.addSphere(x + ox * s, 1.24f * s, z + oz * s, 0.18f * s, latBands = 5, lonBands = 7, color = Color(0xFFFFF3B0))
                    }
                }
            }
            BuildingKind.BANGKA_BOAT -> {
                mb.addBox(x, 0.16f * s, z, 3.2f * s, 0.42f * s, 0.95f * s, Color(0xFFFFFDF7))
                mb.addBox(x, 0.26f * s, z, 3.25f * s, 0.16f * s, 1.0f * s, b.primaryColor)
                // Outrigger bamboo poles
                mb.addBeam(Vec3(x - 0.9f * s, 0.12f * s, z + 1.15f * s), Vec3(x + 0.9f * s, 0.12f * s, z + 1.15f * s), 0.1f * s, Color(0xFFC29558))
                mb.addBeam(Vec3(x - 0.9f * s, 0.12f * s, z - 1.15f * s), Vec3(x + 0.9f * s, 0.12f * s, z - 1.15f * s), 0.1f * s, Color(0xFFC29558))
                mb.addBeam(Vec3(x - 0.6f * s, 0.22f * s, z - 1.15f * s), Vec3(x - 0.6f * s, 0.22f * s, z + 1.15f * s), 0.08f * s, Color(0xFF9C6644))
                mb.addBeam(Vec3(x + 0.6f * s, 0.22f * s, z - 1.15f * s), Vec3(x + 0.6f * s, 0.22f * s, z + 1.15f * s), 0.08f * s, Color(0xFF9C6644))
            }
            BuildingKind.LAMP_POST -> {
                mb.addCylinder(x, 0f, z, 0.11f * s, 0.08f * s, 2.7f * s, 6, Color(0xFF6B4F35))
                mb.addBeam(Vec3(x, 2.65f * s, z), Vec3(x + 0.52f * s, 2.65f * s, z), 0.1f * s, Color(0xFF6B4F35))
                mb.addSphere(x + 0.55f * s, 2.5f * s, z, 0.135f * s, latBands = 5, lonBands = 6, color = Color(0xFFFFF6C2))
                glassMb.addSphere(x + 0.55f * s, 2.5f * s, z, 0.255f * s, latBands = 7, lonBands = 10, color = warmLampGlassTint)
            }
        }
    }

    private fun addTree(mb: MeshBuilder, t: WorldTree) {
        val x = t.x
        val z = t.z
        val s = t.scale
        when (t.kind) {
            TreeKind.COCONUT -> {
                // Curved 5-segment ringed palm trunk for softer organic shading
                val segs = 5
                var curX = x
                var curY = 0f
                val segH = 0.78f * s
                for (i in 0 until segs) {
                    val rBot = (0.28f - i * 0.025f) * s
                    val rTop = (0.255f - i * 0.025f) * s
                    val stepLean = t.lean * (0.18f + i * 0.10f) * s
                    val bark = if (i % 2 == 0) Color(0xFFA97550) else Color(0xFF8C5B38)
                    mb.addCylinder(curX, curY, z, rBot, rTop, segH + 0.04f, 8, bark, leanX = stepLean)
                    curX += stepLean
                    curY += segH
                }
                val topX = curX
                val topY = curY
                // Fuller 8-frond multi-layered curved palm crown
                val frondCount = 8
                for (i in 0 until frondCount) {
                    val a = i * (2f * PI.toFloat() / frondCount) + (if (i % 2 == 0) 0.0f else 0.14f)
                    val reach = (if (i % 2 == 0) 2.25f else 1.85f) * s
                    val lift = (if (i % 2 == 0) 0.56f else 0.88f) * s
                    val root = Vec3(topX, topY, z)
                    val mid1 = Vec3(topX + cos(a) * reach * 0.45f, topY + lift, z + sin(a) * reach * 0.45f)
                    val mid2 = Vec3(topX + cos(a) * reach * 0.80f, topY + lift * 0.18f, z + sin(a) * reach * 0.80f)
                    val tip = Vec3(topX + cos(a) * reach * 1.05f, topY - 0.65f * s, z + sin(a) * reach * 1.05f)
                    val topGreen = if (i % 2 == 0) Color(0xFF42C374) else Color(0xFF5AD484)
                    val underGreen = Color(0xFF288C55)
                    mb.addLeafBlade(root, mid1, 0.16f * s, 0.34f * s, 0.06f * s, topGreen, underGreen)
                    mb.addLeafBlade(mid1, mid2, 0.34f * s, 0.28f * s, 0.12f * s, topGreen, underGreen)
                    mb.addLeafBlade(mid2, tip, 0.28f * s, 0.05f * s, 0.16f * s, Color(0xFF34A863), underGreen)
                }
                // Cluster of plump coconuts beneath the fronds
                listOf(
                    Vec3(0.20f, -0.18f, 0.14f),
                    Vec3(-0.18f, -0.22f, 0.12f),
                    Vec3(0.02f, -0.25f, -0.18f),
                ).forEachIndexed { idx, off ->
                    mb.addSphere(
                        topX + off.x * s,
                        topY + off.y * s,
                        z + off.z * s,
                        0.19f * s,
                        latBands = 5,
                        lonBands = 7,
                        color = if (idx == 0) Color(0xFF8C5D34) else Color(0xFF6B4423),
                    )
                }
            }
            TreeKind.MANGO -> {
                // Softly flared & ringed wooden trunk
                mb.addCylinder(x, 0f, z, 0.38f * s, 0.27f * s, 0.52f * s, 8, Color(0xFF7F4F24))
                mb.addCylinder(x, 0.48f * s, z, 0.27f * s, 0.20f * s, 1.48f * s, 8, Color(0xFF9C6644))
                // Lush sculpted 5-lobe mango canopy
                mb.addSphere(x, 2.52f * s, z, 1.52f * s, 1.18f * s, 1.45f * s, 7, 10, Color(0xFF38984C))
                mb.addSphere(x - 0.72f * s, 2.95f * s, z + 0.42f * s, 0.92f * s, 0.78f * s, 0.9f * s, 6, 8, Color(0xFF5DC46E))
                mb.addSphere(x + 0.76f * s, 2.82f * s, z - 0.26f * s, 0.88f * s, 0.76f * s, 0.86f * s, 6, 8, Color(0xFF74D17E))
                mb.addSphere(x + 0.1f * s, 3.25f * s, z + 0.18f * s, 0.86f * s, 0.66f * s, 0.82f * s, 6, 8, Color(0xFF8AD88D))
                mb.addSphere(x - 0.22f * s, 2.35f * s, z - 0.75f * s, 0.82f * s, 0.70f * s, 0.82f * s, 6, 8, Color(0xFF2F8442))
                if (t.hasMangoes) {
                    listOf(
                        Vec3(x - 0.75f * s, 2.15f * s, z + 1.0f * s),
                        Vec3(x + 0.82f * s, 2.24f * s, z + 0.9f * s),
                        Vec3(x + 0.16f * s, 2.98f * s, z + 1.12f * s),
                    ).forEach { mp ->
                        mb.addSphere(mp.x, mp.y, mp.z, 0.21f * s, 0.25f * s, 0.21f * s, 5, 7, Color(0xFFFBBF24))
                    }
                }
            }
            TreeKind.NARRA -> {
                // Uniform rounded Philippine Narra/Acacia canopy (clean silhouette & low-end GPU friendly)
                mb.addCylinder(x, 0f, z, 0.42f * s, 0.22f * s, 2.08f * s, 5, Color(0xFF8C5B38))
                // Broad lush multi-lobe umbrella rounded canopy (consistent warm sunlit top + deeper shade below)
                mb.addSphere(x, 3.05f * s, z, 2.25f * s, 1.02f * s, 2.08f * s, 4, 7, Color(0xFF2F8B4B))
                mb.addSphere(x - 1.12f * s, 3.22f * s, z + 0.40f * s, 1.32f * s, 0.78f * s, 1.24f * s, 4, 6, Color(0xFF4FB864))
                mb.addSphere(x + 1.12f * s, 3.22f * s, z - 0.30f * s, 1.36f * s, 0.78f * s, 1.26f * s, 4, 6, Color(0xFF72CF78))
                // Subtle golden narra blossom crown accent
                mb.addSphere(x - 0.44f * s, 3.74f * s, z + 0.46f * s, 0.30f * s, 0.17f * s, 0.25f * s, 3, 5, Color(0xFFFDE047))
            }
            TreeKind.BANANA -> {
                // Dedicated lush Philippine Saging (banana) clump with broad arching leaves & hanging bunch!
                val stems = listOf(
                    Triple(0f, 0f, 1.85f),
                    Triple(0.48f, 0.30f, 1.42f),
                    Triple(-0.42f, 0.25f, 1.56f),
                )
                stems.forEachIndexed { idx, (ox, oz, h) ->
                    val sx = x + ox * s
                    val sz = z + oz * s
                    mb.addCylinder(sx, 0f, sz, 0.18f * s, 0.13f * s, h * s, 7, if (idx == 0) Color(0xFF72BC64) else Color(0xFF83C972))
                    val crown = Vec3(sx, h * s, sz)
                    val leaves = if (idx == 0) 7 else 5
                    for (i in 0 until leaves) {
                        val a = i * (2f * PI.toFloat() / leaves) + idx * 0.4f
                        val reach = (if (idx == 0) 1.55f else 1.18f) * s
                        val mid = Vec3(sx + cos(a) * reach * 0.52f, crown.y + 0.56f * s, sz + sin(a) * reach * 0.52f)
                        val tip = Vec3(sx + cos(a) * reach, crown.y - 0.18f * s, sz + sin(a) * reach)
                        mb.addLeafBlade(crown, mid, 0.12f * s, 0.38f * s, 0.04f * s, Color(0xFF66D16C), Color(0xFF34994B))
                        mb.addLeafBlade(mid, tip, 0.38f * s, 0.10f * s, 0.18f * s, Color(0xFF4FBE5A), Color(0xFF2B8442))
                    }
                }
                // Cute golden-green hanging banana bunch (piling)
                mb.addSphere(x + 0.26f * s, 1.56f * s, z + 0.18f * s, 0.18f * s, 0.28f * s, 0.18f * s, 5, 6, Color(0xFFFACC15))
            }
            TreeKind.BAMBOO -> {
                // Lush Philippine bamboo grove (kawayan)
                listOf(-0.35f to 0f, 0.26f to 0.22f, 0.02f to -0.32f, -0.05f to 0.34f).forEachIndexed { idx, (ox, oz) ->
                    val h = (2.5f + (idx % 3) * 0.55f) * s
                    mb.addCylinder(x + ox * s, 0f, z + oz * s, 0.11f * s, 0.08f * s, h, 6, if (idx % 2 == 0) Color(0xFF6EC16E) else Color(0xFF56B05A))
                    mb.addSphere(x + ox * s, h, z + oz * s, 0.44f * s, 0.32f * s, 0.42f * s, 5, 6, Color(0xFF53C26A))
                }
            }
            TreeKind.BUSH -> {
                mb.addSphere(x, 0.55f * s, z, 0.86f * s, 0.65f * s, 0.80f * s, 6, 8, t.color)
                mb.addSphere(x + 0.45f * s, 0.48f * s, z + 0.25f * s, 0.58f * s, 0.50f * s, 0.58f * s, 5, 7, shade(t.color, 1.12f))
                mb.addSphere(x - 0.38f * s, 0.42f * s, z - 0.22f * s, 0.48f * s, 0.42f * s, 0.48f * s, 5, 7, shade(t.color, 0.88f))
            }
            TreeKind.FLOWER_POT -> {
                mb.addCylinder(x, 0f, z, 0.28f * s, 0.38f * s, 0.52f * s, 8, Color(0xFFD97757))
                mb.addCylinder(x, 0.44f * s, z, 0.41f * s, 0.41f * s, 0.10f * s, 8, Color(0xFFC26444))
                mb.addSphere(x, 0.80f * s, z, 0.44f * s, 0.36f * s, 0.44f * s, 5, 7, Color(0xFF43A047))
                mb.addSphere(x - 0.18f * s, 1.02f * s, z + 0.15f * s, 0.18f * s, latBands = 5, lonBands = 6, color = t.color)
                mb.addSphere(x + 0.18f * s, 0.96f * s, z - 0.1f * s, 0.16f * s, latBands = 5, lonBands = 6, color = t.color)
            }
        }
    }

    /**
     * Builds a detailed cozy miniature 3D Filipino Jeepney facing +X:
     * rounded roof rails, glowing headlights, windshield frame, side mirrors, cylindrical wheels + hubs, colorful stripes!
     */
    fun buildJeepney(primary: Color, accent: Color, roofColor: Color = Color(0xFFFFF8E1)): JeepneyMesh3D {
        val mb = MeshBuilder(4096)
        val chrome = Color(0xFFE2E8F0)
        val darkMetal = Color(0xFF334155)
        val tireColor = Color(0xFF1F2937)

        // Lower passenger cabin + side step skirts
        mb.addBox(-0.35f, 0.88f, 0f, 3.02f, 0.92f, 1.56f, primary)
        mb.addBox(-0.35f, 0.42f, 0f, 2.94f, 0.14f, 1.66f, shade(primary, 0.82f))

        // Iconic colorful Filipino triple stripes along both sides
        mb.addBox(-0.35f, 1.06f, 0f, 3.06f, 0.14f, 1.60f, accent)
        mb.addBox(-0.35f, 0.88f, 0f, 3.06f, 0.12f, 1.61f, Color(0xFFE63946))
        mb.addBox(-0.35f, 0.72f, 0f, 3.06f, 0.10f, 1.60f, Color(0xFF38BDF8))
        // Diagonal decorative side chevron flashes
        mb.addBeam(Vec3(-1.35f, 0.72f, 0.80f), Vec3(-0.95f, 1.12f, 0.80f), 0.08f, Color(0xFFFDE047))
        mb.addBeam(Vec3(-1.35f, 0.72f, -0.80f), Vec3(-0.95f, 1.12f, -0.80f), 0.08f, Color(0xFFFDE047))

        // Open side chrome pillars + rear grab bars
        listOf(-1.62f, -0.74f, 0.14f, 0.98f).forEach { px ->
            mb.addBox(px, 1.58f, 0.73f, 0.10f, 0.72f, 0.10f, chrome)
            mb.addBox(px, 1.58f, -0.73f, 0.10f, 0.72f, 0.10f, chrome)
        }
        // Rear passenger chrome grab handles + entry step
        mb.addBeam(Vec3(-1.86f, 1.12f, 0.56f), Vec3(-1.86f, 1.92f, 0.56f), 0.06f, chrome)
        mb.addBeam(Vec3(-1.86f, 1.12f, -0.56f), Vec3(-1.86f, 1.92f, -0.56f), 0.06f, chrome)
        mb.addBox(-1.98f, 0.36f, 0f, 0.32f, 0.10f, 1.16f, chrome)

        val gb = MeshBuilder(512)
        val windshieldGlass = Color(red = 0.62f, green = 0.88f, blue = 1.0f, alpha = 0.78f)
        val headlightGlass = Color(red = 0.96f, green = 0.98f, blue = 1.0f, alpha = 0.62f)

        // Recessed driver cabin interior, low dash, steering wheel & passenger benches visible behind transparent glass!
        mb.addBox(0.86f, 1.24f, 0f, 0.34f, 0.24f, 1.38f, Color(0xFF283142))
        mb.addBox(0.45f, 0.98f, -0.26f, 0.26f, 0.40f, 0.46f, Color(0xFF4B5563)) // driver seat back (left LHD)
        mb.addBox(0.45f, 0.98f, 0.27f, 0.26f, 0.40f, 0.46f, Color(0xFF4B5563)) // front passenger seat back
        // Steering column + steering wheel torus ring facing Manong Driver
        mb.addBeam(Vec3(0.92f, 1.22f, -0.26f), Vec3(0.75f, 1.36f, -0.26f), 0.04f, darkMetal)
        mb.addTorusRing(0.74f, 1.37f, -0.26f, 0.135f, 0.135f, 0.024f, yawDeg = 90f, majorSegs = 14, minorSegs = 6, color = Color(0xFF1F2937))
        // Cushioned side passenger benches along the open jeepney sides
        mb.addBox(-0.62f, 0.96f, -0.50f, 1.98f, 0.12f, 0.40f, Color(0xFF7F4F24))
        mb.addBox(-0.62f, 0.96f, 0.50f, 1.98f, 0.12f, 0.40f, Color(0xFF7F4F24))

        // Windshield outer frame + center divider + wipers + route signboard visor
        mb.addBox(1.06f, 1.90f, 0f, 0.12f, 0.08f, 1.54f, darkMetal)
        mb.addBox(1.06f, 1.22f, 0f, 0.12f, 0.08f, 1.54f, darkMetal)
        mb.addBox(1.06f, 1.56f, 0.72f, 0.12f, 0.74f, 0.10f, darkMetal)
        mb.addBox(1.06f, 1.56f, -0.72f, 0.12f, 0.74f, 0.10f, darkMetal)
        mb.addBox(1.13f, 1.56f, 0f, 0.04f, 0.64f, 0.06f, chrome)
        mb.addBeam(Vec3(1.15f, 1.32f, 0.25f), Vec3(1.15f, 1.58f, 0.45f), 0.03f, darkMetal)
        mb.addBeam(Vec3(1.15f, 1.32f, -0.35f), Vec3(1.15f, 1.58f, -0.15f), 0.03f, darkMetal)
        // True transparent tinted glass windshield pane + slim side rain-guard windows
        gb.addBox(1.09f, 1.56f, 0f, 0.035f, 0.62f, 1.36f, windshieldGlass)
        gb.addBox(0.56f, 1.66f, 0.73f, 0.80f, 0.40f, 0.025f, Color(0.68f, 0.90f, 1.0f, 0.46f))
        gb.addBox(0.56f, 1.66f, -0.73f, 0.80f, 0.40f, 0.025f, Color(0.68f, 0.90f, 1.0f, 0.46f))

        // Painted destination signboard visor above windshield
        mb.addBox(1.22f, 1.94f, 0f, 0.34f, 0.18f, 1.48f, accent)
        mb.addBox(1.32f, 1.94f, 0f, 0.18f, 0.11f, 0.96f, Color(0xFFFFFBEB))

        // Side mirrors (left & right chrome stalks + mirror housings + reflective glass)
        listOf(0.82f, -0.82f).forEach { sz ->
            val outZ = if (sz > 0) 1.02f else -1.02f
            mb.addBeam(Vec3(1.02f, 1.46f, sz), Vec3(1.06f, 1.48f, outZ), 0.04f, chrome)
            mb.addBox(1.06f, 1.48f, outZ, 0.10f, 0.24f, 0.14f, darkMetal)
            gb.addBox(1.00f, 1.48f, outZ, 0.03f, 0.19f, 0.10f, Color(0.86f, 0.95f, 1.0f, 0.88f))
        }

        // Softly rounded tiered roof + tubular chrome roof rails
        mb.addBox(-0.28f, 1.98f, 0f, 3.18f, 0.22f, 1.68f, roofColor)
        mb.addBox(-0.28f, 2.11f, 0f, 2.94f, 0.12f, 1.42f, shade(roofColor, 0.98f))
        // Rounded perimeter roof rails
        listOf(0.68f, -0.68f).forEach { rz ->
            mb.addBeam(Vec3(-1.72f, 2.24f, rz), Vec3(1.08f, 2.24f, rz), 0.055f, chrome)
            listOf(-1.68f, -0.75f, 0.15f, 1.04f).forEach { rx ->
                mb.addBeam(Vec3(rx, 2.10f, rz), Vec3(rx, 2.24f, rz), 0.045f, chrome)
            }
        }
        mb.addBeam(Vec3(-1.72f, 2.24f, -0.68f), Vec3(-1.72f, 2.24f, 0.68f), 0.055f, chrome)
        mb.addBeam(Vec3(1.08f, 2.24f, -0.68f), Vec3(1.08f, 2.24f, 0.68f), 0.055f, chrome)

        // Colorful roof rack bayong & luggage
        mb.addBox(-0.68f, 2.34f, -0.22f, 0.82f, 0.36f, 0.62f, Color(0xFFE63946))
        mb.addBox(0.16f, 2.31f, 0.22f, 0.68f, 0.32f, 0.54f, accent)
        mb.addBox(-1.26f, 2.29f, 0.24f, 0.52f, 0.26f, 0.44f, Color(0xFF38BDF8))

        // Elongated front hood, chrome hood ornament & sturdy bumper
        mb.addBox(1.52f, 0.84f, 0f, 0.98f, 0.74f, 1.38f, shade(primary, 1.07f))
        mb.addBox(1.52f, 1.21f, 0f, 0.88f, 0.08f, 1.18f, shade(primary, 1.13f))
        mb.addBox(1.56f, 1.26f, 0f, 0.68f, 0.05f, 0.16f, accent)
        // Little silver hood horse mascot
        mb.addBox(1.88f, 1.31f, 0f, 0.14f, 0.14f, 0.07f, chrome)
        // Heavy chrome bumper
        mb.addBox(2.06f, 0.50f, 0f, 0.22f, 0.22f, 1.60f, chrome)
        // Chrome grille slats
        mb.addBox(2.02f, 0.84f, 0f, 0.08f, 0.46f, 0.74f, darkMetal)
        listOf(-0.22f, 0f, 0.22f).forEach { gz ->
            mb.addBox(2.05f, 0.84f, gz, 0.06f, 0.40f, 0.06f, chrome)
        }
        // Glowing twin headlights with chrome bezels + transparent glass domes + amber turn signals
        listOf(0.50f, -0.50f).forEach { hz ->
            mb.addBox(2.01f, 0.88f, hz, 0.12f, 0.26f, 0.26f, chrome)
            mb.addSphere(2.05f, 0.88f, hz, 0.09f, latBands = 5, lonBands = 8, color = Color(0xFFFFF8B8))
            gb.addSphere(2.07f, 0.88f, hz, 0.125f, latBands = 6, lonBands = 9, color = headlightGlass)
            mb.addSphere(2.05f, 0.66f, hz * 1.1f, 0.07f, latBands = 4, lonBands = 6, color = Color(0xFFF59E0B))
        }

        // Proper chunky cylindrical rubber tires with steel rim hubs & lug caps
        listOf(-1.08f, 1.28f).forEach { wx ->
            listOf(0.76f, -0.76f).forEach { wz ->
                val outSign = if (wz > 0) 1f else -1f
                mb.addWheelZ(wx, 0.38f, wz, 0.39f, 0.26f, 12, tireColor)
                mb.addWheelZ(wx, 0.38f, wz + outSign * 0.05f, 0.22f, 0.20f, 10, chrome)
                mb.addWheelZ(wx, 0.38f, wz + outSign * 0.11f, 0.09f, 0.12f, 8, darkMetal)
            }
        }
        return JeepneyMesh3D(
            body = mb.build(),
            primary = primary,
            glass = gb.build(),
            occupants = buildJeepneyOccupants(),
        )
    }

    /**
     * Soft pastel clay/vinyl-toy seated Manong Driver & chibi passengers inside the jeepney
     * so every moving jeep feels lively through the transparent glass windshield & open sides.
     */
    private fun buildJeepneyOccupants(): ColorMesh {
        val om = MeshBuilder(4096)

        fun rot(lx: Float, lz: Float, cosY: Float, sinY: Float): Pair<Float, Float> =
            (lx * cosY + lz * sinY) to (-lx * sinY + lz * cosY)

        fun addSeatedMiniChibi(
            cx: Float,
            cy: Float,
            cz: Float,
            yawDeg: Float,
            skin: Color,
            hair: Color,
            shirt: Color,
            accent: Color = Color(0xFFFBBF24),
            hairKind: String = "short",
            mustache: Boolean = false,
            glasses: Boolean = false,
            reachWheel: Boolean = false,
            bayongColor: Color? = null,
            backpackColor: Color? = null,
        ) {
            val rad = yawDeg * PI.toFloat() / 180f
            val cosY = cos(rad)
            val sinY = sin(rad)
            fun p(lx: Float, ly: Float, lz: Float): Vec3 {
                val (rx, rz) = rot(lx, lz, cosY, sinY)
                return Vec3(cx + rx, cy + ly, cz + rz)
            }

            // Rounded clay torso & soft puff shoulders
            val torsoPos = p(0f, 0.24f, 0f)
            om.addSphere(torsoPos.x, torsoPos.y, torsoPos.z, 0.19f, 0.21f, 0.16f, latBands = 7, lonBands = 10, color = shirt)
            val collarPos = p(0f, 0.40f, 0.02f)
            om.addSphere(collarPos.x, collarPos.y, collarPos.z, 0.13f, 0.06f, 0.12f, latBands = 5, lonBands = 8, color = tintColor(shirt, 0.35f))

            for (side in -1..1 step 2) {
                val sh = p(side * 0.17f, 0.33f, 0.02f)
                om.addSphere(sh.x, sh.y, sh.z, 0.085f, 0.085f, 0.085f, latBands = 5, lonBands = 7, color = shirt)
                val hand = if (reachWheel) p(side * 0.11f, 0.34f, 0.22f) else p(side * 0.15f, 0.20f, 0.10f)
                om.addSphere(hand.x, hand.y, hand.z, 0.055f, 0.055f, 0.055f, latBands = 4, lonBands = 6, color = skin)
            }

            // Optional backpack / woven bayong
            backpackColor?.let { bc ->
                val bp = p(0f, 0.26f, -0.17f)
                om.addSmoothRoundedBox(bp.x, bp.y, bp.z, 0.22f, 0.24f, 0.12f, bc, latBands = 5, lonBands = 8)
            }
            bayongColor?.let { by ->
                val bpos = p(0.16f, 0.18f, 0.16f)
                om.addSmoothRoundedBox(bpos.x, bpos.y, bpos.z, 0.16f, 0.15f, 0.12f, by, latBands = 4, lonBands = 6)
            }

            // Cute big rounded chibi head
            val headPos = p(0f, 0.56f, 0f)
            om.addSphere(headPos.x, headPos.y, headPos.z, 0.205f, 0.19f, 0.19f, latBands = 9, lonBands = 14, color = skin)
            // Soft tiny ears
            for (side in -1..1 step 2) {
                val ear = p(side * 0.195f, 0.54f, 0f)
                om.addSphere(ear.x, ear.y, ear.z, 0.042f, 0.048f, 0.036f, latBands = 4, lonBands = 6, color = skin)
            }

            // Glossy bead eyes, tiny white catchlights, soft rosy blush cheeks & gentle smile
            val eyeColor = Color(0xFF2B211E)
            val blushColor = Color(0xFFF5A3A3)
            for (side in -1..1 step 2) {
                val eye = p(side * 0.072f, 0.565f, 0.165f)
                om.addSphere(eye.x, eye.y, eye.z, 0.026f, 0.031f, 0.020f, latBands = 4, lonBands = 6, color = eyeColor)
                val glint = p(side * 0.064f, 0.578f, 0.180f)
                om.addSphere(glint.x, glint.y, glint.z, 0.010f, 0.010f, 0.008f, latBands = 3, lonBands = 4, color = Color.White)
                val blush = p(side * 0.116f, 0.515f, 0.148f)
                om.addSphere(blush.x, blush.y, blush.z, 0.032f, 0.019f, 0.014f, latBands = 3, lonBands = 5, color = blushColor)
            }
            // Cute tiny nose/smile
            val mouth = p(0f, 0.505f, 0.182f)
            om.addSphere(mouth.x, mouth.y, mouth.z, 0.026f, 0.011f, 0.012f, latBands = 3, lonBands = 5, color = Color(0xFFC46D6D))

            if (mustache) {
                val stL = p(-0.038f, 0.525f, 0.180f)
                val stR = p(0.038f, 0.525f, 0.180f)
                om.addSphere(stL.x, stL.y, stL.z, 0.044f, 0.016f, 0.018f, latBands = 3, lonBands = 5, color = Color(0xFF332724))
                om.addSphere(stR.x, stR.y, stR.z, 0.044f, 0.016f, 0.018f, latBands = 3, lonBands = 5, color = Color(0xFF332724))
            }

            if (glasses) {
                val frameCol = Color(0xFF3B2F2F)
                val glL = p(-0.072f, 0.566f, 0.186f)
                val glR = p(0.072f, 0.566f, 0.186f)
                om.addTorusRing(glL.x, glL.y, glL.z, 0.048f, 0.044f, 0.009f, yawDeg = yawDeg, majorSegs = 12, minorSegs = 5, color = frameCol)
                om.addTorusRing(glR.x, glR.y, glR.z, 0.048f, 0.044f, 0.009f, yawDeg = yawDeg, majorSegs = 12, minorSegs = 5, color = frameCol)
                val bridge = p(0f, 0.572f, 0.192f)
                om.addBeam(p(-0.025f, 0.572f, 0.190f), p(0.025f, 0.572f, 0.190f), 0.014f, frameCol)
                om.addSphere(bridge.x, bridge.y, bridge.z, 0.008f, 0.008f, 0.008f, latBands = 3, lonBands = 4, color = frameCol)
            }

            // Rounded clay hair cap & distinctive styles
            val cap = p(0f, 0.62f, -0.025f)
            om.addSphere(cap.x, cap.y, cap.z, 0.215f, 0.165f, 0.20f, latBands = 7, lonBands = 12, color = hair)

            when (hairKind) {
                "driver_cap" -> {
                    val crown = p(0f, 0.68f, -0.01f)
                    om.addSphere(crown.x, crown.y, crown.z, 0.21f, 0.125f, 0.20f, latBands = 6, lonBands = 10, color = shirt)
                    val band = p(0f, 0.64f, 0.02f)
                    om.addSphere(band.x, band.y, band.z, 0.215f, 0.035f, 0.205f, latBands = 4, lonBands = 10, color = accent)
                    val brim = p(0f, 0.625f, 0.175f)
                    om.addSmoothRoundedBox(brim.x, brim.y, brim.z, 0.26f, 0.032f, 0.16f, shade(shirt, 0.85f), latBands = 4, lonBands = 8)
                }
                "long_silky" -> {
                    val back = p(0f, 0.42f, -0.145f)
                    om.addSmoothRoundedBox(back.x, back.y, back.z, 0.34f, 0.38f, 0.14f, hair, latBands = 6, lonBands = 10)
                    for (side in -1..1 step 2) {
                        val lock = p(side * 0.17f, 0.48f, 0.06f)
                        om.addSphere(lock.x, lock.y, lock.z, 0.06f, 0.14f, 0.06f, latBands = 5, lonBands = 7, color = hair)
                    }
                    val bow = p(-0.11f, 0.72f, 0.06f)
                    om.addSphere(bow.x, bow.y, bow.z, 0.055f, 0.038f, 0.042f, latBands = 4, lonBands = 6, color = accent)
                }
                "ponytail" -> {
                    val tail = p(0f, 0.56f, -0.22f)
                    om.addSphere(tail.x, tail.y, tail.z, 0.095f, 0.125f, 0.105f, latBands = 5, lonBands = 8, color = hair)
                    val tie = p(0f, 0.60f, -0.17f)
                    om.addSphere(tie.x, tie.y, tie.z, 0.058f, 0.040f, 0.042f, latBands = 4, lonBands = 6, color = accent)
                }
                "bun" -> {
                    val bun = p(0f, 0.71f, -0.14f)
                    om.addSphere(bun.x, bun.y, bun.z, 0.105f, 0.098f, 0.105f, latBands = 5, lonBands = 8, color = hair)
                }
                "sunhat" -> {
                    val brim = p(0f, 0.66f, 0f)
                    om.addCylinder(brim.x, brim.y, brim.z, 0.30f, 0.30f, 0.03f, 12, Color(0xFFEBD19D))
                    val crown = p(0f, 0.69f, 0f)
                    om.addSphere(crown.x, crown.y, crown.z, 0.19f, 0.11f, 0.19f, latBands = 5, lonBands = 10, color = Color(0xFFF3DBA9))
                    val ribbon = p(0f, 0.70f, 0f)
                    om.addCylinder(ribbon.x, ribbon.y, ribbon.z, 0.196f, 0.192f, 0.032f, 12, accent)
                }
                else -> {
                    val bang = p(0f, 0.66f, 0.135f)
                    om.addSphere(bang.x, bang.y, bang.z, 0.16f, 0.068f, 0.075f, latBands = 4, lonBands = 8, color = hair)
                }
            }
        }

        // 1. Manong Driver (left LHD seat facing +X, clearly visible behind steering wheel & transparent windshield!)
        addSeatedMiniChibi(
            cx = 0.50f, cy = 1.02f, cz = -0.26f, yawDeg = 90f,
            skin = Color(0xFFD9A37C), hair = Color(0xFF2B211E),
            shirt = Color(0xFF3E9AB0), accent = Color(0xFFFFE59E),
            hairKind = "driver_cap", mustache = true, reachWheel = true,
        )
        // 2. Cheerful Ate front passenger beside Manong (facing +X, right windshield side!)
        addSeatedMiniChibi(
            cx = 0.48f, cy = 1.02f, cz = 0.27f, yawDeg = 90f,
            skin = Color(0xFFF1C6A8), hair = Color(0xFF332622),
            shirt = Color(0xFFF5A39B), accent = Color(0xFFFDE047),
            hairKind = "ponytail",
        )

        // 3. Far bench passengers (facing +Z right toward the camera so their cute faces shine!)
        addSeatedMiniChibi(
            cx = -0.18f, cy = 1.00f, cz = -0.44f, yawDeg = 0f,
            skin = Color(0xFFF6D2B8), hair = Color(0xFF28201E),
            shirt = Color(0xFFFCC7B2), accent = Color(0xFFFF7EB6),
            hairKind = "long_silky",
        )
        addSeatedMiniChibi(
            cx = -0.78f, cy = 1.00f, cz = -0.44f, yawDeg = 0f,
            skin = Color(0xFFF2C8AA), hair = Color(0xFF231F20),
            shirt = Color(0xFF3D5A80), accent = Color(0xFFFDE047),
            hairKind = "short", glasses = true,
        )
        addSeatedMiniChibi(
            cx = -1.36f, cy = 1.00f, cz = -0.44f, yawDeg = 0f,
            skin = Color(0xFFE5B490), hair = Color(0xFFD1D5DB),
            shirt = Color(0xFFFDE08D), accent = Color(0xFFEF7A6B),
            hairKind = "bun", bayongColor = Color(0xFFD99A6C),
        )

        // 4. Near bench passengers (facing -Z, staggered between far bench faces so nobody is blocked!)
        addSeatedMiniChibi(
            cx = -0.48f, cy = 1.00f, cz = 0.45f, yawDeg = 180f,
            skin = Color(0xFFE6B692), hair = Color(0xFF3B2B23),
            shirt = Color(0xFF81D8B6), accent = Color(0xFFE76F51),
            hairKind = "sunhat",
        )
        addSeatedMiniChibi(
            cx = -1.10f, cy = 1.00f, cz = 0.45f, yawDeg = 180f,
            skin = Color(0xFFF2C6A6), hair = Color(0xFF2C2220),
            shirt = Color(0xFFFFF3DC), accent = Color(0xFF38BDF8),
            hairKind = "short", backpackColor = Color(0xFF7CC6FE),
        )

        return om.build()
    }

    fun buildTricycle(primary: Color, roofColor: Color): TricycleMesh3D {
        val mb = MeshBuilder(1536)
        val gb = MeshBuilder(256)
        val chrome = Color(0xFFE2E8F0)
        mb.addBox(0f, 0.62f, 0f, 1.52f, 0.68f, 1.25f, primary)
        mb.addBox(0f, 0.68f, 0f, 1.55f, 0.14f, 1.28f, Color(0xFFFACC15))
        mb.addBox(-0.1f, 1.22f, 0f, 1.38f, 0.18f, 1.32f, roofColor)
        mb.addBox(0.77f, 0.66f, 0f, 0.10f, 0.20f, 0.20f, Color(0xFFFFF8B8))
        gb.addSphere(0.83f, 0.66f, 0f, 0.115f, latBands = 5, lonBands = 8, color = Color(0.95f, 0.98f, 1.0f, 0.65f))
        mb.addBox(-0.1f, 1.0f, 0.56f, 0.08f, 0.44f, 0.08f, chrome)
        mb.addBox(-0.1f, 1.0f, -0.56f, 0.08f, 0.44f, 0.08f, chrome)
        mb.addBox(0.54f, 1.0f, 0.56f, 0.06f, 0.44f, 0.06f, chrome)
        mb.addBox(0.54f, 1.0f, -0.56f, 0.06f, 0.44f, 0.06f, chrome)
        // Transparent front sidecar windshield + side rain curtains
        gb.addBox(0.54f, 1.02f, 0f, 0.03f, 0.36f, 1.06f, Color(0.64f, 0.88f, 1.0f, 0.78f))
        gb.addBox(0.22f, 1.04f, 0.56f, 0.56f, 0.30f, 0.025f, Color(0.70f, 0.90f, 1.0f, 0.48f))
        gb.addBox(0.22f, 1.04f, -0.56f, 0.56f, 0.30f, 0.025f, Color(0.70f, 0.90f, 1.0f, 0.48f))
        listOf(-0.6f, 0.55f).forEach { wx ->
            listOf(0.62f, -0.62f).forEach { wz ->
                val outSign = if (wz > 0) 1f else -1f
                mb.addWheelZ(wx, 0.28f, wz, 0.29f, 0.18f, 10, Color(0xFF1F2937))
                mb.addWheelZ(wx, 0.28f, wz + outSign * 0.04f, 0.14f, 0.14f, 8, chrome)
            }
        }
        return TricycleMesh3D(mb.build(), gb.build())
    }

    /**
     * Builds a complete articulated 3D Chibi player rig with smooth rounded clay/vinyl-toy geometry,
     * puff sleeves, pleated/flared skirts, long feminine hairstyles, and 3D nerd eyeglasses.
     */
    fun buildChibiPlayer(preset: CharacterPreset): ChibiRig3D {
        // 1. Sculpted Smooth Chibi Head + Soft Ears + Neck Collar
        val hb = MeshBuilder(4096)
        hb.addSphere(0f, 0f, 0f, 0.58f, 0.54f, 0.54f, latBands = 14, lonBands = 20, color = preset.skin)
        // Cute rounded ears
        hb.addSphere(-0.56f, -0.04f, -0.01f, 0.115f, 0.135f, 0.095f, latBands = 7, lonBands = 9, color = preset.skin)
        hb.addSphere(0.56f, -0.04f, -0.01f, 0.115f, 0.135f, 0.095f, latBands = 7, lonBands = 9, color = preset.skin)

        // Smooth rounded hair cap hugging crown & back of head
        val hairDark = shade(preset.hair, 0.88f)
        hb.addSphere(0f, 0.14f, -0.07f, 0.618f, 0.485f, 0.565f, latBands = 12, lonBands = 18, color = preset.hair)

        when (preset.hairStyle) {
            "long_silky" -> {
                // Chinita: Mahabang buhok pambabae — lush silky long feminine hair flowing down past shoulders
                val backStrandXs = floatArrayOf(-0.38f, -0.20f, 0.0f, 0.20f, 0.38f)
                val backZShift = floatArrayOf(-0.33f, -0.44f, -0.48f, -0.44f, -0.33f)
                val tipXSpread = floatArrayOf(-0.46f, -0.23f, 0.0f, 0.23f, 0.46f)
                for (k in backStrandXs.indices) {
                    val sx = backStrandXs[k]
                    val sz = backZShift[k]
                    val tx = tipXSpread[k]
                    hb.addSmoothCurvedTube(
                        points = listOf(
                            Vec3(sx * 0.85f, 0.24f, sz * 0.78f) to 0.17f,
                            Vec3(sx, -0.08f, sz * 1.02f) to 0.21f,
                            Vec3((sx + tx) * 0.5f, -0.44f, sz * 1.08f) to 0.19f,
                            Vec3(tx, -0.76f, sz * 1.04f) to 0.11f,
                            Vec3(tx, -0.84f, sz * 0.96f) to 0.02f,
                        ),
                        segments = 10,
                        color = preset.hair,
                        scaleX = 1.18f,
                        scaleZ = 0.72f,
                    )
                }
                // Face-framing front side locks (hime locks) hugging cheeks softly
                for (side in -1..1 step 2) {
                    hb.addSmoothCurvedTube(
                        points = listOf(
                            Vec3(side * 0.48f, 0.24f, 0.16f) to 0.11f,
                            Vec3(side * 0.53f, -0.04f, 0.24f) to 0.105f,
                            Vec3(side * 0.49f, -0.30f, 0.26f) to 0.08f,
                            Vec3(side * 0.44f, -0.44f, 0.23f) to 0.02f,
                        ),
                        segments = 8,
                        color = preset.hair,
                    )
                }
                // Sweet curved feminine wispy bangs across forehead (keeping eyes completely visible)
                hb.addSmoothCurvedTube(
                    points = listOf(
                        Vec3(-0.42f, 0.22f, 0.36f) to 0.07f,
                        Vec3(-0.22f, 0.32f, 0.48f) to 0.115f,
                        Vec3(0.0f, 0.34f, 0.51f) to 0.12f,
                        Vec3(0.22f, 0.32f, 0.48f) to 0.115f,
                        Vec3(0.42f, 0.22f, 0.36f) to 0.07f,
                    ),
                    segments = 9,
                    color = preset.hair,
                    scaleX = 1.0f,
                    scaleZ = 0.75f,
                )
            }
            "wavy_long" -> {
                // Morena: Bouncy cascading wavy long feminine hair
                val backXs = floatArrayOf(-0.36f, -0.18f, 0.0f, 0.18f, 0.36f)
                val backZs = floatArrayOf(-0.34f, -0.45f, -0.49f, -0.45f, -0.34f)
                for (k in backXs.indices) {
                    val sx = backXs[k]
                    val sz = backZs[k]
                    val wave = if (k % 2 == 0) 0.05f else -0.05f
                    hb.addSmoothCurvedTube(
                        points = listOf(
                            Vec3(sx * 0.85f, 0.22f, sz * 0.80f) to 0.17f,
                            Vec3(sx + wave, -0.10f, sz * 1.05f) to 0.22f,
                            Vec3(sx - wave * 0.8f, -0.44f, sz * 1.12f) to 0.20f,
                            Vec3(sx * 1.15f, -0.74f, sz * 1.06f) to 0.12f,
                            Vec3(sx * 1.18f, -0.82f, sz * 0.96f) to 0.02f,
                        ),
                        segments = 10,
                        color = preset.hair,
                        scaleX = 1.15f,
                        scaleZ = 0.85f,
                    )
                }
                // Soft side-swept bangs + curly cheek locks
                for (side in -1..1 step 2) {
                    hb.addSmoothCurvedTube(
                        points = listOf(
                            Vec3(side * 0.48f, 0.22f, 0.15f) to 0.11f,
                            Vec3(side * 0.54f, -0.06f, 0.23f) to 0.10f,
                            Vec3(side * 0.48f, -0.32f, 0.24f) to 0.065f,
                        ),
                        segments = 8,
                        color = preset.hair,
                    )
                }
                hb.addSmoothCurvedTube(
                    points = listOf(
                        Vec3(-0.38f, 0.25f, 0.39f) to 0.09f,
                        Vec3(-0.08f, 0.36f, 0.49f) to 0.12f,
                        Vec3(0.32f, 0.28f, 0.44f) to 0.08f,
                    ),
                    segments = 8,
                    color = preset.hair,
                )
            }
            "twin_buns" -> {
                // Kultura: Plump twin buns + ribbon rings + sweet parted bangs
                hb.addSphere(-0.46f, 0.46f, -0.14f, 0.24f, 0.24f, 0.22f, 10, 12, preset.hair)
                hb.addSphere(0.46f, 0.46f, -0.14f, 0.24f, 0.24f, 0.22f, 10, 12, preset.hair)
                for (side in -1..1 step 2) {
                    val bunCx = side * 0.41f
                    val bunCy = 0.41f
                    val bunCz = -0.14f
                    val beadCount = 8
                    for (b in 0 until beadCount) {
                        val a = b * (2f * kotlin.math.PI.toFloat() / beadCount)
                        // Circle orthogonal to bun axis (side * 0.707, 0.707, 0)
                        val r = 0.165f
                        val bx = bunCx + kotlin.math.cos(a) * r * 0.707f
                        val by = bunCy - side * kotlin.math.cos(a) * r * 0.707f
                        val bz = bunCz + kotlin.math.sin(a) * r
                        hb.addSphere(bx, by, bz, 0.044f, 0.044f, 0.044f, 6, 8, preset.accent)
                    }
                }
                for (side in -1..1 step 2) {
                    hb.addSmoothCurvedTube(
                        points = listOf(
                            Vec3(side * 0.08f, 0.38f, 0.46f) to 0.085f,
                            Vec3(side * 0.34f, 0.30f, 0.40f) to 0.095f,
                            Vec3(side * 0.51f, 0.06f, 0.22f) to 0.075f,
                            Vec3(side * 0.49f, -0.22f, 0.22f) to 0.035f,
                        ),
                        segments = 8,
                        color = preset.hair,
                    )
                }
            }
            "ponytail" -> {
                // Tisay: Bouncy curved high-mid ponytail + hairband + sweet bangs
                hb.addTorusRing(0f, 0.14f, -0.58f, 0.14f, 0.14f, 0.038f, yawDeg = 0f, color = preset.accent)
                hb.addSmoothCurvedTube(
                    points = listOf(
                        Vec3(0f, 0.16f, -0.56f) to 0.13f,
                        Vec3(0f, 0.06f, -0.74f) to 0.21f,
                        Vec3(0f, -0.22f, -0.76f) to 0.19f,
                        Vec3(0f, -0.48f, -0.68f) to 0.11f,
                        Vec3(0f, -0.58f, -0.62f) to 0.03f,
                    ),
                    segments = 10,
                    color = preset.hair,
                    scaleX = 1.15f,
                    scaleZ = 0.9f,
                )
                hb.addSmoothCurvedTube(
                    points = listOf(
                        Vec3(-0.34f, 0.26f, 0.41f) to 0.08f,
                        Vec3(0f, 0.34f, 0.49f) to 0.11f,
                        Vec3(0.34f, 0.26f, 0.41f) to 0.08f,
                    ),
                    segments = 8,
                    color = preset.hair,
                )
            }
            "comma_hair" -> {
                // Chinito: Iconic sculpted Korean/Pinoy comma bangs sweeping cleanly above nerd glasses
                hb.addSmoothCurvedTube(
                    points = listOf(
                        Vec3(-0.18f, 0.46f, 0.26f) to 0.11f,
                        Vec3(-0.02f, 0.40f, 0.46f) to 0.125f,
                        Vec3(0.16f, 0.28f, 0.50f) to 0.105f,
                        Vec3(0.24f, 0.17f, 0.47f) to 0.05f,
                    ),
                    segments = 9,
                    color = preset.hair,
                    scaleX = 1.1f,
                    scaleZ = 0.72f,
                )
                hb.addSmoothCurvedTube(
                    points = listOf(
                        Vec3(-0.20f, 0.44f, 0.30f) to 0.10f,
                        Vec3(-0.36f, 0.30f, 0.42f) to 0.10f,
                        Vec3(-0.48f, 0.14f, 0.28f) to 0.06f,
                    ),
                    segments = 8,
                    color = preset.hair,
                )
                // Tapered sideburns
                for (side in -1..1 step 2) {
                    hb.addSphere(side * 0.54f, 0.10f, 0.09f, 0.07f, 0.16f, 0.11f, 6, 8, preset.hair)
                }
            }
            "wavy_tousled", "messy_swept" -> {
                // Sculpted fluffy wavy curls across crown & forehead
                hb.addSmoothCurvedTube(
                    points = listOf(
                        Vec3(-0.32f, 0.36f, 0.32f) to 0.11f,
                        Vec3(-0.12f, 0.44f, 0.42f) to 0.13f,
                        Vec3(0.14f, 0.38f, 0.44f) to 0.11f,
                        Vec3(0.36f, 0.24f, 0.34f) to 0.07f,
                    ),
                    segments = 8,
                    color = preset.hair,
                )
                hb.addSphere(-0.18f, 0.49f, 0.10f, 0.24f, 0.17f, 0.22f, 8, 10, preset.hair)
                hb.addSphere(0.20f, 0.46f, 0.16f, 0.20f, 0.15f, 0.20f, 8, 10, preset.hair)
            }
            "neat_parted" -> {
                // Clean sculpted side-parted gentlemanly hair
                hb.addSmoothCurvedTube(
                    points = listOf(
                        Vec3(-0.38f, 0.30f, 0.36f) to 0.09f,
                        Vec3(-0.12f, 0.43f, 0.42f) to 0.11f,
                        Vec3(0.22f, 0.38f, 0.41f) to 0.10f,
                        Vec3(0.44f, 0.22f, 0.28f) to 0.07f,
                    ),
                    segments = 8,
                    color = preset.hair,
                )
                hb.addSphere(0.08f, 0.48f, 0.06f, 0.32f, 0.16f, 0.28f, 8, 10, preset.hair)
            }
        }

        // Accessories (Sculpted 3D)
        when (preset.accessory) {
            "hibiscus" -> {
                for (pIdx in 0 until 5) {
                    val ang = pIdx * (2f * kotlin.math.PI.toFloat() / 5f)
                    val px = 0.47f + kotlin.math.cos(ang) * 0.075f
                    val py = 0.31f + kotlin.math.sin(ang) * 0.075f
                    hb.addSphere(px, py, 0.27f, 0.075f, 0.075f, 0.045f, 6, 8, Color(0xFFFF4D6D))
                }
                hb.addSphere(0.47f, 0.31f, 0.31f, 0.055f, 0.055f, 0.045f, 6, 8, Color(0xFFFFD166))
            }
            "pearl_clip" -> {
                hb.addSphere(-0.42f, 0.28f, 0.33f, 0.065f, 0.065f, 0.06f, 7, 9, Color(0xFFFFFDF9))
                hb.addSphere(-0.31f, 0.33f, 0.39f, 0.075f, 0.075f, 0.065f, 7, 9, Color(0xFFFFFDF9))
                hb.addSphere(-0.20f, 0.36f, 0.43f, 0.055f, 0.055f, 0.05f, 6, 8, Color(0xFFFDE68A))
            }
            "sunhat" -> {
                // Smooth curved floppy straw sunhat
                hb.addSmoothLathe(
                    profile = listOf(
                        0.94f to 0.35f,
                        0.82f to 0.38f,
                        0.66f to 0.41f,
                        0.55f to 0.43f,
                    ),
                    segments = 22,
                    color = Color(0xFFF3D59B),
                    capBottom = true,
                    capTop = false,
                    bottomColor = Color(0xFFE7BA6B),
                )
                hb.addSmoothLathe(
                    profile = listOf(
                        0.55f to 0.43f,
                        0.54f to 0.54f,
                        0.48f to 0.72f,
                        0.32f to 0.80f,
                    ),
                    segments = 20,
                    color = Color(0xFFE7BA6B),
                    capBottom = false,
                    capTop = true,
                    topColor = Color(0xFFF5DBAA),
                )
                hb.addSmoothLathe(
                    profile = listOf(
                        0.56f to 0.43f,
                        0.565f to 0.48f,
                        0.555f to 0.53f,
                    ),
                    segments = 20,
                    color = preset.accent,
                    capBottom = false,
                    capTop = false,
                )
            }
            "bandana" -> {
                hb.addSmoothLathe(
                    profile = listOf(
                        0.625f to 0.21f,
                        0.635f to 0.28f,
                        0.615f to 0.35f,
                    ),
                    segments = 20,
                    color = Color(0xFFE63946),
                    scaleZ = 0.94f,
                    offsetZ = -0.04f,
                    capBottom = false,
                    capTop = false,
                )
                // Cute bandana knot at back
                hb.addSphere(-0.08f, 0.22f, -0.62f, 0.08f, 0.09f, 0.07f, 6, 8, Color(0xFFE63946))
                hb.addSphere(0.08f, 0.20f, -0.62f, 0.08f, 0.09f, 0.07f, 6, 8, Color(0xFFC82834))
            }
            "glasses" -> {
                // Chinito: Pang-nerd oversized open round-frame eyeglasses (eyes clearly visible!)
                val frameColor = Color(0xFF232734)
                val glintColor = Color(0xFFE0F2FE)
                // Left & right 3D hollow rims hugging the face curvature
                hb.addTorusRing(
                    cx = -0.180f, cy = 0.020f, cz = 0.552f,
                    majorRx = 0.138f, majorRy = 0.122f, tubeR = 0.022f,
                    yawDeg = -17.5f, majorSegs = 22, minorSegs = 8, color = frameColor,
                )
                hb.addTorusRing(
                    cx = 0.180f, cy = 0.020f, cz = 0.552f,
                    majorRx = 0.138f, majorRy = 0.122f, tubeR = 0.022f,
                    yawDeg = 17.5f, majorSegs = 22, minorSegs = 8, color = frameColor,
                )
                // Cute curved nose bridge connecting the two frames
                hb.addSmoothCurvedTube(
                    points = listOf(
                        Vec3(-0.056f, 0.042f, 0.576f) to 0.019f,
                        Vec3(0.0f, 0.058f, 0.588f) to 0.020f,
                        Vec3(0.056f, 0.042f, 0.576f) to 0.019f,
                    ),
                    segments = 7,
                    color = frameColor,
                )
                // Sleek temple arms curving cleanly back over the ears
                for (side in -1..1 step 2) {
                    hb.addSmoothCurvedTube(
                        points = listOf(
                            Vec3(side * 0.305f, 0.025f, 0.506f) to 0.017f,
                            Vec3(side * 0.505f, 0.028f, 0.310f) to 0.016f,
                            Vec3(side * 0.568f, 0.020f, 0.075f) to 0.016f,
                            Vec3(side * 0.555f, -0.045f, -0.055f) to 0.014f,
                        ),
                        segments = 6,
                        color = frameColor,
                    )
                }
                // Delicate glossy highlight dot on top-outer corner of each nerd lens frame
                hb.addSphere(-0.268f, 0.095f, 0.532f, 0.016f, 0.016f, 0.014f, 5, 6, glintColor)
                hb.addSphere(0.096f, 0.095f, 0.578f, 0.016f, 0.016f, 0.014f, 5, 6, glintColor)
            }
            "sampaguita" -> {
                hb.addSphere(-0.36f, 0.34f, 0.36f, 0.105f, latBands = 7, lonBands = 9, color = Color.White)
                hb.addSphere(-0.22f, 0.40f, 0.36f, 0.105f, latBands = 7, lonBands = 9, color = Color.White)
                hb.addSphere(-0.29f, 0.37f, 0.41f, 0.058f, latBands = 6, lonBands = 8, color = Color(0xFFFDE047))
            }
        }

        // 2. Sculpted Smooth Torso & Outfit (zero blocky rectangles!)
        val tb = MeshBuilder(2560)
        val bagDark = shade(preset.bag, 0.78f)
        val topLight = tintColor(preset.top, 0.12f)
        val bottomLight = tintColor(preset.bottom, 0.10f)

        if (preset.gender == PlayerGender.BABAE) {
            val isPleated = preset.outfitStyle == "pleated_skirt" || preset.outfitStyle == "baro_modern"
            val pleatAmp = if (isPleated) 0.022f else 0.012f
            val pleatFreq = if (isPleated) 12 else 8

            // Smooth curved A-line / pleated palda with soft light-to-shadow gradient along the skirt sides
            tb.addSmoothLathe(
                profile = listOf(
                    0.495f to 0.01f,
                    0.465f to 0.11f,
                    0.410f to 0.23f,
                    0.350f to 0.34f,
                    0.295f to 0.43f,
                ),
                segments = 24,
                color = preset.bottom,
                scaleX = 1.04f,
                scaleZ = 0.96f,
                capBottom = true,
                capTop = false,
                pleatAmp = pleatAmp,
                pleatFreq = pleatFreq,
                bottomColor = bottomLight,
                topColor = shade(preset.bottom, 0.92f),
            )
            // Soft hem piping / accent stripe along skirt edge
            tb.addSmoothLathe(
                profile = listOf(
                    0.499f to 0.025f,
                    0.486f to 0.070f,
                ),
                segments = 24,
                color = preset.accent,
                scaleX = 1.04f,
                scaleZ = 0.96f,
                capBottom = false,
                capTop = false,
                pleatAmp = pleatAmp,
                pleatFreq = pleatFreq,
            )
            // Rounded waist sash / skirt waistband
            tb.addSmoothLathe(
                profile = listOf(
                    0.308f to 0.41f,
                    0.315f to 0.45f,
                    0.298f to 0.49f,
                ),
                segments = 20,
                color = shade(preset.bottom, 0.88f),
                scaleX = 1.04f,
                scaleZ = 0.92f,
                capBottom = false,
                capTop = false,
            )
        } else {
            // Smooth rounded shorts / trousers hip base for Lalaki (replaces boxy rectangle!)
            tb.addSmoothLathe(
                profile = listOf(
                    0.315f to 0.07f,
                    0.340f to 0.17f,
                    0.348f to 0.28f,
                    0.332f to 0.42f,
                ),
                segments = 20,
                color = preset.bottom,
                scaleX = 1.08f,
                scaleZ = 0.88f,
                capBottom = true,
                capTop = false,
                bottomColor = shade(preset.bottom, 0.92f),
                topColor = preset.bottom,
            )
        }

        // Smooth plump chibi upper torso (bust/chest, rounded shoulders, smooth waist curve)
        tb.addSmoothLathe(
            profile = listOf(
                0.295f to 0.39f,
                0.335f to 0.50f,
                0.352f to 0.65f,
                0.335f to 0.78f,
                0.265f to 0.86f,
                0.175f to 0.90f,
            ),
            segments = 22,
            color = preset.top,
            scaleX = 1.06f,
            scaleZ = 0.88f,
            capBottom = false,
            capTop = true,
            bottomColor = shade(preset.top, 0.94f),
            topColor = topLight,
        )
        // Smooth skin neck connecting cleanly into chin
        tb.addSmoothLathe(
            profile = listOf(
                0.185f to 0.84f,
                0.165f to 0.92f,
                0.155f to 0.99f,
            ),
            segments = 16,
            color = preset.skin,
            capBottom = false,
            capTop = true,
        )

        // Tailored Outfit Collar & Chest Details (all smooth curved geometry)
        when (preset.outfitStyle) {
            "pleated_skirt" -> {
                // Chinita City Casual: Sweet rounded Peter Pan collar + coral ribbon bow
                tb.addSmoothLathe(
                    profile = listOf(
                        0.285f to 0.81f,
                        0.255f to 0.86f,
                        0.195f to 0.89f,
                    ),
                    segments = 20,
                    color = preset.accent,
                    scaleX = 1.08f,
                    scaleZ = 0.92f,
                    capBottom = false,
                    capTop = false,
                )
                // Cute rounded coral ribbon bow at collar
                tb.addSphere(0f, 0.78f, 0.31f, 0.048f, 0.045f, 0.04f, 6, 8, preset.bag)
                tb.addSphere(-0.07f, 0.79f, 0.30f, 0.055f, 0.042f, 0.032f, 6, 8, preset.bag)
                tb.addSphere(0.07f, 0.79f, 0.30f, 0.055f, 0.042f, 0.032f, 6, 8, preset.bag)
            }
            "baro_modern", "filipiniana" -> {
                // Soft scalloped traditional shawl/collar + gold brooch
                tb.addSmoothLathe(
                    profile = listOf(
                        0.320f to 0.77f,
                        0.285f to 0.83f,
                        0.205f to 0.88f,
                    ),
                    segments = 20,
                    color = tintColor(preset.top, 0.22f),
                    scaleX = 1.08f,
                    scaleZ = 0.92f,
                    capBottom = false,
                    capTop = false,
                )
                tb.addSphere(0f, 0.76f, 0.315f, 0.055f, 0.055f, 0.038f, 6, 8, preset.accent)
            }
            "sundress" -> {
                // Sweet curved dress collar + little waist ribbon
                tb.addSmoothLathe(
                    profile = listOf(
                        0.312f to 0.44f,
                        0.316f to 0.47f,
                    ),
                    segments = 20,
                    color = preset.accent,
                    scaleX = 1.05f,
                    scaleZ = 0.92f,
                    capBottom = false,
                    capTop = false,
                )
                tb.addSphere(0f, 0.46f, 0.305f, 0.055f, 0.045f, 0.04f, 6, 8, preset.accent)
            }
            "varsity" -> {
                // Chinito Varsity Jacket: Smooth striped ribbed collar + center snap placket + crest pill!
                tb.addSmoothLathe(
                    profile = listOf(
                        0.245f to 0.84f,
                        0.220f to 0.89f,
                        0.195f to 0.91f,
                    ),
                    segments = 18,
                    color = preset.accent,
                    scaleX = 1.08f,
                    scaleZ = 0.90f,
                    capBottom = false,
                    capTop = false,
                )
                // Clean vertical jacket placket strip + white snap buttons
                tb.addSmoothCurvedTube(
                    points = listOf(
                        Vec3(0f, 0.44f, 0.30f) to 0.026f,
                        Vec3(0f, 0.64f, 0.315f) to 0.026f,
                        Vec3(0f, 0.83f, 0.285f) to 0.024f,
                    ),
                    segments = 7,
                    color = Color(0xFFFDFBF7),
                )
                // Small varsity chest badge on left chest
                tb.addSphere(0.15f, 0.69f, 0.30f, 0.058f, 0.068f, 0.032f, 6, 8, preset.accent)
                // Ribbed bottom jacket hem
                tb.addSmoothLathe(
                    profile = listOf(
                        0.328f to 0.39f,
                        0.334f to 0.44f,
                    ),
                    segments = 20,
                    color = preset.accent,
                    scaleX = 1.07f,
                    scaleZ = 0.89f,
                    capBottom = false,
                    capTop = false,
                )
            }
            "barong" -> {
                // Kultura Barong: Smooth embroidered front panel + festive sash
                tb.addSmoothRoundedBox(0f, 0.66f, 0.285f, 0.19f, 0.38f, 0.06f, tintColor(preset.top, 0.08f))
                tb.addSphere(0f, 0.77f, 0.31f, 0.026f, 0.026f, 0.022f, 5, 6, preset.accent)
                tb.addSphere(0f, 0.67f, 0.315f, 0.026f, 0.026f, 0.022f, 5, 6, preset.accent)
                tb.addSmoothCurvedTube(
                    points = listOf(
                        Vec3(-0.30f, 0.83f, 0.16f) to 0.042f,
                        Vec3(-0.02f, 0.63f, 0.32f) to 0.045f,
                        Vec3(0.32f, 0.42f, 0.14f) to 0.042f,
                    ),
                    segments = 8,
                    color = preset.bag,
                )
            }
            else -> {
                // Open polo / coastal linen: Soft curved collar & undershirt tee
                tb.addSmoothLathe(
                    profile = listOf(
                        0.265f to 0.82f,
                        0.230f to 0.88f,
                        0.195f to 0.90f,
                    ),
                    segments = 18,
                    color = tintColor(preset.top, 0.15f),
                    scaleX = 1.08f,
                    scaleZ = 0.90f,
                    capBottom = false,
                    capTop = false,
                )
                tb.addSmoothRoundedBox(0f, 0.66f, 0.285f, 0.16f, 0.36f, 0.06f, preset.accent)
            }
        }

        // Smooth rounded crossbody woven bag hugging torso & hip
        tb.addSmoothCurvedTube(
            points = listOf(
                Vec3(-0.27f, 0.86f, 0.12f) to 0.038f,
                Vec3(-0.02f, 0.65f, 0.30f) to 0.036f,
                Vec3(0.30f, 0.45f, 0.14f) to 0.038f,
                Vec3(0.35f, 0.39f, -0.04f) to 0.036f,
            ),
            segments = 7,
            color = bagDark,
        )
        tb.addSmoothRoundedBox(0.35f, 0.36f, -0.02f, 0.21f, 0.22f, 0.15f, preset.bag)

        // 3. Smooth Rounded Arms (Puff sleeves for Babae, softly cuffed sleeves for Lalaki)
        fun buildArmMesh(inwardX: Float): ColorMesh {
            val ab = MeshBuilder(768)
            val sleeveColor = if (preset.outfitStyle == "varsity") Color(0xFFFDFBF7) else preset.top
            if (preset.gender == PlayerGender.BABAE) {
                // Lush sculpted puff sleeve with seamless rounded dome + gathered cuff + bare forearm + plump mitten hand
                ab.addSmoothLathe(
                    profile = listOf(
                        0.110f to -0.18f,
                        0.175f to -0.12f,
                        0.192f to -0.05f,
                        0.168f to 0.02f,
                        0.110f to 0.07f,
                        0.025f to 0.09f,
                    ),
                    segments = 16,
                    color = sleeveColor,
                    offsetX = inwardX,
                    capBottom = true,
                    capTop = true,
                    bottomColor = shade(sleeveColor, 0.92f),
                    topColor = tintColor(sleeveColor, 0.14f),
                )
                // Delicate gathered sleeve cuff ring
                ab.addSmoothLathe(
                    profile = listOf(
                        0.116f to -0.195f,
                        0.122f to -0.172f,
                    ),
                    segments = 14,
                    color = preset.accent,
                    offsetX = inwardX,
                    capBottom = false,
                    capTop = false,
                )
                // Smooth bare lower arm
                ab.addSmoothLathe(
                    profile = listOf(
                        0.078f to -0.34f,
                        0.088f to -0.25f,
                        0.094f to -0.17f,
                    ),
                    segments = 12,
                    color = preset.skin,
                    offsetX = inwardX * 0.5f,
                    capBottom = false,
                    capTop = false,
                )
            } else {
                // Smooth rounded sporty sleeve + cuff + smooth forearm
                ab.addSmoothLathe(
                    profile = listOf(
                        0.118f to -0.24f,
                        0.132f to -0.14f,
                        0.145f to -0.04f,
                        0.128f to 0.05f,
                        0.030f to 0.09f,
                    ),
                    segments = 16,
                    color = sleeveColor,
                    offsetX = inwardX,
                    capBottom = true,
                    capTop = true,
                    bottomColor = shade(sleeveColor, 0.92f),
                    topColor = tintColor(sleeveColor, 0.10f),
                )
                if (preset.outfitStyle == "varsity") {
                    ab.addSmoothLathe(
                        profile = listOf(
                            0.124f to -0.255f,
                            0.128f to -0.220f,
                        ),
                        segments = 14,
                        color = preset.top,
                        offsetX = inwardX,
                        capBottom = false,
                        capTop = false,
                    )
                }
                ab.addSmoothLathe(
                    profile = listOf(
                        0.082f to -0.35f,
                        0.095f to -0.24f,
                    ),
                    segments = 12,
                    color = preset.skin,
                    offsetX = inwardX * 0.5f,
                    capBottom = false,
                    capTop = false,
                )
            }
            // Plump cute vinyl-toy chibi hand + tiny thumb
            ab.addSphere(inwardX * 0.4f, -0.375f, 0.01f, 0.106f, 0.104f, 0.106f, 8, 10, preset.skin)
            ab.addSphere(inwardX * 0.4f - kotlin.math.sign(inwardX) * 0.065f, -0.355f, 0.075f, 0.042f, 0.048f, 0.042f, 5, 7, preset.skin)
            return ab.build()
        }
        val la = buildArmMesh(inwardX = 0.035f)
        val ra = buildArmMesh(inwardX = -0.035f)

        // 4. Smooth Rounded Legs & Sculpted Vinyl Sneakers / Shoes
        fun buildLegMesh(): ColorMesh {
            val lb = MeshBuilder(640)
            lb.addSmoothLathe(
                profile = listOf(
                    0.102f to -0.30f,
                    0.118f to -0.14f,
                    0.128f to 0.02f,
                    0.090f to 0.06f,
                ),
                segments = 14,
                color = preset.skin,
                capBottom = false,
                capTop = true,
            )
            // White sock/ankle cuff
            lb.addSmoothLathe(
                profile = listOf(
                    0.114f to -0.305f,
                    0.118f to -0.260f,
                ),
                segments = 14,
                color = Color(0xFFFFFDF9),
                capBottom = false,
                capTop = false,
            )
            // Sculpted rounded sneaker: cushioned white sole + rounded body + plump toe dome
            lb.addSmoothLathe(
                profile = listOf(
                    0.126f to -0.380f,
                    0.136f to -0.355f,
                    0.134f to -0.335f,
                ),
                segments = 16,
                color = Color(0xFFFDFBF7),
                scaleX = 0.96f,
                scaleZ = 1.44f,
                offsetZ = 0.055f,
                capBottom = true,
                capTop = false,
            )
            lb.addSmoothRoundedBox(0f, -0.312f, 0.048f, 0.23f, 0.125f, 0.31f, preset.shoe, latBands = 7, lonBands = 10)
            lb.addSphere(0f, -0.320f, 0.135f, 0.112f, 0.072f, 0.115f, 7, 10, tintColor(preset.shoe, 0.06f))
            return lb.build()
        }
        val ll = buildLegMesh()
        val rl = buildLegMesh()

        val species = if (preset.gender == PlayerGender.BABAE) FaceSpecies.CHIBI_BABAE else FaceSpecies.CHIBI_LALAKI
        return ChibiRig3D(hb.build(), tb.build(), la, ra, ll, rl, species)
    }

    /**
     * Builds expressive rounded clay/vinyl-toy 3D animal villagers + Pinsan Miguel!
     */
    fun buildNpcRig(id: NpcId): ChibiRig3D {
        return when (id) {
            NpcId.CARDO -> {
                val tamarawBrown = Color(0xFF694F3E)
                val hornDark = Color(0xFF2F2623)
                val creamBarong = Color(0xFFFFF8E7)
                val navyPants = Color(0xFF2B303A)
                val goldTrim = Color(0xFFD97706)

                val head = MeshBuilder(2048).apply {
                    addSphere(0f, 0f, 0f, 0.56f, 0.52f, 0.52f, 14, 18, tamarawBrown)
                    // Soft rounded ears under horns
                    addSphere(-0.54f, 0.08f, -0.02f, 0.14f, 0.09f, 0.09f, 6, 8, tamarawBrown)
                    addSphere(0.54f, 0.08f, -0.02f, 0.14f, 0.09f, 0.09f, 6, 8, tamarawBrown)
                    // Smooth sculpted curved Tamaraw horns
                    for (side in -1..1 step 2) {
                        addSmoothCurvedTube(
                            points = listOf(
                                Vec3(side * 0.34f, 0.33f, 0f) to 0.105f,
                                Vec3(side * 0.62f, 0.46f, -0.03f) to 0.095f,
                                Vec3(side * 0.80f, 0.66f, -0.03f) to 0.075f,
                                Vec3(side * 0.72f, 0.92f, 0.02f) to 0.048f,
                                Vec3(side * 0.63f, 1.02f, 0.04f) to 0.015f,
                            ),
                            segments = 10,
                            color = hornDark,
                        )
                    }
                }.build()

                val torso = MeshBuilder(1280).apply {
                    addSmoothLathe(
                        profile = listOf(
                            0.34f to 0.08f,
                            0.37f to 0.20f,
                            0.37f to 0.34f,
                            0.34f to 0.43f,
                        ),
                        segments = 18,
                        color = navyPants,
                        scaleX = 1.08f,
                        scaleZ = 0.90f,
                    )
                    addSmoothLathe(
                        profile = listOf(
                            0.35f to 0.38f,
                            0.40f to 0.54f,
                            0.41f to 0.70f,
                            0.37f to 0.84f,
                            0.24f to 0.93f,
                        ),
                        segments = 20,
                        color = creamBarong,
                        scaleX = 1.08f,
                        scaleZ = 0.90f,
                        bottomColor = shade(creamBarong, 0.94f),
                        topColor = Color.White,
                    )
                    addSmoothLathe(
                        profile = listOf(0.20f to 0.88f, 0.18f to 0.98f),
                        segments = 14,
                        color = tamarawBrown,
                        capBottom = false,
                    )
                    addSmoothRoundedBox(0f, 0.66f, 0.31f, 0.22f, 0.42f, 0.08f, goldTrim)
                }.build()

                fun buildCardoArm(inwardX: Float) = MeshBuilder(512).apply {
                    addSmoothLathe(
                        profile = listOf(
                            0.122f to -0.24f,
                            0.142f to -0.10f,
                            0.145f to 0.02f,
                            0.040f to 0.09f,
                        ),
                        segments = 14,
                        color = creamBarong,
                        offsetX = inwardX,
                    )
                    addSphere(inwardX * 0.4f, -0.36f, 0.01f, 0.115f, 0.11f, 0.115f, 8, 10, tamarawBrown)
                }.build()

                val leg = MeshBuilder(512).apply {
                    addSmoothLathe(
                        profile = listOf(0.125f to -0.30f, 0.138f to 0.02f, 0.09f to 0.06f),
                        segments = 14,
                        color = navyPants,
                    )
                    addSmoothRoundedBox(0f, -0.33f, 0.04f, 0.24f, 0.12f, 0.31f, hornDark, latBands = 6, lonBands = 10)
                }.build()

                ChibiRig3D(head, torso, buildCardoArm(0.035f), buildCardoArm(-0.035f), leg, leg, FaceSpecies.TAMARAW)
            }
            NpcId.BEBANG -> {
                val featherCream = Color(0xFFFFFDF7)
                val combRed = Color(0xFFE63946)
                val goldYellow = Color(0xFFF59E0B)

                val head = MeshBuilder(1792).apply {
                    addSphere(0f, 0f, 0f, 0.48f, 0.46f, 0.46f, 14, 18, featherCream)
                    // Plump sculpted 3-lobe hen comb
                    addSphere(-0.09f, 0.48f, 0.08f, 0.12f, 0.14f, 0.11f, 7, 9, combRed)
                    addSphere(0.0f, 0.54f, -0.02f, 0.14f, 0.17f, 0.13f, 7, 9, combRed)
                    addSphere(0.09f, 0.47f, -0.13f, 0.11f, 0.13f, 0.11f, 7, 9, combRed)
                    // Cute rounded 3D beak
                    addSmoothCurvedTube(
                        points = listOf(
                            Vec3(0f, -0.07f, 0.40f) to 0.135f,
                            Vec3(0f, -0.09f, 0.54f) to 0.085f,
                            Vec3(0f, -0.11f, 0.64f) to 0.020f,
                        ),
                        segments = 10,
                        color = goldYellow,
                        scaleX = 1.15f,
                        scaleZ = 0.85f,
                    )
                }.build()

                val torso = MeshBuilder(1280).apply {
                    addSphere(0f, 0.54f, 0f, 0.53f, 0.49f, 0.48f, 12, 16, featherCream)
                    // Soft curved wrap-around sari-sari apron with pocket & cream waist tie
                    addSmoothLathe(
                        profile = listOf(
                            0.515f to 0.24f,
                            0.555f to 0.44f,
                            0.530f to 0.66f,
                        ),
                        segments = 18,
                        color = combRed,
                        scaleX = 0.94f,
                        scaleZ = 1.06f,
                        offsetZ = 0.045f,
                        capBottom = true,
                        capTop = false,
                    )
                    addSmoothLathe(
                        profile = listOf(0.54f to 0.62f, 0.545f to 0.68f),
                        segments = 18,
                        color = Color(0xFFFDE68A),
                        scaleX = 0.95f,
                        scaleZ = 1.06f,
                        offsetZ = 0.045f,
                        capBottom = false,
                        capTop = false,
                    )
                }.build()

                val wing = MeshBuilder(384).apply {
                    addSphere(0f, -0.16f, 0f, 0.125f, 0.27f, 0.22f, 8, 10, Color(0xFFFFF5E1))
                }.build()
                val leg = MeshBuilder(384).apply {
                    addSmoothLathe(
                        profile = listOf(0.068f to -0.34f, 0.082f to 0.02f),
                        segments = 10,
                        color = goldYellow,
                    )
                    addSmoothRoundedBox(0f, -0.355f, 0.055f, 0.17f, 0.065f, 0.23f, goldYellow, latBands = 5, lonBands = 8)
                }.build()

                ChibiRig3D(head, torso, wing, wing, leg, leg, FaceSpecies.CHICKEN)
            }
            NpcId.BOGART -> {
                val dogTan = Color(0xFFD19A66)
                val earBrown = Color(0xFF8C5D34)
                val shirtTeal = Color(0xFF16A374)
                val shortsSlate = Color(0xFF475569)

                val head = MeshBuilder(1792).apply {
                    addSphere(0f, 0f, 0f, 0.52f, 0.48f, 0.50f, 14, 18, dogTan)
                    // Plump smooth floppy askal ears
                    for (side in -1..1 step 2) {
                        addSmoothCurvedTube(
                            points = listOf(
                                Vec3(side * 0.44f, 0.18f, 0.0f) to 0.11f,
                                Vec3(side * 0.56f, -0.04f, 0.02f) to 0.145f,
                                Vec3(side * 0.54f, -0.26f, 0.04f) to 0.115f,
                                Vec3(side * 0.49f, -0.34f, 0.04f) to 0.03f,
                            ),
                            segments = 10,
                            color = earBrown,
                            scaleX = 0.72f,
                            scaleZ = 1.15f,
                        )
                    }
                }.build()

                val torso = MeshBuilder(1280).apply {
                    addSmoothLathe(
                        profile = listOf(0.30f to 0.08f, 0.34f to 0.24f, 0.33f to 0.42f),
                        segments = 18,
                        color = shortsSlate,
                        scaleX = 1.06f,
                        scaleZ = 0.88f,
                    )
                    addSmoothLathe(
                        profile = listOf(
                            0.30f to 0.38f,
                            0.35f to 0.58f,
                            0.33f to 0.78f,
                            0.20f to 0.90f,
                        ),
                        segments = 20,
                        color = shirtTeal,
                        scaleX = 1.06f,
                        scaleZ = 0.88f,
                        bottomColor = shade(shirtTeal, 0.92f),
                        topColor = tintColor(shirtTeal, 0.12f),
                    )
                    addSmoothLathe(
                        profile = listOf(0.17f to 0.84f, 0.15f to 0.96f),
                        segments = 14,
                        color = dogTan,
                        capBottom = false,
                    )
                    // Cute rounded wagging askal tail
                    addSmoothCurvedTube(
                        points = listOf(
                            Vec3(0f, 0.26f, -0.26f) to 0.075f,
                            Vec3(0.05f, 0.40f, -0.50f) to 0.082f,
                            Vec3(0.10f, 0.60f, -0.64f) to 0.058f,
                            Vec3(0.12f, 0.68f, -0.66f) to 0.020f,
                        ),
                        segments = 9,
                        color = Color(0xFFC28E5C),
                    )
                }.build()

                fun buildBogartArm(inwardX: Float) = MeshBuilder(512).apply {
                    addSmoothLathe(
                        profile = listOf(0.108f to -0.22f, 0.128f to -0.06f, 0.115f to 0.04f, 0.03f to 0.08f),
                        segments = 14,
                        color = shirtTeal,
                        offsetX = inwardX,
                    )
                    addSphere(inwardX * 0.4f, -0.34f, 0.01f, 0.108f, 0.105f, 0.108f, 8, 10, dogTan)
                }.build()

                val leg = MeshBuilder(512).apply {
                    addSmoothLathe(
                        profile = listOf(0.105f to -0.29f, 0.122f to 0.02f, 0.08f to 0.06f),
                        segments = 14,
                        color = shortsSlate,
                    )
                    addSmoothRoundedBox(0f, -0.33f, 0.04f, 0.21f, 0.11f, 0.28f, Color(0xFFFDFBF7), latBands = 6, lonBands = 10)
                }.build()

                ChibiRig3D(head, torso, buildBogartArm(0.032f), buildBogartArm(-0.032f), leg, leg, FaceSpecies.ASKAL)
            }
            NpcId.MIGUEL -> {
                val skinTan = Color(0xFFC98B5E)
                val hairDark = Color(0xFF231815)
                val shirtTeal = Color(0xFF0EA5A5)
                val kerchiefGold = Color(0xFFFDE047)
                val pantsSlate = Color(0xFF334155)

                val head = MeshBuilder(1792).apply {
                    addSphere(0f, 0f, 0f, 0.54f, 0.51f, 0.50f, 14, 18, skinTan)
                    addSphere(0f, 0.16f, -0.06f, 0.58f, 0.45f, 0.52f, 12, 16, hairDark)
                    // Cute friendly tousled bangs for Pinsan Miguel
                    addSmoothCurvedTube(
                        points = listOf(
                            Vec3(-0.32f, 0.28f, 0.36f) to 0.085f,
                            Vec3(-0.06f, 0.37f, 0.44f) to 0.105f,
                            Vec3(0.24f, 0.31f, 0.40f) to 0.090f,
                        ),
                        segments = 8,
                        color = hairDark,
                    )
                }.build()

                val torso = MeshBuilder(1280).apply {
                    addSmoothLathe(
                        profile = listOf(0.30f to 0.08f, 0.335f to 0.24f, 0.325f to 0.42f),
                        segments = 18,
                        color = pantsSlate,
                        scaleX = 1.06f,
                        scaleZ = 0.88f,
                    )
                    addSmoothLathe(
                        profile = listOf(0.295f to 0.38f, 0.345f to 0.58f, 0.33f to 0.78f, 0.19f to 0.90f),
                        segments = 20,
                        color = shirtTeal,
                        scaleX = 1.06f,
                        scaleZ = 0.88f,
                        bottomColor = shade(shirtTeal, 0.92f),
                        topColor = tintColor(shirtTeal, 0.12f),
                    )
                    addSmoothLathe(
                        profile = listOf(0.17f to 0.84f, 0.15f to 0.96f),
                        segments = 14,
                        color = skinTan,
                        capBottom = false,
                    )
                    // Cheerful yellow scarf/kerchief band
                    addSmoothLathe(
                        profile = listOf(0.325f to 0.68f, 0.310f to 0.76f, 0.260f to 0.84f),
                        segments = 18,
                        color = kerchiefGold,
                        scaleX = 1.08f,
                        scaleZ = 0.92f,
                        capBottom = false,
                        capTop = false,
                    )
                }.build()

                fun buildMiguelArm(inwardX: Float) = MeshBuilder(512).apply {
                    addSmoothLathe(
                        profile = listOf(0.105f to -0.22f, 0.125f to -0.06f, 0.115f to 0.04f, 0.03f to 0.08f),
                        segments = 14,
                        color = shirtTeal,
                        offsetX = inwardX,
                    )
                    addSphere(inwardX * 0.4f, -0.34f, 0.01f, 0.105f, 0.102f, 0.105f, 8, 10, skinTan)
                }.build()

                val leg = MeshBuilder(512).apply {
                    addSmoothLathe(
                        profile = listOf(0.105f to -0.29f, 0.122f to 0.02f, 0.08f to 0.06f),
                        segments = 14,
                        color = pantsSlate,
                    )
                    addSmoothRoundedBox(0f, -0.33f, 0.04f, 0.21f, 0.11f, 0.28f, Color(0xFF1E293B), latBands = 6, lonBands = 10)
                }.build()

                ChibiRig3D(head, torso, buildMiguelArm(0.032f), buildMiguelArm(-0.032f), leg, leg, FaceSpecies.MIGUEL)
            }
        }
    }

    fun buildMango(): ColorMesh = MeshBuilder(256).apply {
        addSphere(0f, 0.42f, 0f, 0.34f, 0.4f, 0.32f, 6, 8, Color(0xFFFBBF24))
        addSphere(0.14f, 0.8f, 0.05f, 0.15f, 0.08f, 0.1f, 4, 6, Color(0xFF2BB673))
    }.build()

    fun buildTrash(): ColorMesh = MeshBuilder(256).apply {
        addSphere(-0.18f, 0.22f, 0f, 0.26f, 0.22f, 0.24f, 5, 6, Color(0xFFE2E8F0))
        addCylinder(0.24f, 0.0f, 0.1f, 0.12f, 0.12f, 0.38f, 6, Color(0xFFEF4444))
        addSphere(-0.08f, 0.16f, 0.25f, 0.18f, 0.14f, 0.16f, 5, 6, Color(0xFF94A3B8))
    }.build()

    fun buildFishShadow(): ColorMesh = MeshBuilder(256).apply {
        addSphere(0f, 0.06f, 0f, 0.58f, 0.08f, 0.26f, 5, 8, Color(0xFF073652).copy(alpha = 0.72f))
        addCylinder(-0.56f, 0.02f, 0f, 0.25f, 0.04f, 0.08f, 4, Color(0xFF073652).copy(alpha = 0.72f))
    }.build()

    fun buildCloudPuff(): ColorMesh = MeshBuilder(512).apply {
        val white = Color(0xFFFFFDF9).copy(alpha = 0.92f)
        addSphere(0f, 0f, 0f, 1.45f, 0.78f, 0.95f, 6, 8, white)
        addSphere(-1.05f, -0.18f, 0.12f, 0.95f, 0.6f, 0.72f, 5, 7, white)
        addSphere(1.1f, -0.14f, -0.1f, 0.9f, 0.56f, 0.7f, 5, 7, white)
    }.build()

    fun buildUnitSphere(color: Color = Color.White): ColorMesh = MeshBuilder(256).apply {
        addSphere(0f, 0f, 0f, 1f, 1f, 1f, 6, 8, color)
    }.build()

    /**
     * Builds a seamless 3-layer Filipino probinsya intro diorama:
     * 1) Near roadside village strip (exact 40f period): wider highway, road markings,
     *    sagging utility wires, coconut palms, mango/narra/banana/bamboo, bahay kubo,
     *    pastel sari-sari store, pastel concrete house, glass windows & wildflowers.
     * 2) Midground rolling green hills / burol (exact 64f periodic smooth wave + tiny palms & huts).
     * 3) Far misty pastel mountain ridges (exact 96f periodic smooth wave).
     */
    fun buildIntroBackdrop(key: BarangayKey): IntroBackdrop3D {
        val nearPeriod = 40f
        val mb = MeshBuilder(16384)
        val gb = MeshBuilder(1024)

        // Blend grass softly so each Barangay theme feels harmonious
        val roadCol = Color(0xFF5D6A79)
        val shoulderCol = Color(0xFFE5DAC2)
        val grassNear = key.grassColor
        val grassSouth = key.grassAltColor
        val grassDeep = shade(key.grassColor, 0.90f)
        val lineCream = Color(0xFFFFF7E6)
        val dashGold = Color(0xFFFDE68A)
        val poleWood = Color(0xFF8C6239)
        val wireCol = Color(0xFF475569)
        val fenceWood = Color(0xFFC49464)
        val warmLampGlass = Color(red = 1.0f, green = 0.96f, blue = 0.78f, alpha = 0.68f)

        val tileCx = nearPeriod * 0.5f

        // 1. Wider highway (8.2f) + warm concrete/sandy shoulders + crisp edge lines
        mb.addBox(tileCx, -0.15f, 0f, nearPeriod, 0.30f, 8.2f, roadCol)
        mb.addBox(tileCx, -0.16f, -4.58f, nearPeriod, 0.28f, 0.98f, shoulderCol)
        mb.addBox(tileCx, -0.16f, 4.58f, nearPeriod, 0.28f, 0.98f, shoulderCol)
        mb.addBox(tileCx, 0.012f, -3.78f, nearPeriod, 0.025f, 0.14f, lineCream)
        mb.addBox(tileCx, 0.012f, 3.78f, nearPeriod, 0.025f, 0.14f, lineCream)
        // Exact integer divisor dashes: 8 dashes * 5f = 40f (zero seam pop!)
        for (i in 0 until 8) {
            val dx = i * 5.0f + 2.5f
            mb.addBox(dx, 0.015f, 0f, 2.5f, 0.03f, 0.26f, dashGold)
        }

        // Lush flat roadside lawns extending far enough under the hills
        mb.addBox(tileCx, -0.24f, -11.5f, nearPeriod, 0.30f, 13.0f, grassNear)
        mb.addBox(tileCx, -0.27f, -21.5f, nearPeriod, 0.30f, 10.0f, grassDeep)
        mb.addBox(tileCx, -0.24f, 10.8f, nearPeriod, 0.30f, 11.6f, grassSouth)

        // Subtle dirt/sand front-yard pads under roadside village buildings
        mb.addBox(6.8f, -0.07f, -10.8f, 6.2f, 0.06f, 5.2f, Color(0xFFE7D8BC))
        mb.addBox(17.4f, -0.07f, -11.4f, 5.6f, 0.06f, 4.6f, Color(0xFFE0D1B4))
        mb.addBox(27.6f, -0.07f, -10.9f, 6.2f, 0.06f, 5.0f, Color(0xFFE7D8BC))
        mb.addBox(35.8f, -0.07f, -11.6f, 4.8f, 0.06f, 4.2f, Color(0xFFE0D1B4))

        // Utility / lamp poles every 20f (at x=10 and x=30) with seamless sagging wires across [0, 40]
        val poleXs = listOf(10f, 30f)
        val wireY = 4.74f
        for (px in poleXs) {
            mb.addCylinder(px, 0f, -4.85f, 0.14f, 0.11f, 5.0f, 7, poleWood)
            mb.addBox(px, 4.72f, -4.85f, 1.35f, 0.12f, 0.16f, shade(poleWood, 0.85f))
            // Cozy roadside lamp arm + warm core + transparent glass globe
            mb.addBeam(Vec3(px, 3.85f, -4.85f), Vec3(px, 4.05f, -4.18f), 0.06f, Color(0xFF475569))
            mb.addSphere(px, 3.92f, -4.12f, 0.12f, latBands = 4, lonBands = 6, color = Color(0xFFFFF8B8))
            gb.addSphere(px, 3.92f, -4.12f, 0.185f, latBands = 6, lonBands = 8, color = warmLampGlass)
        }
        // Seamless periodic power wire spanning [0..40]: high at poles (10 & 30), lowest mid-span (0, 20, 40)
        val wireSegs = 24
        for (i in 0 until wireSegs) {
            val x0 = (i.toFloat() / wireSegs) * nearPeriod
            val x1 = ((i + 1).toFloat() / wireSegs) * nearPeriod
            val sag0 = 0.44f * kotlin.math.abs(sin(PI.toFloat() * (x0 - 10f) / 20f))
            val sag1 = 0.44f * kotlin.math.abs(sin(PI.toFloat() * (x1 - 10f) / 20f))
            mb.addBeam(Vec3(x0, wireY - sag0, -4.85f), Vec3(x1, wireY - sag1, -4.85f), 0.024f, wireCol)
        }

        // Low bamboo roadside picket fence accents flanking yards
        fun addBambooFence(startX: Float, endX: Float, z: Float) {
            var fx = startX
            while (fx <= endX + 0.01f) {
                mb.addCylinder(fx, 0f, z, 0.055f, 0.05f, 0.72f, 5, fenceWood)
                fx += 0.9f
            }
            mb.addBeam(Vec3(startX, 0.28f, z), Vec3(endX, 0.28f, z), 0.045f, shade(fenceWood, 1.08f))
            mb.addBeam(Vec3(startX, 0.56f, z), Vec3(endX, 0.56f, z), 0.045f, shade(fenceWood, 1.08f))
        }
        addBambooFence(14.0f, 16.0f, -7.8f)
        addBambooFence(19.0f, 21.0f, -7.8f)
        addBambooFence(24.0f, 25.8f, -7.6f)
        addBambooFence(30.2f, 32.0f, -7.6f)

        // Roadside Filipino village buildings (pastel Sari-Sari Store, Bahay Kubo, Pastel House)
        addBuilding(
            mb, gb,
            WorldBuilding(
                kind = BuildingKind.SARI_SARI,
                x = 6.8f, z = -10.8f, scale = 1.02f,
                primaryColor = Color(0xFF66C7B5),
                accentColor = Color(0xFFFFA58C),
            ),
        )
        addBuilding(
            mb, gb,
            WorldBuilding(
                kind = BuildingKind.BAHAY_KUBO,
                x = 17.4f, z = -11.4f, scale = 1.06f,
            ),
        )
        addBuilding(
            mb, gb,
            WorldBuilding(
                kind = BuildingKind.CONCRETE_HOUSE,
                x = 27.6f, z = -10.9f, scale = 1.02f,
                primaryColor = Color(0xFFFFE5B8),
                accentColor = Color(0xFFE2856E),
            ),
        )
        addBuilding(
            mb, gb,
            WorldBuilding(
                kind = BuildingKind.BAHAY_KUBO,
                x = 35.8f, z = -11.6f, scale = 0.90f,
            ),
        )

        // Varied Philippine trees framing the village & keeping clear sightlines to the huts/store!
        // Coconut trees (puno ng niyog) — tall leaning tropical silhouettes
        addTree(mb, WorldTree(TreeKind.COCONUT, 2.2f, -6.5f, scale = 1.24f, lean = 0.45f))
        addTree(mb, WorldTree(TreeKind.COCONUT, 11.9f, -7.0f, scale = 1.32f, lean = -0.48f))
        addTree(mb, WorldTree(TreeKind.COCONUT, 21.8f, -6.7f, scale = 1.18f, lean = 0.40f))
        addTree(mb, WorldTree(TreeKind.COCONUT, 32.0f, -6.8f, scale = 1.28f, lean = -0.42f))
        addTree(mb, WorldTree(TreeKind.COCONUT, 38.6f, -10.6f, scale = 1.30f, lean = 0.30f))
        addTree(mb, WorldTree(TreeKind.COCONUT, 14.0f, -13.2f, scale = 1.16f, lean = -0.28f))

        // Lush Mango trees with golden fruit
        addTree(mb, WorldTree(TreeKind.MANGO, 13.6f, -10.0f, scale = 0.92f, hasMangoes = true))
        addTree(mb, WorldTree(TreeKind.MANGO, 32.4f, -12.6f, scale = 0.96f, hasMangoes = true))

        // Broad Narra accent trees in the village back line
        addTree(mb, WorldTree(TreeKind.NARRA, 22.8f, -12.8f, scale = 0.92f))
        addTree(mb, WorldTree(TreeKind.NARRA, 3.4f, -13.4f, scale = 0.88f))

        // Banana clumps (saging) & bamboo groves (kawayan)
        addTree(mb, WorldTree(TreeKind.BANANA, 10.6f, -8.4f, scale = 0.90f))
        addTree(mb, WorldTree(TreeKind.BANANA, 20.6f, -9.8f, scale = 0.88f))
        addTree(mb, WorldTree(TreeKind.BANANA, 33.4f, -9.0f, scale = 0.88f))
        addTree(mb, WorldTree(TreeKind.BAMBOO, 14.6f, -6.1f, scale = 0.84f))
        addTree(mb, WorldTree(TreeKind.BAMBOO, 24.4f, -6.2f, scale = 0.88f))

        // Soft rounded flowering bushes & wildflowers along north verge + sparse low tufts on south foreground
        val bushColors = listOf(Color(0xFF4FBF6B), Color(0xFF66CF7A), Color(0xFF3EAB62))
        val flowerColors = listOf(Color(0xFFFF85A1), Color(0xFFFDE047), Color(0xFFFFA07A), Color(0xFFC4B5FD))
        val northBushes = listOf(
            0.9f to -5.5f, 4.4f to -5.6f, 8.8f to -5.5f, 12.8f to -5.6f,
            16.6f to -5.5f, 19.6f to -5.6f, 23.2f to -5.5f, 26.8f to -5.6f,
            29.0f to -5.5f, 34.4f to -5.6f, 37.4f to -5.5f, 39.2f to -5.6f,
        )
        northBushes.forEachIndexed { idx, (bx, bz) ->
            addTree(mb, WorldTree(TreeKind.BUSH, bx, bz, scale = 0.56f + (idx % 3) * 0.10f, color = bushColors[idx % bushColors.size]))
            // Little pastel wildflower dots tucked next to bushes
            mb.addSphere(bx + 0.55f, 0.22f, bz + 0.35f, 0.12f, latBands = 4, lonBands = 6, color = flowerColors[idx % flowerColors.size])
        }
        // Very low sparse grass/flower tufts along foreground road edge (never obstructs jeepney!)
        listOf(3.5f, 11.2f, 18.8f, 27.4f, 35.6f).forEachIndexed { idx, sx ->
            addTree(mb, WorldTree(TreeKind.BUSH, sx, 5.45f, scale = 0.32f, color = bushColors[(idx + 1) % bushColors.size]))
            mb.addSphere(sx + 0.38f, 0.16f, 5.25f, 0.09f, latBands = 3, lonBands = 5, color = flowerColors[(idx + 2) % flowerColors.size])
        }

        // Helper for mathematically seamless periodic rolling green hills / burol
        fun addPeriodicHillRidge(
            target: MeshBuilder,
            period: Float,
            segs: Int,
            zFront: Float,
            zCrest: Float,
            zBack: Float,
            baseY: Float,
            amp: Float,
            phase: Float,
            colLow: Color,
            colHigh: Color,
            heightFn: (Float) -> Float,
        ) {
            fun lerpCol(a: Color, b: Color, t: Float): Color = Color(
                red = a.red + (b.red - a.red) * t,
                green = a.green + (b.green - a.green) * t,
                blue = a.blue + (b.blue - a.blue) * t,
                alpha = 1f,
            )
            val eps = 0.25f
            for (i in 0 until segs) {
                val x0 = (i.toFloat() / segs) * period
                val x1 = ((i + 1).toFloat() / segs) * period
                val h0 = heightFn(x0)
                val h1 = heightFn(x1)
                val dh0 = (heightFn(x0 + eps) - heightFn(x0 - eps)) / (2f * eps)
                val dh1 = (heightFn(x1 + eps) - heightFn(x1 - eps)) / (2f * eps)

                val t0 = ((h0 - baseY) / maxOf(amp * 1.15f, 0.1f)).coerceIn(0f, 1f)
                val t1 = ((h1 - baseY) / maxOf(amp * 1.15f, 0.1f)).coerceIn(0f, 1f)
                val cCrest0 = lerpCol(colLow, colHigh, t0)
                val cCrest1 = lerpCol(colLow, colHigh, t1)

                val nFront0 = Vec3(-dh0 * 0.55f, 0.72f, 0.68f).normalized()
                val nFront1 = Vec3(-dh1 * 0.55f, 0.72f, 0.68f).normalized()
                val nTop0 = Vec3(-dh0 * 0.75f, 0.92f, 0.26f).normalized()
                val nTop1 = Vec3(-dh1 * 0.75f, 0.92f, 0.26f).normalized()

                val pF0 = Vec3(x0, -0.32f, zFront)
                val pF1 = Vec3(x1, -0.32f, zFront)
                val pM0 = Vec3(x0, (h0 - 0.32f) * 0.55f, (zFront + zCrest) * 0.5f)
                val pM1 = Vec3(x1, (h1 - 0.32f) * 0.55f, (zFront + zCrest) * 0.5f)
                val pC0 = Vec3(x0, h0, zCrest)
                val pC1 = Vec3(x1, h1, zCrest)
                val pB0 = Vec3(x0, -0.32f, zBack)
                val pB1 = Vec3(x1, -0.32f, zBack)

                val cMid0 = lerpCol(colLow, cCrest0, 0.45f)
                val cMid1 = lerpCol(colLow, cCrest1, 0.45f)

                // Softly curved front slope (base -> mid -> crest)
                target.vertex(pF0, nFront0, colLow)
                target.vertex(pF1, nFront1, colLow)
                target.vertex(pM1, nFront1, cMid1)
                target.vertex(pF0, nFront0, colLow)
                target.vertex(pM1, nFront1, cMid1)
                target.vertex(pM0, nFront0, cMid0)

                target.vertex(pM0, nTop0, cMid0)
                target.vertex(pM1, nTop1, cMid1)
                target.vertex(pC1, nTop1, cCrest1)
                target.vertex(pM0, nTop0, cMid0)
                target.vertex(pC1, nTop1, cCrest1)
                target.vertex(pC0, nTop0, cCrest0)

                // Back slope closing cleanly to ground
                val nBack = Vec3(0f, 0.55f, -0.84f)
                target.vertex(pC0, nBack, cCrest0)
                target.vertex(pC1, nBack, cCrest1)
                target.vertex(pB1, nBack, colLow)
                target.vertex(pC0, nBack, cCrest0)
                target.vertex(pB1, nBack, colLow)
                target.vertex(pB0, nBack, colLow)
            }
            // Tiny unused phase lint safeguard kept harmless inside signature
            if (phase < -9999f) target.addBox(0f, 0f, 0f, 0.01f, 0.01f, 0.01f, colLow)
        }

        // 2. Midground Rolling Green Hills / Burol (exact 64f periodic parallax layer)
        val midPeriod = 64f
        val midMb = MeshBuilder(8192)
        val twoPiMid = (2.0 * PI / midPeriod).toFloat()
        fun midHillH(x: Float): Float =
            3.35f +
                1.55f * sin(twoPiMid * x + 0.35f) +
                0.82f * cos(twoPiMid * 2f * x - 0.65f) +
                0.42f * sin(twoPiMid * 3f * x + 1.25f)

        val midLow = Color(
            red = (grassNear.red * 0.62f + 0.35f * 0.38f).coerceIn(0f, 1f),
            green = (grassNear.green * 0.68f + 0.72f * 0.32f).coerceIn(0f, 1f),
            blue = (grassNear.blue * 0.65f + 0.48f * 0.35f).coerceIn(0f, 1f),
            alpha = 1f,
        )
        val midHigh = tintColor(midLow, 0.24f)
        addPeriodicHillRidge(
            target = midMb,
            period = midPeriod,
            segs = 48,
            zFront = -17.5f,
            zCrest = -23.5f,
            zBack = -29.5f,
            baseY = 2.0f,
            amp = 3.2f,
            phase = 0f,
            colLow = midLow,
            colHigh = midHigh,
            heightFn = ::midHillH,
        )

        // Subtle secondary rolling mound closer to village edge for extra depth
        fun midFrontH(x: Float): Float =
            2.15f +
                0.95f * cos(twoPiMid * x + 1.1f) +
                0.55f * sin(twoPiMid * 2f * x + 0.2f)
        val moundLow = shade(midLow, 1.06f)
        val moundHigh = tintColor(moundLow, 0.18f)
        addPeriodicHillRidge(
            target = midMb,
            period = midPeriod,
            segs = 40,
            zFront = -14.2f,
            zCrest = -18.6f,
            zBack = -22.5f,
            baseY = 1.2f,
            amp = 2.1f,
            phase = 0f,
            colLow = moundLow,
            colHigh = moundHigh,
            heightFn = ::midFrontH,
        )

        // Tiny distant coconut palms & rounded trees perched right along the burol ridges!
        listOf(5.5f, 13.0f, 22.4f, 34.0f, 43.2f, 52.8f, 60.0f).forEachIndexed { idx, hx ->
            val hy = midHillH(hx) - 0.18f
            val ts = 0.72f + (idx % 3) * 0.12f
            // Compact distant rounded green tree or tiny palm silhouette
            if (idx % 2 == 0) {
                midMb.addCylinder(hx, hy, -23.2f, 0.15f * ts, 0.10f * ts, 1.9f * ts, 5, Color(0xFF7F6249))
                for (f in 0 until 5) {
                    val a = f * (2f * PI.toFloat() / 5f)
                    val p0 = Vec3(hx, hy + 1.85f * ts, -23.2f)
                    val p1 = Vec3(hx + cos(a) * 1.15f * ts, hy + 1.65f * ts, -23.2f + sin(a) * 0.9f * ts)
                    midMb.addLeafBlade(p0, p1, 0.14f * ts, 0.24f * ts, 0.26f * ts, Color(0xFF56B870), Color(0xFF3F945B))
                }
            } else {
                midMb.addCylinder(hx, hy, -23.4f, 0.16f * ts, 0.12f * ts, 1.1f * ts, 5, Color(0xFF7F6249))
                midMb.addSphere(hx, hy + 1.45f * ts, -23.4f, 1.05f * ts, 0.85f * ts, 0.95f * ts, latBands = 4, lonBands = 6, color = Color(0xFF60C077))
            }
        }
        // Two adorable tiny distant hillside kubo dots
        listOf(18.5f, 48.0f).forEach { kx ->
            val ky = midHillH(kx) - 0.12f
            midMb.addBox(kx, ky + 0.45f, -23.2f, 1.15f, 0.82f, 0.95f, Color(0xFFF3DEC0))
            midMb.addPyramidRoof(kx, ky + 0.82f, -23.2f, 1.55f, 1.32f, 0.82f, Color(0xFFC89B5B))
        }

        // 3. Far Misty Pastel Mountain Ridges (exact 96f periodic parallax layer)
        val farPeriod = 96f
        val farMb = MeshBuilder(4096)
        val twoPiFar = (2.0 * PI / farPeriod).toFloat()
        fun farHillH(x: Float): Float =
            6.8f +
                3.2f * sin(twoPiFar * x - 0.4f) +
                1.7f * cos(twoPiFar * 2f * x + 0.9f) +
                0.75f * sin(twoPiFar * 3f * x + 0.2f)

        val farLow = Color(0xFF83C6AE)
        val farHigh = Color(0xFFB3E3CF)
        addPeriodicHillRidge(
            target = farMb,
            period = farPeriod,
            segs = 48,
            zFront = -32.0f,
            zCrest = -41.0f,
            zBack = -50.0f,
            baseY = 4.2f,
            amp = 6.2f,
            phase = 0f,
            colLow = farLow,
            colHigh = farHigh,
            heightFn = ::farHillH,
        )

        return IntroBackdrop3D(
            nearPeriod = nearPeriod,
            nearOpaque = mb.build(),
            nearGlass = gb.build(),
            midPeriod = midPeriod,
            midHills = midMb.build(),
            farPeriod = farPeriod,
            farHills = farMb.build(),
        )
    }

    fun buildCreatorPedestal(grass: Color): ColorMesh {
        val mb = MeshBuilder(1024)
        mb.addCylinder(0f, -0.35f, 0f, 1.55f, 1.55f, 0.35f, 18, Color(0xFFB5946B))
        mb.addCylinder(0f, 0.0f, 0f, 1.5f, 1.48f, 0.14f, 18, grass)
        mb.addCylinder(0f, 0.08f, 0f, 1.15f, 1.12f, 0.08f, 16, Color(0xFFF6EFE0))
        return mb.build()
    }
}
