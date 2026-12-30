package com.example.game

import android.content.Context
import androidx.core.content.edit

data class SavedProgress(
    val hasSavedGame: Boolean,
    val playerName: String,
    val playerGender: PlayerGender,
    val playerPresetId: String,
    val homeTheme: BarangayKey,
    val mangoes: Int,
    val coins: Int,
    val trashCleaned: Int,
    val discoveredFishIds: Set<String>,
    val muted: Boolean,
    val graphicsQuality: GraphicsQuality = GraphicsQuality.HIGH,
    val fxaaEnabled: Boolean = true,
    val tiltShiftEnabled: Boolean = true,
    val autoResolutionEnabled: Boolean = true,
    val resolutionScalePct: Int = 85,
    val realtimeShadowsEnabled: Boolean = false,
    val planarShadowsEnabled: Boolean = true,
    val globalIlluminationEnabled: Boolean = true,
    val cloudShadowsEnabled: Boolean = true,
    val surfaceDetailEnabled: Boolean = true,
    val characterGlossyPct: Int = 65,
    val vehicleGlossyPct: Int = 80,
    val glassOpacityPct: Int = 52,
    val cloudShadowIntensityPct: Int = 58,
    val cloudShadowScalePct: Int = 100,
    val cloudShadowSpeedPct: Int = 100,
    val resolutionScaleMode: ResolutionScaleMode = ResolutionScaleMode.AUTO,
    val meters: Map<BarangayKey, Int>,
    val house: PlayerHouseState = PlayerHouseState(),
    val phoneGifted: Boolean = false,
    val phoneIconVisible: Boolean = false,
    val phoneCallState: PhoneCallState = PhoneCallState.HIDDEN,
    val freeRoamTimerSec: Float = 0f,
    val bogartQuestStatus: QuestStatus = QuestStatus.LOCKED,
    val bogartPlanted: Boolean = false,
    val bogartHarvested: Boolean = false,
    val bogartAmbagDone: Boolean = false,
    val punlaCount: Int = 0,
    val gulayCount: Int = 0,
    val unlockedMemories: Set<String> = emptySet(),
    val debriefDone: Boolean = false,
    val questDone: Boolean = false,
)

class GameRepository(context: Context) {
    private val prefs = context.getSharedPreferences("isla_bayanihan_prefs", Context.MODE_PRIVATE)

