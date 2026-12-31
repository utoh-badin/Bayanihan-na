package com.example.game

import androidx.compose.ui.graphics.Color
import kotlin.random.Random

enum class BarangayKey(
    val id: String,
    val displayName: String,
    val shortLabel: String,
    val subtitle: String,
    val skyColor: Color,
    val grassColor: Color,
    val grassAltColor: Color,
    val shoreColor: Color,
    val waterColor: Color,
    val waterDeepColor: Color,
    val jeepPrimary: Color,
    val jeepAccent: Color,
    val habitat: String,
) {
    BAYBAYIN(
        id = "baybayin",
        displayName = "Brgy. Baybayin",
        shortLabel = "Baybayin",
        subtitle = "Sandy beach & ocean",
        skyColor = Color(0xFFDDF3FF),
        grassColor = Color(0xFF9EE08A),
        grassAltColor = Color(0xFF8CD67A),
        shoreColor = Color(0xFFF6DFAB),
        waterColor = Color(0xFF3CBCE2),
        waterDeepColor = Color(0xFF0E7AA0),
        jeepPrimary = Color(0xFF0EA5A5),
        jeepAccent = Color(0xFFFBBF24),
        habitat = "ocean",
    ),
    BUNDOK(
        id = "bundok",
        displayName = "Brgy. Bundok-Tala",
        shortLabel = "Bundok-Tala",
        subtitle = "Green hills & pines",
        skyColor = Color(0xFFDEF5E8),
        grassColor = Color(0xFF96DC8B),
        grassAltColor = Color(0xFF7ECB77),
        shoreColor = Color(0xFFD2B48C),
        waterColor = Color(0xFF56C1D8),
        waterDeepColor = Color(0xFF1E7E9C),
        jeepPrimary = Color(0xFF2BB673),
        jeepAccent = Color(0xFFFFD166),
        habitat = "creek",
    ),
    KANTO(
        id = "kanto",
        displayName = "Brgy. Kanto-Buhay",
        shortLabel = "Kanto-Buhay",
        subtitle = "Warm plaza & stalls",
        skyColor = Color(0xFFFFEED9),
        grassColor = Color(0xFFB5E292),
        grassAltColor = Color(0xFFA0D57E),
        shoreColor = Color(0xFFE7D3B0),
        waterColor = Color(0xFF4FB8D4),
        waterDeepColor = Color(0xFF1B7496),
        jeepPrimary = Color(0xFFEE6C4D),
        jeepAccent = Color(0xFFFACC15),
        habitat = "creek",
    );

    companion object {
        fun fromId(id: String): BarangayKey = entries.firstOrNull { it.id == id } ?: BAYBAYIN
    }
}

enum class PlayerGender(val id: String, val label: String) {
    BABAE("babae", "Babae"),
    LALAKI("lalaki", "Lalaki"),
}

data class CharacterPreset(
    val id: String,
    val name: String,
    val sub: String,
    val gender: PlayerGender,
    val skin: Color,
    val cheek: Color,
    val hair: Color,
    val hairStyle: String,
    val lashes: Boolean,
    val outfitStyle: String,
    val top: Color,
    val accent: Color,
    val bottom: Color,
    val shoe: Color,
    val bag: Color,
    val accessory: String,
    val swatches: List<Color>,
)

