package com.example.ui

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.game.GamePhase
import com.example.game.GameUiState
import com.example.game.NpcEntity
import com.example.game.NpcId
import com.example.game.QuestBadge
import com.example.gl.ProjectionSnapshot
import com.example.ui.theme.FredokaFontFamily
import com.example.ui.theme.IslaColors
import com.example.ui.theme.JakartaFontFamily
import com.example.vulkan.NativeVulkan
import com.example.vulkan.VulkanProjection
import com.example.vulkan.VulkanSceneMapper
import com.example.vulkan.VulkanSurfaceView
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.hypot
import kotlin.math.roundToInt

private fun Modifier.centeredAbove(screenX: Float, screenY: Float, gap: Dp = 0.dp): Modifier =
    layout { measurable, constraints ->
        val placeable = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
        val gapPx = gap.roundToPx()
        layout(placeable.width, placeable.height) {
            placeable.place(
                x = (screenX - placeable.width / 2f).roundToInt(),
                y = (screenY - placeable.height - gapPx).roundToInt(),
            )
        }
    }

/**
 * Full-bleed native C++17 / Vulkan 1.1 3D miniature diorama surface with soft tilt-shift
 * framing and projected floating Compose world tags & fishing line overlay.
 */
@Composable
fun DioramaWorld(
    state: GameUiState,
    onTapWorld: (Float, Float) -> Unit,
    onJoystickMove: (Float, Float) -> Unit,
    onOrbitCamera: (Float) -> Unit,
    onRotateCreator: (Float) -> Unit,
    onGraphicsMetrics: (Int, Int) -> Unit = { _, _ -> },
    renderStateProvider: (() -> GameUiState)? = null,
    modifier: Modifier = Modifier,
) {
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    val projectionPending = remember { AtomicBoolean(false) }
    var projections by remember { mutableStateOf(ProjectionSnapshot()) }
    val latestOnMetrics by rememberUpdatedState(onGraphicsMetrics)
    val latestRenderStateProvider by rememberUpdatedState(renderStateProvider)
    val latestState = rememberUpdatedState(state)
    val mapper = remember { VulkanSceneMapper() }
    val viewportHolder = remember { DioramaViewportHolder() }

    val targetSky = when {
        state.phase == GamePhase.INTRO || state.phase == GamePhase.CREATOR -> state.theme.skyColor
        state.bayanihan <= 30 -> lerp(IslaColors.SkyGloomy, state.theme.skyColor, state.bayanihan / 30f)
        state.bayanihan >= 70 -> lerp(state.theme.skyColor, IslaColors.SkyFiesta, (state.bayanihan - 70) / 30f)
        else -> state.theme.skyColor
    }

    // Feeder thread: stages world/frame packets into the native Vulkan engine and computes
    // the 2D label projections with the same camera math as the renderer.
    DisposableEffect(Unit) {
        val disposed = AtomicBoolean(false)
        val feeder = Thread {
            val metrics = FloatArray(5)
            var lastWorldKey: com.example.game.BarangayKey? = null
            var tick = 0
            while (!disposed.get()) {
                try {
                    if (NativeVulkan.available) {
                        val s = latestRenderStateProvider?.invoke() ?: latestState.value
                        val key = s.world?.key
                        if (tick == 0 || (key != null && key != lastWorldKey)) {
                            lastWorldKey = key
                            NativeVulkan.setWorld(mapper.packWorld(s))
                        }
                        NativeVulkan.setFrame(mapper.packFrame(s))
                        val vw = viewportHolder.width
                        val vh = viewportHolder.height
                        if (tick % 2 == 0 && vw > 0 && vh > 0) {
                            val snapshot = mapper.projections(s, vw, vh, s.elapsedTime)
                            if (snapshot != null && projectionPending.compareAndSet(false, true)) {
                                mainHandler.post {
                                    projectionPending.set(false)
                                    projections = snapshot
                                }
                            }
                        }
                        if (tick % 24 == 0) {
                            NativeVulkan.getMetrics(metrics)
                            val fps = metrics[0]
                            if (fps > 1f) {
                                val fpsInt = fps.roundToInt()
                                mainHandler.post {
                                    latestOnMetrics(fpsInt, 100)
                                }
                            }
                        }
                    }
                    Thread.sleep(8L)
                } catch (_: InterruptedException) {
                    break
                } catch (_: Throwable) {
                    try {
                        Thread.sleep(32L)
                    } catch (_: InterruptedException) {
                        break
                    }
                }
                tick++
            }
        }
        feeder.name = "VulkanFeeder"
        feeder.isDaemon = true
        feeder.start()
        onDispose {
            disposed.set(true)
            feeder.interrupt()
            try {
                feeder.join(150)
            } catch (_: InterruptedException) {
            }
            mainHandler.removeCallbacksAndMessages(null)
            projectionPending.set(true.toBoolean()) // reset guard
            projectionPending.set(false)
        }
    }

    var vulkanViewRef by remember { mutableStateOf<VulkanSurfaceView?>(null) }

    Box(modifier = modifier.fillMaxSize()) {
        // Real 3D native Vulkan 1.1 Miniature World hosted on a SurfaceView via AndroidView
        AndroidView(
            factory = { ctx ->
                VulkanSurfaceView(ctx).apply {
                    onSurfaceReady = { w, h ->
                        viewportHolder.width = w
                        viewportHolder.height = h
                    }
                    onSurfaceResized = { w, h ->
                        viewportHolder.width = w
                        viewportHolder.height = h
                    }
                    vulkanViewRef = this
                }
            },
            onRelease = { view ->
                view.releaseNative()
                if (vulkanViewRef === view) vulkanViewRef = null
            },
            modifier = Modifier.fillMaxSize(),
        )

        // Touch gesture overlay: spin 3D chibi in CREATOR; strict multi-touch split in PLAY
        // (left zone = dynamic hidden-until-pressed floating joystick, right zone = camera orbit only,
        //  ground tap-to-walk completely disabled; tap-to-snap kept only for House Edit Placement mode).
        val latestOnMove by rememberUpdatedState(onJoystickMove)
        val latestOnTap by rememberUpdatedState(onTapWorld)
        val cutsceneActive = state.onboarding.morningCutsceneStep in setOf("walking_out", "shout", "miguel_approach") ||
            state.onboarding.phoneGiftCutsceneStep == "call_back"
        val playInputActive = (state.phase == GamePhase.PLAY || state.phase == GamePhase.HOUSE_INTERIOR || state.phase == GamePhase.TOWN_PLAZA) &&
            state.dialogue == null &&
            !state.phone.isOpen &&
            state.catchReveal == null &&
            !state.showJournal &&
            !state.showHousePanel &&
            !state.showGraphicsPanel &&
            state.fishing == null &&
            !state.playerHouse.editMode &&
            !cutsceneActive

        if (state.phase == GamePhase.CREATOR) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { _, dragAmount ->
                            NativeVulkan.setCamera(latestState.value.creatorYaw, dragAmount * 0.015f)
                            onRotateCreator(dragAmount * 0.015f)
                        }
                    },
            )
        } else if (state.phase == GamePhase.PLAY && state.playerHouse.editMode) {
            // House Edit Placement mode: tap to snap house onto grid (camera angle stays fixed)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            NativeVulkan.onTouch(0, offset.x, offset.y)
                            val vw = viewportHolder.width
                            val vh = viewportHolder.height
                            if (vw > 0 && vh > 0) {
                                val vp = VulkanProjection.viewProj(latestState.value, vw, vh)
                                val hit = VulkanProjection.screenToGround(offset.x, offset.y, vp, vw, vh, 0f)
                                if (hit != null) {
                                    latestOnTap(hit.first, hit.second)
                                }
                            }
                        }
                    },
            )
        } else if (playInputActive) {
            DynamicControlsOverlay(
                onMove = { x, y ->
                    NativeVulkan.setJoystick(x, y)
                    latestOnMove(x, y)
                },
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Lightweight tilt-shift miniature depth-softening veil (no heavy multi-pass GPU blur spikes!)
        val mistTint = lerp(targetSky, Color(0xFFD6EEF2), 0.34f)
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to mistTint.copy(alpha = 0.52f),
                            0.42f to mistTint.copy(alpha = 0.24f),
                            0.78f to targetSky.copy(alpha = 0.06f),
                            1.0f to Color.Transparent,
                        ),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(60.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colorStops = arrayOf(
                            0.0f to Color.Transparent,
                            0.45f to mistTint.copy(alpha = 0.08f),
                            1.0f to mistTint.copy(alpha = 0.36f),
                        ),
                    ),
                ),
        )

        // Crisp fishing line connecting player rod hand to the 3D bobber
        if (state.phase == GamePhase.PLAY && state.fishing != null) {
            projections.fishingLine?.let { (start, end) ->
                Canvas(modifier = Modifier.fillMaxSize()) {
                    drawLine(
                        color = Color.White.copy(alpha = 0.9f),
                        start = Offset(start.x, start.y),
                        end = Offset(end.x, end.y),
                        strokeWidth = 2.6f,
                    )
                }
            }
        }

        // Projected 2D floating world labels driven straight from the 3D camera matrix
        val world = state.world
        if (state.phase == GamePhase.PLAY && world != null) {
            val activePrompt = state.interactTarget?.takeIf {
                state.dialogue == null && state.fishing == null && !state.showHousePanel && !state.showGraphicsPanel && !state.playerHouse.editMode
            }

            world.parkedJeeps.forEach { j ->
                val isPromptedJeep = activePrompt?.kind == "jeep" && activePrompt.id == j.key.id
                val proj = projections.jeeps[j.key]
                if (proj != null && proj.visible && !isPromptedJeep) {
                    val shortName = j.key.displayName.removePrefix("Brgy. ")
                    Row(
                        modifier = Modifier
                            .centeredAbove(proj.sx, proj.sy)
                            .shadow(2.dp, RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.88f), RoundedCornerShape(999.dp))
                            .border(1.dp, j.primary.copy(alpha = 0.85f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 6.dp, vertical = 1.5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(5.dp)
                                .background(j.primary, CircleShape),
                        )
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = if (j.isCurrent) "$shortName •" else shortName,
                            fontFamily = FredokaFontFamily,
                            fontSize = 8.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = IslaColors.TextPrimary,
                            lineHeight = 9.sp,
                            maxLines = 1,
                        )
                    }
                }
            }

            world.npcs.forEach { npc ->
                if (npc.hidden) return@forEach
                val isPromptedNpc = activePrompt?.kind == "npc" && activePrompt.id == npc.id.name
                val proj = projections.npcs[npc.id]
                if (proj != null && proj.visible) {
                    NpcFloatingTag(
                        npc = npc,
                        screenX = proj.sx,
                        screenY = proj.sy,
                        hideNamePill = isPromptedNpc,
                        showMiguelShout = npc.id == NpcId.MIGUEL && state.onboarding.miguelShoutVisible,
                        miguelShoutText = state.onboarding.miguelShoutText,
                    )
                }
            }

            activePrompt?.let { target ->
                val proj = projections.interactPrompt
                if (proj != null && proj.visible) {
                    Box(
                        modifier = Modifier
                            .centeredAbove(proj.sx, proj.sy)
                            .shadow(4.dp, RoundedCornerShape(999.dp))
                            .background(IslaColors.DarkPill.copy(alpha = 0.94f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = target.label,
                            fontFamily = FredokaFontFamily,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            lineHeight = 11.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        } else if (state.phase == GamePhase.HOUSE_INTERIOR && world != null) {
            val activePrompt = state.interactTarget?.takeIf {
                state.dialogue == null && !state.showHousePanel && !state.showGraphicsPanel
            }
            val miguel = world.npcs.firstOrNull { it.id == NpcId.MIGUEL }
            val miguelProj = projections.npcs[NpcId.MIGUEL]
            if (miguel != null && miguelProj != null && miguelProj.visible) {
                val isPromptedMiguel = activePrompt?.kind == "miguel_interior"
                NpcFloatingTag(
                    npc = miguel,
                    screenX = miguelProj.sx,
                    screenY = miguelProj.sy,
                    hideNamePill = isPromptedMiguel,
                    showMiguelShout = false,
                    miguelShoutText = "",
                )
            }
            activePrompt?.let { target ->
                val proj = projections.interactPrompt
                if (proj != null && proj.visible) {
                    Box(
                        modifier = Modifier
                            .centeredAbove(proj.sx, proj.sy)
                            .shadow(4.dp, RoundedCornerShape(999.dp))
                            .background(IslaColors.DarkPill.copy(alpha = 0.94f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = target.label,
                            fontFamily = FredokaFontFamily,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            lineHeight = 11.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        } else if (state.phase == GamePhase.TOWN_PLAZA) {
            val activePrompt = state.interactTarget?.takeIf {
                state.dialogue == null && !state.phone.isOpen && !state.showHousePanel && !state.showGraphicsPanel
            }
            projections.worldLabels.forEach { tag ->
                if (tag.visible) {
                    Box(
                        modifier = Modifier
                            .centeredAbove(tag.sx, tag.sy)
                            .shadow(3.dp, RoundedCornerShape(999.dp))
                            .background(Color.White.copy(alpha = 0.90f), RoundedCornerShape(999.dp))
                            .border(1.dp, Color(0xFFE0C8AE), RoundedCornerShape(999.dp))
                            .padding(horizontal = 7.dp, vertical = 2.dp),
                    ) {
                        Text(
                            text = tag.id,
                            fontFamily = FredokaFontFamily,
                            fontSize = 8.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = IslaColors.TextPrimary,
                            lineHeight = 10.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
            activePrompt?.let { target ->
                val proj = projections.interactPrompt
                if (proj != null && proj.visible) {
                    Box(
                        modifier = Modifier
                            .centeredAbove(proj.sx, proj.sy)
                            .shadow(4.dp, RoundedCornerShape(999.dp))
                            .background(IslaColors.DarkPill.copy(alpha = 0.94f), RoundedCornerShape(999.dp))
                            .padding(horizontal = 9.dp, vertical = 3.dp),
                    ) {
                        Text(
                            text = target.label,
                            fontFamily = FredokaFontFamily,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = Color.White,
                            lineHeight = 11.sp,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun NpcFloatingTag(
    npc: NpcEntity,
    screenX: Float,
    screenY: Float,
    hideNamePill: Boolean,
    showMiguelShout: Boolean,
    miguelShoutText: String,
) {
    val badge = npc.questBadge
    val verticalGap = if (hideNamePill) 22.dp else 0.dp
    Column(
        modifier = Modifier.centeredAbove(screenX, screenY, gap = verticalGap),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (showMiguelShout) {
            Row(
                modifier = Modifier
                    .shadow(4.dp, RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.95f), RoundedCornerShape(999.dp))
                    .border(1.5.dp, IslaColors.Gold, RoundedCornerShape(999.dp))
                    .padding(horizontal = 7.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(
                    modifier = Modifier
                        .size(13.dp)
                        .background(Color(0xFFEF4444), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("!", fontFamily = FredokaFontFamily, fontSize = 8.5.sp, fontWeight = FontWeight.Bold, color = Color.White, lineHeight = 9.sp)
                }
                Spacer(Modifier.width(3.dp))
                Text(
                    text = miguelShoutText,
                    fontFamily = FredokaFontFamily,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = IslaColors.TextPrimary,
                    lineHeight = 10.sp,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(2.dp))
        } else if (npc.gossipText != null) {
            Box(
                modifier = Modifier
                    .shadow(2.dp, RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.94f), RoundedCornerShape(10.dp))
                    .padding(horizontal = 6.dp, vertical = 1.dp),
            ) {
                Text(
                    text = npc.gossipText,
                    fontFamily = FredokaFontFamily,
                    fontSize = 8.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = IslaColors.TextMuted,
                    lineHeight = 10.sp,
                    maxLines = 1,
                )
            }
            Spacer(Modifier.height(2.dp))
        } else if (badge != QuestBadge.NONE) {
            val badgeBg = when (badge) {
                QuestBadge.AVAILABLE -> IslaColors.Gold
                QuestBadge.PROGRESS -> Color(0xFF64748B)
                QuestBadge.TURN_IN -> IslaColors.Bayanihan
                QuestBadge.NONE -> Color.Transparent
            }
            val symbol = when (badge) {
                QuestBadge.AVAILABLE -> "!"
                QuestBadge.PROGRESS -> "?"
                QuestBadge.TURN_IN -> "✓"
                QuestBadge.NONE -> ""
            }
            Box(
                modifier = Modifier
                    .size(16.dp)
                    .shadow(2.dp, CircleShape)
                    .background(badgeBg, CircleShape)
                    .border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(symbol, fontFamily = FredokaFontFamily, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = Color.White, lineHeight = 9.sp)
            }
            Spacer(Modifier.height(1.dp))
        }

        if (!hideNamePill) {
            Box(
                modifier = Modifier
                    .shadow(2.dp, RoundedCornerShape(999.dp))
                    .background(Color.White.copy(alpha = 0.86f), RoundedCornerShape(999.dp))
                    .padding(horizontal = 6.dp, vertical = 1.5.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = npc.name,
                    fontFamily = FredokaFontFamily,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = IslaColors.TextPrimary,
                    lineHeight = 9.sp,
                    maxLines = 1,
                )
            }
        }
    }
}

/**
 * Touch input surface for fixed isometric camera play:
 * Dynamic floating virtual analog stick hidden until touch-down, spawning at the exact
 * press origin with deadzone + clamped radius, hidden & reset on release/cancel.
 */
@Composable
private fun DynamicControlsOverlay(
    onMove: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val latestOnMove by rememberUpdatedState(onMove)
    val density = LocalDensity.current
    val baseDiameter = 96.dp
    val knobDiameter = 42.dp
    val maxRadiusPx = remember(density) { with(density) { 44.dp.toPx() } }
    val baseHalfPx = remember(density) { with(density) { (baseDiameter / 2f).toPx() } }
    val knobHalfPx = remember(density) { with(density) { (knobDiameter / 2f).toPx() } }
    val deadzoneFrac = 0.14f

    var joyVisible by remember { mutableStateOf(false) }
    var joyOrigin by remember { mutableStateOf(Offset.Zero) }
    var joyKnobOffset by remember { mutableStateOf(Offset.Zero) }

    DisposableEffect(Unit) {
        onDispose {
            joyVisible = false
            joyKnobOffset = Offset.Zero
            latestOnMove(0f, 0f)
        }
    }

    Box(
        modifier = modifier
            .testTag("dynamic_controls_overlay")
            .pointerInput(maxRadiusPx) {
                var movePointerId: PointerId? = null

                fun resetJoystick() {
                    movePointerId = null
                    joyVisible = false
                    joyKnobOffset = Offset.Zero
                    latestOnMove(0f, 0f)
                }

                awaitPointerEventScope {
                    while (true) {
                        val event = awaitPointerEvent()

                        for (change in event.changes) {
                            when {
                                // New finger down (ignore if already consumed by a HUD control above)
                                change.pressed && !change.previousPressed && !change.isConsumed -> {
                                    if (movePointerId == null && change.position.x < size.width * 0.84f) {
                                        movePointerId = change.id
                                        joyOrigin = change.position
                                        joyKnobOffset = Offset.Zero
                                        joyVisible = true
                                        latestOnMove(0f, 0f)
                                        change.consume()
                                    }
                                }

                                // Active movement joystick pointer
                                change.id == movePointerId -> {
                                    if (!change.pressed) {
                                        resetJoystick()
                                        change.consume()
                                    } else {
                                        val delta = change.position - joyOrigin
                                        val dist = hypot(delta.x, delta.y)
                                        val deadzonePx = maxRadiusPx * deadzoneFrac
                                        if (dist > maxRadiusPx && dist > 0f) {
                                            val scale = maxRadiusPx / dist
                                            joyKnobOffset = Offset(delta.x * scale, delta.y * scale)
                                        } else {
                                            joyKnobOffset = delta
                                        }
                                        if (dist <= deadzonePx || dist <= 0f) {
                                            latestOnMove(0f, 0f)
                                        } else {
                                            val normMag = ((dist - deadzonePx) / (maxRadiusPx - deadzonePx))
                                                .coerceIn(0f, 1f)
                                            latestOnMove((delta.x / dist) * normMag, (delta.y / dist) * normMag)
                                        }
                                        change.consume()
                                    }
                                }
                            }
                        }

                        // Safeguard against OS gesture cancellation / dropped pointers
                        if (movePointerId != null && event.changes.none { it.id == movePointerId && it.pressed }) {
                            resetJoystick()
                        }
                    }
                }
            },
    ) {
        if (joyVisible) {
            // Dynamic floating joystick base spawned at exact touch-down coordinates
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (joyOrigin.x - baseHalfPx).roundToInt(),
                            (joyOrigin.y - baseHalfPx).roundToInt(),
                        )
                    }
                    .size(baseDiameter)
                    .background(Color.White.copy(alpha = 0.26f), CircleShape)
                    .border(2.dp, Color.White.copy(alpha = 0.72f), CircleShape)
                    .testTag("virtual_joystick_base"),
            )
            // Dynamic joystick thumb knob clamped to max radius around spawn origin
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            (joyOrigin.x + joyKnobOffset.x - knobHalfPx).roundToInt(),
                            (joyOrigin.y + joyKnobOffset.y - knobHalfPx).roundToInt(),
                        )
                    }
                    .size(knobDiameter)
                    .shadow(4.dp, CircleShape)
                    .background(Color.White.copy(alpha = 0.90f), CircleShape)
                    .border(2.5.dp, IslaColors.Bayanihan, CircleShape)
                    .testTag("virtual_joystick_knob"),
            )
        }
    }
}

private class DioramaViewportHolder {
    @Volatile
    var width: Int = 0

    @Volatile
    var height: Int = 0
}