    fun load(): SavedProgress {
        val discoveredRaw = prefs.getString("discovered_fish", "") ?: ""
        val discovered = discoveredRaw.split(",").filter { it.isNotBlank() }.toSet()
        val memoriesRaw = prefs.getString("unlocked_memories", "") ?: ""
        val unlockedMemories = memoriesRaw.split(",").filter { it.isNotBlank() }.toSet()
        val migratedV2 = prefs.getBoolean("house_lot_migrated_v2", false)
        var hx = prefs.getFloat("house_x", -14.6f)
        var hz = prefs.getFloat("house_z", 4.2f)
        if (!migratedV2) {
            if (kotlin.math.abs(hx - (-8.0f)) < 0.25f && kotlin.math.abs(hz - 3.0f) < 0.25f) {
                hx = -14.6f
                hz = 4.2f
            }
            prefs.edit {
                putBoolean("house_lot_migrated_v2", true)
                putFloat("house_x", hx)
                putFloat("house_z", hz)
            }
        }
        val house = PlayerHouseState(
            x = hx,
            z = hz,
            yawDeg = prefs.getFloat("house_yaw", 0f),
            tier = prefs.getInt("house_tier", 1).coerceIn(1, 3),
            posteStyle = YardPosteStyle.fromName(prefs.getString("house_poste", YardPosteStyle.WOOD_LAMP.name) ?: YardPosteStyle.WOOD_LAMP.name),
            harangStyle = YardHarangStyle.fromName(prefs.getString("house_harang", YardHarangStyle.BAMBOO_FENCE.name) ?: YardHarangStyle.BAMBOO_FENCE.name),
            halamanStyle = YardHalamanStyle.fromName(prefs.getString("house_halaman", YardHalamanStyle.SAMPAGUITA_POT.name) ?: YardHalamanStyle.SAMPAGUITA_POT.name),
        )
        return SavedProgress(
            hasSavedGame = prefs.getBoolean("has_saved", false),
            playerName = prefs.getString("player_name", "Maya") ?: "Maya",
            playerGender = if (prefs.getString("player_gender", "babae") == "lalaki") {
                PlayerGender.LALAKI
            } else {
                PlayerGender.BABAE
            },
            playerPresetId = prefs.getString("player_preset", "babae_morena") ?: "babae_morena",
            homeTheme = BarangayKey.fromId(prefs.getString("home_theme", "baybayin") ?: "baybayin"),
            mangoes = prefs.getInt("mangoes", 0),
            coins = prefs.getInt("coins", 0),
            trashCleaned = prefs.getInt("trash_cleaned", 0),
            discoveredFishIds = discovered,
            muted = prefs.getBoolean("muted", false),
            graphicsQuality = GraphicsQuality.fromId(prefs.getString("graphics_quality", GraphicsQuality.HIGH.id) ?: GraphicsQuality.HIGH.id),
            fxaaEnabled = prefs.getBoolean("fxaa_enabled", true),
            tiltShiftEnabled = prefs.getBoolean("tilt_shift_enabled", true),
            autoResolutionEnabled = prefs.getBoolean(
                "auto_res_enabled",
                prefs.getString("res_scale_mode", ResolutionScaleMode.AUTO.id) == ResolutionScaleMode.AUTO.id,
            ),
            resolutionScalePct = prefs.getInt(
                "res_scale_pct",
                when (prefs.getString("res_scale_mode", ResolutionScaleMode.AUTO.id)) {
                    ResolutionScaleMode.SCALE_75.id -> 75
                    ResolutionScaleMode.SCALE_100.id -> 100
                    else -> 85
                },
            ).coerceIn(50, 100),
            realtimeShadowsEnabled = prefs.getBoolean("realtime_shadows_enabled", false),
            planarShadowsEnabled = prefs.getBoolean("planar_shadows_enabled", true) && !prefs.getBoolean("realtime_shadows_enabled", false),
            globalIlluminationEnabled = prefs.getBoolean("gi_enabled", true),
            cloudShadowsEnabled = prefs.getBoolean("cloud_shadows_enabled", true),
            surfaceDetailEnabled = prefs.getBoolean("surface_detail_enabled", true),
            characterGlossyPct = prefs.getInt("character_glossy_pct", 65).coerceIn(0, 100),
            vehicleGlossyPct = prefs.getInt("vehicle_glossy_pct", 80).coerceIn(0, 100),
            glassOpacityPct = prefs.getInt("glass_opacity_pct", 52).coerceIn(20, 90),
            cloudShadowIntensityPct = prefs.getInt("cloud_shadow_intensity_pct", 58).coerceIn(0, 100),
            cloudShadowScalePct = prefs.getInt("cloud_shadow_scale_pct", 100).coerceIn(50, 200),
            cloudShadowSpeedPct = prefs.getInt("cloud_shadow_speed_pct", 100).coerceIn(20, 220),
            resolutionScaleMode = ResolutionScaleMode.fromId(prefs.getString("res_scale_mode", ResolutionScaleMode.AUTO.id) ?: ResolutionScaleMode.AUTO.id),
            meters = mapOf(
                BarangayKey.BAYBAYIN to prefs.getInt("meter_baybayin", 62),
                BarangayKey.BUNDOK to prefs.getInt("meter_bundok", 74),
                BarangayKey.KANTO to prefs.getInt("meter_kanto", 48),
            ),
            house = house,
            phoneGifted = prefs.getBoolean("phone_gifted", false),
            phoneIconVisible = prefs.getBoolean("phone_icon_visible", false),
            phoneCallState = runCatching {
                PhoneCallState.valueOf(prefs.getString("phone_call_state", PhoneCallState.HIDDEN.name) ?: PhoneCallState.HIDDEN.name)
            }.getOrDefault(PhoneCallState.HIDDEN),
            freeRoamTimerSec = prefs.getFloat("phone_free_roam_sec", 0f).coerceAtLeast(0f),
            bogartQuestStatus = runCatching {
                QuestStatus.valueOf(prefs.getString("bogart_quest_status", QuestStatus.LOCKED.name) ?: QuestStatus.LOCKED.name)
            }.getOrDefault(QuestStatus.LOCKED),
            bogartPlanted = prefs.getBoolean("bogart_planted", false),
            bogartHarvested = prefs.getBoolean("bogart_harvested", false),
            bogartAmbagDone = prefs.getBoolean("bogart_ambag_done", false),
            punlaCount = prefs.getInt("punla_count", 0).coerceAtLeast(0),
            gulayCount = prefs.getInt("gulay_count", 0).coerceAtLeast(0),
            unlockedMemories = unlockedMemories,
            debriefDone = prefs.getBoolean("debrief_done", false),
            questDone = prefs.getBoolean("quest_done", false),
        )
    }