object GameCatalog {
    val BABAE_PRESETS = listOf(
        CharacterPreset(
            id = "babae_morena",
            name = "Morena",
            sub = "Baro't Saya",
            gender = PlayerGender.BABAE,
            skin = Color(0xFFC8885A),
            cheek = Color(0x8FEC6276),
            hair = Color(0xFF241714),
            hairStyle = "wavy_long",
            lashes = true,
            outfitStyle = "baro_modern",
            top = Color(0xFFE85D55),
            accent = Color(0xFFF4C95D),
            bottom = Color(0xFF14919B),
            shoe = Color(0xFF7F4F24),
            bag = Color(0xFFD4A359),
            accessory = "hibiscus",
            swatches = listOf(Color(0xFFC8885A), Color(0xFFE85D55), Color(0xFF14919B)),
        ),
        CharacterPreset(
            id = "babae_chinita",
            name = "Chinita",
            sub = "City Casual",
            gender = PlayerGender.BABAE,
            skin = Color(0xFFF4C8A8),
            cheek = Color(0x8FFF8094),
            hair = Color(0xFF1F1818),
            hairStyle = "long_silky",
            lashes = true,
            outfitStyle = "pleated_skirt",
            top = Color(0xFF6EC6B2),
            accent = Color(0xFFFFFDF7),
            bottom = Color(0xFFF4E8D1),
            shoe = Color(0xFFFFFFFF),
            bag = Color(0xFFF28482),
            accessory = "pearl_clip",
            swatches = listOf(Color(0xFFF4C8A8), Color(0xFF6EC6B2), Color(0xFFF28482)),
        ),
        CharacterPreset(
            id = "babae_tisay",
            name = "Tisay",
            sub = "Sundress",
            gender = PlayerGender.BABAE,
            skin = Color(0xFFFAD7C4),
            cheek = Color(0x94FF7A8A),
            hair = Color(0xFF6B3E26),
            hairStyle = "ponytail",
            lashes = true,
            outfitStyle = "sundress",
            top = Color(0xFFFBBF24),
            accent = Color(0xFF38BDF8),
            bottom = Color(0xFFF59E0B),
            shoe = Color(0xFFF27059),
            bag = Color(0xFFE7CBA9),
            accessory = "sunhat",
            swatches = listOf(Color(0xFFFAD7C4), Color(0xFFFBBF24), Color(0xFF38BDF8)),
        ),
        CharacterPreset(
            id = "babae_kultura",
            name = "Kultura",
            sub = "Filipiniana",
            gender = PlayerGender.BABAE,
            skin = Color(0xFFDDA170),
            cheek = Color(0x8AF47084),
            hair = Color(0xFF291B15),
            hairStyle = "twin_buns",
            lashes = true,
            outfitStyle = "filipiniana",
            top = Color(0xFF2B59C3),
            accent = Color(0xFFFACC15),
            bottom = Color(0xFFD63C4A),
            shoe = Color(0xFF1E3A8A),
            bag = Color(0xFFD4A359),
            accessory = "sampaguita",
            swatches = listOf(Color(0xFFDDA170), Color(0xFF2B59C3), Color(0xFFD63C4A)),
        ),
    )

    val LALAKI_PRESETS = listOf(
        CharacterPreset(
            id = "lalaki_moreno",
            name = "Moreno",
            sub = "Island Polo",
            gender = PlayerGender.LALAKI,
            skin = Color(0xFFC48355),
            cheek = Color(0x70E0626C),
            hair = Color(0xFF221712),
            hairStyle = "wavy_tousled",
            lashes = false,
            outfitStyle = "open_polo",
            top = Color(0xFF1AA6B7),
            accent = Color(0xFFFFFDF7),
            bottom = Color(0xFFC9B082),
            shoe = Color(0xFF2BB673),
            bag = Color(0xFFD4A359),
            accessory = "bandana",
            swatches = listOf(Color(0xFFC48355), Color(0xFF1AA6B7), Color(0xFFE63946)),
        ),
        CharacterPreset(
            id = "lalaki_chinito",
            name = "Chinito",
            sub = "Varsity",
            gender = PlayerGender.LALAKI,
            skin = Color(0xFFF1C5A4),
            cheek = Color(0x75F57C88),
            hair = Color(0xFF1E1718),
            hairStyle = "comma_hair",
            lashes = false,
            outfitStyle = "varsity",
            top = Color(0xFF274060),
            accent = Color(0xFFFACC15),
            bottom = Color(0xFF475569),
            shoe = Color(0xFFE63946),
            bag = Color(0xFF334155),
            accessory = "glasses",
            swatches = listOf(Color(0xFFF1C5A4), Color(0xFF274060), Color(0xFFE63946)),
        ),
        CharacterPreset(
            id = "lalaki_tisoy",
            name = "Tisoy",
            sub = "Coastal Linen",
            gender = PlayerGender.LALAKI,
            skin = Color(0xFFF7D5C2),
            cheek = Color(0x7AFF7C8A),
            hair = Color(0xFF6E4228),
            hairStyle = "messy_swept",
            lashes = false,
            outfitStyle = "striped_linen",
            top = Color(0xFFFFFDF7),
            accent = Color(0xFFF4A261),
            bottom = Color(0xFF3B6EA5),
            shoe = Color(0xFF8D5A36),
            bag = Color(0xFFC9A26B),
            accessory = "none",
            swatches = listOf(Color(0xFFF7D5C2), Color(0xFFF4A261), Color(0xFF3B6EA5)),
        ),
        CharacterPreset(
            id = "lalaki_kultura",
            name = "Kultura",
            sub = "Barong",
            gender = PlayerGender.LALAKI,
            skin = Color(0xFFDA9F6E),
            cheek = Color(0x73E86C78),
            hair = Color(0xFF261914),
            hairStyle = "neat_parted",
            lashes = false,
            outfitStyle = "barong",
            top = Color(0xFFFFF9EC),
            accent = Color(0xFFEAB308),
            bottom = Color(0xFF334155),
            shoe = Color(0xFF1F2937),
            bag = Color(0xFFC93B43),
            accessory = "sash",
            swatches = listOf(Color(0xFFDA9F6E), Color(0xFFFFF9EC), Color(0xFFC93B43)),
        ),
    )

