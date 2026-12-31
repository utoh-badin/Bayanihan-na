package com.example.gl

/**
 * Shared dimensions and collision boxes of Bahay ni Pinsan Miguel's cutaway interior.
 * Geometry is rendered natively by the Vulkan engine (vulkan_engine.cpp drawHouseInteriorScene).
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
}
