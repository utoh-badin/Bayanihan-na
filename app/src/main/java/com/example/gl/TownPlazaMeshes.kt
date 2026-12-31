package com.example.gl

/**
 * Shared dimensions and collision boxes of the Town Plaza diorama.
 * Geometry is rendered natively by the Vulkan engine (vulkan_engine.cpp drawTownPlazaScene).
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
}