    fun presetsFor(gender: PlayerGender): List<CharacterPreset> =
        if (gender == PlayerGender.BABAE) BABAE_PRESETS else LALAKI_PRESETS

    fun presetById(gender: PlayerGender, id: String): CharacterPreset {
        val list = presetsFor(gender)
        return list.firstOrNull { it.id == id } ?: list.first()
    }

    val FISH_TYPES = listOf(
        FishSpecies(
            id = "bangus",
            name = "Bangus",
            rarity = "Common",
            rarityColor = Color(0xFF0EA5A5),
            habitat = "ocean",
            weight = 30,
            scale = 1.0f,
            cmMin = 34,
            cmMax = 48,
            value = 25,
            bodyColor = Color(0xFFB8DCF7),
            bellyColor = Color(0xFFF8FAFC),
            finColor = Color(0xFF38BDF8),
            accentColor = Color(0xFF60A5FA),
            pattern = "stripe",
            quip = "Classic Pinoy paborito—sarap i-sinigang o daing!",
        ),
        FishSpecies(
            id = "galunggong",
            name = "Galunggong",
            rarity = "Common",
            rarityColor = Color(0xFF0EA5A5),
            habitat = "ocean",
            weight = 26,
            scale = 0.78f,
            cmMin = 16,
            cmMax = 24,
            value = 18,
            bodyColor = Color(0xFF7FB3D5),
            bellyColor = Color(0xFFEBF5FB),
            finColor = Color(0xFF2C5E80),
            accentColor = Color(0xFF1F618D),
            pattern = "stripe",
            quip = "Solid iprito! Sabayan mo agad ng mainit na kanin!",
        ),
        FishSpecies(
            id = "tilapia",
            name = "Tilapia",
            rarity = "Common",
            rarityColor = Color(0xFF0EA5A5),
            habitat = "creek",
            weight = 38,
            scale = 0.88f,
            cmMin = 20,
            cmMax = 31,
            value = 20,
            bodyColor = Color(0xFF7A8D7B),
            bellyColor = Color(0xFFDCE3D5),
            finColor = Color(0xFF4A5B4E),
            accentColor = Color(0xFF5C6F60),
            pattern = "bars",
            quip = "Preskong-presko galing sapa—bagay sa ensalada!",
        ),
        FishSpecies(
            id = "maya",
            name = "Maya-Maya",
            rarity = "Uncommon",
            rarityColor = Color(0xFF2563EB),
            habitat = "ocean",
            weight = 16,
            scale = 1.05f,
            cmMin = 32,
            cmMax = 46,
            value = 35,
            bodyColor = Color(0xFFF472B6),
            bellyColor = Color(0xFFFFE4E6),
            finColor = Color(0xFFE11D48),
            accentColor = Color(0xFFFDA4AF),
            pattern = "spot",
            quip = "Ang tingkad ng kulay—pang-fiesta sa barangay!",
        ),
        FishSpecies(
            id = "tulingan",
            name = "Tulingan",
            rarity = "Uncommon",
            rarityColor = Color(0xFF2563EB),
            habitat = "ocean",
            weight = 15,
            scale = 0.96f,
            cmMin = 28,
            cmMax = 42,
            value = 32,
            bodyColor = Color(0xFF3B82F6),
            bellyColor = Color(0xFFDBEAFE),
            finColor = Color(0xFF1E3A8A),
            accentColor = Color(0xFF1D4ED8),
            pattern = "stripe",
            quip = "Mabilis lumangoy pero hindi nakaligtas sa timing mo!",
        ),
        FishSpecies(
            id = "lapu",
            name = "Lapu-Lapu",
            rarity = "Uncommon",
            rarityColor = Color(0xFF2563EB),
            habitat = "ocean",
            weight = 13,
            scale = 1.24f,
            cmMin = 42,
            cmMax = 62,
            value = 42,
            bodyColor = Color(0xFFEF6C4D),
            bellyColor = Color(0xFFFFEDD5),
            finColor = Color(0xFF9A3412),
            accentColor = Color(0xFFFDE047),
            pattern = "spot",
            quip = "Bigatin! Pwede na pang-sweet and sour sa plaza!",
        ),
        FishSpecies(
            id = "tanigue",
            name = "Tanigue",
            rarity = "Rare",
            rarityColor = Color(0xFFD97706),
            habitat = "ocean",
            weight = 7,
            scale = 1.32f,
            cmMin = 55,
            cmMax = 82,
            value = 58,
            bodyColor = Color(0xFF14B8A6),
            bellyColor = Color(0xFFCCFBF1),
            finColor = Color(0xFF0F766E),
            accentColor = Color(0xFFFACC15),
            pattern = "bars",
            quip = "RARE CATCH! Swerte—pang-kinilaw ng buong purok!",
        ),
        FishSpecies(
            id = "koi",
            name = "Golden Koi",
            rarity = "Rare",
            rarityColor = Color(0xFFD97706),
            habitat = "creek",
            weight = 9,
            scale = 1.1f,
            cmMin = 38,
            cmMax = 56,
            value = 75,
            bodyColor = Color(0xFFFBBF24),
            bellyColor = Color(0xFFFEF3C7),
            finColor = Color(0xFFEA580C),
            accentColor = Color(0xFFFFFFFF),
            pattern = "spot",
            quip = "JACKPOT! Gintong lucky isda ng Isla Bayanihan!",
        ),
    )

