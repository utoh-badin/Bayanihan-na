package com.example.gl

import com.example.game.BarangayKey
import com.example.game.NpcId

data class ProjectedTag(
    val id: String,
    val sx: Float,
    val sy: Float,
    val visible: Boolean,
)

data class ProjectionSnapshot(
    val npcs: Map<NpcId, ProjectedTag> = emptyMap(),
    val jeeps: Map<BarangayKey, ProjectedTag> = emptyMap(),
    val interactPrompt: ProjectedTag? = null,
    val fishingLine: Pair<ScreenPoint, ScreenPoint>? = null,
    val worldLabels: List<ProjectedTag> = emptyList(),
)
