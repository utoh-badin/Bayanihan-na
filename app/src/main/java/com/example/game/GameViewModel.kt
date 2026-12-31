package com.example.game

import android.app.Application
import androidx.compose.ui.graphics.Color
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.gl.HouseInteriorMeshes
import com.example.gl.TownPlazaMeshes
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

class GameViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = GameRepository(application)
    val sound = SoundEngine()

    private val _uiState = MutableStateFlow(GameUiState())
    val uiState: StateFlow<GameUiState> = _uiState.asStateFlow()

    @Volatile
    var liveRenderState: GameUiState = GameUiState()
        private set

    private var lastUiEmitNs = 0L

    private var joystickX = 0f
    private var joystickY = 0f
    private var stepTimer = 0f
    private var toastToken = 0
    private var bumpToken = 0
    private var gossipTimer = 3.5f
    private var roamGuardCooldown = 0f
    private var lastBandState = "normal"
    private var colOutX = 0f
    private var colOutZ = 0f

    companion object {
        private val GOSSIP_LOW = arrayOf("...", "!?", "tsk", "hmph")
        private val GOSSIP_HIGH = arrayOf("♪", "♥", "yay!")
    }

    private inline fun emitState(transform: (GameUiState) -> GameUiState) {
        val next = transform(liveRenderState)
        liveRenderState = next
        _uiState.value = next
        lastUiEmitNs = System.nanoTime()
    }

    init {
        val saved = repository.load()
        sound.muted = saved.muted
        emitState {
            it.copy(
                playerName = saved.playerName,
                playerGender = saved.playerGender,
                playerPresetId = saved.playerPresetId,
                homeTheme = saved.homeTheme,
                theme = saved.homeTheme,
                mangoes = saved.mangoes,
                coins = saved.coins,
                trashCleaned = saved.trashCleaned,
                discoveredFishIds = saved.discoveredFishIds,
                muted = saved.muted,
                graphicsQuality = saved.graphicsQuality,
                fxaaEnabled = saved.fxaaEnabled,
                tiltShiftEnabled = saved.tiltShiftEnabled,
                autoResolutionEnabled = saved.autoResolutionEnabled,
                resolutionScalePct = saved.resolutionScalePct,
                realtimeShadowsEnabled = saved.realtimeShadowsEnabled,
                planarShadowsEnabled = saved.planarShadowsEnabled,
                globalIlluminationEnabled = saved.globalIlluminationEnabled,
                cloudShadowsEnabled = saved.cloudShadowsEnabled,
                surfaceDetailEnabled = saved.surfaceDetailEnabled,
                characterGlossyPct = saved.characterGlossyPct,
                vehicleGlossyPct = saved.vehicleGlossyPct,
                glassOpacityPct = saved.glassOpacityPct,
                cloudShadowIntensityPct = saved.cloudShadowIntensityPct,
                cloudShadowScalePct = saved.cloudShadowScalePct,
                cloudShadowSpeedPct = saved.cloudShadowSpeedPct,
                resolutionScaleMode = saved.resolutionScaleMode,
                barangayMeters = saved.meters,
                bayanihan = saved.meters[saved.homeTheme] ?: 50,
                playerHouse = saved.house,
                punlaCount = saved.punlaCount,
                gulayCount = saved.gulayCount,
                onboarding = OnboardingState(
                    debriefDone = saved.debriefDone,
                    questDone = saved.questDone,
                ),
                phone = PhoneState(
                    gifted = saved.phoneGifted,
                    iconVisible = saved.phoneIconVisible,
                    callState = saved.phoneCallState,
                    freeRoamTimerSec = saved.freeRoamTimerSec,
                    bogartQuestStatus = saved.bogartQuestStatus,
                    bogartPlanted = saved.bogartPlanted,
                    bogartHarvested = saved.bogartHarvested,
                    bogartAmbagDone = saved.bogartAmbagDone,
                    unlockedMemories = saved.unlockedMemories,
                ),
                world = WorldBuilder.buildWorld(saved.homeTheme, saved.homeTheme),
                vehicles = WorldBuilder.initialVehicles(),
            )
        }
        rebuildInitialThreadsIfNeeded()
        startIntroDialogue()
        startGameLoop()
    }

    private fun startGameLoop() {
        viewModelScope.launch {
            var lastTime = System.nanoTime()
            while (true) {
                val frameDelayMs = when (liveRenderState.phase) {
                    GamePhase.PLAY, GamePhase.HOUSE_INTERIOR, GamePhase.TOWN_PLAZA -> 16L
                    GamePhase.TRANSITION, GamePhase.TOWN_SPOKE -> 32L
                    GamePhase.INTRO, GamePhase.CREATOR -> 16L
                }
                delay(frameDelayMs)
                val now = System.nanoTime()
                val dt = ((now - lastTime) / 1_000_000_000f).coerceIn(0.004f, 0.06f)
                lastTime = now
                tick(dt, now)
            }
        }
    }

    private fun tick(dt: Float, nowNs: Long = System.nanoTime()) {
        val cur = liveRenderState
        val emitted = _uiState.value
        val nextElapsed = cur.elapsedTime + dt

        // Passing vehicles keep the world alive in all phases
        val updatedVehicles = if (cur.vehicles.isEmpty()) {
            cur.vehicles
        } else {
            ArrayList<PassingVehicle>(cur.vehicles.size).apply {
                for (i in 0 until cur.vehicles.size) {
                    val v = cur.vehicles[i]
                    var nx = v.x + v.speed * dt
                    if (nx > 46f) nx = -46f
                    if (nx < -46f) nx = 46f
                    add(v.copy(x = nx))
                }
            }
        }

        // Update particles (zero allocation when no particles are active)
        val updatedParticles = if (cur.particles.isEmpty()) {
            cur.particles
        } else {
            ArrayList<BurstParticle>(cur.particles.size).apply {
                for (i in 0 until cur.particles.size) {
                    val p = cur.particles[i]
                    val nl = p.life - dt
                    if (nl > 0f) {
                        add(
                            p.copy(
                                x = p.x + p.vx * dt,
                                y = p.y + p.vy * dt,
                                z = p.z + p.vz * dt,
                                vy = p.vy - 9.8f * dt,
                                life = nl,
                            )
                        )
                    }
                }
            }
        }

        if (cur.phase == GamePhase.INTRO || cur.phase == GamePhase.CREATOR) {
            val nextHop = (cur.playerHopTimer - dt).coerceAtLeast(0f)
            val nextExpr = if (cur.playerHopTimer > 0f && nextHop <= 0f && cur.playerExpression == Expression.JOY) {
                Expression.HAPPY
            } else {
                cur.playerExpression
            }
            val nextState = cur.copy(
                elapsedTime = nextElapsed,
                introJeepX = sin(nextElapsed * 0.45f) * 0.25f,
                introBounce = sin(nextElapsed * 14f) * 0.045f,
                playerHopTimer = nextHop,
                playerExpression = nextExpr,
                vehicles = updatedVehicles,
                particles = updatedParticles,
            )
            liveRenderState = nextState
            if (nextExpr != emitted.playerExpression ||
                nextState.phase != emitted.phase ||
                (nextState.playerHopTimer == 0f && emitted.playerHopTimer > 0f) ||
                nowNs - lastUiEmitNs >= 250_000_000L
            ) {
                _uiState.value = nextState
                lastUiEmitNs = nowNs
            }
            return
        }

        if (cur.phase == GamePhase.HOUSE_INTERIOR) {
            tickHouseInterior(cur, dt, nextElapsed, nowNs)
            return
        }

        if (cur.phase == GamePhase.TOWN_PLAZA) {
            tickTownPlaza(cur, dt, nextElapsed, nowNs)
            return
        }

        if (cur.phase != GamePhase.PLAY || cur.world == null) {
            val nextState = cur.copy(
                elapsedTime = nextElapsed,
                vehicles = updatedVehicles,
                particles = updatedParticles,
            )
            liveRenderState = nextState
            if (nowNs - lastUiEmitNs >= 100_000_000L) {
                _uiState.value = nextState
                lastUiEmitNs = nowNs
            }
            return
        }

        // Ticking barangay clock (1 real sec = 1 game min)
        val nextClock = (cur.clockMinutes + dt * 1.0f) % (24f * 60f)

        // Player movement (blocked when dialogue, phone, morning cutscene, phone callback, catch reveal, journal, house panel, graphics panel, edit mode, or fishing is active)
        val cutsceneLocked = cur.onboarding.morningCutsceneStep in setOf("walking_out", "shout", "miguel_approach") ||
            cur.onboarding.phoneGiftCutsceneStep == "call_back"
        val inputLocked = cutsceneLocked || cur.dialogue != null || cur.phone.isOpen || cur.catchReveal != null || cur.showJournal || cur.showHousePanel || cur.showGraphicsPanel || cur.playerHouse.editMode || cur.fishing != null
        var px = cur.playerX
        var pz = cur.playerZ
        var pFacing = cur.playerFacing
        var pMoving = false
        var pWalk = cur.playerWalkCycle
        val walkTarget: Pair<Float, Float>? = null

        if (cur.onboarding.morningCutsceneStep == "walking_out") {
            // Walk straight FORWARD out of the front doorway, down the steps, and past the yard fence before Miguel calls out!
            val (yardOutX, yardOutZ) = cur.playerHouse.porchWorldPos(houseYardClearDist(cur.playerHouse))
            val dx = yardOutX - px
            val dz = yardOutZ - pz
            val dist = hypot(dx, dz)
            if (dist > 0.12f) {
                val spd = 2.6f * dt
                px += (dx / dist) * minOf(spd, dist)
                pz += (dz / dist) * minOf(spd, dist)
                pFacing = atan2(dx, dz)
                pMoving = true
                pWalk += dt * 10.0f
            }
        } else if (!inputLocked) {
            val moveX = joystickX
            val moveZ = joystickY
            val mag = hypot(moveX, moveZ)
            if (mag > 0.12f) {
                val clamped = mag.coerceAtMost(1f)
                val nx = moveX / mag
                val nz = moveZ / mag
                val speed = 6.2f * clamped
                val candX = (px + nx * speed * dt).coerceIn(WorldBuilder.WORLD_MIN_X, WorldBuilder.WORLD_MAX_X)
                val candZ = (pz + nz * speed * dt).coerceIn(WorldBuilder.WORLD_MIN_Z, WorldBuilder.WORLD_MAX_Z)
                resolveCollisions(cur.world, candX, candZ, px, pz)
                px = colOutX
                pz = colOutZ
                pFacing = atan2(nx, nz)
                pMoving = true
                pWalk += dt * 11f * clamped
                stepTimer -= dt
                if (stepTimer <= 0f) {
                    stepTimer = 0.34f
                    sound.step()
                }
            }
        }

        val pHop = (cur.playerHopTimer - dt).coerceAtLeast(0f)
        val pExpr = if (cur.playerHopTimer <= 0f && cur.playerExpression == Expression.JOY && cur.catchReveal == null) {
            Expression.HAPPY
        } else {
            cur.playerExpression
        }

        // Update fishing mini-game state machine
        var nextFishing = cur.fishing
        if (nextFishing != null) {
            nextFishing = tickFishing(nextFishing, dt)
        }

        // Update world items (respawns + swimming fish — reuse untouched items)
        var itemsChanged = false
        val oldItems = cur.world.items
        val updatedItems = ArrayList<WorldItem>(oldItems.size)
        for (i in 0 until oldItems.size) {
            val item = oldItems[i]
            val nextItem = if (!item.active) {
                itemsChanged = true
                val nr = item.respawnTimer - dt
                if (nr <= 0f) {
                    item.copy(active = true, respawnTimer = 0f, x = item.baseX, z = item.baseZ, fleeing = false)
                } else {
                    item.copy(respawnTimer = nr)
                }
            } else if (item.kind == ItemKind.FISH_SPOT) {
                itemsChanged = true
                if (item.fleeing) {
                    val ft = item.fleeTimer - dt
                    if (ft <= 0f) {
                        item.copy(active = false, fleeing = false, fleeTimer = 0f, respawnTimer = 9f)
                    } else {
                        item.copy(x = item.x + item.fleeVx * dt, z = item.z + item.fleeVz * dt, fleeTimer = ft)
                    }
                } else {
                    val ph = item.swimPhase + dt * 0.9f
                    item.copy(
                        swimPhase = ph,
                        x = item.baseX + sin(ph) * 0.85f,
                        z = item.baseZ + cos(ph * 0.7f) * 0.45f,
                    )
                }
            } else {
                item
            }
            updatedItems.add(nextItem)
        }

        // Update NPCs (animations, quest badges, gossip bubbles — reuse unchanged NPC instances)
        gossipTimer -= dt
        val triggerGossip = gossipTimer <= 0f
        if (triggerGossip) gossipTimer = 4.2f
        var npcsChanged = false
        var miguelEnteredHouseNow = false
        val oldNpcs = cur.world.npcs
        val updatedNpcs = ArrayList<NpcEntity>(oldNpcs.size)
        for (i in 0 until oldNpcs.size) {
            val npc = oldNpcs[i]
            val qBadge = computeNpcBadge(npc.id, cur)
            var gText = npc.gossipText
            var gAlpha = (npc.gossipAlpha - dt * 0.45f).coerceAtLeast(0f)
            if (triggerGossip && npc.id != NpcId.MIGUEL && cur.bayanihan <= 35 && Random.nextFloat() < 0.6f) {
                gText = GOSSIP_LOW[Random.nextInt(GOSSIP_LOW.size)]
                gAlpha = 1.2f
            } else if (triggerGossip && npc.id != NpcId.MIGUEL && cur.bayanihan >= 75 && Random.nextFloat() < 0.4f) {
                gText = GOSSIP_HIGH[Random.nextInt(GOSSIP_HIGH.size)]
                gAlpha = 1.0f
            }
            val nextHop = (npc.hopTimer - dt).coerceAtLeast(0f)
            val nextShake = (npc.shakeTimer - dt).coerceAtLeast(0f)
            val nextTalk = (npc.talkTimer - dt).coerceAtLeast(0f)
            val nextGText = if (gAlpha > 0f) gText else null
            var nextX = npc.x
            var nextZ = npc.z
            var nextFacing = npc.facing
            var nextMoving = false
            var nextWalk = npc.walkCycle
            var nextHidden = npc.hidden

            // Pinsan Miguel live companion / escort / morning cutscene / walk-inside-house AI!
            if (npc.id == NpcId.MIGUEL && !cur.isVisitor && !nextHidden) {
                val obCur = cur.onboarding
                when {
                    obCur.morningCutsceneStep == "miguel_approach" -> {
                        val dx = px - nextX
                        val dz = pz - nextZ
                        val dist = hypot(dx, dz)
                        if (dist > 1.85f) {
                            val step = minOf(4.4f * dt, dist - 1.85f)
                            nextX += (dx / dist) * step
                            nextZ += (dz / dist) * step
                            nextFacing = atan2(dx, dz)
                            nextMoving = true
                            nextWalk += dt * 11.5f
                        } else {
                            nextFacing = atan2(dx, dz)
                        }
                    }
                    obCur.cousinStage == "escort_house" -> {
                        val (hx, hz) = cur.playerHouse.porchWorldPos(2.7f)
                        val dx = hx - nextX
                        val dz = hz - nextZ
                        val distToHouse = hypot(dx, dz)
                        val distToPlayer = hypot(px - nextX, pz - nextZ)
                        // Walk gently toward Bahay ni Pinsan, pausing smoothly if player falls too far behind!
                        if (distToHouse > 0.65f && distToPlayer < 7.8f) {
                            val step = minOf(3.45f * dt, distToHouse - 0.35f)
                            nextX += (dx / distToHouse) * step
                            nextZ += (dz / distToHouse) * step
                            nextFacing = atan2(dx, dz)
                            nextMoving = true
                            nextWalk += dt * 10.5f
                        } else {
                            nextFacing = atan2(px - nextX, pz - nextZ)
                        }
                    }
                    obCur.miguelGoingHome -> {
                        // Walk smoothly to Bahay ni Pinsan's open front gate, then UP the porch steps and INSIDE the door!
                        val house = cur.playerHouse
                        val (gateX, gateZ) = house.porchWorldPos(houseYardClearDist(house))
                        val (doorX, doorZ) = house.porchWorldPos(1.52f)
                        val distToDoor = hypot(doorX - nextX, doorZ - nextZ)
                        val rad = Math.toRadians(house.yawDeg.toDouble())
                        val lx = (nextX - house.x) * cos(rad).toFloat() - (nextZ - house.z) * sin(rad).toFloat()
                        val lz = (nextX - house.x) * sin(rad).toFloat() + (nextZ - house.z) * cos(rad).toFloat()
                        val alignedWithGate = kotlin.math.abs(lx) < 1.15f && lz >= 1.4f
                        val goalX = if (alignedWithGate) doorX else gateX
                        val goalZ = if (alignedWithGate) doorZ else gateZ
                        val dx = goalX - nextX
                        val dz = goalZ - nextZ
                        val dist = hypot(dx, dz)
                        if (distToDoor <= 0.38f) {
                            // Reached the doorway -> genuinely enters inside the house!
                            nextX = doorX
                            nextZ = doorZ
                            nextMoving = false
                            nextHidden = true
                            miguelEnteredHouseNow = true
                        } else if (dist > 0.05f) {
                            val step = minOf(3.35f * dt, dist)
                            nextX += (dx / dist) * step
                            nextZ += (dz / dist) * step
                            nextFacing = atan2(dx, dz)
                            nextMoving = true
                            nextWalk += dt * 10.2f
                        }
                    }
                    obCur.cousinStage == "greeting" || obCur.cousinStage == "meet_folks" -> {
                        // Accompany player side-by-side during the barangay introductions!
                        val followTargetX = px - sin(pFacing) * 1.4f + cos(pFacing) * 1.35f
                        val followTargetZ = pz - cos(pFacing) * 1.4f - sin(pFacing) * 1.35f
                        val dx = followTargetX - nextX
                        val dz = followTargetZ - nextZ
                        val dist = hypot(dx, dz)
                        if (dist > 0.55f) {
                            val spd = if (dist > 3.5f) 5.8f else 4.2f
                            val step = minOf(spd * dt, dist - 0.25f)
                            nextX += (dx / dist) * step
                            nextZ += (dz / dist) * step
                            nextFacing = atan2(dx, dz)
                            nextMoving = true
                            nextWalk += dt * 11f
                        }
                    }
                }
            }

            if (nextHop == npc.hopTimer &&
                nextShake == npc.shakeTimer &&
                nextTalk == npc.talkTimer &&
                qBadge == npc.questBadge &&
                nextGText == npc.gossipText &&
                gAlpha == npc.gossipAlpha &&
                nextX == npc.x &&
                nextZ == npc.z &&
                nextMoving == npc.isMoving &&
                nextWalk == npc.walkCycle &&
                nextHidden == npc.hidden
            ) {
                updatedNpcs.add(npc)
            } else {
                npcsChanged = true
                updatedNpcs.add(
                    npc.copy(
                        x = nextX,
                        z = nextZ,
                        facing = nextFacing,
                        isMoving = nextMoving,
                        walkCycle = nextWalk,
                        hidden = nextHidden,
                        hopTimer = nextHop,
                        shakeTimer = nextShake,
                        talkTimer = nextTalk,
                        questBadge = qBadge,
                        gossipText = nextGText,
                        gossipAlpha = gAlpha,
                    )
                )
            }
        }

        val updatedWorld = if (itemsChanged || npcsChanged) {
            cur.world.copy(
                items = if (itemsChanged) updatedItems else oldItems,
                npcs = if (npcsChanged) updatedNpcs else oldNpcs,
            )
        } else {
            cur.world
        }

        // Eksena 2 roam guard: allow visiting Aling Bebang, Kapitan Cardo & farmer Kuya Bogart at Taniman
        roamGuardCooldown = (roamGuardCooldown - dt).coerceAtLeast(0f)
        val ob = cur.onboarding
        var triggeredRoamGuard = false
        if (!cur.isVisitor && !inputLocked && (ob.cousinStage == "greeting" || ob.cousinStage == "meet_folks") && ob.metNpcs.size < 3) {
            val outOfTour = px < -32.8f || px > 11.5f || pz < -14.2f || pz > 10.6f
            if (outOfTour) {
                px = px.coerceIn(-31.8f, 10.2f)
                pz = pz.coerceIn(-12.6f, 9.6f)
                pMoving = false
                if (roamGuardCooldown <= 0f) {
                    roamGuardCooldown = 1.6f
                    triggeredRoamGuard = true
                }
            }
        }

        val interactTarget = if (inputLocked) null else findBestInteractTarget(updatedWorld, px, pz, cur)
        val zoneName = WorldBuilder.detectZoneName(cur.theme, px, pz)

        // Smooth camera follow (frame slightly toward Miguel during morning shout/approach OR phone callback beat)
        val cutsceneFocus = cur.onboarding.morningCutsceneStep == "shout" ||
            cur.onboarding.morningCutsceneStep == "miguel_approach" ||
            cur.onboarding.phoneGiftCutsceneStep == "call_back"
        val miguelCutscene = if (cutsceneFocus) updatedNpcs.firstOrNull { it.id == NpcId.MIGUEL && !it.hidden } else null
        val targetCamX = if (miguelCutscene != null) px + (miguelCutscene.x - px) * 0.36f else px
        val targetCamZ = (if (miguelCutscene != null) pz + (miguelCutscene.z - pz) * 0.36f else pz) + 1.2f
        val camLerp = (dt * (if (cutsceneFocus) 3.4f else 5.2f)).coerceAtMost(1f)
        val camX = cur.camX + (targetCamX - cur.camX) * camLerp
        val camZ = cur.camZ + (targetCamZ - cur.camZ) * camLerp

        // Free-roam 1-minute phone call timer + Taniman crop growth timer
        var nextPhone = cur.phone
        var triggerPocketRing = false
        if (!cur.isVisitor && !inputLocked && cur.phone.gifted && cur.phone.callState == PhoneCallState.WAITING) {
            val nextTimer = cur.phone.freeRoamTimerSec + dt
            if (nextTimer >= 60f) {
                triggerPocketRing = true
                nextPhone = buildPocketRingPhoneState(nextPhone, cur.formattedTime)
            } else {
                nextPhone = nextPhone.copy(freeRoamTimerSec = nextTimer)
            }
        }
        if (nextPhone.bogartPlanted && !nextPhone.bogartHarvested && nextPhone.bogartCropGrowthSec < 6f) {
            nextPhone = nextPhone.copy(bogartCropGrowthSec = (nextPhone.bogartCropGrowthSec + dt).coerceAtMost(6f))
        }

        val nextOnboarding = if (miguelEnteredHouseNow) {
            cur.onboarding.copy(miguelGoingHome = false)
        } else {
            cur.onboarding
        }

        val nextState = cur.copy(
            elapsedTime = nextElapsed,
            clockMinutes = nextClock,
            playerX = px,
            playerZ = pz,
            playerFacing = pFacing,
            playerMoving = pMoving,
            playerWalkCycle = pWalk,
            playerHopTimer = pHop,
            playerExpression = pExpr,
            targetWalkPos = walkTarget,
            zoneName = zoneName,
            onboarding = nextOnboarding,
            world = updatedWorld,
            phone = nextPhone,
            vehicles = updatedVehicles,
            particles = updatedParticles,
            interactTarget = interactTarget,
            fishing = nextFishing,
            camX = camX,
            camZ = camZ,
        )
        liveRenderState = nextState

        val npcUiChanged = updatedNpcs.indices.any { i ->
            val a = updatedNpcs[i]
            val b = emitted.world?.npcs?.getOrNull(i)
            b == null || a.questBadge != b.questBadge || a.gossipText != b.gossipText || a.hidden != b.hidden
        }
        val discreteUiChanged = nextState.interactTarget != emitted.interactTarget ||
            nextState.zoneName != emitted.zoneName ||
            nextState.playerExpression != emitted.playerExpression ||
            nextState.clockMinutes.toInt() != emitted.clockMinutes.toInt() ||
            nextState.fishing?.stage != emitted.fishing?.stage ||
            nextState.fishing?.statusText != emitted.fishing?.statusText ||
            nextState.fishing?.actionLabel != emitted.fishing?.actionLabel ||
            nextState.phone.iconVisible != emitted.phone.iconVisible ||
            nextState.phone.unlockCalloutVisible != emitted.phone.unlockCalloutVisible ||
            nextState.phone.callState != emitted.phone.callState ||
            npcUiChanged
        val activeUiMoving = pMoving ||
            nextFishing != null ||
            kotlin.math.abs(nextState.playerX - emitted.playerX) >= 0.02f ||
            kotlin.math.abs(nextState.playerZ - emitted.playerZ) >= 0.02f

        if (discreteUiChanged ||
            (activeUiMoving && nowNs - lastUiEmitNs >= 32_000_000L) ||
            (nowNs - lastUiEmitNs >= 250_000_000L)
        ) {
            _uiState.value = nextState
            lastUiEmitNs = nowNs
        }
        if (miguelEnteredHouseNow) {
            val (dx, dz) = cur.playerHouse.porchWorldPos(1.52f)
            sound.click()
            spawnBurst(dx, 1.0f, dz, Color(0xFFFFF3B0), 8)
            showToast("Pumasok na si Pinsan Miguel sa bahay.")
        }
        if (triggeredRoamGuard) {
            bumpNpc(NpcId.MIGUEL, hop = true, talk = true)
            showDialogue(
                DialogueState(
                    speaker = "Pinsan Miguel · Cousin",
                    badgeColor = Color(0xFF0EA5A5),
                    text = "Hoy, ${cur.playerName}! Saan ka pupunta?! Dito muna—magpakilala ka muna kina Aling Bebang, Kapitan Cardo, at Kuya Bogart bago ka mag-gala!",
                    choices = listOf(DialogueChoice("Sige, balik ako!", style = ChoiceStyle.PRIMARY) { closeDialogue() }),
                )
            )
        }
        if (triggerPocketRing) {
            sound.phoneRing()
            emitState { it.copy(phone = nextPhone) }
            showToast("Bzzzt—ring! Uy, tumatawag si Pinsan! Silipin mo yung phone sa gilid.")
            persist()
        }
    }

    private fun tickFishing(f: FishingState, dt: Float): FishingState {
        var timer = f.timer + dt
        val jerk = (f.jerkTimer - dt).coerceAtLeast(0f)
        return when (f.stage) {
            FishingStage.CAST -> {
                if (timer >= 0.48f) {
                    sound.splash()
                    spawnBurst(f.castX, 0.2f, f.castZ, Color(0xFFE0F2FE), 7)
                    f.copy(stage = FishingStage.WAIT, timer = 0f, statusText = "Abang lang...", actionLabel = "Maghintay...", jerkTimer = jerk)
                } else {
                    f.copy(timer = timer, jerkTimer = jerk)
                }
            }
            FishingStage.WAIT -> {
                if (timer >= f.waitDuration) {
                    sound.bite()
                    spawnBurst(f.castX, 0.25f, f.castZ, Color(0xFFFDE047), 9)
                    f.copy(stage = FishingStage.BITE, timer = 0f, statusText = "MAY KAGAT! (!)", actionLabel = "HILA NGAYON!", jerkTimer = 0.25f)
                } else {
                    f.copy(timer = timer, jerkTimer = jerk)
                }
            }
            FishingStage.BITE -> {
                if (timer >= 1.8f) {
                    endFishing(false, "Nakatakas! Na-late ka sa kagat.")
                    f
                } else {
                    f.copy(timer = timer, jerkTimer = jerk)
                }
            }
            FishingStage.REEL -> {
                var pos = f.markerPos + f.markerDir * f.markerSpeed * dt
                var dir = f.markerDir
                if (pos >= 1f) {
                    pos = 1f
                    dir = -1f
                } else if (pos <= 0f) {
                    pos = 0f
                    dir = 1f
                }
                f.copy(timer = timer, markerPos = pos, markerDir = dir, jerkTimer = jerk)
            }
        }
    }

    private fun resolveCollisions(
        world: BarangayWorld,
        candX: Float,
        candZ: Float,
        prevX: Float,
        prevZ: Float,
    ) {
        var rx = candX
        var rz = candZ

        // Invisible highway traffic guard: blocks stepping past parked jeepney loading bay into oncoming lanes
        if (rz < WorldBuilder.ROAD_GUARD_Z) {
            rz = WorldBuilder.ROAD_GUARD_Z
        }

        // Roadside wooden fence invisible guard outside the Paradahan bay opening (-10.8..10.8)
        if (rz < -13.6f && (rx < -10.8f || rx > 10.8f)) {
            rz = prevZ.coerceAtLeast(-13.5f)
        }

        // Water zones (allow crossing wide river over any WOODEN_BRIDGE and keep south bank walkable)
        var onBridge = false
        var bridgeX = 0f
        for (i in 0 until world.buildings.size) {
            val b = world.buildings[i]
            if (b.kind == BuildingKind.WOODEN_BRIDGE &&
                kotlin.math.abs(rx - b.x) <= WorldBuilder.BRIDGE_HALF_WIDTH &&
                kotlin.math.abs(rz - b.z) <= 5.4f
            ) {
                onBridge = true
                bridgeX = b.x
                break
            }
        }
        if (!onBridge) {
            for (i in 0 until world.waterZones.size) {
                val wz = world.waterZones[i]
                if (rx in wz.minX..wz.maxX && rz in wz.minZ..wz.maxZ) {
                    var wasOnBridge = false
                    for (j in 0 until world.buildings.size) {
                        val b = world.buildings[j]
                        if (b.kind == BuildingKind.WOODEN_BRIDGE &&
                            kotlin.math.abs(prevX - b.x) <= WorldBuilder.BRIDGE_HALF_WIDTH &&
                            kotlin.math.abs(prevZ - b.z) <= 5.4f
                        ) {
                            wasOnBridge = true
                            bridgeX = b.x
                            break
                        }
                    }
                    if (wasOnBridge && prevZ in wz.minZ..wz.maxZ) {
                        rx = prevX.coerceIn(bridgeX - WorldBuilder.BRIDGE_HALF_WIDTH + 0.1f, bridgeX + WorldBuilder.BRIDGE_HALF_WIDTH - 0.1f)
                    } else if (prevZ > (wz.minZ + wz.maxZ) * 0.5f) {
                        rz = prevZ.coerceAtLeast(wz.maxZ + 0.1f)
                    } else {
                        rz = prevZ.coerceAtMost(wz.minZ - 0.1f)
                    }
                }
            }
        }

        // Static building AABB collisions synced accurately to each structure's real roof/wall footprint
        val playerPad = 0.50f
        for (i in 0 until world.buildings.size) {
            val b = world.buildings[i]
            if (!b.collidable) continue
            val halfW: Float
            val halfD: Float
            when (b.kind) {
                BuildingKind.BAHAY_KUBO -> { halfW = 1.90f * b.scale; halfD = 1.70f * b.scale }
                BuildingKind.SARI_SARI -> { halfW = 2.15f * b.scale; halfD = 2.10f * b.scale }
                BuildingKind.CONCRETE_HOUSE -> { halfW = 2.15f * b.scale; halfD = 1.85f * b.scale }
                BuildingKind.BARANGAY_HALL -> { halfW = 3.35f * b.scale; halfD = 2.65f * b.scale }
                BuildingKind.MINI_STALL -> { halfW = 1.35f * b.scale; halfD = 1.05f * b.scale }
                BuildingKind.FISHBALL_CART -> { halfW = 1.05f * b.scale; halfD = 0.85f * b.scale }
                BuildingKind.BENCH -> { halfW = 1.15f * b.scale; halfD = 0.58f * b.scale }
                else -> { halfW = b.radius; halfD = b.radius }
            }
            val ex = halfW + playerPad
            val ez = halfD + playerPad
            val dx = rx - b.x
            val dz = rz - b.z
            if (kotlin.math.abs(dx) < ex && kotlin.math.abs(dz) < ez) {
                val penX = ex - kotlin.math.abs(dx)
                val penZ = ez - kotlin.math.abs(dz)
                if (penX < penZ) {
                    rx = b.x + if (dx >= 0f) ex else -ex
                } else {
                    rz = b.z + if (dz >= 0f) ez else -ez
                }
            }
        }

        // Rotatable player concrete house OBB collision (skipped while repositioning in Edit Placement mode)
        val ph = liveRenderState.playerHouse
        if (!ph.editMode) {
            val rad = Math.toRadians(ph.yawDeg.toDouble())
            val c = cos(rad).toFloat()
            val s = sin(rad).toFloat()
            val dx = rx - ph.x
            val dz = rz - ph.z
            // Transform candidate point into house's local rotated frame
            val lx = dx * c - dz * s
            val lz = dx * s + dz * c
            val ex = ph.obbHalfW + playerPad
            val ez = ph.obbHalfD + playerPad
            if (kotlin.math.abs(lx) < ex && kotlin.math.abs(lz) < ez) {
                val penX = ex - kotlin.math.abs(lx)
                val penZ = ez - kotlin.math.abs(lz)
                val outLx: Float
                val outLz: Float
                if (penX < penZ) {
                    outLx = if (lx >= 0f) ex else -ex
                    outLz = lz
                } else {
                    outLx = lx
                    outLz = if (lz >= 0f) ez else -ez
                }
                // Rotate resolved point back into world space
                rx = ph.x + outLx * c + outLz * s
                rz = ph.z - outLx * s + outLz * c
            }
        }

        // NPC collisions (soft bump)
        for (i in 0 until world.npcs.size) {
            val npc = world.npcs[i]
            if (npc.hidden) continue
            val dx = rx - npc.x
            val dz = rz - npc.z
            val d = hypot(dx, dz)
            if (d < 0.9f && d > 0.001f) {
                rx = npc.x + (dx / d) * 0.9f
                rz = npc.z + (dz / d) * 0.9f
            }
        }
        colOutX = rx.coerceIn(WorldBuilder.WORLD_MIN_X, WorldBuilder.WORLD_MAX_X)
        colOutZ = rz.coerceIn(WorldBuilder.WORLD_MIN_Z, WorldBuilder.WORLD_MAX_Z)
    }

    private fun findBestInteractTarget(world: BarangayWorld, px: Float, pz: Float, state: GameUiState): InteractTarget? {
        var best: InteractTarget? = null
        var bestDist = Float.MAX_VALUE

        // Bahay ni Pinsan Miguel front porch interaction (always accessible on home barangay!)
        if (!state.isVisitor && !state.playerHouse.editMode) {
            val (pxPorch, pzPorch) = state.playerHouse.porchWorldPos(2.65f)
            val d = hypot(pxPorch - px, pzPorch - pz)
            val dCenter = hypot(state.playerHouse.x - px, state.playerHouse.z - pz)
            if ((d < 3.6f || dCenter < state.playerHouse.collisionRadius + 2.2f) && d < bestDist) {
                bestDist = d
                best = InteractTarget(
                    kind = "house",
                    id = "bahay_ni_pinsan",
                    label = if (state.onboarding.cousinStage == "escort_house") "Pasok · Bahay ni Pinsan" else "Bahay ni Pinsan",
                    x = pxPorch,
                    z = pzPorch,
                    worldY = 2.4f,
                )
            }
        }

        // Taniman garden plot interaction (plant/water/harvest fresh gulay!)
        if (!state.isVisitor && (state.phone.bogartQuestStatus == QuestStatus.ACTIVE || state.phone.bogartQuestStatus == QuestStatus.COMPLETED || state.punlaCount > 0)) {
            val dGarden = hypot(-31.2f - px, 6.2f - pz)
            if (dGarden < 3.6f && dGarden < bestDist) {
                val label = when {
                    !state.phone.bogartPlanted -> "Magtanim ng Punla"
                    state.phone.bogartCropGrowthSec < 6f -> "Diligan · ${((state.phone.bogartCropGrowthSec / 6f) * 100f).toInt()}%"
                    else -> "Mag-ani ng Gulay"
                }
                bestDist = dGarden
                best = InteractTarget("taniman", "taniman_plot", label, -31.2f, 6.2f, 1.4f)
            }
        }

        // Items
        for (it in world.items) {
            if (!it.active) continue
            val maxDist = if (it.kind == ItemKind.FISH_SPOT) 5.8f else 2.8f
            val d = hypot(it.x - px, it.z - pz)
            if (d < maxDist && d < bestDist) {
                bestDist = d
                best = InteractTarget(
                    kind = when (it.kind) {
                        ItemKind.MANGO -> "mango"
                        ItemKind.TRASH -> "trash"
                        ItemKind.FISH_SPOT -> "fish"
                    },
                    id = it.id,
                    label = when (it.kind) {
                        ItemKind.MANGO -> "Pitas Mangga"
                        ItemKind.TRASH -> "Pulot Kalat"
                        ItemKind.FISH_SPOT -> "Mangisda!"
                    },
                    x = it.x,
                    z = it.z,
                    worldY = 1.0f,
                )
            }
        }

        // NPCs
        for (npc in world.npcs) {
            if (npc.hidden) continue
            val d = hypot(npc.x - px, npc.z - pz)
            if (d < 3.1f && d < bestDist) {
                bestDist = d
                best = InteractTarget("npc", npc.id.name, "Usap · ${npc.name.split(' ').last()}", npc.x, npc.z, 2.2f)
            }
        }

        // Parked Jeepneys
        for (j in world.parkedJeeps) {
            val d = hypot(j.x - px, j.z - pz)
            if (d < 3.4f && d < bestDist) {
                bestDist = d
                best = InteractTarget("jeep", j.key.id, if (j.isCurrent) j.key.shortLabel else "Sakay · ${j.key.shortLabel}", j.x, j.z, 2.4f)
            }
        }

        return best
    }

    private fun playerHome(world: BarangayWorld): WorldBuilding? =
        world.buildings.firstOrNull { it.kind == BuildingKind.BAHAY_KUBO && it.x < 0f }
            ?: world.buildings.firstOrNull { it.kind == BuildingKind.BAHAY_KUBO }

    private fun computeNpcBadge(npcId: NpcId, state: GameUiState): QuestBadge {
        if (state.isVisitor) return QuestBadge.NONE
        val ob = state.onboarding
        return when (npcId) {
            NpcId.MIGUEL -> when {
                ob.cousinStage == "greeting" || ob.cousinStage == "escort_house" -> QuestBadge.AVAILABLE
                ob.debriefPending && !ob.debriefDone -> QuestBadge.TURN_IN
                else -> QuestBadge.NONE
            }
            NpcId.BEBANG -> when {
                ob.cousinStage != "done" && !ob.metNpcs.contains(NpcId.BEBANG) -> QuestBadge.AVAILABLE
                ob.cousinStage == "done" && !ob.subBebangDone && state.trashCleaned >= 3 -> QuestBadge.TURN_IN
                ob.cousinStage == "done" && !ob.subBebangDone && ob.questActive -> QuestBadge.PROGRESS
                else -> QuestBadge.NONE
            }
            NpcId.CARDO -> when {
                ob.cousinStage != "done" && !ob.metNpcs.contains(NpcId.CARDO) -> QuestBadge.AVAILABLE
                ob.cousinStage == "done" && !ob.subCardoDone && ob.questActive -> QuestBadge.AVAILABLE
                else -> QuestBadge.NONE
            }
            NpcId.BOGART -> when {
                ob.cousinStage != "done" && !ob.metNpcs.contains(NpcId.BOGART) -> QuestBadge.AVAILABLE
                state.phone.bogartQuestStatus == QuestStatus.ACTIVE &&
                    state.phone.bogartPlanted && state.phone.bogartHarvested && !state.phone.bogartAmbagDone -> QuestBadge.TURN_IN
                state.phone.bogartQuestStatus == QuestStatus.ACTIVE -> QuestBadge.PROGRESS
                else -> QuestBadge.NONE
            }
        }
    }

    // ---------------------------------------------------------
    // Input handlers
    // ---------------------------------------------------------
    fun setJoystick(x: Float, y: Float) {
        joystickX = x.coerceIn(-1f, 1f)
        joystickY = y.coerceIn(-1f, 1f)
    }

    fun rotateCamera(@Suppress("UNUSED_PARAMETER") deltaYaw: Float) {
        // Fixed isometric camera angle (cameraYaw locked at 0f)
        val cur = liveRenderState
        if (cur.cameraYaw != 0f) {
            liveRenderState = cur.copy(cameraYaw = 0f)
        }
    }

    fun walkToWorldPoint(wx: Float, wz: Float) {
        val cur = liveRenderState
        if (cur.phase != GamePhase.PLAY || cur.dialogue != null || cur.phone.isOpen || cur.fishing != null || cur.catchReveal != null || cur.showJournal || cur.showHousePanel || cur.showGraphicsPanel) return
        if (cur.playerHouse.editMode) {
            snapHouseTo(wx, wz)
        }
    }

    // ---------------------------------------------------------
    // Upgradeable Concrete Player House & Modular Yard Controls
    // ---------------------------------------------------------
    private var houseBackupBeforeEdit: PlayerHouseState? = null

    fun toggleHousePanel(open: Boolean) {
        if (open && isCommercialTownZone(liveRenderState.phase)) {
            showCommercialZoneHouseBlocked()
            return
        }
        sound.click()
        emitState { it.copy(showHousePanel = open) }
    }

    fun tryBuildHouseInPlaza() {
        showCommercialZoneHouseBlocked()
    }

    private fun isCommercialTownZone(phase: GamePhase): Boolean =
        phase == GamePhase.TOWN_PLAZA || phase == GamePhase.TOWN_SPOKE

    private fun showCommercialZoneHouseBlocked() {
        sound.selfishDown()
        showToast("Bawal magtayo ng bahay dito—commercial zone lang ng Bayan!")
    }

    fun upgradePlayerHouse() {
        val cur = liveRenderState
        val next = cur.playerHouse.nextTier ?: return
        val freeByBayanihan = cur.bayanihan >= next.bayanihanReq
        val canPayCoins = cur.coins >= next.coinCost
        if (!freeByBayanihan && !canPayCoins) {
            showToast("Need ₱${next.coinCost} or ${next.bayanihanReq}% Bayanihan!")
            return
        }
        val newCoins = if (freeByBayanihan) cur.coins else cur.coins - next.coinCost
        val h = cur.playerHouse
        sound.fiesta()
        spawnBurst(h.x, 2.0f, h.z, Color(0xFFFACC15), 14)
        emitState {
            it.copy(
                coins = newCoins,
                playerHouse = h.copy(tier = next.level),
                playerHopTimer = 0.35f,
                playerExpression = Expression.JOY,
            )
        }
        showToast("Upgraded! Bahay ni Pinsan Tier ${next.level}: ${next.title}!")
        persist()
    }

    fun cycleYardPoste() {
        sound.click()
        emitState { it.copy(playerHouse = it.playerHouse.copy(posteStyle = it.playerHouse.posteStyle.next())) }
        persist()
    }

    fun cycleYardHarang() {
        sound.click()
        emitState { it.copy(playerHouse = it.playerHouse.copy(harangStyle = it.playerHouse.harangStyle.next())) }
        persist()
    }

    fun cycleYardHalaman() {
        sound.click()
        emitState { it.copy(playerHouse = it.playerHouse.copy(halamanStyle = it.playerHouse.halamanStyle.next())) }
        persist()
    }

    fun enterHouseEditMode() {
        if (isCommercialTownZone(liveRenderState.phase)) {
            showCommercialZoneHouseBlocked()
            return
        }
        sound.click()
        houseBackupBeforeEdit = liveRenderState.playerHouse.copy(editMode = false)
        emitState {
            it.copy(
                showHousePanel = false,
                dialogue = null,
                playerHouse = it.playerHouse.copy(editMode = true),
            )
        }
        showToast("Edit Placement: Tap ground or use arrows & Save!")
    }

    fun nudgeHouse(dx: Float, dz: Float) {
        val h = liveRenderState.playerHouse
        snapHouseTo(h.x + dx, h.z + dz)
    }

    private fun snapHouseTo(rawX: Float, rawZ: Float) {
        val h = liveRenderState.playerHouse
        val snap = h.gridSnap.coerceAtLeast(0.5f)
        val sx = (kotlin.math.round(rawX / snap) * snap).coerceIn(-30.0f, 30.0f)
        var sz = (kotlin.math.round(rawZ / snap) * snap).coerceIn(-10.0f, 8.8f)
        // Keep safely outside the wide Malaking Sapa river channel
        if (sz in (WorldBuilder.RIVER_MIN_Z - 3.2f)..(WorldBuilder.RIVER_MAX_Z + 3.2f)) {
            sz = 8.0f
        }
        sound.click()
        emitState {
            it.copy(
                playerHouse = h.copy(x = sx, z = sz),
                camX = sx,
                camZ = sz + 1.2f,
            )
        }
    }

    fun rotateHouse(deltaDeg: Float) {
        sound.click()
        emitState {
            val ny = ((it.playerHouse.yawDeg + deltaDeg) % 360f + 360f) % 360f
            it.copy(playerHouse = it.playerHouse.copy(yawDeg = ny))
        }
    }

    fun saveHousePlacement() {
        sound.bayanihanUp()
        houseBackupBeforeEdit = null
        val h = liveRenderState.playerHouse
        spawnBurst(h.x, 1.8f, h.z, Color(0xFF2BB673), 10)
        emitState {
            it.copy(playerHouse = h.copy(editMode = false))
        }
        showToast("House saved at (${h.x.toInt()}, ${h.z.toInt()}) · ${h.yawDeg.toInt()}°!")
        persist()
    }

    fun cancelHouseEditMode() {
        sound.click()
        val restore = houseBackupBeforeEdit
        houseBackupBeforeEdit = null
        emitState {
            it.copy(playerHouse = (restore ?: it.playerHouse).copy(editMode = false))
        }
    }

    fun toggleMute() {
        val muted = sound.toggleMute()
        emitState { it.copy(muted = muted) }
        persist()
    }

    fun setGraphicsQuality(quality: GraphicsQuality) {
        sound.click()
        emitState {
            when (quality) {
                GraphicsQuality.LOW -> it.copy(
                    graphicsQuality = quality,
                    globalIlluminationEnabled = false,
                    cloudShadowsEnabled = true,
                    surfaceDetailEnabled = false,
                    realtimeShadowsEnabled = false,
                    planarShadowsEnabled = true,
                    fxaaEnabled = false,
                    autoResolutionEnabled = true,
                )
                GraphicsQuality.MEDIUM -> it.copy(
                    graphicsQuality = quality,
                    globalIlluminationEnabled = true,
                    cloudShadowsEnabled = true,
                    surfaceDetailEnabled = false,
                    realtimeShadowsEnabled = false,
                    planarShadowsEnabled = true,
                    fxaaEnabled = true,
                )
                GraphicsQuality.HIGH -> it.copy(
                    graphicsQuality = quality,
                    globalIlluminationEnabled = true,
                    cloudShadowsEnabled = true,
                    surfaceDetailEnabled = true,
                    realtimeShadowsEnabled = false,
                    planarShadowsEnabled = true,
                    fxaaEnabled = true,
                )
            }
        }
        showToast("Preset: ${quality.label} · ${quality.subtitle}")
        persist()
    }

    fun toggleFxaa() {
        sound.click()
        val next = !liveRenderState.fxaaEnabled
        emitState { it.copy(fxaaEnabled = next) }
        showToast(if (next) "Smooth Soft Edges (FXAA): ON" else "Smooth Soft Edges (FXAA): OFF")
        persist()
    }

    fun toggleTiltShift() {
        sound.click()
        val next = !liveRenderState.tiltShiftEnabled
        emitState { it.copy(tiltShiftEnabled = next) }
        showToast(if (next) "Tilt-Shift Miniature: ON" else "Tilt-Shift Miniature: OFF")
        persist()
    }

    fun toggleAutoResolution() {
        sound.click()
        val next = !liveRenderState.autoResolutionEnabled
        emitState {
            it.copy(
                autoResolutionEnabled = next,
                resolutionScaleMode = if (next) ResolutionScaleMode.AUTO else it.resolutionScaleMode,
            )
        }
        showToast(if (next) "Auto Dynamic Resolution: ON" else "Manual Resolution: ${liveRenderState.resolutionScalePct}%")
        persist()
    }

    fun setResolutionScalePct(pct: Int, showFeedback: Boolean = false) {
        val snapped = ((pct.coerceIn(50, 100) + 2) / 5) * 5
        val clamped = snapped.coerceIn(50, 100)
        if (!liveRenderState.autoResolutionEnabled && liveRenderState.resolutionScalePct == clamped) return
        emitState {
            it.copy(
                autoResolutionEnabled = false,
                resolutionScalePct = clamped,
                resolutionScaleMode = when (clamped) {
                    75 -> ResolutionScaleMode.SCALE_75
                    85 -> ResolutionScaleMode.SCALE_85
                    100 -> ResolutionScaleMode.SCALE_100
                    else -> it.resolutionScaleMode
                },
            )
        }
        if (showFeedback) {
            sound.click()
            showToast("Render Resolution: $clamped%")
            persist()
        }
    }

    fun commitResolutionScale() {
        persist()
    }

    fun toggleRealtimeShadows() {
        sound.click()
        val next = !liveRenderState.realtimeShadowsEnabled
        emitState {
            it.copy(
                realtimeShadowsEnabled = next,
                planarShadowsEnabled = if (next) false else it.planarShadowsEnabled,
            )
        }
        showToast(
            if (next) "Real-Time Shadows: ON (Planar OFF)" else "Real-Time Shadows: OFF",
        )
        persist()
    }

    fun togglePlanarShadows() {
        sound.click()
        val next = !liveRenderState.planarShadowsEnabled
        emitState {
            it.copy(
                planarShadowsEnabled = next,
                realtimeShadowsEnabled = if (next) false else it.realtimeShadowsEnabled,
            )
        }
        showToast(
            if (next) "Planar Shadows: ON (Real-Time OFF)" else "Planar Shadows: OFF",
        )
        persist()
    }

    fun toggleGlobalIllumination() {
        sound.click()
        val next = !liveRenderState.globalIlluminationEnabled
        emitState { it.copy(globalIlluminationEnabled = next) }
        showToast(if (next) "Global Illumination: ON" else "Global Illumination: OFF")
        persist()
    }

    fun toggleCloudShadows() {
        sound.click()
        val next = !liveRenderState.cloudShadowsEnabled
        emitState { it.copy(cloudShadowsEnabled = next) }
        showToast(if (next) "Cloud Shadows: ON" else "Cloud Shadows: OFF")
        persist()
    }

    fun toggleSurfaceDetail() {
        sound.click()
        val next = !liveRenderState.surfaceDetailEnabled
        emitState { it.copy(surfaceDetailEnabled = next) }
        showToast(if (next) "Surface Detail & Rim: ON" else "Surface Detail & Rim: OFF")
        persist()
    }

    fun setCharacterGlossyPct(pct: Int) {
        val clamped = pct.coerceIn(0, 100)
        if (liveRenderState.characterGlossyPct == clamped) return
        emitState { it.copy(characterGlossyPct = clamped) }
    }

    fun setVehicleGlossyPct(pct: Int) {
        val clamped = pct.coerceIn(0, 100)
        if (liveRenderState.vehicleGlossyPct == clamped) return
        emitState { it.copy(vehicleGlossyPct = clamped) }
    }

    fun setGlassOpacityPct(pct: Int) {
        val clamped = pct.coerceIn(20, 90)
        if (liveRenderState.glassOpacityPct == clamped) return
        emitState { it.copy(glassOpacityPct = clamped) }
    }

    fun setCloudShadowIntensityPct(pct: Int) {
        val clamped = pct.coerceIn(0, 100)
        if (liveRenderState.cloudShadowIntensityPct == clamped) return
        emitState { it.copy(cloudShadowIntensityPct = clamped) }
    }

    fun setCloudShadowScalePct(pct: Int) {
        val clamped = pct.coerceIn(50, 200)
        if (liveRenderState.cloudShadowScalePct == clamped) return
        emitState { it.copy(cloudShadowScalePct = clamped) }
    }

    fun setCloudShadowSpeedPct(pct: Int) {
        val clamped = pct.coerceIn(20, 220)
        if (liveRenderState.cloudShadowSpeedPct == clamped) return
        emitState { it.copy(cloudShadowSpeedPct = clamped) }
    }

    fun commitAdvancedGraphicsSettings() {
        persist()
    }

    fun resetAdvancedGraphicsSettings() {
        sound.click()
        emitState {
            it.copy(
                characterGlossyPct = 65,
                vehicleGlossyPct = 80,
                glassOpacityPct = 52,
                cloudShadowIntensityPct = 58,
                cloudShadowScalePct = 100,
                cloudShadowSpeedPct = 100,
            )
        }
        showToast("Advanced graphics reset to defaults")
        persist()
    }

    fun setResolutionScaleMode(mode: ResolutionScaleMode) {
        sound.click()
        val auto = mode == ResolutionScaleMode.AUTO
        val pct = ((mode.fixedScale ?: (liveRenderState.resolutionScalePct / 100f)) * 100f).toInt().coerceIn(50, 100)
        emitState {
            it.copy(
                resolutionScaleMode = mode,
                autoResolutionEnabled = auto,
                resolutionScalePct = pct,
            )
        }
        showToast("Resolution Scale: ${mode.label}")
        persist()
    }

    fun toggleGraphicsPanel(open: Boolean) {
        sound.click()
        emitState { it.copy(showGraphicsPanel = open) }
    }

    fun toggleQuestCollapsed() {
        sound.click()
        emitState { it.copy(onboarding = it.onboarding.copy(questCollapsed = !it.onboarding.questCollapsed)) }
    }

    fun toggleJournal(open: Boolean) {
        sound.click()
        emitState { it.copy(showJournal = open) }
    }

    fun triggerPrimaryAction() {
        val cur = liveRenderState
        if (cur.catchReveal != null) {
            closeCatchReveal()
            return
        }
        if (cur.fishing != null) {
            handleFishingAction()
            return
        }
        val target = cur.interactTarget ?: return
        when (target.kind) {
            "mango" -> collectMango(target.id)
            "trash" -> collectTrash(target.id)
            "fish" -> startFishing(target.id)
            "npc" -> {
                val npc = cur.world?.npcs?.firstOrNull { it.id.name == target.id } ?: return
                openNpcDialogue(npc)
            }
            "jeep" -> {
                val jeep = cur.world?.parkedJeeps?.firstOrNull { it.key.id == target.id } ?: return
                openJeepneyDialogue(jeep)
            }
            "house" -> {
                if (cur.onboarding.cousinStage == "escort_house") enterHouseInterior()
                else toggleHousePanel(true)
            }
            "taniman" -> interactTaniman()
            "bed" -> {
                if (!cur.onboarding.morningCutsceneDone) {
                    showDialogue(
                        DialogueState(
                            speaker = "Sarili mong Kama",
                            badgeColor = Color(0xFF0EA5A5),
                            text = "Ang lambot ng higaan na binigay ni Pinsan Miguel! Magpahinga na muna tayo para fresh ka bukas ng umaga.",
                            choices = listOf(
                                DialogueChoice("Matulog na", "7:30 AM", ChoiceStyle.PRIMARY) { sleepUntilMorning() },
                                DialogueChoice("Libot pa", style = ChoiceStyle.DARK) { closeDialogue() },
                            ),
                        )
                    )
                } else {
                    showDialogue(
                        DialogueState(
                            speaker = "Sarili mong Kama",
                            badgeColor = Color(0xFF0EA5A5),
                            text = "Gusto mo bang magpahinga hanggang umaga?",
                            choices = listOf(
                                DialogueChoice("Matulog", "7:30 AM", ChoiceStyle.PRIMARY) { sleepUntilMorning() },
                                DialogueChoice("Hindi muna", style = ChoiceStyle.DARK) { closeDialogue() },
                            ),
                        )
                    )
                }
            }
            "exit_house" -> exitHouseInterior()
            "miguel_interior" -> {
                showDialogue(
                    DialogueState(
                        speaker = "Pinsan Miguel · Cousin",
                        badgeColor = Color(0xFF0EA5A5),
                        text = if (!cur.onboarding.morningCutsceneDone) {
                            "Diyan sa kaliwa ang kwarto mo! Magpahinga ka muna sa kama kapag pagod ka na."
                        } else {
                            "Feel at home lang, ${cur.playerName}! Labas lang tayo sa pinto kapag gusto mo nang umikot."
                        },
                        choices = listOf(DialogueChoice("Salamat!", style = ChoiceStyle.PRIMARY) { closeDialogue() }),
                    )
                )
            }
            "town_gate" -> {
                val spoke = TownSpokeKey.entries.firstOrNull { it.name == target.id }
                if (spoke != null) enterTownSpoke(spoke)
            }
            "town_return" -> exitTownPlaza()
            "town_npc_rosa" -> {
                showDialogue(
                    DialogueState(
                        speaker = "Aling Rosa · Tambay sa Plaza",
                        badgeColor = Color(0xFFE07A5F),
                        text = "Magandang hapon sa Poblacion!",
                        pages = listOf(
                            DialoguePage("Magandang hapon sa Poblacion!\nAng presko ng simoy dito\nsa paligid ni Gat José Rizal."),
                            DialoguePage("Inaayos pa yung 3 gates\nsa tabi ng plaza—pero soon\npwede na mag-shopping dito!"),
                        ),
                        choices = listOf(DialogueChoice("Salamat, Aling Rosa!", style = ChoiceStyle.PRIMARY) { closeDialogue() }),
                    )
                )
            }
            "town_npc_berting" -> {
                showDialogue(
                    DialogueState(
                        speaker = "Mang Berting · Plaza Guide",
                        badgeColor = Color(0xFF0EA5A5),
                        text = "Maligayang pagdating sa Bayan!",
                        pages = listOf(
                            DialoguePage("Commercial zone lang itong\nTown Plaza, kabayan—bawal\nmagtayo ng bahay dito."),
                            DialoguePage("Kung uwi ka na sa isla,\ndiretso ka lang sa timog\npatungong Paradahan!"),
                        ),
                        choices = listOf(DialogueChoice("Sige po, Mang Berting!", style = ChoiceStyle.PRIMARY) { closeDialogue() }),
                    )
                )
            }
        }
    }

    // ---------------------------------------------------------
    // Intro & Character Creator
    // ---------------------------------------------------------
    fun startIntroDialogue() {
        emitState {
            it.copy(
                phase = GamePhase.INTRO,
                dialogue = DialogueState(
                    speaker = "Manong Driver · Tamaraw",
                    badgeColor = Color(0xFF0EA5A5),
                    text = "Bagong salta? Saang barangay ka bababa—at magpakilala ka na rin pagka-pili mo!",
                    choices = listOf(
                        DialogueChoice("Brgy. Baybayin", "Beach", ChoiceStyle.PRIMARY) { pickBarangay(BarangayKey.BAYBAYIN) },
                        DialogueChoice("Brgy. Bundok-Tala", "Hills", ChoiceStyle.WARM) { pickBarangay(BarangayKey.BUNDOK) },
                        DialogueChoice("Brgy. Kanto-Buhay", "Plaza", ChoiceStyle.DARK) { pickBarangay(BarangayKey.KANTO) },
                    ),
                ),
            )
        }
    }

    private fun pickBarangay(key: BarangayKey) {
        sound.horn()
        val meters = mapOf(
            BarangayKey.BAYBAYIN to if (key == BarangayKey.BAYBAYIN) 50 else 62,
            BarangayKey.BUNDOK to if (key == BarangayKey.BUNDOK) 50 else 74,
            BarangayKey.KANTO to if (key == BarangayKey.KANTO) 50 else 48,
        )
        emitState {
            it.copy(
                theme = key,
                homeTheme = key,
                isVisitor = false,
                barangayMeters = meters,
                bayanihan = 50,
                phase = GamePhase.CREATOR,
                dialogue = null,
            )
        }
    }

    fun updatePlayerName(name: String) {
        emitState { it.copy(playerName = name.take(16)) }
    }

    fun setPlayerGender(gender: PlayerGender) {
        sound.click()
        val first = GameCatalog.presetsFor(gender).first()
        emitState {
            it.copy(
                playerGender = gender,
                playerPresetId = first.id,
                playerExpression = Expression.JOY,
                playerHopTimer = 0.28f,
            )
        }
    }

    fun selectPreset(presetId: String) {
        sound.click()
        emitState {
            it.copy(
                playerPresetId = presetId,
                playerExpression = Expression.JOY,
                playerHopTimer = 0.25f,
            )
        }
    }

    fun rotateCreator(deltaYaw: Float) {
        val cur = liveRenderState
        liveRenderState = cur.copy(creatorYaw = cur.creatorYaw + deltaYaw)
    }

    fun confirmCharacterCreator() {
        sound.pickup()
        val cleanName = liveRenderState.playerName.trim().ifBlank { "Maya" }
        emitState {
            it.copy(
                playerName = cleanName,
                phase = GamePhase.INTRO,
                dialogue = DialogueState(
                    speaker = "Manong Driver · Tamaraw",
                    badgeColor = Color(0xFF0EA5A5),
                    text = "Nice to meet you, $cleanName! ${liveRenderState.theme.displayName} tayo. Bago ka bumaba... bayad mo?",
                    choices = listOf(
                        DialogueChoice("Sobra (+₱5 Tip)", "Keep the change · +6", ChoiceStyle.PRIMARY) { resolveFare(true) },
                        DialogueChoice("Kulang (1-2-3)", "-12 Selfish", ChoiceStyle.SELFISH) { resolveFare(false) },
                    ),
                ),
            )
        }
    }

    private fun resolveFare(generous: Boolean) {
        if (generous) {
            applyHomeBayanihanDelta(6)
            sound.bayanihanUp()
            spawnBurst(0f, 1.5f, 0f, Color(0xFFFFC300), 10)
        } else {
            applyHomeBayanihanDelta(-12)
            sound.selfishDown()
            spawnBurst(0f, 1.5f, 0f, Color(0xFF94A3B8), 8)
        }
        val cur = liveRenderState
        emitState {
            it.copy(
                dialogue = DialogueState(
                    speaker = "Manong Driver · Tamaraw",
                    badgeColor = Color(0xFF0EA5A5),
                    text = if (generous) {
                        "Ay salamat, ${cur.playerName}! Bait mo naman—swerte ka sa bagong barangay mo! Baba na!"
                    } else {
                        "Aray ko naman, ${cur.playerName}! Kulang pa sa pang-gas... sige, ingat ka d'yan sa barangay!"
                    },
                    choices = listOf(
                        DialogueChoice("Baba sa ${cur.theme.shortLabel}", style = ChoiceStyle.PRIMARY) { transitionToBarangay(cur.theme) },
                    ),
                ),
            )
        }
    }

    private fun transitionToBarangay(targetKey: BarangayKey, isFirstEntry: Boolean = true) {
        val cur = liveRenderState
        if (cur.phase == GamePhase.TRANSITION) return
        sound.horn()
        emitState { it.copy(phase = GamePhase.TRANSITION, dialogue = null, transitionAlpha = 1f) }

        viewModelScope.launch {
            delay(360)
            val newWorld = WorldBuilder.buildWorld(targetKey, liveRenderState.homeTheme)
            val isVis = targetKey != liveRenderState.homeTheme
            val meter = liveRenderState.barangayMeters[targetKey] ?: 50
            emitState {
                it.copy(
                    theme = targetKey,
                    isVisitor = isVis,
                    bayanihan = meter,
                    phone = if (isVis) {
                        it.phone.copy(unlockedMemories = it.phone.unlockedMemories + "lakbay_jeep")
                    } else it.phone,
                    world = newWorld,
                    playerX = 0f,
                    playerZ = -12.8f,
                    camX = 0f,
                    camZ = -11.6f,
                    playerFacing = 0f,
                    targetWalkPos = null,
                    waypoint = Waypoint(),
                    clockMinutes = if (isFirstEntry) (16 * 60 + 30).toFloat() else it.clockMinutes,
                    zoneName = "Paradahan",
                    phase = GamePhase.PLAY,
                )
            }
            persist()
            delay(180)
            emitState { it.copy(transitionAlpha = 0f) }
            if (isFirstEntry && !liveRenderState.onboarding.morningCutsceneDone) {
                delay(240)
                triggerArrivalWelcome()
            } else {
                showToast(
                    if (isVis) "Welcome, Visitor sa ${targetKey.displayName}!"
                    else "Welcome back home sa ${targetKey.displayName}!"
                )
            }
        }
    }

    // ---------------------------------------------------------
    // Eksena 2: Hapon Arrival -> Cousin Follow & Intros -> Bahay ni Pinsan Interior
    // ---------------------------------------------------------
    private fun tickHouseInterior(cur: GameUiState, dt: Float, nextElapsed: Float, nowNs: Long) {
        val inputLocked = cur.dialogue != null || cur.showJournal || cur.showHousePanel || cur.showGraphicsPanel
        var px = cur.playerX
        var pz = cur.playerZ
        var pFacing = cur.playerFacing
        var pMoving = false
        var pWalk = cur.playerWalkCycle

        if (!inputLocked) {
            val mag = hypot(joystickX, joystickY)
            if (mag > 0.12f) {
                val clamped = mag.coerceAtMost(1f)
                val nx = joystickX / mag
                val nz = joystickY / mag
                val speed = 4.6f * clamped
                val candX = (px + nx * speed * dt).coerceIn(HouseInteriorMeshes.ROOM_MIN_X, HouseInteriorMeshes.ROOM_MAX_X)
                val candZ = (pz + nz * speed * dt).coerceIn(HouseInteriorMeshes.ROOM_MIN_Z, HouseInteriorMeshes.ROOM_MAX_Z)
                var rx = candX
                var rz = candZ
                val pad = 0.45f
                for (box in HouseInteriorMeshes.COLLIDERS) {
                    val minX = box.minX - pad
                    val maxX = box.maxX + pad
                    val minZ = box.minZ - pad
                    val maxZ = box.maxZ + pad
                    if (rx > minX && rx < maxX && rz > minZ && rz < maxZ) {
                        val dL = rx - minX
                        val dR = maxX - rx
                        val dT = rz - minZ
                        val dB = maxZ - rz
                        val m = minOf(dL, dR, dT, dB)
                        when (m) {
                            dL -> rx = minX
                            dR -> rx = maxX
                            dT -> rz = minZ
                            else -> rz = maxZ
                        }
                    }
                }
                // Soft bump with Miguel
                val mdx = rx - HouseInteriorMeshes.MIGUEL_X
                val mdz = rz - HouseInteriorMeshes.MIGUEL_Z
                val md = hypot(mdx, mdz)
                if (md < 0.85f && md > 0.001f) {
                    rx = HouseInteriorMeshes.MIGUEL_X + (mdx / md) * 0.85f
                    rz = HouseInteriorMeshes.MIGUEL_Z + (mdz / md) * 0.85f
                }
                px = rx.coerceIn(HouseInteriorMeshes.ROOM_MIN_X, HouseInteriorMeshes.ROOM_MAX_X)
                pz = rz.coerceIn(HouseInteriorMeshes.ROOM_MIN_Z, HouseInteriorMeshes.ROOM_MAX_Z)
                pFacing = atan2(nx, nz)
                pMoving = true
                pWalk += dt * 10.5f * clamped
                stepTimer -= dt
                if (stepTimer <= 0f) {
                    stepTimer = 0.36f
                    sound.step()
                }
            }
        }

        val pHop = (cur.playerHopTimer - dt).coerceAtLeast(0f)

        // Find best indoor interact target (Bed, Exit, Pinsan Miguel)
        var target: InteractTarget? = null
        var bestDist = Float.MAX_VALUE
        if (!inputLocked) {
            val dBed = hypot(HouseInteriorMeshes.BED_X - px, HouseInteriorMeshes.BED_Z - pz)
            if (dBed < 3.1f && dBed < bestDist) {
                bestDist = dBed
                target = InteractTarget("bed", "player_bed", "Magpahinga", HouseInteriorMeshes.BED_X, HouseInteriorMeshes.BED_Z, 1.55f)
            }
            val dExit = hypot(HouseInteriorMeshes.EXIT_X - px, HouseInteriorMeshes.EXIT_Z - pz)
            if (dExit < 2.2f && dExit < bestDist) {
                bestDist = dExit
                target = InteractTarget("exit_house", "exit_door", "Lumabas", HouseInteriorMeshes.EXIT_X, HouseInteriorMeshes.EXIT_Z, 1.15f)
            }
            val dMig = hypot(HouseInteriorMeshes.MIGUEL_X - px, HouseInteriorMeshes.MIGUEL_Z - pz)
            if (dMig < 2.5f && dMig < bestDist) {
                bestDist = dMig
                target = InteractTarget("miguel_interior", "miguel_int", "Usap · Miguel", HouseInteriorMeshes.MIGUEL_X, HouseInteriorMeshes.MIGUEL_Z, 2.2f)
            }
        }

        val nextState = cur.copy(
            elapsedTime = nextElapsed,
            playerX = px,
            playerZ = pz,
            playerFacing = pFacing,
            playerMoving = pMoving,
            playerWalkCycle = pWalk,
            playerHopTimer = pHop,
            interactTarget = target,
        )
        liveRenderState = nextState
        val emitInterval = if (nextState.interactTarget?.id != _uiState.value.interactTarget?.id) 0L else 50_000_000L
        if (nowNs - lastUiEmitNs >= emitInterval) {
            _uiState.value = nextState
            lastUiEmitNs = nowNs
        }
    }

    // ---------------------------------------------------------
    // Town Plaza (Bayan / Poblacion) Phase 1 MVP Hub & Empty Spoke Zones
    // ---------------------------------------------------------
    fun enterTownPlaza() {
        val cur = liveRenderState
        if (cur.phase == GamePhase.TRANSITION || cur.phase == GamePhase.TOWN_PLAZA) return
        sound.pickup()
        val retX = cur.playerX
        val retZ = cur.playerZ
        emitState {
            it.copy(
                phase = GamePhase.TRANSITION,
                dialogue = null,
                showHousePanel = false,
                transitionAlpha = 1f,
                townReturnX = retX,
                townReturnZ = retZ,
            )
        }
        viewModelScope.launch {
            delay(280)
            emitState {
                it.copy(
                    phase = GamePhase.TOWN_PLAZA,
                    activeTownSpoke = null,
                    playerX = TownPlazaMeshes.GATE_PARADAHAN_X,
                    playerZ = 5.45f,
                    playerFacing = kotlin.math.PI.toFloat(),
                    playerMoving = false,
                    interactTarget = null,
                    zoneName = "Town Plaza · Bayan",
                    playerHouse = it.playerHouse.copy(editMode = false),
                )
            }
            delay(180)
            emitState { it.copy(transitionAlpha = 0f) }
        }
    }

    fun exitTownPlaza() {
        val cur = liveRenderState
        if (cur.phase == GamePhase.TRANSITION) return
        sound.pickup()
        emitState {
            it.copy(
                phase = GamePhase.TRANSITION,
                dialogue = null,
                transitionAlpha = 1f,
            )
        }
        viewModelScope.launch {
            delay(260)
            emitState {
                it.copy(
                    phase = GamePhase.PLAY,
                    activeTownSpoke = null,
                    playerX = cur.townReturnX,
                    playerZ = cur.townReturnZ,
                    camX = cur.townReturnX,
                    camZ = cur.townReturnZ + 1.2f,
                    playerFacing = 0f,
                    playerMoving = false,
                    interactTarget = null,
                    zoneName = "Paradahan",
                )
            }
            delay(180)
            emitState { it.copy(transitionAlpha = 0f) }
        }
    }

    fun enterTownSpoke(spoke: TownSpokeKey) {
        if (liveRenderState.phase == GamePhase.TRANSITION) return
        sound.click()
        // Hard-cut zone transition into lightweight empty placeholder spoke
        emitState {
            it.copy(
                phase = GamePhase.TOWN_SPOKE,
                activeTownSpoke = spoke,
                dialogue = null,
                interactTarget = null,
                playerMoving = false,
                zoneName = spoke.title,
                transitionAlpha = 0f,
            )
        }
    }

    fun exitTownSpoke() {
        if (liveRenderState.phase != GamePhase.TOWN_SPOKE) return
        sound.click()
        val lastSpoke = liveRenderState.activeTownSpoke
        val spawnPos = when (lastSpoke) {
            TownSpokeKey.MALL -> (TownPlazaMeshes.GATE_MALL_X + 1.45f) to TownPlazaMeshes.GATE_MALL_Z
            TownSpokeKey.GILID_GILID -> TownPlazaMeshes.GATE_GILID_X to (TownPlazaMeshes.GATE_GILID_Z + 1.45f)
            TownSpokeKey.UKAY_AGRI -> (TownPlazaMeshes.GATE_UKAY_X - 1.45f) to TownPlazaMeshes.GATE_UKAY_Z
            null -> TownPlazaMeshes.GATE_PARADAHAN_X to 5.45f
        }
        emitState {
            it.copy(
                phase = GamePhase.TOWN_PLAZA,
                activeTownSpoke = null,
                playerX = spawnPos.first,
                playerZ = spawnPos.second,
                playerMoving = false,
                interactTarget = null,
                zoneName = "Town Plaza · Bayan",
                transitionAlpha = 0f,
            )
        }
    }

    private fun tickTownPlaza(cur: GameUiState, dt: Float, nextElapsed: Float, nowNs: Long) {
        val nextClock = (cur.clockMinutes + dt * 1.0f) % (24f * 60f)
        val inputLocked = cur.dialogue != null || cur.phone.isOpen || cur.showJournal || cur.showHousePanel || cur.showGraphicsPanel
        var px = cur.playerX
        var pz = cur.playerZ
        var pFacing = cur.playerFacing
        var pMoving = false
        var pWalk = cur.playerWalkCycle

        if (!inputLocked) {
            val mag = hypot(joystickX, joystickY)
            if (mag > 0.12f) {
                val clamped = mag.coerceAtMost(1f)
                val nx = joystickX / mag
                val nz = joystickY / mag
                val speed = 4.9f * clamped
                var rx = (px + nx * speed * dt).coerceIn(TownPlazaMeshes.PLAZA_MIN_X, TownPlazaMeshes.PLAZA_MAX_X)
                var rz = (pz + nz * speed * dt).coerceIn(TownPlazaMeshes.PLAZA_MIN_Z, TownPlazaMeshes.PLAZA_MAX_Z)

                // Circular collision against Rizal monument pedestal
                val md = hypot(rx, rz)
                if (md < TownPlazaMeshes.MONUMENT_RADIUS && md > 0.001f) {
                    rx = (rx / md) * TownPlazaMeshes.MONUMENT_RADIUS
                    rz = (rz / md) * TownPlazaMeshes.MONUMENT_RADIUS
                }

                // Bench & corner planter AABBs
                val pad = 0.42f
                for (box in TownPlazaMeshes.COLLIDERS) {
                    val minX = box.minX - pad
                    val maxX = box.maxX + pad
                    val minZ = box.minZ - pad
                    val maxZ = box.maxZ + pad
                    if (rx > minX && rx < maxX && rz > minZ && rz < maxZ) {
                        val dL = rx - minX
                        val dR = maxX - rx
                        val dT = rz - minZ
                        val dB = maxZ - rz
                        when (minOf(dL, dR, dT, dB)) {
                            dL -> rx = minX
                            dR -> rx = maxX
                            dT -> rz = minZ
                            else -> rz = maxZ
                        }
                    }
                }

                // Soft bump against the 2 standby NPCs
                for ((nxPos, nzPos) in listOf(
                    TownPlazaMeshes.NPC_ROSA_X to TownPlazaMeshes.NPC_ROSA_Z,
                    TownPlazaMeshes.NPC_BERTING_X to TownPlazaMeshes.NPC_BERTING_Z,
                )) {
                    val dx = rx - nxPos
                    val dz = rz - nzPos
                    val d = hypot(dx, dz)
                    if (d < 0.85f && d > 0.001f) {
                        rx = nxPos + (dx / d) * 0.85f
                        rz = nzPos + (dz / d) * 0.85f
                    }
                }

                px = rx.coerceIn(TownPlazaMeshes.PLAZA_MIN_X, TownPlazaMeshes.PLAZA_MAX_X)
                pz = rz.coerceIn(TownPlazaMeshes.PLAZA_MIN_Z, TownPlazaMeshes.PLAZA_MAX_Z)
                pFacing = atan2(nx, nz)
                pMoving = true
                pWalk += dt * 10.5f * clamped
                stepTimer -= dt
                if (stepTimer <= 0f) {
                    stepTimer = 0.36f
                    sound.step()
                }
            }
        }

        // Preserve & tick free-roam phone timer safely while exploring Town Plaza
        var nextPhone = cur.phone
        var triggerPocketRing = false
        if (!cur.isVisitor && !inputLocked && cur.phone.gifted && cur.phone.callState == PhoneCallState.WAITING) {
            val nextTimer = cur.phone.freeRoamTimerSec + dt
            if (nextTimer >= 60f) {
                triggerPocketRing = true
                nextPhone = buildPocketRingPhoneState(nextPhone, cur.formattedTime)
            } else {
                nextPhone = nextPhone.copy(freeRoamTimerSec = nextTimer)
            }
        }
        if (nextPhone.bogartPlanted && !nextPhone.bogartHarvested && nextPhone.bogartCropGrowthSec < 6f) {
            nextPhone = nextPhone.copy(bogartCropGrowthSec = (nextPhone.bogartCropGrowthSec + dt).coerceAtMost(6f))
        }

        val pHop = (cur.playerHopTimer - dt).coerceAtLeast(0f)

        // Find closest interact target (3 placeholder gates, Paradahan return, 2 standby NPCs)
        var target: InteractTarget? = null
        var bestDist = Float.MAX_VALUE
        if (!inputLocked) {
            fun consider(dist: Float, candidate: InteractTarget, threshold: Float) {
                if (dist < threshold && dist < bestDist) {
                    bestDist = dist
                    target = candidate
                }
            }
            consider(
                hypot(TownPlazaMeshes.GATE_MALL_X - px, TownPlazaMeshes.GATE_MALL_Z - pz),
                InteractTarget("town_gate", TownSpokeKey.MALL.name, "Pasok · Mall", TownPlazaMeshes.GATE_MALL_X, TownPlazaMeshes.GATE_MALL_Z, 2.2f),
                2.7f,
            )
            consider(
                hypot(TownPlazaMeshes.GATE_GILID_X - px, TownPlazaMeshes.GATE_GILID_Z - pz),
                InteractTarget("town_gate", TownSpokeKey.GILID_GILID.name, "Pasok · Gilid-Gilid", TownPlazaMeshes.GATE_GILID_X, TownPlazaMeshes.GATE_GILID_Z, 2.2f),
                2.7f,
            )
            consider(
                hypot(TownPlazaMeshes.GATE_UKAY_X - px, TownPlazaMeshes.GATE_UKAY_Z - pz),
                InteractTarget("town_gate", TownSpokeKey.UKAY_AGRI.name, "Pasok · Ukay & Agri", TownPlazaMeshes.GATE_UKAY_X, TownPlazaMeshes.GATE_UKAY_Z, 2.2f),
                2.7f,
            )
            consider(
                hypot(TownPlazaMeshes.GATE_PARADAHAN_X - px, TownPlazaMeshes.GATE_PARADAHAN_Z - pz),
                InteractTarget("town_return", "town_return", "Balik sa Paradahan", TownPlazaMeshes.GATE_PARADAHAN_X, TownPlazaMeshes.GATE_PARADAHAN_Z, 1.45f),
                2.4f,
            )
            consider(
                hypot(TownPlazaMeshes.NPC_ROSA_X - px, TownPlazaMeshes.NPC_ROSA_Z - pz),
                InteractTarget("town_npc_rosa", "town_rosa", "Usap · Aling Rosa", TownPlazaMeshes.NPC_ROSA_X, TownPlazaMeshes.NPC_ROSA_Z, 2.2f),
                2.5f,
            )
            consider(
                hypot(TownPlazaMeshes.NPC_BERTING_X - px, TownPlazaMeshes.NPC_BERTING_Z - pz),
                InteractTarget("town_npc_berting", "town_berting", "Usap · Mang Berting", TownPlazaMeshes.NPC_BERTING_X, TownPlazaMeshes.NPC_BERTING_Z, 2.2f),
                2.5f,
            )
        }

        val nextState = cur.copy(
            elapsedTime = nextElapsed,
            clockMinutes = nextClock,
            playerX = px,
            playerZ = pz,
            playerFacing = pFacing,
            playerMoving = pMoving,
            playerWalkCycle = pWalk,
            playerHopTimer = pHop,
            interactTarget = target,
            phone = nextPhone,
        )
        liveRenderState = nextState
        if (triggerPocketRing) {
            sound.phoneRing()
            showToast("Bzzzt—ring! Uy, tumatawag si Pinsan!")
            persist()
        }
        val emitInterval = if (triggerPocketRing || nextState.interactTarget?.id != _uiState.value.interactTarget?.id) 0L else 50_000_000L
        if (nowNs - lastUiEmitNs >= emitInterval) {
            _uiState.value = nextState
            lastUiEmitNs = nowNs
        }
    }

    private fun triggerArrivalWelcome() {
        val name = liveRenderState.playerName
        bumpNpc(NpcId.MIGUEL, hop = true, talk = true)
        emitState {
            it.copy(
                onboarding = it.onboarding.copy(
                    cousinStage = "greeting",
                    miguelShoutVisible = true,
                    miguelShoutText = "Uy, $name! Dito!",
                ),
            )
        }
        viewModelScope.launch {
            delay(950)
            emitState {
                it.copy(
                    onboarding = it.onboarding.copy(miguelShoutVisible = false),
                    dialogue = DialogueState(
                        speaker = "Pinsan Miguel · Cousin",
                        badgeColor = Color(0xFF0EA5A5),
                        text = "Uy $name! Sakto ang dating mo ngayong hapon!",
                        pages = listOf(
                            DialoguePage("Uy, $name! Sakto ang dating mo ngayong hapon. Tara, sasamahan kita!"),
                            DialoguePage("Ipakikilala kita kay Kapitan Cardo, Aling Bebang, at Kuya Bogart."),
                        ),
                        choices = listOf(
                            DialogueChoice("Tara, pinsan!", "0/3 Villagers", ChoiceStyle.PRIMARY) {
                                emitState { st ->
                                    st.copy(
                                        dialogue = null,
                                        onboarding = st.onboarding.copy(cousinStage = "meet_folks"),
                                    )
                                }
                                showToast("Samahan si Miguel: Cardo, Bebang & Bogart (0/3)")
                            }
                        ),
                    ),
                )
            }
        }
    }

    private fun openIntroMeetDialogue(npc: NpcEntity) {
        val cur = liveRenderState
        val alreadyMet = cur.onboarding.metNpcs.contains(npc.id)
        val newMet = cur.onboarding.metNpcs + npc.id
        bumpNpc(npc.id, hop = true, talk = true)
        bumpNpc(NpcId.MIGUEL, hop = false, talk = true)
        sound.pickup()
        spawnBurst(npc.x, 1.4f, npc.z, npc.badgeColor, 8)
        emitState {
            it.copy(
                onboarding = it.onboarding.copy(
                    cousinStage = "meet_folks",
                    metNpcs = newMet,
                ),
            )
        }
        val miguelCol = Color(0xFF0EA5A5)
        val allMetNow = !alreadyMet &&
            newMet.containsAll(setOf(NpcId.BEBANG, NpcId.CARDO, NpcId.BOGART))

        val introPages: List<DialoguePage> = if (alreadyMet) {
            listOf(DialoguePage(npc.introFollowup, speaker = "${npc.name} · ${npc.role}", badgeColor = npc.badgeColor))
        } else {
            val miguelIntro = when (npc.id) {
                NpcId.CARDO -> "Siya si Kapitan Cardo, ang kapitan ng barangay natin. Maasahan siya ng buong purok!"
                NpcId.BEBANG -> "Ito naman si Aling Bebang! Siya ang tindera ng sari-sari store dito sa kanto."
                NpcId.BOGART -> "At siya si Kuya Bogart! Siya ang magsasaka sa Taniman natin—alaga niya lahat ng gulay rito."
                NpcId.MIGUEL -> npc.introGreet
            }
            listOf(
                DialoguePage(miguelIntro, speaker = "Pinsan Miguel · Cousin", badgeColor = miguelCol),
                DialoguePage(npc.introGreet, speaker = "${npc.name} · ${npc.role}", badgeColor = npc.badgeColor),
            )
        }

        showDialogue(
            DialogueState(
                speaker = introPages.first().speaker ?: "${npc.name} · ${npc.role}",
                badgeColor = introPages.first().badgeColor ?: npc.badgeColor,
                text = introPages.first().text,
                pages = introPages,
                choices = listOf(
                    DialogueChoice(
                        label = if (allMetNow) "Tara sa bahay!" else "Nice to meet you!",
                        sub = if (!alreadyMet) "${newMet.size}/3 met" else null,
                        style = ChoiceStyle.PRIMARY,
                    ) {
                        closeDialogue()
                        if (allMetNow) {
                            advanceToBahayNiPinsanEscort()
                        } else if (!alreadyMet) {
                            showToast("Naipakilala na: ${newMet.size}/3 kapitbahay!")
                        }
                    }
                ),
            )
        )
    }

    private fun advanceToBahayNiPinsanEscort() {
        val (hx, hz) = liveRenderState.playerHouse.porchWorldPos(2.7f)
        emitState {
            it.copy(
                onboarding = it.onboarding.copy(cousinStage = "escort_house"),
                waypoint = Waypoint(true, "house", hx, hz, "Bahay ni Pinsan"),
            )
        }
        sound.bayanihanUp()
        bumpNpc(NpcId.MIGUEL, hop = true, talk = true)
        showDialogue(
            DialogueState(
                speaker = "Pinsan Miguel · Cousin",
                badgeColor = Color(0xFF0EA5A5),
                text = "Ayos! Kilala mo na sila.",
                pages = listOf(
                    DialoguePage("Ayos, kilala mo na sila! Tara, sundan mo ako sa bahay ko."),
                    DialoguePage("Wala ka pang tirahan dito, kaya binigyan kita ng sarili mong kwarto sa amin!"),
                ),
                choices = listOf(
                    DialogueChoice("Sundan si Miguel", "Bahay ni Pinsan", ChoiceStyle.PRIMARY) { closeDialogue() },
                ),
            )
        )
    }

    private fun houseExitStartDist(house: PlayerHouseState): Float = when {
        house.tier >= 3 -> 2.86f
        house.tier == 2 -> 2.56f
        else -> 2.28f
    }

    private fun houseYardClearDist(house: PlayerHouseState): Float =
        maxOf(house.obbHalfD + 1.30f, 3.85f)

    fun enterHouseInterior() {
        val cur = liveRenderState
        if (cur.phase == GamePhase.TRANSITION || cur.phase == GamePhase.HOUSE_INTERIOR) return
        val (retX, retZ) = cur.playerHouse.porchWorldPos(houseYardClearDist(cur.playerHouse))
        val firstVisit = !cur.onboarding.enteredHouseOnce
        sound.pickup()
        emitState {
            it.copy(
                phase = GamePhase.TRANSITION,
                dialogue = null,
                showHousePanel = false,
                transitionAlpha = 1f,
                interiorReturnX = retX,
                interiorReturnZ = retZ,
            )
        }
        viewModelScope.launch {
            delay(360)
            emitState {
                it.copy(
                    playerX = HouseInteriorMeshes.EXIT_X,
                    playerZ = 2.65f,
                    playerFacing = kotlin.math.PI.toFloat(),
                    playerMoving = false,
                    interactTarget = null,
                    zoneName = "Bahay ni Pinsan",
                    phase = GamePhase.HOUSE_INTERIOR,
                    onboarding = it.onboarding.copy(
                        enteredHouseOnce = true,
                        cousinStage = if (it.onboarding.cousinStage == "escort_house") "inside_house" else it.onboarding.cousinStage,
                    ),
                )
            }
            delay(200)
            emitState { it.copy(transitionAlpha = 0f) }
            if (firstVisit || liveRenderState.onboarding.cousinStage == "inside_house" && !liveRenderState.onboarding.morningCutsceneDone) {
                delay(240)
                showDialogue(
                    DialogueState(
                        speaker = "Pinsan Miguel · Bahay ni Pinsan",
                        badgeColor = Color(0xFF0EA5A5),
                        text = "Welcome sa bahay ko!",
                        pages = listOf(
                            DialoguePage("Welcome sa bahay ko! Maliit lang pero presko at maluwag sa loob."),
                            DialoguePage("Diyan sa kaliwa ang sarili mong kwarto. Magpahinga ka na muna sa kama!"),
                        ),
                        choices = listOf(
                            DialogueChoice("Salamat, pinsan!", "Punta sa kama", ChoiceStyle.PRIMARY) { closeDialogue() },
                        ),
                    )
                )
            }
        }
    }

    private fun exitHouseInterior() {
        val cur = liveRenderState
        if (cur.phase == GamePhase.TRANSITION) return
        sound.pickup()
        emitState {
            it.copy(
                phase = GamePhase.TRANSITION,
                dialogue = null,
                transitionAlpha = 1f,
            )
        }
        viewModelScope.launch {
            delay(320)
            emitState {
                it.copy(
                    playerX = cur.interiorReturnX,
                    playerZ = cur.interiorReturnZ,
                    camX = cur.interiorReturnX,
                    camZ = cur.interiorReturnZ + 1.2f,
                    playerFacing = 0f,
                    playerMoving = false,
                    interactTarget = null,
                    zoneName = "Purok Tirahan",
                    phase = GamePhase.PLAY,
                )
            }
            delay(200)
            emitState { it.copy(transitionAlpha = 0f) }
        }
    }

    private fun sleepUntilMorning() {
        sound.bayanihanUp()
        val firstMorning = !liveRenderState.onboarding.morningCutsceneDone
        emitState {
            it.copy(
                phase = GamePhase.TRANSITION,
                dialogue = null,
                transitionAlpha = 1f,
                waypoint = Waypoint(),
            )
        }
        viewModelScope.launch {
            delay(520)
            val house = liveRenderState.playerHouse
            val yardDist = houseYardClearDist(house)
            val (startX, startZ) = if (firstMorning) {
                // Start cleanly on the front steps outside the closed door leaf, then walk fully out past the fence
                house.porchWorldPos(houseExitStartDist(house))
            } else {
                house.porchWorldPos(yardDist)
            }
            val worldNow = liveRenderState.world
            val bogart = worldNow?.npcs?.firstOrNull { it.id == NpcId.BOGART }
            val nearBogartX = (bogart?.x ?: -27.2f) + 2.6f
            val nearBogartZ = (bogart?.z ?: 6.2f) + 1.4f
            val (migX, migZ) = if (hypot(nearBogartX - startX, nearBogartZ - startZ) >= 4.5f) {
                nearBogartX to nearBogartZ
            } else {
                house.porchWorldPos(yardDist + 4.8f)
            }
            val migFaceBogart = if (bogart != null) atan2(bogart.x - migX, bogart.z - migZ) else 0f
            val outRad = Math.toRadians(house.yawDeg.toDouble()).toFloat()
            val updatedWorld = if (firstMorning && worldNow != null) {
                worldNow.copy(
                    npcs = worldNow.npcs.map { n ->
                        if (n.id == NpcId.MIGUEL) n.copy(x = migX, z = migZ, facing = migFaceBogart, isMoving = false, walkCycle = 0f)
                        else n
                    }
                )
            } else worldNow

            emitState {
                it.copy(
                    world = updatedWorld,
                    clockMinutes = (7 * 60 + 30).toFloat(),
                    playerX = startX,
                    playerZ = startZ,
                    camX = startX,
                    camZ = startZ + 1.2f,
                    playerFacing = outRad,
                    playerMoving = false,
                    targetWalkPos = null,
                    phase = GamePhase.PLAY,
                    onboarding = it.onboarding.copy(
                        cousinStage = "done",
                        morningCutsceneStep = if (firstMorning) "walking_out" else it.onboarding.morningCutsceneStep,
                    ),
                )
            }
            delay(220)
            emitState { it.copy(transitionAlpha = 0f) }
            if (firstMorning) {
                triggerMorningCousinCutscene()
            } else {
                showToast("Magandang umaga! 7:30 AM na!")
            }
        }
    }

    // ---------------------------------------------------------
    // Eksena 3: Animated Morning Cutscene -> Starter Quest
    // ---------------------------------------------------------
    private fun triggerMorningCousinCutscene() {
        val name = liveRenderState.playerName
        viewModelScope.launch {
            // 1. Wait until the player has physically walked completely outside the doorway, steps & fence!
            var walkWaited = 0
            while (walkWaited < 35) {
                val st = liveRenderState
                val (clearX, clearZ) = st.playerHouse.porchWorldPos(houseYardClearDist(st.playerHouse))
                if (st.transitionAlpha == 0f && hypot(clearX - st.playerX, clearZ - st.playerZ) <= 0.22f) break
                delay(80)
                walkWaited++
            }
            delay(360)
            // 2. Sudden shout from Pinsan Miguel over near Kuya Bogart! Both turn toward each other!
            val cur = liveRenderState
            val miguel = cur.world?.npcs?.firstOrNull { it.id == NpcId.MIGUEL }
            val turnYaw = if (miguel != null) atan2(miguel.x - cur.playerX, miguel.z - cur.playerZ) else 0f
            val migTurnYaw = if (miguel != null) atan2(cur.playerX - miguel.x, cur.playerZ - miguel.z) else 0f
            sound.pickup()
            emitState {
                it.copy(
                    world = it.world?.copy(
                        npcs = it.world.npcs.map { n ->
                            if (n.id == NpcId.MIGUEL) n.copy(facing = migTurnYaw, hopTimer = 0.28f) else n
                        },
                    ),
                    playerMoving = false,
                    playerHopTimer = 0.24f,
                    playerExpression = Expression.SURPRISED,
                    playerFacing = turnYaw,
                    onboarding = it.onboarding.copy(
                        morningCutsceneStep = "shout",
                        miguelShoutVisible = true,
                        miguelShoutText = "Hoy, $name! Gising ka na pala!",
                    ),
                )
            }
            delay(1150)
            // 3. Miguel jogs over from near Kuya Bogart right up to the player!
            emitState {
                it.copy(
                    playerExpression = Expression.HAPPY,
                    onboarding = it.onboarding.copy(
                        morningCutsceneStep = "miguel_approach",
                    ),
                )
            }
            // Wait until Miguel walks up close (max ~5.0s safety)
            var waited = 0
            while (waited < 50) {
                val st = liveRenderState
                val m = st.world?.npcs?.firstOrNull { it.id == NpcId.MIGUEL } ?: break
                if (hypot(st.playerX - m.x, st.playerZ - m.z) <= 2.0f) break
                delay(100)
                waited++
            }
            bumpNpc(NpcId.MIGUEL, hop = true, talk = true)
            val trashLeft = liveRenderState.world?.items?.count { it.kind == ItemKind.TRASH && it.active } ?: 0
            val purokLine = if (trashLeft > 0) "May kalat sa tapat ni Aling Bebang ngayong umaga."
            else "Maaliwalas naman sa tapat ni Aling Bebang ngayong umaga."

            emitState {
                it.copy(
                    onboarding = it.onboarding.copy(
                        miguelShoutVisible = false,
                        morningCutsceneStep = "done",
                        cousinStage = "done",
                    ),
                    dialogue = DialogueState(
                        speaker = "Pinsan Miguel · Cousin",
                        badgeColor = Color(0xFF0EA5A5),
                        text = "Hoy, $name! Gising ka na pala!",
                        pages = listOf(
                            DialoguePage("Hoy, $name! Gising ka na pala! Akala ko tanghali na ang gising mo."),
                            DialoguePage("$purokLine Tara, tulungan natin ang barangay!"),
                            DialoguePage("Pumitas ka muna ng mangga o mangisda sa Sapa—i-ambag mo o itabi sa stash!"),
                        ),
                        choices = listOf(
                            DialogueChoice("Sige, game!", "Starter Quest", ChoiceStyle.PRIMARY) { finishMorningCutscene() },
                            DialogueChoice("Tingnan natin", style = ChoiceStyle.WARM) { finishMorningCutscene() },
                        ),
                    ),
                )
            }
        }
    }

    private fun finishMorningCutscene() {
        sound.bayanihanUp()
        emitState {
            it.copy(
                dialogue = null,
                playerHopTimer = 0.3f,
                onboarding = it.onboarding.copy(
                    morningCutsceneDone = true,
                    morningCutsceneStep = "done",
                    cousinStage = "done",
                    questActive = !it.onboarding.questDone,
                    questGathered = it.mangoes >= 1 || it.fishCount >= 1,
                    subBebangTrash = it.trashCleaned.coerceAtMost(3),
                ),
            )
        }
        showToast("Unang Quest active! (0/4)")
        syncStarterSubQuests()
    }

    private fun syncStarterSubQuests() {
        val cur = liveRenderState
        val ob = cur.onboarding
        val gathered = ob.questGathered || cur.mangoes >= 1 || cur.fishCount >= 1
        val trashCount = if (ob.subBebangDone) 3 else cur.trashCleaned.coerceAtMost(3)
        val shouldDebrief = ob.questActive && !ob.questDone && !ob.debriefPending &&
            gathered && ob.subAmbagDone && ob.subBebangDone && ob.subCardoDone

        emitState {
            it.copy(
                onboarding = ob.copy(
                    questGathered = gathered,
                    subBebangTrash = trashCount,
                    debriefPending = if (shouldDebrief) true else ob.debriefPending,
                    miguelShoutVisible = if (shouldDebrief) true else ob.miguelShoutVisible,
                    miguelShoutText = if (shouldDebrief) "Hoy, ${cur.playerName}! Kumusta yung ikot mo?" else ob.miguelShoutText,
                ),
            )
        }
        if (shouldDebrief) {
            sound.bayanihanUp()
            showToast("4/4 tapos! Balik kay Pinsan Miguel!")
        }
    }

    // ---------------------------------------------------------
    // Gathering & Fishing
    // ---------------------------------------------------------
    private fun collectMango(id: String) {
        val cur = liveRenderState
        val world = cur.world ?: return
        val item = world.items.firstOrNull { it.id == id && it.active } ?: return
        val updatedItems = world.items.map {
            if (it.id == id) it.copy(active = false, respawnTimer = 18f) else it
        }
        sound.pickup()
        spawnBurst(item.x, 1.0f, item.z, Color(0xFFFBBF24), 10)
        emitState {
            it.copy(
                world = world.copy(items = updatedItems),
                mangoes = it.mangoes + 1,
                playerHopTimer = 0.28f,
                playerExpression = Expression.JOY,
            )
        }
        triggerBump("mango")
        showToast("+1 Sweet Mango!")
        syncStarterSubQuests()
        persist()
    }

    private fun collectTrash(id: String) {
        val cur = liveRenderState
        val world = cur.world ?: return
        val item = world.items.firstOrNull { it.id == id && it.active } ?: return
        val updatedItems = world.items.map {
            if (it.id == id) it.copy(active = false, respawnTimer = 24f) else it
        }
        sound.pickup()
        spawnBurst(item.x, 0.7f, item.z, Color(0xFF2BB673), 10)
        val newTrash = cur.trashCleaned + 1
        emitState {
            it.copy(
                world = world.copy(items = updatedItems),
                trashCleaned = newTrash,
                trashToReport = it.trashToReport + 1,
                playerHopTimer = 0.26f,
            )
        }
        triggerBump("trash")
        if (!cur.isVisitor) {
            applyHomeBayanihanDelta(2)
            showToast("Kalat nalinis! (${newTrash.coerceAtMost(3)}/3)")
        } else {
            showToast("Kalat napulot! I-report para sa ₱15 tip")
        }
        syncStarterSubQuests()
        persist()
    }

    private fun startFishing(id: String) {
        val cur = liveRenderState
        val item = cur.world?.items?.firstOrNull { it.id == id && it.active } ?: return
        sound.splash()
        emitState {
            it.copy(
                playerFacing = atan2(item.x - it.playerX, item.z - it.playerZ),
                fishing = FishingState(
                    itemId = item.id,
                    stage = FishingStage.CAST,
                    statusText = "Ibinabato ang pain...",
                    actionLabel = "Casting...",
                    waitDuration = 1.6f + Random.nextFloat() * 1.4f,
                    castX = item.x,
                    castZ = item.z,
                ),
            )
        }
    }

    fun handleFishingAction() {
        val cur = liveRenderState
        val f = cur.fishing ?: return
        when (f.stage) {
            FishingStage.CAST -> Unit
            FishingStage.WAIT -> endFishing(false, "Ay! Napaaga ka ng hila—lumangoy palayo ang isda!")
            FishingStage.BITE -> {
                sound.splash()
                spawnBurst(f.castX, 0.2f, f.castZ, Color(0xFFE0F2FE), 9)
                emitState {
                    it.copy(
                        fishing = f.copy(
                            stage = FishingStage.REEL,
                            timer = 0f,
                            zoneWidth = 0.32f,
                            zoneStart = 0.22f + Random.nextFloat() * 0.26f,
                            markerPos = 0.06f,
                            markerDir = 1f,
                            markerSpeed = 1.15f,
                            statusText = "HILA SA GREEN!",
                            actionLabel = "HILA!",
                        )
                    )
                }
            }
            FishingStage.REEL -> {
                val hit = f.markerPos in f.zoneStart..(f.zoneStart + f.zoneWidth)
                if (hit) {
                    val nh = f.hits + 1
                    spawnBurst(f.castX, 0.25f, f.castZ, Color(0xFF38BDF8), 8)
                    if (nh >= f.hitsNeeded) {
                        endFishing(true, null)
                    } else {
                        sound.pickup()
                        emitState {
                            it.copy(
                                fishing = f.copy(
                                    hits = nh,
                                    jerkTimer = 0.22f,
                                    zoneWidth = 0.25f,
                                    zoneStart = 0.16f + Random.nextFloat() * 0.42f,
                                    markerSpeed = 1.52f,
                                    statusText = "Isa pa! Hila sa green!",
                                )
                            )
                        }
                    }
                } else {
                    val nm = f.misses + 1
                    sound.selfishDown()
                    if (nm >= f.maxMisses) {
                        endFishing(false, "Sablay sa timing—nakatakas ang isda!")
                    } else {
                        emitState {
                            it.copy(
                                fishing = f.copy(misses = nm, statusText = "Sablay! Ingat sa linya!")
                            )
                        }
                    }
                }
            }
        }
    }

    fun cancelFishing() {
        emitState { it.copy(fishing = null) }
    }

    private fun endFishing(success: Boolean, msg: String?) {
        val cur = liveRenderState
        val f = cur.fishing ?: return
        val world = cur.world ?: return
        val item = world.items.firstOrNull { it.id == f.itemId } ?: return
        if (success) {
            val caught = GameCatalog.rollFishSpecies(item.habitat)
            val updatedItems = world.items.map {
                if (it.id == item.id) it.copy(active = false, respawnTimer = 11f, fleeing = false) else it
            }
            sound.bayanihanUp()
            spawnBurst(item.x, 0.4f, item.z, caught.species.bodyColor, 14)
            emitState {
                it.copy(
                    world = world.copy(items = updatedItems),
                    fishBag = it.fishBag + caught,
                    discoveredFishIds = it.discoveredFishIds + caught.species.id,
                    fishing = null,
                    catchReveal = caught,
                    playerHopTimer = 0.4f,
                    playerExpression = Expression.JOY,
                )
            }
            triggerBump("fish")
            syncStarterSubQuests()
            persist()
        } else {
            val dx = item.x - cur.playerX
            val dz = item.z - cur.playerZ
            val len = hypot(dx, dz).coerceAtLeast(0.1f)
            val updatedItems = world.items.map {
                if (it.id == item.id) it.copy(fleeing = true, fleeTimer = 0.72f, fleeVx = (dx / len) * 6f, fleeVz = (dz / len) * 6f)
                else it
            }
            sound.selfishDown()
            emitState {
                it.copy(
                    world = world.copy(items = updatedItems),
                    fishing = null,
                    playerExpression = Expression.SURPRISED,
                )
            }
            if (msg != null) showToast(msg)
        }
    }

    fun closeCatchReveal() {
        sound.click()
        emitState { it.copy(catchReveal = null) }
    }

    // ---------------------------------------------------------
    // Jeepney Inter-Barangay Travel
    // ---------------------------------------------------------
    private fun openJeepneyDialogue(jeep: ParkedJeepney) {
        if (jeep.isCurrent) {
            showDialogue(
                DialogueState(
                    speaker = "Manong · ${jeep.label}",
                    badgeColor = jeep.primary,
                    text = "Haha, dito ka na sa ${jeep.label}, 'tol! Gusto mo bang pumasyal sa Town Plaza (Bayan)?",
                    choices = listOf(
                        DialogueChoice("Town Plaza", "Bayan / Hub", ChoiceStyle.PRIMARY) { enterTownPlaza() },
                        DialogueChoice("Got it", style = ChoiceStyle.DARK) { closeDialogue() },
                    ),
                )
            )
            return
        }
        val goingHome = jeep.key == liveRenderState.homeTheme
        showDialogue(
            DialogueState(
                speaker = "Manong · ${jeep.label}",
                badgeColor = jeep.primary,
                text = if (goingHome) {
                    "Sakay na, 'tol! Balik sa ${jeep.label}, o daan muna sa Town Plaza (Bayan)?"
                } else {
                    "Byaheng ${jeep.label} na—o gusto mo munang pumasyal sa Town Plaza (Bayan)?"
                },
                choices = listOf(
                    DialogueChoice(
                        label = if (goingHome) "Go home" else "Visit",
                        sub = if (goingHome) jeep.key.shortLabel else "Trade Only",
                        style = ChoiceStyle.PRIMARY,
                    ) { transitionToBarangay(jeep.key, isFirstEntry = false) },
                    DialogueChoice("Town Plaza", "Bayan / Hub", ChoiceStyle.WARM) { enterTownPlaza() },
                    DialogueChoice("Leave", style = ChoiceStyle.DARK) { closeDialogue() },
                ),
            )
        )
    }

    // ---------------------------------------------------------
    // NPC Dialogues (Home Quests + Visitor Trade-Only Mode!)
    // ---------------------------------------------------------
    private fun openNpcDialogue(npc: NpcEntity) {
        val cur = liveRenderState
        bumpNpc(npc.id, hop = false, talk = true)

        if (npc.id == NpcId.MIGUEL) {
            openMiguelDialogue(npc)
            return
        }

        if (cur.isVisitor) {
            openVisitorTradeDialogue(npc)
            return
        }

        // Eksena 2: Meet-and-greet before morning starter quest
        if (cur.onboarding.cousinStage != "done") {
            openIntroMeetDialogue(npc)
            return
        }

        when (npc.id) {
            NpcId.BEBANG -> {
                if (!cur.onboarding.subBebangDone) openBebangCleanPrompt(npc)
                else openBebangFollowup(npc)
            }
            NpcId.CARDO -> openCardoStatusDialogue(npc)
            NpcId.BOGART -> {
                if (!cur.onboarding.bogartFlavorSeen && cur.mangoes == 0 && cur.fishCount == 0) openBogartTravelTeaser(npc)
                else openBogartAmbagFollowup(npc)
            }
            NpcId.MIGUEL -> Unit
        }
    }

    private fun openMiguelDialogue(npc: NpcEntity) {
        val cur = liveRenderState
        val ob = cur.onboarding
        if (!cur.isVisitor && (ob.cousinStage == "greeting" || ob.cousinStage == "meet_folks")) {
            val metCount = ob.metNpcs.size
            showDialogue(
                DialogueState(
                    speaker = "Pinsan Miguel · Cousin",
                    badgeColor = npc.badgeColor,
                    text = "Magpakilala muna tayo kina Kapitan Cardo, Aling Bebang, at Kuya Bogart sa Taniman ($metCount/3)!",
                    choices = listOf(DialogueChoice("Sige!", style = ChoiceStyle.PRIMARY) { closeDialogue() }),
                )
            )
            return
        }
        if (!cur.isVisitor && ob.cousinStage == "escort_house") {
            showDialogue(
                DialogueState(
                    speaker = "Pinsan Miguel · Cousin",
                    badgeColor = npc.badgeColor,
                    text = "Sundan mo lang ako papunta sa bahay ko—malapit lang sa Purok Tirahan!",
                    choices = listOf(
                        DialogueChoice("Sige, sundan kita", style = ChoiceStyle.PRIMARY) { closeDialogue() },
                    ),
                )
            )
            return
        }
        if (ob.debriefPending && !ob.debriefDone) {
            sound.fiesta()
            spawnBurst(npc.x, 1.5f, npc.z, Color(0xFF2BB673), 14)
            emitState {
                it.copy(
                    coins = it.coins + 50,
                    onboarding = ob.copy(
                        debriefPending = false,
                        debriefDone = true,
                        questDone = true,
                        questActive = false,
                        miguelShoutVisible = false,
                    ),
                    phone = it.phone.copy(
                        unlockedMemories = it.phone.unlockedMemories + "chapter1",
                    ),
                )
            }
            triggerBump("coins")
            applyHomeBayanihanDelta(10)
            showDialogue(
                DialogueState(
                    speaker = "Pinsan Miguel · Chapter 1",
                    badgeColor = npc.badgeColor,
                    text = "Hoy, ${cur.playerName}! Ayos ah, tapos mo na ang unang ikot! Ramdam na ng purok ang Bayanihan vibes mo.",
                    pages = listOf(
                        DialoguePage("Hoy, ${cur.playerName}! Ayos ah, tapos mo na ang unang ikot sa barangay!"),
                        DialoguePage("Ramdam na ng purok ang Bayanihan mo. Keep it up—bawat ambag, umaangat ang meter!"),
                    ),
                    choices = listOf(
                        DialogueChoice("Salamat, pinsan!", "+₱50 · +10", ChoiceStyle.PRIMARY) {
                            startPhoneCallbackCutscene(npc)
                        },
                    ),
                )
            )
            persist()
            return
        }
        showDialogue(
            DialogueState(
                speaker = "Pinsan Miguel · Cousin",
                badgeColor = npc.badgeColor,
                text = "Kumusta na, ${cur.playerName}? Subukan mong mamitas ng mangga, mangisda sa pier, o mag-ambag kina Aling Bebang at Kuya Bogart!",
                choices = listOf(
                    DialogueChoice("I-pin Paradahan", "North · Jeep", ChoiceStyle.WARM) {
                        pinWaypoint("paradahan", 0f, -15.6f, "Paradahan (North)")
                        showToast("Paradahan pinned · Sundan ang golden dots!")
                        closeDialogue()
                    },
                    DialogueChoice("Sige!", style = ChoiceStyle.PRIMARY) { closeDialogue() },
                ),
            )
        )
    }

    private fun openBebangCleanPrompt(npc: NpcEntity) {
        val cur = liveRenderState
        val curTrash = cur.trashCleaned.coerceAtMost(3)
        if (curTrash >= 3) {
            showDialogue(
                DialogueState(
                    speaker = "${npc.name} · ${npc.role}",
                    badgeColor = npc.badgeColor,
                    text = "Buk-buk-buk! Uy suki, tapos mo na palang linisin ang 3/3 kalat sa labas! I-confirm na natin sa listahan ng tindahan?",
                    choices = listOf(
                        DialogueChoice("Kumpirmahin (3/3)", "+6 Bayanihan", ChoiceStyle.PRIMARY) { confirmBebangClean(npc) },
                        DialogueChoice("Mamaya na", style = ChoiceStyle.DARK) { closeDialogue() },
                    ),
                )
            )
            return
        }
        showDialogue(
            DialogueState(
                speaker = "${npc.name} · ${npc.role}",
                badgeColor = npc.badgeColor,
                text = "Buk-buk-buk! Uy suki, makalat sa tapat ng sari-sari store ko ($curTrash/3). Tulungan mo muna akong magpulot ng 3 kalat?",
                choices = listOf(
                    DialogueChoice("I-pin Kalat", "Hanapin sa plaza", ChoiceStyle.WARM) {
                        val trash = cur.world?.items?.firstOrNull { it.kind == ItemKind.TRASH && it.active }
                        if (trash != null) pinWaypoint("trash", trash.x, trash.z, "Kalat")
                        showToast("Sundan ang golden dots para sa kalat!")
                        closeDialogue()
                    },
                    DialogueChoice("Mamaya na", style = ChoiceStyle.DARK) { closeDialogue() },
                ),
            )
        )
    }

    private fun confirmBebangClean(npc: NpcEntity) {
        applyHomeBayanihanDelta(6)
        sound.bayanihanUp()
        bumpNpc(npc.id, hop = true, talk = true)
        spawnBurst(npc.x, 1.5f, npc.z, Color(0xFF2BB673), 12)
        emitState {
            it.copy(
                trashToReport = 0,
                onboarding = it.onboarding.copy(subBebangDone = true, subBebangTrash = 3, bebangCleanDone = true),
            )
        }
        syncStarterSubQuests()
        persist()
        showDialogue(
            DialogueState(
                speaker = "${npc.name} · ${npc.role}",
                badgeColor = npc.badgeColor,
                text = "Buk-buk-buk! Confirm na ang 3/3 kalat—ang kintab na ng tapat ko! Maraming salamat, suki!",
                choices = listOf(DialogueChoice("Walang anuman!", style = ChoiceStyle.PRIMARY) { closeDialogue() }),
            )
        )
    }

    private fun openBebangFollowup(npc: NpcEntity) {
        val cur = liveRenderState
        if (cur.mangoes > 0 || cur.fishCount > 0) {
            openAmbagExchange(
                npc = npc,
                prompt = "Buk-buk-buk! Malinis na ang tapat, salamat ulit suki! May extra ka bang pagkain para sa meryenda ng kapitbahay?",
                shareOk = { item -> "Ay bongga! Salamat sa $item, suki! Libre ka na sa kwentuhan bukas, buk-buk-buk!" },
            )
        } else {
            showDialogue(
                DialogueState(
                    speaker = "${npc.name} · ${npc.role}",
                    badgeColor = npc.badgeColor,
                    text = "Buk-buk-buk! Ang presko na ng tapat ng tindahan ko, salamat suki! Balik ka lang kung may kailangan o kwento ka!",
                    choices = listOf(DialogueChoice("Sige, balik ako", style = ChoiceStyle.PRIMARY) { closeDialogue() }),
                )
            )
        }
    }

    private fun openCardoStatusDialogue(npc: NpcEntity) {
        val cur = liveRenderState
        val tier = when {
            cur.bayanihan >= 70 -> "Fiesta Ready!"
            cur.bayanihan <= 30 -> "Nag-aalangan"
            else -> "Masigla"
        }
        showDialogue(
            DialogueState(
                speaker = "${npc.name} · Purok Bulletin",
                badgeColor = npc.badgeColor,
                text = "Magandang araw, ka-barangay! Mabilisan purok check-in lang para sa ${cur.theme.displayName} (${cur.bayanihan}% - $tier). Pakitingnan at kumpirmahin ang barangay bulletin reminder natin.",
                choices = listOf(
                    DialogueChoice("Noted, Kap!", "Check-in", ChoiceStyle.PRIMARY) {
                        sound.pickup()
                        bumpNpc(npc.id, hop = true, talk = true)
                        spawnBurst(npc.x, 1.5f, npc.z, Color(0xFFFBBF24), 8)
                        emitState {
                            it.copy(onboarding = it.onboarding.copy(subCardoDone = true, cardoStatusSeen = true))
                        }
                        syncStarterSubQuests()
                        showToast("Sub-quest done: Kapitan Cardo · Status (1/1)!")
                        closeDialogue()
                    },
                    DialogueChoice("Close", style = ChoiceStyle.DARK) { closeDialogue() },
                ),
            )
        )
    }

    private fun openBogartTravelTeaser(npc: NpcEntity) {
        val others = BarangayKey.entries.filter { it != liveRenderState.theme }
        // Pure flavor text / ambient dialogue — NOT part of the quest, ONLY ONE choice: "Oo"!
        showDialogue(
            DialogueState(
                speaker = "${npc.name} · ${npc.role}",
                badgeColor = npc.badgeColor,
                text = "Arf! Alam mo ba, sa North sa Paradahan may mga jeep pa-${others[0].shortLabel} at ${others[1].shortLabel}?",
                pages = listOf(
                    DialoguePage("Arf! Busy ako sa taniman ngayon, bro—pero share ko lang."),
                    DialoguePage("Sa North sa Paradahan, may mga jeep kung gusto mong bumisita sa ${others[0].shortLabel} o ${others[1].shortLabel}."),
                ),
                choices = listOf(
                    DialogueChoice("Oo", style = ChoiceStyle.PRIMARY) {
                        emitState { it.copy(onboarding = it.onboarding.copy(bogartFlavorSeen = true)) }
                        closeDialogue()
                    },
                ),
            )
        )
    }

    private fun openBogartAmbagFollowup(npc: NpcEntity) {
        val cur = liveRenderState
        val pinChoice = if (cur.waypoint.active && cur.waypoint.kind == "paradahan") {
            DialogueChoice("Tanggalin pin", style = ChoiceStyle.DARK) {
                clearWaypoint()
                closeDialogue()
            }
        } else {
            DialogueChoice("I-pin Paradahan", "North", ChoiceStyle.WARM) {
                pinWaypoint("paradahan", 0f, -15.6f, "Paradahan (North)")
                showToast("Paradahan pinned!")
                closeDialogue()
            }
        }
        if (cur.mangoes > 0 || cur.fishCount > 0) {
            val itemName = if (cur.mangoes > 0) "Mango" else cur.fishBag.firstOrNull()?.name ?: "pagkain"
            openAmbagExchange(
                npc = npc,
                prompt = "Arf! Uy, may extra ka palang $itemName d'yan, bro. I-share mo ba sa tropa o itabi muna sa stash mo?",
                shareOk = { item -> "Woof! Solid ka talaga, 'tol! Thank you sa sweet $item! Best neighbor ever!" },
                extra = listOf(pinChoice),
            )
        } else {
            showDialogue(
                DialogueState(
                    speaker = "${npc.name} · ${npc.role}",
                    badgeColor = npc.badgeColor,
                    text = "Arf! Chill lang sa bench, bro. Kung trip mong lumabas, nasa North lang yung Paradahan. 'Pag may mangga o isda ka na, chika tayo ulit.",
                    choices = listOf(pinChoice, DialogueChoice("Dito muna", style = ChoiceStyle.PRIMARY) { closeDialogue() }),
                )
            )
        }
    }

    private fun openAmbagExchange(
        npc: NpcEntity,
        prompt: String,
        shareOk: (String) -> String,
        extra: List<DialogueChoice> = emptyList(),
    ) {
        val cur = liveRenderState
        val itemLabel = when {
            cur.gulayCount > 0 -> "1 Gulay"
            cur.mangoes > 0 -> "1 Mango"
            else -> cur.fishBag.firstOrNull()?.name ?: "Item"
        }
        val choices = mutableListOf(
            DialogueChoice("Share $itemLabel", "+6 Bayanihan", ChoiceStyle.PRIMARY) {
                val stateNow = liveRenderState
                val given = when {
                    stateNow.gulayCount > 0 -> {
                        emitState { it.copy(gulayCount = it.gulayCount - 1, onboarding = it.onboarding.copy(subAmbagDone = true)) }
                        triggerBump("gulay")
                        "Sariwang Gulay"
                    }
                    stateNow.mangoes > 0 -> {
                        emitState { it.copy(mangoes = it.mangoes - 1, onboarding = it.onboarding.copy(subAmbagDone = true)) }
                        triggerBump("mango")
                        "Mango"
                    }
                    stateNow.fishBag.isNotEmpty() -> {
                        val f = stateNow.fishBag.first()
                        emitState { it.copy(fishBag = it.fishBag.drop(1), onboarding = it.onboarding.copy(subAmbagDone = true)) }
                        triggerBump("fish")
                        f.name
                    }
                    else -> null
                }
                if (given != null) {
                    if (liveRenderState.phone.bogartQuestStatus == QuestStatus.ACTIVE && !liveRenderState.phone.bogartAmbagDone) {
                        emitState { it.copy(phone = it.phone.copy(bogartAmbagDone = true)) }
                        checkBogartQuestComplete()
                    }
                    applyHomeBayanihanDelta(6)
                    sound.bayanihanUp()
                    bumpNpc(npc.id, hop = true, talk = true)
                    spawnBurst(npc.x, 1.5f, npc.z, Color(0xFFFFC300), 11)
                    syncStarterSubQuests()
                    persist()
                    showDialogue(
                        DialogueState(
                            speaker = "${npc.name} · ${npc.role}",
                            badgeColor = npc.badgeColor,
                            text = shareOk(given),
                            choices = listOf(DialogueChoice("Anytime!", style = ChoiceStyle.PRIMARY) { closeDialogue() }),
                        )
                    )
                }
            },
            DialogueChoice("Keep", "-12 Selfish", ChoiceStyle.SELFISH) {
                applyHomeBayanihanDelta(-12)
                sound.selfishDown()
                bumpNpc(npc.id, hop = false, talk = true, shake = true)
                spawnBurst(npc.x, 1.5f, npc.z, Color(0xFF94A3B8), 8)
                emitState { it.copy(onboarding = it.onboarding.copy(subAmbagDone = true)) }
                syncStarterSubQuests()
                persist()
                showDialogue(
                    DialogueState(
                        speaker = "${npc.name} · ${npc.role}",
                        badgeColor = npc.badgeColor,
                        text = npc.selfishLine,
                        choices = listOf(DialogueChoice("Sorry...", style = ChoiceStyle.DARK) { closeDialogue() }),
                    )
                )
            },
        )
        choices.addAll(extra)
        showDialogue(
            DialogueState(
                speaker = "${npc.name} · Ambag",
                badgeColor = npc.badgeColor,
                text = prompt,
                choices = choices,
            )
        )
    }

    private fun openVisitorTradeDialogue(npc: NpcEntity) {
        showDialogue(
            DialogueState(
                speaker = "${npc.name} · Trade Only",
                badgeColor = Color(0xFFD97706),
                text = npc.greet,
                choices = listOf(
                    DialogueChoice("Trade", style = ChoiceStyle.PRIMARY) { openVisitorTradeMenu(npc) },
                    DialogueChoice("Comeback", style = ChoiceStyle.WARM) {
                        sound.click()
                        bumpNpc(npc.id, hop = true, talk = true)
                        showToast("Trade-only rivalry! Home meter unchanged.")
                        showDialogue(
                            DialogueState(
                                speaker = "${npc.name} · Friendly Rivalry",
                                badgeColor = Color(0xFFD97706),
                                text = npc.visitorTease,
                                choices = listOf(
                                    DialogueChoice("Trade", style = ChoiceStyle.PRIMARY) { openVisitorTradeMenu(npc) },
                                    DialogueChoice("Leave", style = ChoiceStyle.DARK) { closeDialogue() },
                                ),
                            )
                        )
                    },
                    DialogueChoice("Leave", style = ChoiceStyle.DARK) { closeDialogue() },
                ),
            )
        )
    }

    private fun openVisitorTradeMenu(npc: NpcEntity) {
        val cur = liveRenderState
        val choices = mutableListOf<DialogueChoice>()
        when (npc.id) {
            NpcId.BOGART -> {
                if (cur.mangoes > 0) {
                    choices += DialogueChoice("Swap Mango", "→ Bangus", ChoiceStyle.PRIMARY) {
                        val bangus = CaughtFish(GameCatalog.FISH_TYPES.first(), 38)
                        emitState {
                            it.copy(
                                mangoes = it.mangoes - 1,
                                fishBag = it.fishBag + bangus,
                                discoveredFishIds = it.discoveredFishIds + bangus.species.id,
                            )
                        }
                        sound.pickup()
                        triggerBump("fish")
                        showToast("Swapped: -1 Mango, +1 Bangus")
                        persist()
                        openVisitorTradeMenu(npc)
                    }
                }
                choices += DialogueChoice("Report Trash", if (cur.trashToReport > 0) "+₱15" else "Need 1", ChoiceStyle.WARM, enabled = cur.trashToReport > 0) {
                    emitState { it.copy(trashToReport = it.trashToReport - 1, coins = it.coins + 15) }
                    sound.pickup()
                    triggerBump("coins")
                    bumpNpc(npc.id, hop = true, talk = true)
                    showToast("+₱15 tip (Trade Only)")
                    persist()
                    showDialogue(
                        DialogueState(
                            speaker = "${npc.name} · Trade Only",
                            badgeColor = Color(0xFFD97706),
                            text = "Solid trade, bro! Salamat sa pagtulong maglinis—eto ₱15 tip mo. Next time dalhan mo ko chika mula ${cur.homeTheme.displayName} ha!",
                            choices = listOf(
                                DialogueChoice("Trade pa", style = ChoiceStyle.PRIMARY) { openVisitorTradeMenu(npc) },
                                DialogueChoice("Salamat!", style = ChoiceStyle.DARK) { closeDialogue() },
                            ),
                        )
                    )
                }
            }
            NpcId.BEBANG -> {
                val bestFish = cur.fishBag.maxByOrNull { it.value }
                if (bestFish != null) {
                    choices += DialogueChoice("Sell ${bestFish.name}", "+₱${bestFish.value}", ChoiceStyle.PRIMARY) {
                        emitState { it.copy(fishBag = it.fishBag - bestFish, coins = it.coins + bestFish.value) }
                        sound.pickup()
                        triggerBump("coins")
                        showToast("+₱${bestFish.value} (-1 ${bestFish.name})")
                        persist()
                        openVisitorTradeMenu(npc)
                    }
                } else {
                    choices += DialogueChoice("Sell Mango", if (cur.mangoes > 0) "+₱20" else "Need 1", ChoiceStyle.PRIMARY, enabled = cur.mangoes > 0) {
                        emitState { it.copy(mangoes = it.mangoes - 1, coins = it.coins + 20) }
                        sound.pickup()
                        triggerBump("coins")
                        showToast("+₱20 (-1 Mango)")
                        persist()
                        openVisitorTradeMenu(npc)
                    }
                }
                choices += DialogueChoice("Buy Mango", if (cur.coins >= 15) "-₱15" else "Need ₱15", ChoiceStyle.WARM, enabled = cur.coins >= 15) {
                    emitState { it.copy(coins = it.coins - 15, mangoes = it.mangoes + 1) }
                    sound.pickup()
                    triggerBump("mango")
                    showToast("+1 Mango (-₱15)")
                    persist()
                    openVisitorTradeMenu(npc)
                }
            }
            else -> {
                val bestFish = cur.fishBag.maxByOrNull { it.value }
                choices += DialogueChoice(
                    label = if (bestFish != null) "Sell ${bestFish.name}" else "Sell Mango",
                    sub = if (bestFish != null) "+₱${bestFish.value}" else if (cur.mangoes > 0) "+₱20" else "Need item",
                    style = ChoiceStyle.PRIMARY,
                    enabled = bestFish != null || cur.mangoes > 0,
                ) {
                    if (bestFish != null) {
                        emitState { it.copy(fishBag = it.fishBag - bestFish, coins = it.coins + bestFish.value) }
                        showToast("+₱${bestFish.value} (-1 ${bestFish.name})")
                    } else {
                        emitState { it.copy(mangoes = it.mangoes - 1, coins = it.coins + 20) }
                        showToast("+₱20 (-1 Mango)")
                    }
                    sound.pickup()
                    triggerBump("coins")
                    persist()
                    openVisitorTradeMenu(npc)
                }
            }
        }
        choices += DialogueChoice("Back", style = ChoiceStyle.DARK) { openVisitorTradeDialogue(npc) }
        showDialogue(
            DialogueState(
                speaker = "${npc.name} · Trade Only",
                badgeColor = Color(0xFFD97706),
                text = "Pili ng palit—walang meter change dito!",
                choices = choices,
            )
        )
    }

    // ---------------------------------------------------------
    // Helpers
    // ---------------------------------------------------------
    private fun applyHomeBayanihanDelta(delta: Int) {
        val cur = liveRenderState
        val home = cur.homeTheme
        val oldVal = cur.barangayMeters[home] ?: 50
        val newVal = (oldVal + delta).coerceIn(0, 100)
        val newMeters = cur.barangayMeters.toMutableMap().apply { put(home, newVal) }
        val displayed = if (cur.isVisitor) cur.bayanihan else newVal
        emitState {
            it.copy(
                barangayMeters = newMeters,
                bayanihan = displayed,
                phone = if (!cur.isVisitor && newVal >= 75) {
                    it.phone.copy(unlockedMemories = it.phone.unlockedMemories + "fiesta")
                } else it.phone,
            )
        }

        if (!cur.isVisitor) {
            when {
                newVal >= 70 && lastBandState != "fiesta" -> {
                    lastBandState = "fiesta"
                    if (cur.phase == GamePhase.PLAY) {
                        sound.fiesta()
                        showToast("Fiesta vibes! Banderitas unlocked!")
                    }
                }
                newVal <= 30 && lastBandState != "selfish" -> {
                    lastBandState = "selfish"
                    if (cur.phase == GamePhase.PLAY) {
                        showToast("Lumalaganap ang Kanya-Kanya... NPCs are gossiping!")
                    }
                }
                newVal in 31..69 -> lastBandState = "normal"
            }
        }
    }

    private fun showDialogue(d: DialogueState) {
        emitState { it.copy(dialogue = d) }
    }

    fun closeDialogue() {
        sound.click()
        emitState { it.copy(dialogue = null) }
    }

    private fun pinWaypoint(kind: String, x: Float, z: Float, label: String) {
        emitState { it.copy(waypoint = Waypoint(true, kind, x, z, label)) }
    }

    private fun clearWaypoint() {
        emitState { it.copy(waypoint = Waypoint()) }
    }

    private fun bumpNpc(id: NpcId, hop: Boolean, talk: Boolean, shake: Boolean = false) {
        val world = liveRenderState.world ?: return
        val updated = world.npcs.map {
            if (it.id == id) it.copy(
                hopTimer = if (hop) 0.65f else it.hopTimer,
                talkTimer = if (talk) 0.9f else it.talkTimer,
                shakeTimer = if (shake) 0.7f else it.shakeTimer,
                expression = if (shake) Expression.SKEPTICAL else Expression.JOY,
            ) else it
        }
        emitState { it.copy(world = world.copy(npcs = updated)) }
    }

    private fun spawnBurst(x: Float, y: Float, z: Float, color: Color, count: Int) {
        val list = List(count) { i ->
            val a = (i.toFloat() / count) * 6.28318f + Random.nextFloat() * 0.4f
            val sp = 1.6f + Random.nextFloat() * 2.2f
            BurstParticle(
                x = x,
                y = y,
                z = z,
                vx = cos(a) * sp,
                vy = 3.2f + Random.nextFloat() * 2.4f,
                vz = sin(a) * sp,
                color = color,
                life = 0.75f + Random.nextFloat() * 0.3f,
                maxLife = 1.0f,
                size = 5f + Random.nextFloat() * 5f,
            )
        }
        emitState { it.copy(particles = (it.particles + list).takeLast(80)) }
    }

    private fun showToast(msg: String) {
        val token = ++toastToken
        emitState { it.copy(toastMessage = msg) }
        viewModelScope.launch {
            delay(2600)
            if (toastToken == token) {
                emitState { it.copy(toastMessage = null) }
            }
        }
    }

    private fun triggerBump(row: String) {
        val token = ++bumpToken
        emitState { it.copy(bumpRow = row) }
        viewModelScope.launch {
            delay(360)
            if (bumpToken == token) {
                emitState { it.copy(bumpRow = null) }
            }
        }
    }

    fun resetProgress() {
        sound.click()
        val cur = liveRenderState
        val keepQuality = cur.graphicsQuality
        val keepMuted = cur.muted
        val keepFxaa = cur.fxaaEnabled
        val keepTiltShift = cur.tiltShiftEnabled
        val keepAutoRes = cur.autoResolutionEnabled
        val keepResPct = cur.resolutionScalePct
        val keepRtShadows = cur.realtimeShadowsEnabled
        val keepPlanarShadows = cur.planarShadowsEnabled
        val keepGi = cur.globalIlluminationEnabled
        val keepClouds = cur.cloudShadowsEnabled
        val keepDetail = cur.surfaceDetailEnabled
        val keepScale = cur.resolutionScaleMode
        repository.clear()
        lastBandState = "normal"
        emitState {
            GameUiState(
                muted = keepMuted,
                graphicsQuality = keepQuality,
                fxaaEnabled = keepFxaa,
                tiltShiftEnabled = keepTiltShift,
                autoResolutionEnabled = keepAutoRes,
                resolutionScalePct = keepResPct,
                realtimeShadowsEnabled = keepRtShadows,
                planarShadowsEnabled = keepPlanarShadows,
                globalIlluminationEnabled = keepGi,
                cloudShadowsEnabled = keepClouds,
                surfaceDetailEnabled = keepDetail,
                resolutionScaleMode = keepScale,
                world = WorldBuilder.buildWorld(BarangayKey.BAYBAYIN, BarangayKey.BAYBAYIN),
                vehicles = WorldBuilder.initialVehicles(),
            )
        }
        persist()
        startIntroDialogue()
    }

    private fun persist() {
        repository.save(liveRenderState)
    }

    // ---------------------------------------------------------
    // In-Game Phone, BarangayChat, Notes, Inventory & Gallery
    // ---------------------------------------------------------
    private fun startPhoneCallbackCutscene(npc: NpcEntity) {
        emitState {
            it.copy(
                dialogue = null,
                onboarding = it.onboarding.copy(
                    phoneGiftCutsceneStep = "waiting_call_back",
                ),
            )
        }
        viewModelScope.launch {
            // Animal Crossing / Pokémon beat: let the player start walking away (~2.0s) first!
            delay(2000L)
            val cur = liveRenderState
            if (cur.phase != GamePhase.PLAY || cur.phone.gifted) return@launch
            val miguel = cur.world?.npcs?.firstOrNull { it.id == NpcId.MIGUEL } ?: npc
            val turnPlayerYaw = atan2(miguel.x - cur.playerX, miguel.z - cur.playerZ)
            val turnMiguelYaw = atan2(cur.playerX - miguel.x, cur.playerZ - miguel.z)
            sound.pickup()
            emitState {
                it.copy(
                    dialogue = null,
                    playerMoving = false,
                    playerHopTimer = 0.25f,
                    playerExpression = Expression.SURPRISED,
                    playerFacing = turnPlayerYaw,
                    world = it.world?.copy(
                        npcs = it.world.npcs.map { n ->
                            if (n.id == NpcId.MIGUEL) n.copy(facing = turnMiguelYaw, hopTimer = 0.28f, isMoving = false) else n
                        },
                    ),
                    onboarding = it.onboarding.copy(
                        phoneGiftCutsceneStep = "call_back",
                        miguelShoutVisible = true,
                        miguelShoutText = "Ay naku, sandali lang!",
                    ),
                )
            }
            delay(720L)
            val latestMiguel = liveRenderState.world?.npcs?.firstOrNull { it.id == NpcId.MIGUEL } ?: miguel
            emitState {
                it.copy(playerExpression = Expression.HAPPY)
            }
            openPhoneGiftDialogue(latestMiguel)
        }
    }

    private fun openPhoneGiftDialogue(npc: NpcEntity) {
        sound.pickup()
        showDialogue(
            DialogueState(
                speaker = "Pinsan Miguel · Regalo",
                badgeColor = npc.badgeColor,
                text = "Ay naku, sandali lang!\nKakapansin ko lang—basag na\npala 'yang lumang phone mo.",
                pages = listOf(
                    DialoguePage("Ay naku, sandali lang!\nKakapansin ko lang—basag na\npala 'yang lumang phone mo."),
                    DialoguePage("Eto, may extra pa ako rito.\nHuwag mo nang isipin ang bayad—\npara sa isla mo na 'yan."),
                    DialoguePage("Nand'yan na ang BarangayChat,\nNotes, Inventory, at Gallery.\nIkot ka muna; tatawag lang ako."),
                ),
                choices = listOf(
                    DialogueChoice("Salamat, pinsan!", "Free Roam", ChoiceStyle.PRIMARY) {
                        finishPhoneGift()
                    },
                ),
            )
        )
    }

    private fun finishPhoneGift() {
        sound.bayanihanUp()
        val nowTime = liveRenderState.formattedTime
        val initialThreads = buildBaseChatThreads(nowTime, liveRenderState.phone)
        emitState {
            it.copy(
                dialogue = null,
                onboarding = it.onboarding.copy(
                    phoneGiftCutsceneStep = "done",
                    miguelGoingHome = true,
                    miguelShoutVisible = false,
                ),
                phone = it.phone.copy(
                    gifted = true,
                    iconVisible = true,
                    callState = PhoneCallState.WAITING,
                    freeRoamTimerSec = 0f,
                    ringAlertVisible = false,
                    unlockCalloutVisible = true,
                    threads = initialThreads,
                    unlockedMemories = it.phone.unlockedMemories + setOf("arrival", "bahay_ni_pinsan", "chapter1"),
                ),
            )
        }
        showToast("May bagong Isla Phone ka na! Ikot ka muna.")
        persist()
        viewModelScope.launch {
            delay(3200)
            if (liveRenderState.phone.unlockCalloutVisible) {
                emitState { it.copy(phone = it.phone.copy(unlockCalloutVisible = false)) }
            }
        }
    }

    private fun buildBaseChatThreads(timeLabel: String, phone: PhoneState): List<ChatThread> {
        val bogartMsgs = listOf(
            ChatMessage(
                "b_teaser",
                fromPlayer = false,
                text = "Woof! Gising ka na pala.\nSabi ni Miguel, may phone ka na.\nDa'an ka sa Taniman pag trip mo.",
                timeLabel = timeLabel,
            ),
            ChatMessage(
                "b_p1",
                fromPlayer = false,
                text = "May punla akong sobra rito.\nKung gusto mo ng pang-araw-araw,\ndito mag-uumpisa ang kabuhayan mo.",
                timeLabel = timeLabel,
            ),
            ChatMessage(
                "b_p2",
                fromPlayer = false,
                text = "Magtanim ka, mag-ani, tapos\nmag-ambag kahit konti sa barangay.\nAyos 'yan para sa Bayanihan Points.",
                timeLabel = timeLabel,
            ),
        )
        val miguelMsgs = listOf(
            ChatMessage(
                "m_handoff",
                fromPlayer = false,
                text = "Nakuha mo na yung phone?\nNand'yan na ang BarangayChat.\nSi Kuya Bogart muna ang silipin mo.",
                timeLabel = timeLabel,
            ),
        )
        val threads = mutableListOf(
            ChatThread(
                id = ChatThreadId.MIGUEL,
                senderName = "Pinsan Miguel",
                senderRole = "Cousin · Guide",
                avatarTag = "PM",
                badgeColor = Color(0xFF0EA5A5),
                preview = if (phone.callState == PhoneCallState.RINGING) {
                    "Bzzzt—ring! Tumatawag si Pinsan!"
                } else {
                    "Nakuha mo na yung phone?"
                },
                timeLabel = timeLabel,
                unread = phone.callState == PhoneCallState.RINGING,
                messages = miguelMsgs,
                revealedCount = 1,
            ),
        )
        if (phone.callState == PhoneCallState.ANSWERED || phone.bogartQuestStatus != QuestStatus.LOCKED) {
            val bogartDone = phone.bogartQuestStatus == QuestStatus.COMPLETED
            val finalMsgs = if (bogartDone) {
                bogartMsgs + ChatMessage(
                    "b_done",
                    fromPlayer = false,
                    text = "Woof! Solid ng ani mo, 'tol!\nSalamat sa ambag mo sa purok.\nBalik ka lang sa Taniman anytime!",
                    timeLabel = timeLabel,
                )
            } else bogartMsgs
            threads += ChatThread(
                id = ChatThreadId.BOGART,
                senderName = "Kuya Bogart",
                senderRole = "Askal · Farmer",
                avatarTag = "KB",
                badgeColor = Color(0xFF16A374),
                preview = if (bogartDone) "Solid ng ani mo, 'tol!" else "Woof! Da'an ka sa Taniman pag trip mo.",
                timeLabel = timeLabel,
                unread = phone.bogartQuestStatus == QuestStatus.AVAILABLE,
                messages = finalMsgs,
                revealedCount = if (phone.bogartQuestStatus == QuestStatus.LOCKED || phone.bogartQuestStatus == QuestStatus.AVAILABLE) 1 else finalMsgs.size,
            )
        }
        threads += ChatThread(
            id = ChatThreadId.BEBANG,
            senderName = "Aling Bebang",
            senderRole = "Tindera · Sari-Sari",
            avatarTag = "AB",
            badgeColor = Color(0xFFE63946),
            preview = "Buk-buk-buk! Daan ka sa kanto, suki!",
            timeLabel = timeLabel,
            unread = false,
            messages = listOf(
                ChatMessage(
                    "ab_1",
                    fromPlayer = false,
                    text = "Buk-buk-buk! Uy suki,\nsalamat sa tulong sa tapat ng tindahan!\nDaan ka lang pag may kailangan ka.",
                    timeLabel = timeLabel,
                ),
            ),
            revealedCount = 1,
        )
        threads += ChatThread(
            id = ChatThreadId.CARDO,
            senderName = "Kapitan Cardo",
            senderRole = "Punong Barangay",
            avatarTag = "KC",
            badgeColor = Color(0xFF2B59C3),
            preview = "Purok status updated. Salamat!",
            timeLabel = timeLabel,
            unread = false,
            messages = listOf(
                ChatMessage(
                    "kc_1",
                    fromPlayer = false,
                    text = "Magandang araw, ka-barangay!\nSilipin mo ang Notes > Barangay Goals\npara sa progreso ng Bayanihan natin.",
                    timeLabel = timeLabel,
                ),
            ),
            revealedCount = 1,
        )
        return threads
    }

    private fun buildPocketRingPhoneState(phone: PhoneState, timeLabel: String): PhoneState {
        val updated = phone.copy(
            iconVisible = true,
            callState = PhoneCallState.RINGING,
            freeRoamTimerSec = 60f,
            ringAlertVisible = true,
            unlockCalloutVisible = false,
        )
        val threads = buildBaseChatThreads(timeLabel, updated)
        return updated.copy(threads = threads)
    }

    private fun rebuildInitialThreadsIfNeeded() {
        val cur = liveRenderState
        if (!cur.phone.gifted || cur.phone.threads.isNotEmpty()) return
        val threads = buildBaseChatThreads(cur.formattedTime, cur.phone)
        emitState {
            it.copy(
                world = it.world?.copy(
                    npcs = it.world.npcs.map { n ->
                        if (n.id == NpcId.MIGUEL) n.copy(hidden = true, isMoving = false) else n
                    },
                ),
                phone = it.phone.copy(threads = threads),
            )
        }
    }

    fun openPhone(initialApp: PhoneApp = PhoneApp.HOME) {
        val cur = liveRenderState
        if (!cur.phone.iconVisible) return
        sound.click()
        val targetApp = if (cur.phone.callState == PhoneCallState.RINGING && initialApp == PhoneApp.HOME) {
            PhoneApp.CHAT
        } else {
            initialApp
        }
        val targetThread = if (cur.phone.callState == PhoneCallState.RINGING && targetApp == PhoneApp.CHAT) {
            ChatThreadId.MIGUEL
        } else null
        emitState {
            it.copy(
                dialogue = null,
                showJournal = false,
                showHousePanel = false,
                showGraphicsPanel = false,
                phone = it.phone.copy(
                    isOpen = true,
                    ringAlertVisible = false,
                    unlockCalloutVisible = false,
                    activeApp = targetApp,
                    activeThreadId = targetThread,
                    threads = if (it.phone.threads.isEmpty()) buildBaseChatThreads(it.formattedTime, it.phone) else it.phone.threads,
                ),
            )
        }
    }

    fun closePhone() {
        sound.click()
        emitState {
            it.copy(
                phone = it.phone.copy(
                    isOpen = false,
                    activeThreadId = null,
                ),
            )
        }
    }

    fun setPhoneApp(app: PhoneApp) {
        sound.click()
        emitState {
            it.copy(
                phone = it.phone.copy(
                    activeApp = app,
                    activeThreadId = null,
                ),
            )
        }
    }

    fun setNotesTab(tab: Int) {
        sound.click()
        emitState { it.copy(phone = it.phone.copy(notesTab = tab.coerceIn(0, 2))) }
    }

    fun openChatThread(id: ChatThreadId) {
        sound.click()
        emitState { st ->
            val updatedThreads = st.phone.threads.map { th ->
                if (th.id == id) th.copy(unread = false) else th
            }
            st.copy(
                phone = st.phone.copy(
                    activeApp = PhoneApp.CHAT,
                    activeThreadId = id,
                    threads = updatedThreads,
                ),
            )
        }
    }

    fun closeChatThread() {
        sound.click()
        emitState { it.copy(phone = it.phone.copy(activeThreadId = null)) }
    }

    fun answerMiguelCall() {
        val cur = liveRenderState
        if (cur.phone.callState != PhoneCallState.RINGING) return
        sound.chatPing()
        val nowTime = cur.formattedTime
        val bogartThread = ChatThread(
            id = ChatThreadId.BOGART,
            senderName = "Kuya Bogart",
            senderRole = "Askal · Farmer",
            avatarTag = "KB",
            badgeColor = Color(0xFF16A374),
            preview = "Woof! Da'an ka sa Taniman pag trip mo.",
            timeLabel = nowTime,
            unread = true,
            messages = listOf(
                ChatMessage(
                    "b_teaser",
                    fromPlayer = false,
                    text = "Woof! Gising ka na pala.\nSabi ni Miguel, may phone ka na.\nDa'an ka sa Taniman pag trip mo.",
                    timeLabel = nowTime,
                ),
                ChatMessage(
                    "b_p1",
                    fromPlayer = false,
                    text = "May punla akong sobra rito.\nKung gusto mo ng pang-araw-araw,\ndito mag-uumpisa ang kabuhayan mo.",
                    timeLabel = nowTime,
                ),
                ChatMessage(
                    "b_p2",
                    fromPlayer = false,
                    text = "Magtanim ka, mag-ani, tapos\nmag-ambag kahit konti sa barangay.\nAyos 'yan para sa Bayanihan Points.",
                    timeLabel = nowTime,
                ),
            ),
            revealedCount = 1,
        )
        emitState { st ->
            val nextThreads = st.phone.threads.map { th ->
                if (th.id == ChatThreadId.MIGUEL) {
                    th.copy(
                        unread = false,
                        preview = "Nakuha mo na yung phone? Si Kuya Bogart muna!",
                        timeLabel = nowTime,
                    )
                } else th
            }.toMutableList()
            if (nextThreads.none { it.id == ChatThreadId.BOGART }) {
                nextThreads.add(1.coerceAtMost(nextThreads.size), bogartThread)
            }
            st.copy(
                phone = st.phone.copy(
                    callState = PhoneCallState.ANSWERED,
                    ringAlertVisible = false,
                    bogartQuestStatus = if (st.phone.bogartQuestStatus == QuestStatus.LOCKED) QuestStatus.AVAILABLE else st.phone.bogartQuestStatus,
                    threads = nextThreads,
                ),
            )
        }
        showToast("New chat: Kuya Bogart · Taniman!")
        persist()
    }

    fun advanceChatThread(id: ChatThreadId) {
        sound.click()
        emitState { st ->
            val updated = st.phone.threads.map { th ->
                if (th.id == id && th.revealedCount < th.messages.size) {
                    th.copy(revealedCount = th.revealedCount + 1, unread = false)
                } else th
            }
            st.copy(phone = st.phone.copy(threads = updated))
        }
    }

    fun sendBogartMiniReply() {
        sound.chatPing()
        val nowTime = liveRenderState.formattedTime
        emitState { st ->
            val updated = st.phone.threads.map { th ->
                if (th.id == ChatThreadId.BOGART && !th.miniReplySent) {
                    val replyMsg = ChatMessage(
                        "player_reply_bogart",
                        fromPlayer = true,
                        text = "Sige Kuya, papunta na.",
                        timeLabel = nowTime,
                    )
                    val newMsgs = th.messages + replyMsg
                    th.copy(
                        messages = newMsgs,
                        revealedCount = newMsgs.size,
                        miniReplySent = true,
                        preview = "Ikaw: Sige Kuya, papunta na.",
                    )
                } else th
            }
            st.copy(phone = st.phone.copy(threads = updated))
        }
    }

    fun confirmBogartQuest() {
        val cur = liveRenderState
        if (cur.phone.bogartQuestStatus == QuestStatus.ACTIVE || cur.phone.bogartQuestStatus == QuestStatus.COMPLETED) return
        sound.bayanihanUp()
        emitState { st ->
            st.copy(
                punlaCount = st.punlaCount + 3,
                phone = st.phone.copy(
                    bogartQuestStatus = QuestStatus.ACTIVE,
                    threads = st.phone.threads.map { th ->
                        if (th.id == ChatThreadId.BOGART) th.copy(unread = false, revealedCount = th.messages.size) else th
                    },
                ),
            )
        }
        pinWaypoint("taniman", -31.2f, 6.2f, "Taniman (Kuya Bogart)")
        showToast("Quest Confirmed: Tanim, Ani, Ambag! (+3 Punla)")
        persist()
    }

    private fun interactTaniman() {
        val cur = liveRenderState
        when {
            !cur.phone.bogartPlanted -> {
                if (cur.punlaCount <= 0 && cur.phone.bogartQuestStatus != QuestStatus.ACTIVE) {
                    showToast("Wala ka pang punla—bumisita kay Kuya Bogart!")
                    return
                }
                sound.pickup()
                spawnBurst(-31.2f, 0.8f, 6.2f, Color(0xFF4CAF50), 12)
                emitState {
                    it.copy(
                        punlaCount = (it.punlaCount - 1).coerceAtLeast(0),
                        playerHopTimer = 0.25f,
                        playerExpression = Expression.JOY,
                        phone = it.phone.copy(
                            bogartPlanted = true,
                            bogartCropGrowthSec = 0f,
                        ),
                    )
                }
                showToast("Naitanim na ang punla! Hintayin tumubo sa Taniman.")
                persist()
            }
            cur.phone.bogartCropGrowthSec < 6f -> {
                sound.splash()
                spawnBurst(-31.2f, 0.9f, 6.2f, Color(0xFF38BDF8), 10)
                emitState {
                    it.copy(
                        phone = it.phone.copy(
                            bogartCropGrowthSec = (it.phone.bogartCropGrowthSec + 2.5f).coerceAtMost(6f),
                        ),
                    )
                }
                showToast("Diniligan ang mga tanim! Malapit na anihin!")
            }
            else -> {
                sound.bayanihanUp()
                spawnBurst(-31.2f, 1.0f, 6.2f, Color(0xFFFBBF24), 14)
                emitState {
                    it.copy(
                        gulayCount = it.gulayCount + 2,
                        playerHopTimer = 0.30f,
                        playerExpression = Expression.JOY,
                        phone = it.phone.copy(
                            bogartHarvested = true,
                            bogartPlanted = if (it.phone.bogartQuestStatus == QuestStatus.COMPLETED) false else it.phone.bogartPlanted,
                            bogartCropGrowthSec = if (it.phone.bogartQuestStatus == QuestStatus.COMPLETED) 0f else it.phone.bogartCropGrowthSec,
                        ),
                    )
                }
                showToast("+2 Sariwang Gulay! I-ambag sa kapitbahay!")
                checkBogartQuestComplete()
                persist()
            }
        }
    }

    private fun checkBogartQuestComplete() {
        val cur = liveRenderState
        val p = cur.phone
        if (p.bogartQuestStatus != QuestStatus.ACTIVE) return
        if (p.bogartPlanted && p.bogartHarvested && p.bogartAmbagDone) {
            sound.fiesta()
            applyHomeBayanihanDelta(12)
            val nowTime = cur.formattedTime
            emitState { st ->
                val doneMsg = ChatMessage(
                    "b_done",
                    fromPlayer = false,
                    text = "Woof! Solid ng ani mo, 'tol!\nSalamat sa ambag mo sa purok.\nBalik ka lang sa Taniman anytime!",
                    timeLabel = nowTime,
                )
                st.copy(
                    coins = st.coins + 60,
                    phone = st.phone.copy(
                        bogartQuestStatus = QuestStatus.COMPLETED,
                        unlockedMemories = st.phone.unlockedMemories + "sariwang_ani",
                        threads = st.phone.threads.map { th ->
                            if (th.id == ChatThreadId.BOGART) {
                                val nextMsgs = if (th.messages.any { it.id == "b_done" }) th.messages else th.messages + doneMsg
                                th.copy(
                                    messages = nextMsgs,
                                    revealedCount = nextMsgs.size,
                                    unread = true,
                                    preview = "Solid ng ani mo, 'tol!",
                                    timeLabel = nowTime,
                                )
                            } else th
                        },
                    ),
                )
            }
            if (cur.waypoint.kind == "taniman") clearWaypoint()
            showToast("Quest Complete: Tanim, Ani, Ambag! +₱60 · +12 Bayanihan")
            persist()
        }
    }
}