    fun rollFishSpecies(habitat: String): CaughtFish {
        val pool = FISH_TYPES.filter { f ->
            if (habitat == "creek") f.habitat == "creek" || f.id == "bangus"
            else f.habitat == "ocean" || f.id == "koi"
        }
        val weights = pool.map { f ->
            when {
                habitat == "ocean" && f.id == "koi" -> 3
                habitat == "creek" && f.id == "bangus" -> 12
                else -> f.weight
            }
        }
        val total = weights.sum()
        var r = Random.nextInt(total)
        var chosen = pool.first()
        for (i in pool.indices) {
            r -= weights[i]
            if (r < 0) {
                chosen = pool[i]
                break
            }
        }
        val lengthCm = Random.nextInt(chosen.cmMin, chosen.cmMax + 1)
        return CaughtFish(species = chosen, lengthCm = lengthCm)
    }
}

data class FishSpecies(
    val id: String,
    val name: String,
    val rarity: String,
    val rarityColor: Color,
    val habitat: String,
    val weight: Int,
    val scale: Float,
    val cmMin: Int,
    val cmMax: Int,
    val value: Int,
    val bodyColor: Color,
    val bellyColor: Color,
    val finColor: Color,
    val accentColor: Color,
    val pattern: String,
    val quip: String,
)

data class CaughtFish(
    val species: FishSpecies,
    val lengthCm: Int,
) {
    val name: String get() = species.name
    val value: Int get() = species.value
}

enum class GamePhase {
    INTRO,
    CREATOR,
    TRANSITION,
    PLAY,
    HOUSE_INTERIOR,
    TOWN_PLAZA,
    TOWN_SPOKE,
}

enum class TownSpokeKey(
    val title: String,
    val gateLabel: String,
    val statusText: String,
    val subtitle: String,
    val accentHex: Long,
) {
    MALL(
        title = "Town Mall",
        gateLabel = "Gate Pa-Mall",
        statusText = "Malapit na — Inaayos pa ang Mall",
        subtitle = "Soon: shops, cinema & arcade",
        accentHex = 0xFFE07A5F,
    ),
    GILID_GILID(
        title = "Gilid-Gilid Shops",
        gateLabel = "Gate Pa-Gilid-Gilid Shops",
        statusText = "Malapit na — Kanto & Sari-Sari Row",
        subtitle = "Soon: panaderya, turo-turo & snacks",
        accentHex = 0xFF0EA5A5,
    ),
    UKAY_AGRI(
        title = "Ukay-Ukay & Agri Yard",
        gateLabel = "Gate Pa-Ukay-Ukay & Agri Yard",
        statusText = "Malapit na — Ukay & Taniman Supply",
        subtitle = "Soon: thrift finds, seeds & tools",
        accentHex = 0xFF5A9A6F,
    ),
}