    fun save(state: GameUiState) {
        val h = state.playerHouse
        prefs.edit {
            putBoolean("has_saved", state.phase == GamePhase.PLAY)
            putString("player_name", state.playerName)
            putString("player_gender", state.playerGender.id)
            putString("player_preset", state.playerPresetId)
            putString("home_theme", state.homeTheme.id)
            putInt("mangoes", state.mangoes)
            putInt("coins", state.coins)
            putInt("trash_cleaned", state.trashCleaned)
            putString("discovered_fish", state.discoveredFishIds.joinToString(","))
            putBoolean("muted", state.muted)
            putString("graphics_quality", state.graphicsQuality.id)
            putBoolean("fxaa_enabled", state.fxaaEnabled)
            putBoolean("tilt_shift_enabled", state.tiltShiftEnabled)
            putBoolean("auto_res_enabled", state.autoResolutionEnabled)
            putInt("res_scale_pct", state.resolutionScalePct.coerceIn(50, 100))
            putBoolean("realtime_shadows_enabled", state.realtimeShadowsEnabled)
            putBoolean("planar_shadows_enabled", state.planarShadowsEnabled)
            putBoolean("gi_enabled", state.globalIlluminationEnabled)
            putBoolean("cloud_shadows_enabled", state.cloudShadowsEnabled)
            putBoolean("surface_detail_enabled", state.surfaceDetailEnabled)
            putInt("character_glossy_pct", state.characterGlossyPct.coerceIn(0, 100))
            putInt("vehicle_glossy_pct", state.vehicleGlossyPct.coerceIn(0, 100))
            putInt("glass_opacity_pct", state.glassOpacityPct.coerceIn(20, 90))
            putInt("cloud_shadow_intensity_pct", state.cloudShadowIntensityPct.coerceIn(0, 100))
            putInt("cloud_shadow_scale_pct", state.cloudShadowScalePct.coerceIn(50, 200))
            putInt("cloud_shadow_speed_pct", state.cloudShadowSpeedPct.coerceIn(20, 220))
            putString("res_scale_mode", if (state.autoResolutionEnabled) ResolutionScaleMode.AUTO.id else state.resolutionScalePct.toString())
            putInt("meter_baybayin", state.barangayMeters[BarangayKey.BAYBAYIN] ?: 62)
            putInt("meter_bundok", state.barangayMeters[BarangayKey.BUNDOK] ?: 74)
            putInt("meter_kanto", state.barangayMeters[BarangayKey.KANTO] ?: 48)
            putFloat("house_x", h.x)
            putFloat("house_z", h.z)
            putFloat("house_yaw", h.yawDeg)
            putInt("house_tier", h.tier)
            putString("house_poste", h.posteStyle.name)
            putString("house_harang", h.harangStyle.name)
            putString("house_halaman", h.halamanStyle.name)
            putBoolean("phone_gifted", state.phone.gifted)
            putBoolean("phone_icon_visible", state.phone.iconVisible)
            putString("phone_call_state", state.phone.callState.name)
            putFloat("phone_free_roam_sec", state.phone.freeRoamTimerSec)
            putString("bogart_quest_status", state.phone.bogartQuestStatus.name)
            putBoolean("bogart_planted", state.phone.bogartPlanted)
            putBoolean("bogart_harvested", state.phone.bogartHarvested)
            putBoolean("bogart_ambag_done", state.phone.bogartAmbagDone)
            putInt("punla_count", state.punlaCount)
            putInt("gulay_count", state.gulayCount)
            putString("unlocked_memories", state.phone.unlockedMemories.joinToString(","))
            putBoolean("debrief_done", state.onboarding.debriefDone)
            putBoolean("quest_done", state.onboarding.questDone)
        }
    }

    fun clear() {
        prefs.edit { clear() }
    }
}
