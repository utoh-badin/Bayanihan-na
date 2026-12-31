package com.example.vulkan

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.example.game.BarangayKey
import com.example.game.GamePhase
import com.example.game.GameUiState
import com.example.game.NpcId
import com.example.game.TownSpokeKey
import com.example.gl.HouseInteriorMeshes
import com.example.gl.ProjectionSnapshot
import com.example.gl.ProjectedTag
import com.example.gl.ScreenPoint
import com.example.gl.TownPlazaMeshes
import com.example.ui.theme.IslaColors
import kotlin.math.sin

/**
 * Packs Kotlin game state into the flat float protocol consumed by the native Vulkan
 * engine (vulkan_engine.cpp parseWorld/parseFrame) and mirrors the old renderer's
 * projected-label snapshot using the same camera matrices.
 */
class VulkanSceneMapper {

    fun packWorld(state: GameUiState): FloatArray {
        val world = state.world
        val palette = world?.key ?: state.theme
        val buildings = world?.buildings ?: emptyList()
        val trees = world?.trees ?: emptyList()
        val out = FloatArray(19 + buildings.size * 10 + trees.size * 8)
        out[0] = world?.roadZ ?: -18.5f
        out[1] = world?.plazaCenterZ ?: 1.5f
        out[2] = buildings.size.toFloat()
        out[3] = trees.size.toFloat()
        putRgb(out, 4, palette.grassColor)
        putRgb(out, 7, palette.grassAltColor)
        putRgb(out, 10, palette.shoreColor)
        putRgb(out, 13, palette.waterColor)
        putRgb(out, 16, palette.waterDeepColor)
        var i = 19
        for (b in buildings) {
            out[i++] = b.kind.ordinal.toFloat()
            out[i++] = b.x
            out[i++] = b.z
            out[i++] = b.scale
            i = putRgb(out, i, b.primaryColor)
            i = putRgb(out, i, b.accentColor)
        }
        for (t in trees) {
            out[i++] = t.kind.ordinal.toFloat()
            out[i++] = t.x
            out[i++] = t.z
            out[i++] = t.scale
            i = putRgb(out, i, t.color)
            out[i++] = if (t.hasMangoes) 1f else 0f
        }
        return out
    }

    fun packFrame(state: GameUiState): FloatArray {
        val world = state.world
        val preset = state.playerPreset
        val house = state.playerHouse
        val npcs = world?.npcs ?: emptyList()
        val jeeps = world?.parkedJeeps ?: emptyList()
        val vehicles = state.vehicles
        val items = world?.items ?: emptyList()
        val out = FloatArray(54 + 1 + npcs.size * 10 + 1 + jeeps.size * 9 + 1 + vehicles.size * 13 + 1 + items.size * 4)
        var i = 0
        out[i++] = state.phase.ordinal.toFloat()
        out[i++] = state.playerX
        out[i++] = state.playerZ
        out[i++] = state.playerFacing
        out[i++] = if (state.playerMoving) 1f else 0f
        out[i++] = state.playerWalkCycle
        out[i++] = state.playerHopTimer
        out[i++] = state.camX
        out[i++] = state.camZ
        out[i++] = state.cameraYaw
        out[i++] = state.bayanihan.toFloat()
        out[i++] = state.elapsedTime
        out[i++] = house.x
        out[i++] = house.z
        out[i++] = house.yawDeg
        out[i++] = house.tier.toFloat()
        out[i++] = house.obbHalfW
        out[i++] = house.obbHalfD
        out[i++] = house.pozteStyle.ordinal.toFloat()
        out[i++] = if (house.editMode) 1f else 0f
        val sky = skyFor(state)
        i = putRgb(out, i, state.theme.grassColor)
        i = putRgb(out, i, state.theme.grassAltColor)
        i = putRgb(out, i, state.theme.shoreColor)
        i = putRgb(out, i, state.theme.waterColor)
        i = putRgb(out, i, state.theme.waterDeepColor)
        i = putRgb(out, i, sky)
        i = putRgb(out, i, preset.skin)
        i = putRgb(out, i, preset.top)
        i = putRgb(out, i, preset.bottom)
        i = putRgb(out, i, preset.hair)
        i = putRgb(out, i, preset.accent)
        out[i++] = state.creatorYaw

        out[i++] = npcs.size.toFloat()
        for (n in npcs) {
            out[i++] = n.id.ordinal.toFloat()
            out[i++] = n.x
            out[i++] = n.z
            out[i++] = Math.toDegrees(n.facing.toDouble()).toFloat()
            out[i++] = if (n.isMoving) 1f else 0f
            out[i++] = n.walkCycle
            out[i++] = if (n.hidden) 1f else 0f
            i = putRgb(out, i, n.badgeColor)
        }

        out[i++] = jeeps.size.toFloat()
        for (j in jeeps) {
            out[i++] = if (j.isCurrent) 1f else 0f
            out[i++] = j.x
            out[i++] = j.z
            i = putRgb(out, i, j.primary)
            i = putRgb(out, i, j.accent)
        }

        out[i++] = vehicles.size.toFloat()
        for (v in vehicles) {
            out[i++] = if (v.isTricycle) 1f else 0f
            out[i++] = v.x
            out[i++] = v.z
            out[i++] = v.speed
            i = putRgb(out, i, v.primary)
            i = putRgb(out, i, v.accent)
            i = putRgb(out, i, v.roofColor)
        }

        out[i++] = items.size.toFloat()
        for (item in items) {
            out[i++] = item.kind.ordinal.toFloat()
            out[i++] = item.x
            out[i++] = item.z
            out[i++] = if (item.active) 1f else 0f
        }
        return out
    }