enum class GraphicsQuality(val id: String, val label: String, val subtitle: String) {
    LOW("low", "Low", "Fastest FPS"),
    MEDIUM("medium", "Med", "Soft GI"),
    HIGH("high", "High", "Clay GI + Clouds");

    companion object {
        fun fromId(id: String): GraphicsQuality = entries.firstOrNull { it.id == id } ?: HIGH
    }
}

enum class ResolutionScaleMode(val id: String, val label: String, val fixedScale: Float?) {
    AUTO("auto", "Auto", null),
    SCALE_75("75", "75%", 0.75f),
    SCALE_85("85", "85%", 0.85f),
    SCALE_100("100", "100%", 1.0f);

    companion object {
        fun fromId(id: String): ResolutionScaleMode = entries.firstOrNull { it.id == id } ?: AUTO
    }
}

enum class Expression {
    NEUTRAL,
    HAPPY,
    JOY,
    SKEPTICAL,
    SURPRISED,
}

enum class ChoiceStyle {
    DEFAULT,
    PRIMARY,
    WARM,
    SELFISH,
    DARK,
}

data class DialogueChoice(
    val label: String,
    val sub: String? = null,
    val style: ChoiceStyle = ChoiceStyle.DEFAULT,
    val enabled: Boolean = true,
    val onClick: () -> Unit,
)

data class DialoguePage(
    val text: String,
    val speaker: String? = null,
    val badgeColor: Color? = null,
)

data class DialogueState(
    val speaker: String,
    val badgeColor: Color,
    val text: String,
    val choices: List<DialogueChoice>,
    val pages: List<DialoguePage>? = null,
)

enum class NpcId {
    CARDO,
    BEBANG,
    BOGART,
    MIGUEL,
}

enum class QuestBadge {
    NONE,
    AVAILABLE,
    PROGRESS,
    TURN_IN,
}

data class NpcEntity(
    val id: NpcId,
    val name: String,
    val role: String,
    val badgeColor: Color,
    val x: Float,
    val z: Float,
    val facing: Float = 0f,
    val expression: Expression = Expression.HAPPY,
    val hopTimer: Float = 0f,
    val shakeTimer: Float = 0f,
    val talkTimer: Float = 0f,
    val gossipText: String? = null,
    val gossipAlpha: Float = 0f,
    val questBadge: QuestBadge = QuestBadge.NONE,
    val greet: String = "",
    val introGreet: String = "",
    val introFollowup: String = "",
    val visitorTease: String = "",
    val shareEmpty: String = "",
    val selfishLine: String = "",
    val isMoving: Boolean = false,
    val walkCycle: Float = 0f,
    val hidden: Boolean = false,
)

enum class ItemKind {
    MANGO,
    TRASH,
    FISH_SPOT,
}

data class WorldItem(
    val id: String,
    val kind: ItemKind,
    val x: Float,
    val z: Float,
    val baseX: Float,
    val baseZ: Float,
    val active: Boolean = true,
    val respawnTimer: Float = 0f,
    val habitat: String = "ocean",
    val swimPhase: Float = 0f,
    val fleeing: Boolean = false,
    val fleeTimer: Float = 0f,
    val fleeVx: Float = 0f,
    val fleeVz: Float = 0f,
)

enum class BuildingKind {
    BAHAY_KUBO,
    SARI_SARI,
    CONCRETE_HOUSE,
    BARANGAY_HALL,
    GARDEN_PLOT,
    MINI_STALL,
    FISHBALL_CART,
    BENCH,
    PARADAHAN_ARCH,
    SIGNPOST,
    WOODEN_BRIDGE,
    BANGKA_BOAT,
    LAMP_POST,
}

data class WorldBuilding(
    val kind: BuildingKind,
    val x: Float,
    val z: Float,
    val scale: Float = 1f,
    val primaryColor: Color = Color(0xFF2A9D8F),
    val accentColor: Color = Color(0xFFE63946),
    val label: String = "",
    val radius: Float = 1.6f,
    val collidable: Boolean = true,
)

enum class TreeKind {
    COCONUT,
    MANGO,
    NARRA,
    BANANA,
    BAMBOO,
    BUSH,
    FLOWER_POT,
}

data class WorldTree(
    val kind: TreeKind,
    val x: Float,
    val z: Float,
    val scale: Float = 1f,
    val lean: Float = 0.2f,
    val color: Color = Color(0xFF4CAF50),
    val hasMangoes: Boolean = false,
)

