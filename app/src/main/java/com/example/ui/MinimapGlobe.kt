package com.example.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.BarangayWorld
import com.example.game.NpcId
import com.example.game.Waypoint
import com.example.ui.theme.FredokaFontFamily
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun MinimapGlobe(
    world: BarangayWorld?,
    playerX: Float,
    playerZ: Float,
    playerHouse: com.example.game.PlayerHouseState? = null,
    waypoint: Waypoint,
    elapsed: Float,
    globeSize: Dp = 96.dp,
    modifier: Modifier = Modifier,
) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    val innerPx = remember(globeSize, density) { with(density) { (globeSize - 8.dp).toPx() } }
    val oceanBrush = remember(innerPx) {
        val r = innerPx * 0.5f
        Brush.radialGradient(
            colors = listOf(Color(0xFF38BDF8), Color(0xFF0E7AA0), Color(0xFF082F49)),
            center = Offset(r * 0.75f, r * 0.75f),
            radius = (r * 1.4f).coerceAtLeast(1f),
        )
    }

    Box(
        modifier = modifier
            .size(globeSize)
            .shadow(10.dp, CircleShape, ambientColor = Color(0x330F172A))
            .background(Color.White, CircleShape)
            .border(2.dp, Color(0xB3BAE6FD), CircleShape)
            .padding(4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .size(globeSize - 8.dp)
                .clip(CircleShape)
        ) {
            val w = size.width
            val h = size.height
            val cx = w / 2f
            val cy = h / 2f
            val r = minOf(w, h) / 2f

            // Ocean sphere gradient
            drawCircle(
                brush = oceanBrush,
                radius = r,
            )

            fun mapX(wx: Float): Float = cx + (wx / 42f) * (r * 0.80f)
            fun mapZ(wz: Float): Float = cy + (wz / 30f) * (r * 0.78f)

            // Island flat landmass
            val islandColor = world?.key?.grassColor ?: Color(0xFF96DC8B)
            drawRoundRect(
                color = islandColor,
                topLeft = Offset(cx - r * 0.78f, cy - r * 0.68f),
                size = Size(r * 1.56f, r * 1.38f),
                cornerRadius = androidx.compose.ui.geometry.CornerRadius(r * 0.24f, r * 0.24f),
            )
            // Widened highway strip along north
            val roadTop = mapZ(-23.1f)
            val roadBot = mapZ(-14.4f)
            drawRect(
                color = Color(0xFF5D6B7A),
                topLeft = Offset(cx - r * 0.78f, roadTop),
                size = Size(r * 1.56f, (roadBot - roadTop).coerceAtLeast(3.5.dp.toPx())),
            )

            // Wide creek/river (Malaking Sapa)
            val riverColor = world?.key?.waterColor ?: Color(0xFF38BDF8)
            world?.waterZones?.forEach { wz ->
                val y1 = mapZ(wz.minZ)
                val y2 = mapZ(wz.maxZ)
                drawRect(
                    color = riverColor,
                    topLeft = Offset(cx - r * 0.78f, y1),
                    size = Size(r * 1.56f, (y2 - y1).coerceAtLeast(3.dp.toPx())),
                )
            }

            // Open Central Plaza dot so spacing between districts reads clearly on minimap
            drawCircle(
                color = Color(0xFFEDE2CB).copy(alpha = 0.82f),
                radius = 5.4.dp.toPx(),
                center = Offset(mapX(0f), mapZ(-0.8f)),
            )

            // Key flat-world landmarks & residential lot markers (synced directly to WorldBuilder positions!)
            world?.buildings?.forEach { b ->
                when (b.kind) {
                    com.example.game.BuildingKind.WOODEN_BRIDGE -> {
                        val bx = mapX(b.x)
                        val y1 = mapZ(b.z - 4.8f)
                        val y2 = mapZ(b.z + 4.8f)
                        drawRect(
                            color = Color(0xFFB07D4F),
                            topLeft = Offset(bx - 2.6.dp.toPx(), y1),
                            size = Size(5.2.dp.toPx(), (y2 - y1).coerceAtLeast(4.dp.toPx())),
                        )
                    }
                    com.example.game.BuildingKind.BARANGAY_HALL -> {
                        val bx = mapX(b.x)
                        val bz = mapZ(b.z)
                        drawRect(
                            color = Color(0xFFF59E0B),
                            topLeft = Offset(bx - 3.6.dp.toPx(), bz - 2.5.dp.toPx()),
                            size = Size(7.2.dp.toPx(), 5.0.dp.toPx()),
                        )
                        drawRect(
                            color = Color.White,
                            topLeft = Offset(bx - 3.6.dp.toPx(), bz - 2.5.dp.toPx()),
                            size = Size(7.2.dp.toPx(), 5.0.dp.toPx()),
                            style = Stroke(0.8.dp.toPx()),
                        )
                    }
                    com.example.game.BuildingKind.SARI_SARI -> {
                        val bx = mapX(b.x)
                        val bz = mapZ(b.z)
                        drawRect(
                            color = Color(0xFFE63946),
                            topLeft = Offset(bx - 2.4.dp.toPx(), bz - 2.0.dp.toPx()),
                            size = Size(4.8.dp.toPx(), 4.0.dp.toPx()),
                        )
                    }
                    com.example.game.BuildingKind.BAHAY_KUBO -> {
                        val bx = mapX(b.x)
                        val bz = mapZ(b.z)
                        drawRect(
                            color = Color(0xFFC89B5B),
                            topLeft = Offset(bx - 2.2.dp.toPx(), bz - 1.9.dp.toPx()),
                            size = Size(4.4.dp.toPx(), 3.8.dp.toPx()),
                        )
                    }
                    com.example.game.BuildingKind.CONCRETE_HOUSE -> {
                        val bx = mapX(b.x)
                        val bz = mapZ(b.z)
                        drawRect(
                            color = Color(0xFFD96B43),
                            topLeft = Offset(bx - 2.2.dp.toPx(), bz - 1.9.dp.toPx()),
                            size = Size(4.4.dp.toPx(), 3.8.dp.toPx()),
                        )
                    }
                    com.example.game.BuildingKind.GARDEN_PLOT -> {
                        val bx = mapX(b.x)
                        val bz = mapZ(b.z)
                        drawRect(
                            color = Color(0xFF4D7C0F).copy(alpha = 0.85f),
                            topLeft = Offset(bx - 3.6.dp.toPx(), bz - 2.8.dp.toPx()),
                            size = Size(7.2.dp.toPx(), 5.6.dp.toPx()),
                        )
                    }
                    else -> Unit
                }
            }

            // Live-synced upgradeable concrete player house marker
            playerHouse?.let { h ->
                val hx = mapX(h.x)
                val hz = mapZ(h.z)
                val sz = (if (h.tier >= 3) 7.4f else 6.4f).dp.toPx()
                drawRect(
                    color = if (h.tier >= 3) Color(0xFF0EA5A5) else if (h.tier == 2) Color(0xFF2BB673) else Color(0xFF94A3B8),
                    topLeft = Offset(hx - sz / 2f, hz - sz / 2f),
                    size = Size(sz, sz),
                )
                drawRect(
                    color = if (h.editMode) Color(0xFFFACC15) else Color.White,
                    topLeft = Offset(hx - sz / 2f, hz - sz / 2f),
                    size = Size(sz, sz),
                    style = Stroke(1.2.dp.toPx()),
                )
            }

            // NPC dots
            world?.npcs?.forEach { npc ->
                if (npc.hidden) return@forEach
                val c = when (npc.id) {
                    NpcId.CARDO -> Color(0xFFD97706)
                    NpcId.BEBANG -> Color(0xFFE63946)
                    NpcId.BOGART -> Color(0xFF16A374)
                    NpcId.MIGUEL -> Color(0xFF0EA5A5)
                }
                drawCircle(c, 3.0.dp.toPx(), Offset(mapX(npc.x), mapZ(npc.z)))
                drawCircle(Color.White, 3.0.dp.toPx(), Offset(mapX(npc.x), mapZ(npc.z)), style = Stroke(1.dp.toPx()))
            }

            // Waypoint beacon
            if (waypoint.active) {
                val pulse = 4.5f + sin(elapsed * 6f) * 1.8f
                drawCircle(
                    color = Color(0xFFFACC15).copy(alpha = 0.65f),
                    radius = pulse.dp.toPx(),
                    center = Offset(mapX(waypoint.x), mapZ(waypoint.z)),
                )
                drawCircle(
                    color = Color(0xFFF59E0B),
                    radius = 3.2.dp.toPx(),
                    center = Offset(mapX(waypoint.x), mapZ(waypoint.z)),
                )
            }

            // Player dot
            val px = mapX(playerX)
            val py = mapZ(playerZ)
            drawCircle(Color.White, 5.dp.toPx(), Offset(px, py))
            drawCircle(Color(0xFF2BB673), 3.4.dp.toPx(), Offset(px, py))

            // Subtle sphere specular glint
            drawCircle(
                color = Color.White.copy(alpha = 0.22f),
                radius = r * 0.26f,
                center = Offset(cx - r * 0.35f, cy - r * 0.35f),
            )
        }

        // Orbiting North indicator badge on the rim
        val orbitR = (globeSize.value / 2f) - 2f
        val angle = -Math.PI / 2.0 + sin(elapsed * 0.2f) * 0.04
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        x = (cos(angle) * orbitR.dp.toPx()).roundToInt(),
                        y = (sin(angle) * orbitR.dp.toPx()).roundToInt(),
                    )
                }
                .size(14.dp)
                .background(Color(0xFFE63946), CircleShape)
                .border(1.dp, Color.White, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "N",
                color = Color.White,
                fontFamily = FredokaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 7.5.sp,
                lineHeight = 8.sp,
            )
        }
    }
}