    fun projections(state: GameUiState, viewportW: Int, viewportH: Int, t: Float): ProjectionSnapshot? {
        if (viewportW <= 0 || viewportH <= 0) return null
        val cameraPhase = when (state.phase) {
            GamePhase.PLAY, GamePhase.HOUSE_INTERIOR, GamePhase.TOWN_PLAZA -> state.phase
            else -> return null
        }
        val vp = VulkanProjection.viewProj(state, viewportW, viewportH)
        fun tag(text: String, wx: Float, wy: Float, wz: Float): ProjectedTag {
            val p = VulkanProjection.project(vp, wx, wy, wz, viewportW, viewportH)
            return ProjectedTag(text, p.x, p.y, p.visible)
        }
        val promptTag = state.interactTarget?.let { target ->
            tag(target.label, target.x, target.worldY + 0.35f, target.z)
        }
        return when (cameraPhase) {
            GamePhase.PLAY -> {
                val world = state.world ?: return null
                val npcTags = HashMap<NpcId, ProjectedTag>(world.npcs.size)
                for (npc in world.npcs) {
                    if (npc.hidden) continue
                    npcTags[npc.id] = tag(npc.id.name, npc.x, 2.35f, npc.z)
                }
                val jeepTags = HashMap<BarangayKey, ProjectedTag>(world.parkedJeeps.size)
                for (j in world.parkedJeeps) {
                    jeepTags[j.key] = tag(j.key.id, j.x, 2.35f, j.z)
                }
                val fishingLine = state.fishing?.let { f ->
                    val start = VulkanProjection.project(vp, state.playerX, 1.35f, state.playerZ, viewportW, viewportH)
                    val bobY = 0.14f + sin(t * 8f) * (if (f.jerkTimer > 0f) 0.22f else 0.05f)
                    val end = VulkanProjection.project(vp, f.castX, bobY, f.castZ, viewportW, viewportH)
                    if (start.visible && end.visible) {
                        ScreenPoint(start.x, start.y, true) to ScreenPoint(end.x, end.y, true)
                    } else {
                        null
                    }
                }
                ProjectionSnapshot(npcTags, jeepTags, promptTag, fishingLine)
            }
            GamePhase.HOUSE_INTERIOR -> {
                val npcTags = HashMap<NpcId, ProjectedTag>(1)
                npcTags[NpcId.MIGUEL] = tag(NpcId.MIGUEL.name, HouseInteriorMeshes.MIGUEL_X, 2.35f, HouseInteriorMeshes.MIGUEL_Z)
                ProjectionSnapshot(npcTags, emptyMap(), promptTag, null)
            }
            GamePhase.TOWN_PLAZA -> {
                val labels = ArrayList<ProjectedTag>(6)
                fun addLabel(text: String, wx: Float, wy: Float, wz: Float) {
                    val p = VulkanProjection.project(vp, wx, wy, wz, viewportW, viewportH)
                    if (p.visible) labels.add(ProjectedTag(text, p.x, p.y, true))
                }
                addLabel(TownSpokeKey.MALL.gateLabel, TownPlazaMeshes.GATE_MALL_X - 0.5f, 4.35f, TownPlazaMeshes.GATE_MALL_Z)
                addLabel(TownSpokeKey.GILID_GILID.gateLabel, TownPlazaMeshes.GATE_GILID_X, 4.35f, TownPlazaMeshes.GATE_GILID_Z - 0.4f)
                addLabel(TownSpokeKey.UKAY_AGRI.gateLabel, TownPlazaMeshes.GATE_UKAY_X + 0.5f, 4.35f, TownPlazaMeshes.GATE_UKAY_Z)
                addLabel("Balik sa Paradahan", TownPlazaMeshes.GATE_PARADAHAN_X, 1.85f, TownPlazaMeshes.GATE_PARADAHAN_Z + 0.5f)
                if (state.interactTarget?.id != "town_rosa") {
                    addLabel("Aling Rosa", TownPlazaMeshes.NPC_ROSA_X, 2.35f, TownPlazaMeshes.NPC_ROSA_Z)
                }
                if (state.interactTarget?.id != "town_berting") {
                    addLabel("Mang Berting", TownPlazaMeshes.NPC_BERTING_X, 2.35f, TownPlazaMeshes.NPC_BERTING_Z)
                }
                ProjectionSnapshot(emptyMap(), emptyMap(), promptTag, null, labels)
            }
            else -> null
        }
    }

    private fun skyFor(state: GameUiState): Color {
        val base = state.theme.skyColor
        return when {
            state.phase == GamePhase.INTRO || state.phase == GamePhase.CREATOR -> base
            state.bayanihan <= 30 -> lerp(IslaColors.SkyGloomy, base, state.bayanihan / 30f)
            state.bayanihan >= 70 -> lerp(base, IslaColors.SkyFiesta, (state.bayanihan - 70) / 30f)
            else -> base
        }
    }

    private fun putRgb(out: FloatArray, index: Int, c: Color): Int {
        out[index] = c.red
        out[index + 1] = c.green
        out[index + 2] = c.blue
        return index + 3
    }
}