data class TerrainPlot(
    val gridX: Int,
    val gridZ: Int,
    val size: Float = 12f,
    val unlocked: Boolean = true,
    val zoneTag: String = "base",
)

enum class HouseTier(
    val level: Int,
    val title: String,
    val desc: String,
    val coinCost: Int,
    val bayanihanReq: Int,
) {
    TIER_1(1, "Basic Concrete", "Simple concrete block & doorway", 0, 0),
    TIER_2(2, "Painted & Awning", "Mint trim, awning & flower boxes", 45, 58),
    TIER_3(3, "Expanded Porch", "Grand veranda, pillars & roof trim", 90, 70);

    companion object {
        fun fromLevel(level: Int): HouseTier = entries.firstOrNull { it.level == level } ?: TIER_1
    }
}

enum class YardPosteStyle(val label: String) {
    NONE("Wala"),
    WOOD_LAMP("Kahoy Lamp"),
    CAPIZ_POST("Capiz Poste"),
    SOLAR_MODERN("Solar Post");

    fun next(): YardPosteStyle = entries[(ordinal + 1) % entries.size]
    companion object {
        fun fromName(name: String): YardPosteStyle = entries.firstOrNull { it.name == name } ?: WOOD_LAMP
    }
}

enum class YardHarangStyle(val label: String) {
    NONE("Wala"),
    BAMBOO_FENCE("Kawayan"),
    WHITE_PICKET("Puti Picket"),
    HOLLOW_BLOCK("Low Block");

    fun next(): YardHarangStyle = entries[(ordinal + 1) % entries.size]
    companion object {
        fun fromName(name: String): YardHarangStyle = entries.firstOrNull { it.name == name } ?: BAMBOO_FENCE
    }
}

enum class YardHalamanStyle(val label: String) {
    NONE("Wala"),
    SAMPAGUITA_POT("Sampaguita"),
    GUMAMELA_BUSH("Gumamela"),
    PALM_PLANTER("Mini Palm");

    fun next(): YardHalamanStyle = entries[(ordinal + 1) % entries.size]
    companion object {
        fun fromName(name: String): YardHalamanStyle = entries.firstOrNull { it.name == name } ?: SAMPAGUITA_POT
    }
}

data class PlayerHouseState(
    val x: Float = -14.6f,
    val z: Float = 4.2f,
    val yawDeg: Float = 0f,
    val tier: Int = 1,
    val posteStyle: YardPosteStyle = YardPosteStyle.WOOD_LAMP,
    val harangStyle: YardHarangStyle = YardHarangStyle.BAMBOO_FENCE,
    val halamanStyle: YardHalamanStyle = YardHalamanStyle.SAMPAGUITA_POT,
    val editMode: Boolean = false,
    val gridSnap: Float = 1.0f,
) {
    val tierInfo: HouseTier get() = HouseTier.fromLevel(tier)
    val nextTier: HouseTier? get() = HouseTier.entries.firstOrNull { it.level == tier + 1 }
    val collisionRadius: Float get() = if (tier >= 3) 2.65f else 2.35f
    val obbHalfW: Float
        get() = when {
            harangStyle != YardHarangStyle.NONE -> 3.05f
            tier >= 3 -> 2.45f
            else -> 2.15f
        }
    val obbHalfD: Float
        get() = when {
            harangStyle != YardHarangStyle.NONE -> 2.55f
            tier >= 3 -> 2.30f
            else -> 1.95f
        }
    val obbHalfExtents: Pair<Float, Float>
        get() = obbHalfW to obbHalfD

    fun porchWorldPos(dist: Float = 2.65f): Pair<Float, Float> {
        val rad = Math.toRadians(yawDeg.toDouble())
        val ox = (kotlin.math.sin(rad) * dist).toFloat()
        val oz = (kotlin.math.cos(rad) * dist).toFloat()
        return (x + ox) to (z + oz)
    }
}

data class ParkedJeepney(
    val key: BarangayKey,
    val label: String,
    val x: Float,
    val z: Float,
    val primary: Color,
    val accent: Color,
    val isCurrent: Boolean,
)

data class PassingVehicle(
    val id: Int,
    val isTricycle: Boolean,
    val x: Float,
    val z: Float,
    val speed: Float,
    val primary: Color,
    val accent: Color,
    val roofColor: Color,
)

data class BurstParticle(
    val x: Float,
    val y: Float,
    val z: Float,
    val vx: Float,
    val vy: Float,
    val vz: Float,
    val color: Color,
    val life: Float,
    val maxLife: Float,
    val size: Float,
)

data class WaterZone(
    val minX: Float,
    val maxX: Float,
    val minZ: Float,
    val maxZ: Float,
    val habitat: String,
)

data class Waypoint(
    val active: Boolean = false,
    val kind: String? = null,
    val x: Float = 0f,
    val z: Float = 0f,
    val label: String = "",
)

enum class FishingStage {
    CAST,
    WAIT,
    BITE,
    REEL,
}

data class FishingState(
    val itemId: String,
    val stage: FishingStage,
    val statusText: String,
    val actionLabel: String,
    val timer: Float = 0f,
    val waitDuration: Float = 2.0f,
    val castX: Float = 0f,
    val castZ: Float = 0f,
    val zoneStart: Float = 0.34f,
    val zoneWidth: Float = 0.32f,
    val markerPos: Float = 0.1f,
    val markerDir: Float = 1f,
    val markerSpeed: Float = 1.15f,
    val hits: Int = 0,
    val hitsNeeded: Int = 2,
    val misses: Int = 0,
    val maxMisses: Int = 2,
    val jerkTimer: Float = 0f,
)

data class InteractTarget(
    val kind: String, // "npc", "jeep", "mango", "trash", "fish"
    val id: String,
    val label: String,
    val x: Float,
    val z: Float,
    val worldY: Float = 1.4f,
)

enum class PhoneApp {
    HOME,
    CHAT,
    NOTES,
    INVENTORY,
    GALLERY,
}

enum class PhoneCallState {
    HIDDEN,    // Starter quest not finished yet or phone not gifted
    WAITING,   // Phone gifted & visible, Miguel walked home, counting 1 min of free roam
    RINGING,   // Phone icon popped on HUD with ring pulse + call/unread badge!
    ANSWERED,  // Player answered Miguel's call (handoff to Kuya Bogart unlocked)
}

enum class QuestStatus {
    LOCKED,
    AVAILABLE,
    ACTIVE,
    COMPLETED,
}

enum class ChatThreadId {
    MIGUEL,
    BOGART,
    BEBANG,
    CARDO,
}

data class ChatMessage(
    val id: String,
    val fromPlayer: Boolean,
    val text: String,
    val timeLabel: String,
)

data class ChatThread(
    val id: ChatThreadId,
    val senderName: String,
    val senderRole: String,
    val avatarTag: String,
    val badgeColor: Color,
    val preview: String,
    val timeLabel: String,
    val unread: Boolean = false,
    val messages: List<ChatMessage> = emptyList(),
    val revealedCount: Int = 1,
    val miniReplySent: Boolean = false,
)

data class PhoneState(
    val gifted: Boolean = false,
    val iconVisible: Boolean = false,
    val callState: PhoneCallState = PhoneCallState.HIDDEN,
    val freeRoamTimerSec: Float = 0f,
    val ringAlertVisible: Boolean = false,
    val unlockCalloutVisible: Boolean = false,
    val isOpen: Boolean = false,
    val activeApp: PhoneApp = PhoneApp.HOME,
    val activeThreadId: ChatThreadId? = null,
    val notesTab: Int = 0, // 0=Active, 1=Completed, 2=Barangay Goals
    val threads: List<ChatThread> = emptyList(),
    val bogartQuestStatus: QuestStatus = QuestStatus.LOCKED,
    val bogartPlanted: Boolean = false,
    val bogartCropGrowthSec: Float = 0f,
    val bogartHarvested: Boolean = false,
    val bogartAmbagDone: Boolean = false,
    val unlockedMemories: Set<String> = emptySet(),
) {
    val totalUnread: Int
        get() = threads.count { it.unread } + if (callState == PhoneCallState.RINGING) 1 else 0
}

data class OnboardingState(
    val cousinStage: String = "greeting", // greeting, meet_folks, escort_house, inside_house, done
    val metNpcs: Set<NpcId> = emptySet(),
    val morningCutsceneDone: Boolean = false,
    val morningCutsceneStep: String = "", // "", walking_out, shout, miguel_approach, done
    val enteredHouseOnce: Boolean = false,
    val questActive: Boolean = false,
    val questDone: Boolean = false,
    val questCollapsed: Boolean = true,
    val questGathered: Boolean = false,
    val subAmbagDone: Boolean = false,
    val subBebangTrash: Int = 0,
    val subBebangDone: Boolean = false,
    val subCardoDone: Boolean = false,
    val debriefPending: Boolean = false,
    val debriefDone: Boolean = false,
    val bogartTeaserDone: Boolean = false,
    val bogartFlavorSeen: Boolean = false,
    val bebangCleanDone: Boolean = false,
    val cardoStatusSeen: Boolean = false,
    val miguelShoutVisible: Boolean = false,
    val miguelShoutText: String = "",
    val miguelGoingHome: Boolean = false,
    val phoneGiftCutsceneStep: String = "", // "", waiting_call_back, call_back, done
)

data class BarangayWorld(
    val key: BarangayKey,
    val buildings: List<WorldBuilding>,
    val trees: List<WorldTree>,
    val waterZones: List<WaterZone>,
    val parkedJeeps: List<ParkedJeepney>,
    val npcs: List<NpcEntity>,
    val items: List<WorldItem>,
    val roadZ: Float = -18.5f,
    val plazaCenterZ: Float = 1.5f,
    val plots: List<TerrainPlot> = emptyList(),
)

data class GameUiState(
    val phase: GamePhase = GamePhase.INTRO,
    val transitionAlpha: Float = 0f,
    val theme: BarangayKey = BarangayKey.BAYBAYIN,
    val homeTheme: BarangayKey = BarangayKey.BAYBAYIN,
    val isVisitor: Boolean = false,
    val barangayMeters: Map<BarangayKey, Int> = mapOf(
        BarangayKey.BAYBAYIN to 62,
        BarangayKey.BUNDOK to 74,
        BarangayKey.KANTO to 48,
    ),
    val bayanihan: Int = 50,
    val zoneName: String = "Paradahan",
    val clockMinutes: Float = (16 * 60 + 30).toFloat(),
    val playerName: String = "Maya",
    val playerGender: PlayerGender = PlayerGender.BABAE,
    val playerPresetId: String = "babae_morena",
    val creatorYaw: Float = 0.25f,
    val playerX: Float = 0f,
    val playerZ: Float = -14.2f,
    val playerFacing: Float = 0f,
    val playerWalkCycle: Float = 0f,
    val playerMoving: Boolean = false,
    val playerExpression: Expression = Expression.HAPPY,
    val playerHopTimer: Float = 0f,
    val targetWalkPos: Pair<Float, Float>? = null,
    val mangoes: Int = 0,
    val fishBag: List<CaughtFish> = emptyList(),
    val discoveredFishIds: Set<String> = emptySet(),
    val trashCleaned: Int = 0,
    val trashToReport: Int = 0,
    val coins: Int = 0,
    val bumpRow: String? = null,
    val muted: Boolean = false,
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
    val toastMessage: String? = null,
    val dialogue: DialogueState? = null,
    val fishing: FishingState? = null,
    val catchReveal: CaughtFish? = null,
    val showJournal: Boolean = false,
    val showHousePanel: Boolean = false,
    val showGraphicsPanel: Boolean = false,
    val playerHouse: PlayerHouseState = PlayerHouseState(),
    val onboarding: OnboardingState = OnboardingState(),
    val waypoint: Waypoint = Waypoint(),
    val world: BarangayWorld? = null,
    val vehicles: List<PassingVehicle> = emptyList(),
    val particles: List<BurstParticle> = emptyList(),
    val interactTarget: InteractTarget? = null,
    val elapsedTime: Float = 0f,
    val introJeepX: Float = 0f,
    val introBounce: Float = 0f,
    val camX: Float = 0f,
    val camZ: Float = -10f,
    val cameraYaw: Float = 0f,
    val interiorReturnX: Float = -14.6f,
    val interiorReturnZ: Float = 7.4f,
    val punlaCount: Int = 0,
    val gulayCount: Int = 0,
    val phone: PhoneState = PhoneState(),
    val activeTownSpoke: TownSpokeKey? = null,
    val townReturnX: Float = 0f,
    val townReturnZ: Float = -12.8f,
) {
    val playerPreset: CharacterPreset get() = GameCatalog.presetById(playerGender, playerPresetId)
    val fishCount: Int get() = fishBag.size
    val formattedTime: String
        get() {
            val total = clockMinutes.toInt() % (24 * 60)
            val h24 = total / 60
            val m = total % 60
            val period = if (h24 >= 12) "PM" else "AM"
            val h12 = when {
                h24 == 0 -> 12
                h24 > 12 -> h24 - 12
                else -> h24
            }
            return "$h12:${m.toString().padStart(2, '0')} $period"
        }
}
