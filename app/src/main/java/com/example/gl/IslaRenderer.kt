package com.example.gl

import android.opengl.GLES20
import android.opengl.GLSurfaceView
import android.opengl.Matrix
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.example.game.BarangayKey
import com.example.game.BarangayWorld
import com.example.game.BuildingKind
import com.example.game.Expression
import com.example.game.GamePhase
import com.example.game.GameUiState
import com.example.game.GraphicsQuality
import com.example.game.ItemKind
import com.example.game.NpcId
import com.example.game.ResolutionScaleMode
import com.example.game.TownSpokeKey
import com.example.game.TreeKind
import com.example.game.WorldBuilder
import com.example.game.YardPosteStyle
import com.example.ui.theme.IslaColors
import javax.microedition.khronos.egl.EGLConfig
import javax.microedition.khronos.opengles.GL10
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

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

class IslaRenderer(
    private val onProjections: (ProjectionSnapshot) -> Unit,
    private val onGraphicsMetrics: (Int, Int) -> Unit = { _, _ -> },
    private val renderStateProvider: (() -> GameUiState)? = null,
) : GLSurfaceView.Renderer {

    @Volatile
    var latestState: GameUiState = GameUiState()

    @Volatile
    private var lastVpMatrix = FloatArray(16)
    @Volatile
    private var viewportW = 1
    @Volatile
    private var viewportH = 1

    private lateinit var litShader: LitShaderProgram
    private lateinit var texShader: TexturedShaderProgram
    private lateinit var planarShadowShader: PlanarShadowShaderProgram
    private lateinit var shadowMapShader: ShadowMapShaderProgram
    private lateinit var waterShader: WaterShaderProgram
    private lateinit var glassShader: GlassShaderProgram
    private lateinit var postShader: PostProcessShaderProgram
    private val faceAtlas = FaceTextureAtlas()

    private var sceneFbo = 0
    private var sceneTexId = 0
    private var sceneDepthRb = 0
    private var sceneFboW = 0
    private var sceneFboH = 0
    private var sceneFboReady = false
    private var sceneFboFailed = false

    private var shadowFbo = 0
    private var shadowTexId = 0
    private var shadowDepthRb = 0
    private var shadowFboReady = false
    private var shadowFboFailed = false

    private val drsScaleLevels = floatArrayOf(0.65f, 0.75f, 0.85f, 1.00f)
    private var drsScaleIdx = 2
    private var drsCooldownSec = 0f
    private var emaFrameMs = 16.7f
    private var prevFrameNs = 0L
    private var lastMetricsEmitNs = 0L
    private var lastReportedFps = -1
    private var lastReportedScale = -1

    private val facePatches = mutableMapOf<FaceSpecies, CurvedFacePatch>()
    private lateinit var shadowQuad: TexturedQuad
    private lateinit var fullscreenQuad: FullscreenQuad

    private var cachedIntroKey: BarangayKey? = null
    private var cachedPedestalKey: BarangayKey? = null
    private var cachedWorldKey: BarangayKey? = null
    private var staticWorld: WorldStaticGeometry? = null
    private var waterMesh: WaterUvMesh? = null
    private var introBackdrop: IntroBackdrop3D? = null
    private var houseInterior: HouseInterior3D? = null
    private var townPlaza: TownPlaza3D? = null
    private var pedestalMesh: ColorMesh? = null
    private var smallPropVis = FloatArray(0)
    private var itemVis = FloatArray(0)

    private var cachedBanderitaState = -1
    private var banderitasMesh: ColorMesh? = null

    private var cachedHouseTier = -1
    private var playerHouseMesh: ColorMesh? = null
    private var playerHouseGlassMesh: ColorMesh? = null
    private var cachedYardKey: String? = null
    private var playerYardMesh: ColorMesh? = null
    private var playerYardGlassMesh: ColorMesh? = null
    private var editGridPad: ColorMesh? = null

    private var cachedPresetId: String? = null
    private var playerRig: ChibiRig3D? = null
    private var cachedShadowPresetId: String? = null
    private var playerPlanarShadow: ColorMesh? = null

    private val npcRigs = mutableMapOf<NpcId, ChibiRig3D>()
    private val chibiPlanarShadows = mutableMapOf<FaceSpecies, ColorMesh>()
    private val jeepMeshes = mutableMapOf<BarangayKey, JeepneyMesh3D>()
    private var trafficJeepMesh: JeepneyMesh3D? = null
    private var tricycleMesh: TricycleMesh3D? = null
    private var mangoMesh: ColorMesh? = null
    private var trashMesh: ColorMesh? = null
    private var fishShadowMesh: ColorMesh? = null
    private var cloudMesh: ColorMesh? = null
    private var dotMesh: ColorMesh? = null
    private var bobberMesh: ColorMesh? = null

    private var jeepPlanarShadow: ColorMesh? = null
    private var tricyclePlanarShadow: ColorMesh? = null
    private var mangoPlanarShadow: ColorMesh? = null

    private var bahayKuboPlanarShadow: ColorMesh? = null
    private var sariSariPlanarShadow: ColorMesh? = null
    private var concreteHousePlanarShadow: ColorMesh? = null
    private var barangayHallPlanarShadow: ColorMesh? = null
    private var miniStallPlanarShadow: ColorMesh? = null
    private var fishballCartPlanarShadow: ColorMesh? = null
    private var benchPlanarShadow: ColorMesh? = null
    private var paradahanArchPlanarShadow: ColorMesh? = null
    private var cachedHouseShadowTier = -1
    private var playerHousePlanarShadow: ColorMesh? = null

    private var coconutPlanarShadow: ColorMesh? = null
    private var mangoTreePlanarShadow: ColorMesh? = null
    private var narraPlanarShadow: ColorMesh? = null
    private var bananaPlanarShadow: ColorMesh? = null
    private var bambooPlanarShadow: ColorMesh? = null
    private var bushPlanarShadow: ColorMesh? = null
    private var flowerPotPlanarShadow: ColorMesh? = null

    private var lampPostPlanarShadow: ColorMesh? = null
    private var signpostPlanarShadow: ColorMesh? = null
    private var poleFinialPlanarShadow: ColorMesh? = null
    private var capizPostPlanarShadow: ColorMesh? = null

    // Pre-allocated matrices, frustum planes, projection scratch buffers & lighting vectors (0 GC churn per frame)
    private val projMatrix = FloatArray(16)
    private val viewMatrix = FloatArray(16)
    private val vpMatrix = FloatArray(16)
    private val modelMatrix = FloatArray(16)
    private val mvpMatrix = FloatArray(16)
    private val lightProjMatrix = FloatArray(16)
    private val lightViewMatrix = FloatArray(16)
    private val lightVpMatrix = FloatArray(16)
    private val shadowMvpMatrix = FloatArray(16)
    private val frustumPlanes = FloatArray(24)

    private val projInVec = FloatArray(4)
    private val projOutVec = FloatArray(4)
    private val projResult = FloatArray(3)

    private val todSunDir = FloatArray(3)
    private val todSunColor = FloatArray(3)
    private val todSkyHemi = FloatArray(3)
    private val todGroundHemi = FloatArray(3)
    private val todDayTint = FloatArray(3)
    private val todSkyColor = FloatArray(3)

    // Per-frame light-projected shadow vectors
    private var shadowSlantX = -0.5f
    private var shadowSlantZ = -0.4f
    private var shadowDirX = -0.78f
    private var shadowDirZ = -0.62f
    private var shadowAzimuthDeg = -128f
    private var fallbackQuadAzimuthDeg = 52f
    private var shadowTintR = 0.23f
    private var shadowTintG = 0.30f
    private var shadowTintB = 0.49f

    // Per-frame cached material & cloud parameters (zero allocations)
    private var activeCharacterGlossy = 0.65f
    private var activeVehicleGlossy = 0.80f
    private var activeGlassOpacity = 0.52f
    private var activeCloudScale = 1.0f
    private var activeCloudSpeed = 1.0f
    private var activeViewDirX = 0f
    private var activeViewDirY = 0.55f
    private var activeViewDirZ = 0.84f

    private val fogMistColor = Color(0xFFD6EEF2)
    private val bounceWarmColor = Color(0xFFFFF2CF)
    private val bounceDefaultColor = Color(0xFFDFECC8)
    private val waypointGoldColor = Color(0xFFFACC15)

    private var frameCounter = 0
    private var activeProgramId = 0

    private var lastProjCamX = Float.NaN
    private var lastProjCamZ = Float.NaN
    private var lastProjPlayerX = Float.NaN
    private var lastProjPlayerZ = Float.NaN
    private var lastProjTargetId: String? = null
    private var lastProjTargetLabel: String? = null
    private var lastProjFishing = false
    private var lastProjW = 0
    private var lastProjH = 0

    companion object {
        // Fixed 3/4 isometric diorama camera offsets (no camera orbit/rotation)
        private const val ISO_CAM_HEIGHT = 14.6f
        private const val ISO_CAM_OFFSET_Z = 20.6f
        private const val ISO_LOOK_HEIGHT = 0.55f
        private const val ISO_LOOK_OFFSET_Z = -0.8f
        private const val SHADOW_MAP_SIZE = 1024

        // Distance culling radii from player position (smooth reveal band on edges)
        private const val SMALL_PROP_FADE_START = 15.0f
        private const val SMALL_PROP_CULL_RADIUS = 19.5f
        private const val SMALL_PROP_FADE_START_SQ = SMALL_PROP_FADE_START * SMALL_PROP_FADE_START
        private const val SMALL_PROP_CULL_RADIUS_SQ = SMALL_PROP_CULL_RADIUS * SMALL_PROP_CULL_RADIUS

        private const val ITEM_FADE_START = 18.5f
        private const val ITEM_CULL_RADIUS = 23.5f
        private const val ITEM_FADE_START_SQ = ITEM_FADE_START * ITEM_FADE_START
        private const val ITEM_CULL_RADIUS_SQ = ITEM_CULL_RADIUS * ITEM_CULL_RADIUS

        // Beyond this distance (or on Low / auto-scaled frames), movers & structures switch from planar shadow meshes to crisp silhouette alpha cards
        private const val PLANAR_SHADOW_RADIUS = 14.5f
        private const val PLANAR_SHADOW_RADIUS_SQ = PLANAR_SHADOW_RADIUS * PLANAR_SHADOW_RADIUS
        private const val STRUCTURE_PLANAR_RADIUS = 18.5f
        private const val STRUCTURE_PLANAR_RADIUS_SQ = STRUCTURE_PLANAR_RADIUS * STRUCTURE_PLANAR_RADIUS

        private val BANDERITA_POLE_X = floatArrayOf(-8.2f, 8.2f, -7.8f, 7.8f)
        private val BANDERITA_POLE_Z = floatArrayOf(-13.9f, -13.9f, -6.4f, -6.4f)

        private const val DETAIL_FADE_START = 24.0f
        private const val DETAIL_CULL_RADIUS = 32.0f
        private const val DETAIL_CULL_RADIUS_SQ = DETAIL_CULL_RADIUS * DETAIL_CULL_RADIUS

        // 5-stop 24h time-of-day keyframe table (fraction of day: 0.00 midnight, 0.25 6AM, 0.48 11:30AM, 0.72 5:15PM, 0.84 8:10PM)
        private val TOD_STOPS = floatArrayOf(0.00f, 0.25f, 0.48f, 0.72f, 0.84f, 1.00f)
        private val TOD_DAY_TINT_R = floatArrayOf(0.76f, 1.04f, 1.00f, 1.03f, 0.84f, 0.76f)
        private val TOD_DAY_TINT_G = floatArrayOf(0.80f, 0.94f, 1.00f, 0.95f, 0.82f, 0.80f)
        private val TOD_DAY_TINT_B = floatArrayOf(0.96f, 0.88f, 0.99f, 0.89f, 0.95f, 0.96f)

        private val TOD_SUN_X = floatArrayOf(-0.35f, 0.82f, 0.34f, -0.68f, -0.58f, -0.35f)
        private val TOD_SUN_Y = floatArrayOf(0.68f, 0.56f, 0.94f, 0.72f, 0.62f, 0.68f)
        private val TOD_SUN_Z = floatArrayOf(0.45f, 0.42f, 0.36f, 0.48f, 0.46f, 0.45f)

        private val TOD_SUN_COL_R = floatArrayOf(0.72f, 1.02f, 1.00f, 1.02f, 0.80f, 0.72f)
        private val TOD_SUN_COL_G = floatArrayOf(0.78f, 0.90f, 0.98f, 0.92f, 0.80f, 0.78f)
        private val TOD_SUN_COL_B = floatArrayOf(0.95f, 0.78f, 0.90f, 0.80f, 0.94f, 0.95f)

        private val TOD_SKY_R = floatArrayOf(0.72f, 1.02f, 1.00f, 1.00f, 0.82f, 0.72f)
        private val TOD_SKY_G = floatArrayOf(0.77f, 0.93f, 0.98f, 0.94f, 0.82f, 0.77f)
        private val TOD_SKY_B = floatArrayOf(0.95f, 0.88f, 0.94f, 0.88f, 0.95f, 0.95f)

        private val TOD_GRND_R = floatArrayOf(0.60f, 0.80f, 0.74f, 0.78f, 0.66f, 0.60f)
        private val TOD_GRND_G = floatArrayOf(0.66f, 0.78f, 0.82f, 0.79f, 0.70f, 0.66f)
        private val TOD_GRND_B = floatArrayOf(0.86f, 0.88f, 0.96f, 0.92f, 0.88f, 0.86f)
    }

    private fun useProgram(programId: Int) {
        if (activeProgramId != programId) {
            activeProgramId = programId
            GLES20.glUseProgram(programId)
        }
    }

    override fun onSurfaceCreated(gl: GL10?, config: EGLConfig?) {
        activeProgramId = 0
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthFunc(GLES20.GL_LEQUAL)
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)

        litShader = LitShaderProgram()
        texShader = TexturedShaderProgram()
        planarShadowShader = PlanarShadowShaderProgram()
        shadowMapShader = ShadowMapShaderProgram()
        waterShader = WaterShaderProgram()
        glassShader = GlassShaderProgram()
        postShader = PostProcessShaderProgram()
        faceAtlas.initialize()

        sceneFbo = 0
        sceneTexId = 0
        sceneDepthRb = 0
        sceneFboW = 0
        sceneFboH = 0
        sceneFboReady = false
        sceneFboFailed = false
        shadowFbo = 0
        shadowTexId = 0
        shadowDepthRb = 0
        shadowFboReady = false
        shadowFboFailed = false
        Matrix.setIdentityM(lightVpMatrix, 0)
        drsScaleIdx = 2
        drsCooldownSec = 0f
        emaFrameMs = 16.7f
        prevFrameNs = 0L
        lastMetricsEmitNs = 0L
        lastReportedFps = -1
        lastReportedScale = -1

        // Curved ellipsoid face patches snugly hugging every species' exact 3D head radii (+0.015f lift prevents z-fighting)
        facePatches.clear()
        facePatches[FaceSpecies.CHIBI_BABAE] = CurvedFacePatch(0.595f, 0.555f, 0.555f, lonHalfRad = 0.72f, latTopRad = 0.56f, latBottomRad = -0.58f)
        facePatches[FaceSpecies.CHIBI_LALAKI] = CurvedFacePatch(0.595f, 0.555f, 0.555f, lonHalfRad = 0.72f, latTopRad = 0.56f, latBottomRad = -0.58f)
        facePatches[FaceSpecies.TAMARAW] = CurvedFacePatch(0.575f, 0.535f, 0.535f, lonHalfRad = 0.74f, latTopRad = 0.54f, latBottomRad = -0.58f)
        facePatches[FaceSpecies.CHICKEN] = CurvedFacePatch(0.495f, 0.475f, 0.475f, lonHalfRad = 0.72f, latTopRad = 0.58f, latBottomRad = -0.48f)
        facePatches[FaceSpecies.ASKAL] = CurvedFacePatch(0.535f, 0.495f, 0.515f, lonHalfRad = 0.72f, latTopRad = 0.54f, latBottomRad = -0.58f)
        facePatches[FaceSpecies.MIGUEL] = CurvedFacePatch(0.555f, 0.525f, 0.515f, lonHalfRad = 0.72f, latTopRad = 0.56f, latBottomRad = -0.58f)
        shadowQuad = TexturedQuad(0.75f, 0.75f, zOffset = 0.0f, horizontal = true)
        fullscreenQuad = FullscreenQuad()

        // Reset lazy mesh caches whenever the GL context is (re)created
        npcRigs.clear()
        chibiPlanarShadows.clear()
        jeepMeshes.clear()
        trafficJeepMesh = null
        tricycleMesh = null
        mangoMesh = null
        trashMesh = null
        fishShadowMesh = null
        cloudMesh = null
        dotMesh = null
        bobberMesh = null
        jeepPlanarShadow = null
        tricyclePlanarShadow = null
        mangoPlanarShadow = null
        bahayKuboPlanarShadow = null
        sariSariPlanarShadow = null
        concreteHousePlanarShadow = null
        barangayHallPlanarShadow = null
        miniStallPlanarShadow = null
        fishballCartPlanarShadow = null
        benchPlanarShadow = null
        paradahanArchPlanarShadow = null
        playerHousePlanarShadow = null
        cachedHouseShadowTier = -1
        coconutPlanarShadow = null
        mangoTreePlanarShadow = null
        narraPlanarShadow = null
        bananaPlanarShadow = null
        bambooPlanarShadow = null
        bushPlanarShadow = null
        flowerPotPlanarShadow = null
        lampPostPlanarShadow = null
        signpostPlanarShadow = null
        poleFinialPlanarShadow = null
        capizPostPlanarShadow = null
        staticWorld = null
        waterMesh = null
        introBackdrop = null
        houseInterior = null
        townPlaza = null
        pedestalMesh = null
        banderitasMesh = null
        playerHouseMesh = null
        playerHouseGlassMesh = null
        playerYardMesh = null
        playerYardGlassMesh = null
        editGridPad = null
        playerRig = null
        playerPlanarShadow = null
        smallPropVis = FloatArray(0)
        itemVis = FloatArray(0)

        cachedIntroKey = null
        cachedPedestalKey = null
        cachedWorldKey = null
        cachedPresetId = null
        cachedShadowPresetId = null
        cachedBanderitaState = -1
        cachedHouseTier = -1
        cachedYardKey = null
    }

    override fun onSurfaceChanged(gl: GL10?, width: Int, height: Int) {
        viewportW = width.coerceAtLeast(1)
        viewportH = height.coerceAtLeast(1)
        GLES20.glViewport(0, 0, viewportW, viewportH)
        val aspect = viewportW.toFloat() / viewportH.toFloat()
        Matrix.perspectiveM(projMatrix, 0, 34f, aspect, 1.0f, 140f)
    }

    private fun releaseSceneFbo() {
        if (sceneFbo != 0) {
            GLES20.glDeleteFramebuffers(1, intArrayOf(sceneFbo), 0)
            sceneFbo = 0
        }
        if (sceneTexId != 0) {
            GLES20.glDeleteTextures(1, intArrayOf(sceneTexId), 0)
            sceneTexId = 0
        }
        if (sceneDepthRb != 0) {
            GLES20.glDeleteRenderbuffers(1, intArrayOf(sceneDepthRb), 0)
            sceneDepthRb = 0
        }
        sceneFboReady = false
    }

    private fun ensureSceneFbo(targetW: Int, targetH: Int): Boolean {
        if (sceneFboFailed || targetW <= 0 || targetH <= 0) return false
        if (sceneFboReady && sceneFboW == targetW && sceneFboH == targetH) return true

        releaseSceneFbo()
        val texIds = IntArray(1)
        GLES20.glGenTextures(1, texIds, 0)
        sceneTexId = texIds[0]
        if (sceneTexId == 0) {
            sceneFboFailed = true
            return false
        }

        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, sceneTexId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA,
            targetW, targetH, 0,
            GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null
        )

        val rbIds = IntArray(1)
        GLES20.glGenRenderbuffers(1, rbIds, 0)
        sceneDepthRb = rbIds[0]
        GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, sceneDepthRb)
        GLES20.glRenderbufferStorage(GLES20.GL_RENDERBUFFER, GLES20.GL_DEPTH_COMPONENT16, targetW, targetH)

        val fboIds = IntArray(1)
        GLES20.glGenFramebuffers(1, fboIds, 0)
        sceneFbo = fboIds[0]
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, sceneFbo)
        GLES20.glFramebufferTexture2D(
            GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0,
            GLES20.GL_TEXTURE_2D, sceneTexId, 0
        )
        GLES20.glFramebufferRenderbuffer(
            GLES20.GL_FRAMEBUFFER, GLES20.GL_DEPTH_ATTACHMENT,
            GLES20.GL_RENDERBUFFER, sceneDepthRb
        )

        val ok = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) == GLES20.GL_FRAMEBUFFER_COMPLETE
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, 0)

        if (!ok) {
            releaseSceneFbo()
            sceneFboFailed = true
            return false
        }

        sceneFboW = targetW
        sceneFboH = targetH
        sceneFboReady = true
        return true
    }

    private fun releaseShadowFbo() {
        if (shadowFbo != 0) {
            GLES20.glDeleteFramebuffers(1, intArrayOf(shadowFbo), 0)
            shadowFbo = 0
        }
        if (shadowTexId != 0) {
            GLES20.glDeleteTextures(1, intArrayOf(shadowTexId), 0)
            shadowTexId = 0
        }
        if (shadowDepthRb != 0) {
            GLES20.glDeleteRenderbuffers(1, intArrayOf(shadowDepthRb), 0)
            shadowDepthRb = 0
        }
        shadowFboReady = false
    }

    private fun ensureShadowFbo(size: Int): Boolean {
        if (shadowFboFailed || size <= 0) return false
        if (shadowFboReady) return true

        releaseShadowFbo()
        val texIds = IntArray(1)
        GLES20.glGenTextures(1, texIds, 0)
        shadowTexId = texIds[0]
        if (shadowTexId == 0) {
            shadowFboFailed = true
            return false
        }

        // GL_NEAREST is mandatory for RG-packed 16-bit depth (linear filtering corrupts packed bytes)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, shadowTexId)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_NEAREST)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        GLES20.glTexImage2D(
            GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA,
            size, size, 0,
            GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null
        )
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)

        val rbIds = IntArray(1)
        GLES20.glGenRenderbuffers(1, rbIds, 0)
        shadowDepthRb = rbIds[0]
        GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, shadowDepthRb)
        GLES20.glRenderbufferStorage(GLES20.GL_RENDERBUFFER, GLES20.GL_DEPTH_COMPONENT16, size, size)

        val fboIds = IntArray(1)
        GLES20.glGenFramebuffers(1, fboIds, 0)
        shadowFbo = fboIds[0]
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, shadowFbo)
        GLES20.glFramebufferTexture2D(
            GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0,
            GLES20.GL_TEXTURE_2D, shadowTexId, 0
        )
        GLES20.glFramebufferRenderbuffer(
            GLES20.GL_FRAMEBUFFER, GLES20.GL_DEPTH_ATTACHMENT,
            GLES20.GL_RENDERBUFFER, shadowDepthRb
        )

        val ok = GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) == GLES20.GL_FRAMEBUFFER_COMPLETE
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
        GLES20.glBindRenderbuffer(GLES20.GL_RENDERBUFFER, 0)

        if (!ok) {
            releaseShadowFbo()
            shadowFboFailed = true
            return false
        }

        shadowFboReady = true
        return true
    }

    private fun ensureCloudMesh() {
        if (cloudMesh == null) cloudMesh = WorldMeshes.buildCloudPuff()
    }

    private fun ensureJeepMesh(key: BarangayKey) {
        if (!jeepMeshes.containsKey(key)) {
            jeepMeshes[key] = WorldMeshes.buildJeepney(key.jeepPrimary, key.jeepAccent)
        }
        if (jeepPlanarShadow == null) {
            jeepPlanarShadow = ShadowMeshes.buildJeepneyPlanarShadow()
        }
    }

    private fun ensurePlayerRig(state: GameUiState) {
        if (cachedPresetId != state.playerPresetId || playerRig == null) {
            cachedPresetId = state.playerPresetId
            playerRig = WorldMeshes.buildChibiPlayer(state.playerPreset)
        }
        if (cachedShadowPresetId != state.playerPresetId || playerPlanarShadow == null) {
            cachedShadowPresetId = state.playerPresetId
            val preset = state.playerPreset
            val species = if (preset.gender == com.example.game.PlayerGender.BABAE) {
                FaceSpecies.CHIBI_BABAE
            } else {
                FaceSpecies.CHIBI_LALAKI
            }
            playerPlanarShadow = ShadowMeshes.buildChibiPlanarShadow(
                species = species,
                hasSunhat = preset.accessory == "sunhat",
                hasTwinBuns = preset.hairStyle == "twin_buns",
                hasLongHair = preset.hairStyle == "long_silky" || preset.hairStyle == "wavy_long",
            )
        }
    }

    private fun ensurePlayAssets(state: GameUiState, world: BarangayWorld) {
        if (cachedWorldKey != world.key || staticWorld == null || waterMesh == null) {
            cachedWorldKey = world.key
            val built = WorldMeshes.buildStaticWorld(world)
            staticWorld = built
            if (smallPropVis.size < built.smallProps.size) {
                smallPropVis = FloatArray(built.smallProps.size)
            }
            waterMesh = WorldMeshes.buildWaterUvMesh(world)
        }
        if (itemVis.size < world.items.size) {
            itemVis = FloatArray(world.items.size)
        }
        val bTier = when {
            state.bayanihan <= 30 -> 0
            state.bayanihan >= 70 -> 2
            else -> 1
        }
        if (cachedBanderitaState != bTier || banderitasMesh == null) {
            cachedBanderitaState = bTier
            banderitasMesh = WorldMeshes.buildBanderitas(state.bayanihan)
        }
        val ph = state.playerHouse
        if (cachedHouseTier != ph.tier || playerHouseMesh == null || playerHouseGlassMesh == null) {
            cachedHouseTier = ph.tier
            playerHouseMesh = PlayerHouseMeshes.buildHouseMesh(ph.tier)
            playerHouseGlassMesh = PlayerHouseMeshes.buildHouseGlassMesh(ph.tier)
        }
        if (cachedHouseShadowTier != ph.tier || playerHousePlanarShadow == null) {
            cachedHouseShadowTier = ph.tier
            playerHousePlanarShadow = ShadowMeshes.buildPlayerHousePlanarShadow(ph.tier)
        }
        val yardKey = "${ph.posteStyle.name}_${ph.harangStyle.name}_${ph.halamanStyle.name}"
        if (cachedYardKey != yardKey || playerYardMesh == null) {
            cachedYardKey = yardKey
            playerYardMesh = PlayerHouseMeshes.buildYardMesh(ph.posteStyle, ph.harangStyle, ph.halamanStyle)
            playerYardGlassMesh = PlayerHouseMeshes.buildYardGlassMesh(ph.posteStyle)
        }
        if (editGridPad == null) {
            editGridPad = PlayerHouseMeshes.buildEditGridPad()
        }
        ensurePlayerRig(state)
        if (npcRigs.isEmpty()) {
            val entries = NpcId.entries
            for (i in 0 until entries.size) {
                val id = entries[i]
                val rig = WorldMeshes.buildNpcRig(id)
                npcRigs[id] = rig
                if (!chibiPlanarShadows.containsKey(rig.species)) {
                    chibiPlanarShadows[rig.species] = ShadowMeshes.buildChibiPlanarShadow(rig.species)
                }
            }
        }
        val bkEntries = BarangayKey.entries
        for (i in 0 until bkEntries.size) {
            ensureJeepMesh(bkEntries[i])
        }
        if (trafficJeepMesh == null) {
            trafficJeepMesh = WorldMeshes.buildJeepney(Color(0xFF38BDF8), Color(0xFFFACC15), Color(0xFFFEF08A))
        }
        if (tricycleMesh == null) tricycleMesh = WorldMeshes.buildTricycle(Color(0xFFEE6C4D), Color(0xFFFEF3C7))
        if (tricyclePlanarShadow == null) tricyclePlanarShadow = ShadowMeshes.buildTricyclePlanarShadow()
        if (mangoMesh == null) mangoMesh = WorldMeshes.buildMango()
        if (mangoPlanarShadow == null) mangoPlanarShadow = ShadowMeshes.buildMangoPlanarShadow()
        if (bahayKuboPlanarShadow == null) bahayKuboPlanarShadow = ShadowMeshes.buildBahayKuboPlanarShadow()
        if (sariSariPlanarShadow == null) sariSariPlanarShadow = ShadowMeshes.buildSariSariPlanarShadow()
        if (concreteHousePlanarShadow == null) concreteHousePlanarShadow = ShadowMeshes.buildConcreteHousePlanarShadow()
        if (barangayHallPlanarShadow == null) barangayHallPlanarShadow = ShadowMeshes.buildBarangayHallPlanarShadow()
        if (miniStallPlanarShadow == null) miniStallPlanarShadow = ShadowMeshes.buildMiniStallPlanarShadow()
        if (fishballCartPlanarShadow == null) fishballCartPlanarShadow = ShadowMeshes.buildFishballCartPlanarShadow()
        if (benchPlanarShadow == null) benchPlanarShadow = ShadowMeshes.buildBenchPlanarShadow()
        if (paradahanArchPlanarShadow == null) paradahanArchPlanarShadow = ShadowMeshes.buildParadahanArchPlanarShadow()
        if (coconutPlanarShadow == null) coconutPlanarShadow = ShadowMeshes.buildCoconutPlanarShadow()
        if (mangoTreePlanarShadow == null) mangoTreePlanarShadow = ShadowMeshes.buildMangoTreePlanarShadow()
        if (narraPlanarShadow == null) narraPlanarShadow = ShadowMeshes.buildNarraPlanarShadow()
        if (bananaPlanarShadow == null) bananaPlanarShadow = ShadowMeshes.buildBananaPlanarShadow()
        if (bambooPlanarShadow == null) bambooPlanarShadow = ShadowMeshes.buildBambooPlanarShadow()
        if (bushPlanarShadow == null) bushPlanarShadow = ShadowMeshes.buildBushPlanarShadow()
        if (flowerPotPlanarShadow == null) flowerPotPlanarShadow = ShadowMeshes.buildFlowerPotPlanarShadow()
        if (lampPostPlanarShadow == null) lampPostPlanarShadow = ShadowMeshes.buildLampPostPlanarShadow()
        if (signpostPlanarShadow == null) signpostPlanarShadow = ShadowMeshes.buildSignpostPlanarShadow()
        if (poleFinialPlanarShadow == null) poleFinialPlanarShadow = ShadowMeshes.buildPoleFinialPlanarShadow(squareLantern = false)
        if (capizPostPlanarShadow == null) capizPostPlanarShadow = ShadowMeshes.buildPoleFinialPlanarShadow(squareLantern = true)
        if (trashMesh == null) trashMesh = WorldMeshes.buildTrash()
        if (fishShadowMesh == null) fishShadowMesh = WorldMeshes.buildFishShadow()
        ensureCloudMesh()
        if (dotMesh == null) dotMesh = WorldMeshes.buildUnitSphere(Color.White)
        if (bobberMesh == null) bobberMesh = WorldMeshes.buildUnitSphere(Color(0xFFEF4444))
    }

    /**
     * Extracts and normalizes 6 view-frustum planes from the column-major VP matrix.
     */
    private fun extractFrustumPlanes(m: FloatArray) {
        setNormalizedPlane(0, m[3] + m[0], m[7] + m[4], m[11] + m[8], m[15] + m[12])  // Left
        setNormalizedPlane(1, m[3] - m[0], m[7] - m[4], m[11] - m[8], m[15] - m[12])  // Right
        setNormalizedPlane(2, m[3] + m[1], m[7] + m[5], m[11] + m[9], m[15] + m[13])  // Bottom
        setNormalizedPlane(3, m[3] - m[1], m[7] - m[5], m[11] - m[9], m[15] - m[13])  // Top
        setNormalizedPlane(4, m[3] + m[2], m[7] + m[6], m[11] + m[10], m[15] + m[14]) // Near
        setNormalizedPlane(5, m[3] - m[2], m[7] - m[6], m[11] - m[10], m[15] - m[14]) // Far
    }

    private fun setNormalizedPlane(idx: Int, a: Float, b: Float, c: Float, d: Float) {
        val len = sqrt(a * a + b * b + c * c)
        val inv = if (len > 1e-6f) 1f / len else 1f
        val off = idx * 4
        frustumPlanes[off] = a * inv
        frustumPlanes[off + 1] = b * inv
        frustumPlanes[off + 2] = c * inv
        frustumPlanes[off + 3] = d * inv
    }

    private fun isSphereInFrustum(x: Float, y: Float, z: Float, radius: Float): Boolean {
        for (i in 0 until 6) {
            val off = i * 4
            val dist = frustumPlanes[off] * x +
                frustumPlanes[off + 1] * y +
                frustumPlanes[off + 2] * z +
                frustumPlanes[off + 3]
            if (dist < -radius) return false
        }
        return true
    }

    private fun isBoxInFrustum(
        cx: Float,
        cy: Float,
        cz: Float,
        hx: Float,
        hy: Float,
        hz: Float,
    ): Boolean {
        for (i in 0 until 6) {
            val off = i * 4
            val a = frustumPlanes[off]
            val b = frustumPlanes[off + 1]
            val c = frustumPlanes[off + 2]
            val d = frustumPlanes[off + 3]
            val effR = abs(a) * hx + abs(b) * hy + abs(c) * hz
            if (a * cx + b * cy + c * cz + d + effR < 0f) return false
        }
        return true
    }

    private fun updateTimeOfDayLighting(clockMinutes: Float, baseSky: Color, applyDayCycle: Boolean) {
        if (!applyDayCycle) {
            todSunDir[0] = 0.56f; todSunDir[1] = 0.90f; todSunDir[2] = 0.44f
            todSunColor[0] = 1.00f; todSunColor[1] = 0.96f; todSunColor[2] = 0.86f
            todSkyHemi[0] = 1.00f; todSkyHemi[1] = 0.97f; todSkyHemi[2] = 0.90f
            todGroundHemi[0] = 0.74f; todGroundHemi[1] = 0.80f; todGroundHemi[2] = 0.96f
            todDayTint[0] = 1.00f; todDayTint[1] = 1.00f; todDayTint[2] = 1.00f
            todSkyColor[0] = baseSky.red; todSkyColor[1] = baseSky.green; todSkyColor[2] = baseSky.blue
        } else {
            val wrappedMin = ((clockMinutes % 1440f) + 1440f) % 1440f
            val dayFrac = wrappedMin / 1440f
            var seg = 0
            for (i in 0 until TOD_STOPS.size - 1) {
                if (dayFrac >= TOD_STOPS[i] && dayFrac <= TOD_STOPS[i + 1]) {
                    seg = i
                    break
                }
            }
            val t0 = TOD_STOPS[seg]
            val t1 = TOD_STOPS[seg + 1]
            val raw = ((dayFrac - t0) / (t1 - t0).coerceAtLeast(1e-4f)).coerceIn(0f, 1f)
            val s = raw * raw * (3f - 2f * raw)
            val next = seg + 1

            todDayTint[0] = TOD_DAY_TINT_R[seg] + (TOD_DAY_TINT_R[next] - TOD_DAY_TINT_R[seg]) * s
            todDayTint[1] = TOD_DAY_TINT_G[seg] + (TOD_DAY_TINT_G[next] - TOD_DAY_TINT_G[seg]) * s
            todDayTint[2] = TOD_DAY_TINT_B[seg] + (TOD_DAY_TINT_B[next] - TOD_DAY_TINT_B[seg]) * s

            todSunDir[0] = TOD_SUN_X[seg] + (TOD_SUN_X[next] - TOD_SUN_X[seg]) * s
            todSunDir[1] = TOD_SUN_Y[seg] + (TOD_SUN_Y[next] - TOD_SUN_Y[seg]) * s
            todSunDir[2] = TOD_SUN_Z[seg] + (TOD_SUN_Z[next] - TOD_SUN_Z[seg]) * s

            todSunColor[0] = TOD_SUN_COL_R[seg] + (TOD_SUN_COL_R[next] - TOD_SUN_COL_R[seg]) * s
            todSunColor[1] = TOD_SUN_COL_G[seg] + (TOD_SUN_COL_G[next] - TOD_SUN_COL_G[seg]) * s
            todSunColor[2] = TOD_SUN_COL_B[seg] + (TOD_SUN_COL_B[next] - TOD_SUN_COL_B[seg]) * s

            todSkyHemi[0] = TOD_SKY_R[seg] + (TOD_SKY_R[next] - TOD_SKY_R[seg]) * s
            todSkyHemi[1] = TOD_SKY_G[seg] + (TOD_SKY_G[next] - TOD_SKY_G[seg]) * s
            todSkyHemi[2] = TOD_SKY_B[seg] + (TOD_SKY_B[next] - TOD_SKY_B[seg]) * s

            todGroundHemi[0] = TOD_GRND_R[seg] + (TOD_GRND_R[next] - TOD_GRND_R[seg]) * s
            todGroundHemi[1] = TOD_GRND_G[seg] + (TOD_GRND_G[next] - TOD_GRND_G[seg]) * s
            todGroundHemi[2] = TOD_GRND_B[seg] + (TOD_GRND_B[next] - TOD_GRND_B[seg]) * s

            todSkyColor[0] = (baseSky.red * todDayTint[0]).coerceIn(0.32f, 1f)
            todSkyColor[1] = (baseSky.green * todDayTint[1]).coerceIn(0.36f, 1f)
            todSkyColor[2] = (baseSky.blue * todDayTint[2]).coerceIn(0.45f, 1f)
        }

        // Compute light-projected shadow slant vector, azimuth & cool GI shadow tint
        val ly = todSunDir[1].coerceAtLeast(0.55f)
        shadowSlantX = (-todSunDir[0] / ly).coerceIn(-0.78f, 0.78f)
        shadowSlantZ = (-todSunDir[2] / ly).coerceIn(-0.78f, 0.78f)
        val slantLen = sqrt(shadowSlantX * shadowSlantX + shadowSlantZ * shadowSlantZ).coerceAtLeast(1e-4f)
        shadowDirX = shadowSlantX / slantLen
        shadowDirZ = shadowSlantZ / slantLen
        shadowAzimuthDeg = Math.toDegrees(atan2(shadowDirX.toDouble(), shadowDirZ.toDouble())).toFloat()
        fallbackQuadAzimuthDeg = Math.toDegrees(atan2((-shadowDirX).toDouble(), (-shadowDirZ).toDouble())).toFloat()

        shadowTintR = (0.23f * todDayTint[0]).coerceIn(0.14f, 0.34f)
        shadowTintG = (0.30f * todDayTint[1]).coerceIn(0.18f, 0.40f)
        shadowTintB = (0.49f * todDayTint[2]).coerceIn(0.32f, 0.62f)
    }

    /**
     * Resolves a clamped ground plane Y above terrain tiles, plaza steps, highway curbs,
     * and the wooden bridge deck so silhouette shadows never clip or z-fight on curbs/slopes.
     */
    private fun resolveMoverShadowGroundY(x: Float, z: Float, onBridge: Boolean): Float {
        if (onBridge) return 0.405f
        // North coastal highway & raised curb strips
        if (z <= -13.55f) {
            return when {
                z >= -14.90f -> 0.192f // south highway curb top (0.18f) + clearance
                z >= -22.65f -> 0.146f // highway asphalt top (0.13f) + clearance
                z >= -23.55f -> 0.192f // north highway curb top (0.18f) + clearance
                else -> 0.068f
            }
        }
        // Central plaza raised center pedestal (0, -0.8, radius ~1.45)
        val pdx = x
        val pdz = z + 0.8f
        if (pdx * pdx + pdz * pdz <= 2.35f * 2.35f) {
            return 0.084f
        }
        return 0.068f
    }

    private fun resolveStructureShadowGroundY(x: Float, z: Float): Float {
        if (z <= -13.55f) {
            return when {
                z >= -14.90f -> 0.192f
                z >= -22.65f -> 0.146f
                z >= -23.55f -> 0.192f
                else -> 0.066f
            }
        }
        val pdx = x
        val pdz = z + 0.8f
        if (pdx * pdx + pdz * pdz <= 2.35f * 2.35f) {
            return 0.082f
        }
        return 0.066f
    }

    override fun onDrawFrame(gl: GL10?) {
        val state = renderStateProvider?.invoke() ?: latestState
        val world = state.world
        val t = state.elapsedTime

        // Smoothed moving average frame-time tracking + debounced Auto Dynamic Resolution Scaling
        val nowNs = System.nanoTime()
        if (prevFrameNs != 0L) {
            val rawMs = ((nowNs - prevFrameNs) / 1_000_000f).coerceIn(5f, 120f)
            emaFrameMs = emaFrameMs * 0.88f + rawMs * 0.12f
            if (drsCooldownSec > 0f) {
                drsCooldownSec = (drsCooldownSec - (rawMs * 0.001f)).coerceAtLeast(0f)
            }
            if (state.autoResolutionEnabled) {
                if (emaFrameMs > 19.2f && drsCooldownSec <= 0f && drsScaleIdx > 0) {
                    drsScaleIdx--
                    drsCooldownSec = 0.85f
                } else if (emaFrameMs < 15.8f && drsCooldownSec <= 0f && drsScaleIdx < drsScaleLevels.lastIndex) {
                    drsScaleIdx++
                    drsCooldownSec = 2.4f
                }
            } else {
                drsCooldownSec = 0f
            }
        }
        prevFrameNs = nowNs

        val activeScale = if (state.autoResolutionEnabled) {
            drsScaleLevels[drsScaleIdx]
        } else {
            (state.resolutionScalePct / 100f).coerceIn(0.50f, 1.00f)
        }
        val activeScalePct = (activeScale * 100f).toInt()
        val liveFps = (1000f / emaFrameMs.coerceAtLeast(1f)).toInt().coerceIn(1, 120)
        if (nowNs - lastMetricsEmitNs >= 450_000_000L &&
            (liveFps != lastReportedFps || activeScalePct != lastReportedScale)
        ) {
            lastMetricsEmitNs = nowNs
            lastReportedFps = liveFps
            lastReportedScale = activeScalePct
            onGraphicsMetrics(liveFps, activeScalePct)
        }

        // Build ONLY the meshes needed for the currently visible phase
        when (state.phase) {
            GamePhase.INTRO -> {
                if (cachedIntroKey != state.theme || introBackdrop == null) {
                    cachedIntroKey = state.theme
                    introBackdrop = WorldMeshes.buildIntroBackdrop(state.theme)
                }
                ensureJeepMesh(state.theme)
                ensureCloudMesh()
            }
            GamePhase.CREATOR -> {
                if (cachedPedestalKey != state.theme || pedestalMesh == null) {
                    cachedPedestalKey = state.theme
                    pedestalMesh = WorldMeshes.buildCreatorPedestal(state.theme.grassColor)
                }
                ensurePlayerRig(state)
                ensureCloudMesh()
            }
            GamePhase.HOUSE_INTERIOR -> {
                if (houseInterior == null) {
                    houseInterior = HouseInteriorMeshes.build()
                }
                ensurePlayerRig(state)
                if (!npcRigs.containsKey(NpcId.MIGUEL)) {
                    val miguelRig = WorldMeshes.buildNpcRig(NpcId.MIGUEL)
                    npcRigs[NpcId.MIGUEL] = miguelRig
                    if (!chibiPlanarShadows.containsKey(miguelRig.species)) {
                        chibiPlanarShadows[miguelRig.species] = ShadowMeshes.buildChibiPlanarShadow(miguelRig.species)
                    }
                }
            }
            GamePhase.TOWN_SPOKE -> {
                // Hard-cut lightweight spoke placeholder: clear to warm pastel background & skip heavy 3D scene work
                GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
                GLES20.glViewport(0, 0, viewportW, viewportH)
                val spokeColor = Color(state.activeTownSpoke?.accentHex ?: 0xFFE8DCC8)
                GLES20.glClearColor(
                    spokeColor.red * 0.22f + 0.78f,
                    spokeColor.green * 0.22f + 0.75f,
                    spokeColor.blue * 0.22f + 0.70f,
                    1f,
                )
                GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
                return
            }
            GamePhase.TOWN_PLAZA -> {
                if (townPlaza == null) {
                    townPlaza = TownPlazaMeshes.build()
                }
                ensurePlayerRig(state)
                // Reuse existing chibi rigs for the 2 lightweight standby Town Plaza NPCs
                listOf(NpcId.BEBANG, NpcId.CARDO).forEach { id ->
                    if (!npcRigs.containsKey(id)) {
                        val rig = WorldMeshes.buildNpcRig(id)
                        npcRigs[id] = rig
                        if (!chibiPlanarShadows.containsKey(rig.species)) {
                            chibiPlanarShadows[rig.species] = ShadowMeshes.buildChibiPlanarShadow(rig.species)
                        }
                    }
                }
            }
            else -> {
                if (world != null) {
                    ensurePlayAssets(state, world)
                }
            }
        }

        // Dynamic Bayanihan sky & time-of-day shader color tinting (golden afternoon in INTRO + full cycle in PLAY & TOWN_PLAZA)
        val baseSky = when {
            state.phase == GamePhase.HOUSE_INTERIOR -> Color(0xFFE7D8C3)
            state.phase == GamePhase.TOWN_PLAZA -> Color(0xFFFFEFE0)
            state.phase == GamePhase.INTRO || state.phase == GamePhase.CREATOR -> state.theme.skyColor
            state.bayanihan <= 30 -> lerp(IslaColors.SkyGloomy, state.theme.skyColor, state.bayanihan / 30f)
            state.bayanihan >= 70 -> lerp(state.theme.skyColor, IslaColors.SkyFiesta, (state.bayanihan - 70) / 30f)
            else -> state.theme.skyColor
        }
        updateTimeOfDayLighting(
            clockMinutes = state.clockMinutes,
            baseSky = baseSky,
            applyDayCycle = state.phase == GamePhase.PLAY || state.phase == GamePhase.INTRO || state.phase == GamePhase.TOWN_PLAZA,
        )

        // 0. Optional real-time 16-bit RG packed depth shadow map pass (mutually exclusive with planar shadows)
        val useRealtimeShadows = state.realtimeShadowsEnabled &&
            state.phase == GamePhase.PLAY &&
            world != null &&
            ensureShadowFbo(SHADOW_MAP_SIZE)
        if (useRealtimeShadows && world != null) {
            renderShadowMapPass(state, world, t)
        }

        // 1. Determine whether to render 3D scene to offscreen DRS/FXAA/Tilt-Shift FBO or direct FBO 0
        val applyTiltShift = state.tiltShiftEnabled && state.phase != GamePhase.CREATOR
        val wantsOffscreen = state.fxaaEnabled || applyTiltShift || activeScale < 0.99f
        val scaledW = (viewportW * activeScale).toInt().coerceAtLeast(160)
        val scaledH = (viewportH * activeScale).toInt().coerceAtLeast(120)
        val useOffscreen = wantsOffscreen && ensureSceneFbo(scaledW, scaledH)

        if (useOffscreen) {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, sceneFbo)
            GLES20.glViewport(0, 0, sceneFboW, sceneFboH)
        } else {
            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            GLES20.glViewport(0, 0, viewportW, viewportH)
        }

        GLES20.glClearColor(todSkyColor[0], todSkyColor[1], todSkyColor[2], 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)

        // Setup camera for current phase (fixed 3/4 isometric diorama angle in PLAY)
        when (state.phase) {
            GamePhase.INTRO -> {
                Matrix.setLookAtM(
                    viewMatrix, 0,
                    6.8f, 3.85f, 12.2f,
                    -0.2f, 1.65f, -0.8f,
                    0f, 1f, 0f,
                )
            }
            GamePhase.CREATOR -> {
                val wide = viewportW > viewportH
                val offsetX = if (wide) 1.35f else 0.0f
                val targetY = if (wide) 1.02f else 0.25f
                val camZ = if (wide) 6.15f else 6.6f
                Matrix.setLookAtM(
                    viewMatrix, 0,
                    offsetX, targetY + 0.92f, camZ,
                    offsetX, targetY + 0.28f, 0f,
                    0f, 1f, 0f,
                )
            }
            GamePhase.HOUSE_INTERIOR -> {
                // Spacious fixed 3/4 isometric cutaway camera framing both player bedroom & sala
                val lookX = state.playerX * 0.22f
                val lookZ = state.playerZ * 0.14f - 0.15f
                Matrix.setLookAtM(
                    viewMatrix, 0,
                    lookX + 1.8f, 12.2f, lookZ + 14.4f,
                    lookX, 0.9f, lookZ,
                    0f, 1f, 0f,
                )
            }
            GamePhase.TOWN_PLAZA -> {
                // Crisp 3/4 isometric miniature view showcasing Rizal monument & radial brick paths to 3 gates
                val lookX = state.playerX * 0.30f
                val lookZ = state.playerZ * 0.25f
                Matrix.setLookAtM(
                    viewMatrix, 0,
                    lookX, 14.5f, lookZ + 17.6f,
                    lookX, 0.7f, lookZ,
                    0f, 1f, 0f,
                )
            }
            else -> {
                Matrix.setLookAtM(
                    viewMatrix, 0,
                    state.camX, ISO_CAM_HEIGHT, state.camZ + ISO_CAM_OFFSET_Z,
                    state.camX, ISO_LOOK_HEIGHT, state.camZ + ISO_LOOK_OFFSET_Z,
                    0f, 1f, 0f,
                )
            }
        }

        Matrix.multiplyMM(vpMatrix, 0, projMatrix, 0, viewMatrix, 0)
        System.arraycopy(vpMatrix, 0, lastVpMatrix, 0, 16)
        extractFrustumPlanes(vpMatrix)

        // Soft pastel horizon fog + 3-way Global Illumination bounce
        val fogR: Float
        val fogG: Float
        val fogB: Float
        if (state.phase == GamePhase.CREATOR) {
            fogR = todSkyColor[0]
            fogG = todSkyColor[1]
            fogB = todSkyColor[2]
        } else {
            val mistBlend = 0.34f
            fogR = todSkyColor[0] + (fogMistColor.red * todDayTint[0] - todSkyColor[0]) * mistBlend
            fogG = todSkyColor[1] + (fogMistColor.green * todDayTint[1] - todSkyColor[1]) * mistBlend
            fogB = todSkyColor[2] + (fogMistColor.blue * todDayTint[2] - todSkyColor[2]) * mistBlend
        }
        val bounceGI = if (world != null && state.phase == GamePhase.PLAY) {
            lerp(world.key.grassColor, bounceWarmColor, 0.45f)
        } else {
            bounceDefaultColor
        }

        val useGi = state.globalIlluminationEnabled
        val useDetail = state.surfaceDetailEnabled
        val usePlanarShadows = state.planarShadowsEnabled && !state.realtimeShadowsEnabled
        val usePlanarMovers = usePlanarShadows && state.graphicsQuality != GraphicsQuality.LOW && activeScale >= 0.78f
        activeCharacterGlossy = (state.characterGlossyPct / 100f).coerceIn(0f, 1f)
        activeVehicleGlossy = (state.vehicleGlossyPct / 100f).coerceIn(0f, 1f)
        activeGlassOpacity = (state.glassOpacityPct / 100f).coerceIn(0.20f, 0.90f)
        activeCloudScale = (state.cloudShadowScalePct / 100f).coerceIn(0.50f, 2.00f)
        activeCloudSpeed = (state.cloudShadowSpeedPct / 100f).coerceIn(0.20f, 2.20f)
        val rawCloud = (state.cloudShadowIntensityPct / 100f).coerceIn(0f, 1f)
        val cloudAmt = when {
            state.phase == GamePhase.CREATOR || state.phase == GamePhase.HOUSE_INTERIOR || !state.cloudShadowsEnabled -> 0.0f
            state.graphicsQuality == GraphicsQuality.LOW -> rawCloud * 0.72f
            else -> rawCloud
        }

        when (state.phase) {
            GamePhase.INTRO -> { activeViewDirX = 0.50f; activeViewDirY = 0.16f; activeViewDirZ = 0.85f }
            GamePhase.CREATOR -> { activeViewDirX = 0.0f; activeViewDirY = 0.10f; activeViewDirZ = 0.99f }
            else -> { activeViewDirX = 0.0f; activeViewDirY = 0.55f; activeViewDirZ = 0.84f }
        }

        useProgram(litShader.programId)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE1)
        if (useRealtimeShadows) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, shadowTexId)
        }
        GLES20.glUniform1i(litShader.uShadowMapLoc, 1)
        GLES20.glUniform1f(litShader.uShadowEnabledLoc, if (useRealtimeShadows) 1.0f else 0.0f)
        GLES20.glUniform1f(litShader.uShadowTexelLoc, 1.0f / SHADOW_MAP_SIZE.toFloat())
        GLES20.glUniformMatrix4fv(litShader.uLightVpLoc, 1, false, lightVpMatrix, 0)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)

        GLES20.glUniform3f(litShader.uSunDirLoc, todSunDir[0], todSunDir[1], todSunDir[2])
        GLES20.glUniform3f(litShader.uFogColorLoc, fogR, fogG, fogB)
        GLES20.glUniform3f(litShader.uSkyHemiLoc, todSkyHemi[0], todSkyHemi[1], todSkyHemi[2])
        GLES20.glUniform3f(litShader.uGroundHemiLoc, todGroundHemi[0], todGroundHemi[1], todGroundHemi[2])
        GLES20.glUniform3f(litShader.uBounceGiLoc, bounceGI.red, bounceGI.green, bounceGI.blue)
        GLES20.glUniform3f(litShader.uSunColorLoc, todSunColor[0], todSunColor[1], todSunColor[2])
        GLES20.glUniform3f(litShader.uDayTintLoc, todDayTint[0], todDayTint[1], todDayTint[2])
        GLES20.glUniform1f(litShader.uFogDensityLoc, if (state.phase == GamePhase.CREATOR) 0.10f else 0.95f)
        GLES20.glUniform1f(litShader.uTimeLoc, t)
        GLES20.glUniform1f(litShader.uCloudShadowLoc, cloudAmt)
        GLES20.glUniform1f(litShader.uCloudScaleLoc, activeCloudScale)
        GLES20.glUniform1f(litShader.uCloudSpeedLoc, activeCloudSpeed)
        GLES20.glUniform1f(litShader.uGiEnabledLoc, if (useGi) 1.0f else 0.0f)
        GLES20.glUniform1f(litShader.uDetailEnabledLoc, if (useDetail) 1.0f else 0.0f)
        GLES20.glUniform1f(litShader.uToySheenLoc, 0.0f)
        GLES20.glUniform1f(litShader.uVehicleSheenLoc, 0.0f)
        GLES20.glUniform3f(litShader.uViewDirLoc, activeViewDirX, activeViewDirY, activeViewDirZ)

        when (state.phase) {
            GamePhase.INTRO -> drawIntroScene(state, t, usePlanarShadows, usePlanarMovers)
            GamePhase.CREATOR -> drawCreatorScene(state, t, usePlanarShadows, usePlanarMovers)
            GamePhase.HOUSE_INTERIOR -> drawHouseInteriorScene(state, t, usePlanarShadows)
            GamePhase.TOWN_PLAZA -> drawTownPlazaScene(state, t, usePlanarShadows)
            else -> drawPlayScene(state, t, fogR, fogG, fogB, cloudAmt, usePlanarShadows, usePlanarMovers)
        }

        // 2. Blit offscreen FBO -> screen FBO 0 with bilinear DRS upscaling + optional lightweight FXAA
        if (useOffscreen) {
            if (litShader.aNormLoc >= 0) GLES20.glDisableVertexAttribArray(litShader.aNormLoc)
            if (litShader.aColorLoc >= 0) GLES20.glDisableVertexAttribArray(litShader.aColorLoc)
            if (texShader.aUvLoc >= 0) GLES20.glDisableVertexAttribArray(texShader.aUvLoc)
            if (waterShader.aUvLoc >= 0) GLES20.glDisableVertexAttribArray(waterShader.aUvLoc)

            GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, 0)
            GLES20.glViewport(0, 0, viewportW, viewportH)
            GLES20.glDisable(GLES20.GL_DEPTH_TEST)
            GLES20.glDisable(GLES20.GL_BLEND)

            // Compute crisp focal plane V coordinate tracking player torso (zero allocations)
            var focusY = 0.48f
            if (applyTiltShift && state.phase == GamePhase.PLAY) {
                projInVec[0] = state.playerX
                projInVec[1] = 1.05f
                projInVec[2] = state.playerZ
                projInVec[3] = 1.0f
                Matrix.multiplyMV(projOutVec, 0, vpMatrix, 0, projInVec, 0)
                if (projOutVec[3] > 0.001f) {
                    focusY = ((projOutVec[1] / projOutVec[3]) * 0.5f + 0.5f).coerceIn(0.36f, 0.58f)
                }
            }
            val aspect = viewportW.toFloat() / viewportH.coerceAtLeast(1).toFloat()

            useProgram(postShader.programId)
            GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, sceneTexId)
            GLES20.glUniform1i(postShader.uTexLoc, 0)
            GLES20.glUniform2f(postShader.uTexelSizeLoc, 1f / sceneFboW.toFloat(), 1f / sceneFboH.toFloat())
            GLES20.glUniform1f(postShader.uFxaaEnabledLoc, if (state.fxaaEnabled) 1f else 0f)
            GLES20.glUniform1f(postShader.uTiltShiftEnabledLoc, if (applyTiltShift) 1f else 0f)
            GLES20.glUniform1f(postShader.uFocusYLoc, focusY)
            GLES20.glUniform1f(postShader.uAspectLoc, aspect)
            fullscreenQuad.draw(postShader.aPosLoc, postShader.aUvLoc)

            if (postShader.aPosLoc >= 0) GLES20.glDisableVertexAttribArray(postShader.aPosLoc)
            if (postShader.aUvLoc >= 0) GLES20.glDisableVertexAttribArray(postShader.aUvLoc)
            GLES20.glEnable(GLES20.GL_DEPTH_TEST)
            GLES20.glEnable(GLES20.GL_BLEND)
        }

        // Send projected 2D coordinates only when camera/player/prompt moved or fishing is active
        if (state.phase == GamePhase.PLAY && world != null && ++frameCounter % 2 == 0) {
            val fishingActive = state.fishing != null
            val needsProjectionUpdate = fishingActive ||
                abs(state.camX - lastProjCamX) >= 0.015f ||
                abs(state.camZ - lastProjCamZ) >= 0.015f ||
                abs(state.playerX - lastProjPlayerX) >= 0.015f ||
                abs(state.playerZ - lastProjPlayerZ) >= 0.015f ||
                state.interactTarget?.id != lastProjTargetId ||
                state.interactTarget?.label != lastProjTargetLabel ||
                fishingActive != lastProjFishing ||
                viewportW != lastProjW ||
                viewportH != lastProjH

            if (needsProjectionUpdate) {
                lastProjCamX = state.camX
                lastProjCamZ = state.camZ
                lastProjPlayerX = state.playerX
                lastProjPlayerZ = state.playerZ
                lastProjTargetId = state.interactTarget?.id
                lastProjTargetLabel = state.interactTarget?.label
                lastProjFishing = fishingActive
                lastProjW = viewportW
                lastProjH = viewportH

                val npcs = world.npcs
                val npcTags = HashMap<NpcId, ProjectedTag>(npcs.size)
                for (i in 0 until npcs.size) {
                    val npc = npcs[i]
                    if (npc.hidden) continue
                    val vis = Math3D.projectWorldToArray(
                        npc.x, 2.35f, npc.z,
                        vpMatrix, viewportW, viewportH,
                        projInVec, projOutVec, projResult,
                    )
                    npcTags[npc.id] = ProjectedTag(npc.id.name, projResult[0], projResult[1], vis)
                }

                val jeeps = world.parkedJeeps
                val jeepTags = HashMap<BarangayKey, ProjectedTag>(jeeps.size)
                for (i in 0 until jeeps.size) {
                    val j = jeeps[i]
                    val vis = Math3D.projectWorldToArray(
                        j.x, 2.35f, j.z,
                        vpMatrix, viewportW, viewportH,
                        projInVec, projOutVec, projResult,
                    )
                    jeepTags[j.key] = ProjectedTag(j.key.id, projResult[0], projResult[1], vis)
                }

                val promptTag = state.interactTarget?.let { target ->
                    val vis = Math3D.projectWorldToArray(
                        target.x, target.worldY + 0.35f, target.z,
                        vpMatrix, viewportW, viewportH,
                        projInVec, projOutVec, projResult,
                    )
                    ProjectedTag(target.label, projResult[0], projResult[1], vis)
                }

                val fishingLine = state.fishing?.let { f ->
                    val startVis = Math3D.projectWorldToArray(
                        state.playerX, 1.35f, state.playerZ,
                        vpMatrix, viewportW, viewportH,
                        projInVec, projOutVec, projResult,
                    )
                    val sx = projResult[0]
                    val sy = projResult[1]
                    val bobY = 0.14f + sin(t * 8f) * (if (f.jerkTimer > 0f) 0.22f else 0.05f)
                    val endVis = Math3D.projectWorldToArray(
                        f.castX, bobY, f.castZ,
                        vpMatrix, viewportW, viewportH,
                        projInVec, projOutVec, projResult,
                    )
                    if (startVis && endVis) {
                        ScreenPoint(sx, sy, true) to ScreenPoint(projResult[0], projResult[1], true)
                    } else null
                }

                onProjections(ProjectionSnapshot(npcTags, jeepTags, promptTag, fishingLine))
            }
        } else if (state.phase == GamePhase.HOUSE_INTERIOR && ++frameCounter % 2 == 0) {
            val npcTags = HashMap<NpcId, ProjectedTag>(1)
            val mVis = Math3D.projectWorldToArray(
                HouseInteriorMeshes.MIGUEL_X, 2.35f, HouseInteriorMeshes.MIGUEL_Z,
                vpMatrix, viewportW, viewportH,
                projInVec, projOutVec, projResult,
            )
            npcTags[NpcId.MIGUEL] = ProjectedTag(NpcId.MIGUEL.name, projResult[0], projResult[1], mVis)
            val promptTag = state.interactTarget?.let { target ->
                val vis = Math3D.projectWorldToArray(
                    target.x, target.worldY + 0.35f, target.z,
                    vpMatrix, viewportW, viewportH,
                    projInVec, projOutVec, projResult,
                )
                ProjectedTag(target.label, projResult[0], projResult[1], vis)
            }
            onProjections(ProjectionSnapshot(npcTags, emptyMap(), promptTag, null))
        } else if (state.phase == GamePhase.TOWN_PLAZA && ++frameCounter % 2 == 0) {
            val labels = ArrayList<ProjectedTag>(6)
            fun addLabel(text: String, wx: Float, wy: Float, wz: Float) {
                val vis = Math3D.projectWorldToArray(
                    wx, wy, wz,
                    vpMatrix, viewportW, viewportH,
                    projInVec, projOutVec, projResult,
                )
                if (vis) labels.add(ProjectedTag(text, projResult[0], projResult[1], true))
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
            val promptTag = state.interactTarget?.let { target ->
                val vis = Math3D.projectWorldToArray(
                    target.x, target.worldY + 0.35f, target.z,
                    vpMatrix, viewportW, viewportH,
                    projInVec, projOutVec, projResult,
                )
                ProjectedTag(target.label, projResult[0], projResult[1], vis)
            }
            onProjections(ProjectionSnapshot(emptyMap(), emptyMap(), promptTag, null, labels))
        }
    }

    private fun drawIntroScene(state: GameUiState, t: Float, usePlanarShadows: Boolean, usePlanarMovers: Boolean) {
        val jeepScale = 1.42f
        val bg = introBackdrop
        if (bg != null) {
            val farScroll = ((t * 0.90f) % bg.farPeriod + bg.farPeriod) % bg.farPeriod
            val midScroll = ((t * 2.50f) % bg.midPeriod + bg.midPeriod) % bg.midPeriod
            val nearScroll = ((t * 7.20f) % bg.nearPeriod + bg.nearPeriod) % bg.nearPeriod

            // Seamless 3-copy periodic tiling across far -> mid -> near layers (zero pop on wrap!)
            for (k in -1..1) {
                drawLitMesh(bg.farHills, -farScroll + k * bg.farPeriod, 0f, 0f)
            }
            for (k in -1..1) {
                drawLitMesh(bg.midHills, -midScroll + k * bg.midPeriod, 0f, 0f)
            }
            for (k in -1..1) {
                drawLitMesh(bg.nearOpaque, -nearScroll + k * bg.nearPeriod, 0f, 0f)
            }
        }
        cloudMesh?.let { cm ->
            val cloudSpan = 64f
            for (i in 0..4) {
                val cx = (((i * 12.8f - t * (0.95f + (i % 3) * 0.18f)) % cloudSpan) + cloudSpan) % cloudSpan - cloudSpan * 0.5f
                val cy = 8.4f + (i % 2) * 1.4f
                val cz = -28f - (i % 3) * 3.8f
                val sc = 1.25f + (i % 2) * 0.40f
                if (isSphereInFrustum(cx, cy, cz, 2.4f * sc)) {
                    drawLitMesh(cm, cx, cy, cz, scale = sc)
                }
            }
        }
        val jm = jeepMeshes[state.theme]
        val bounceY = abs(state.introBounce) * 0.55f
        if (jm != null) {
            if (usePlanarShadows) {
                if (usePlanarMovers && jeepPlanarShadow != null) {
                    beginPlanarShadows()
                    jeepPlanarShadow?.let { sm ->
                        drawPlanarShadowMesh(
                            mesh = sm,
                            x = state.introJeepX,
                            groundY = 0.026f,
                            z = 0f,
                            rotYDeg = 0f,
                            scaleX = jeepScale,
                            scaleZ = jeepScale,
                            hoverOffset = bounceY * 0.65f,
                            alpha = 0.42f,
                        )
                    }
                    endPlanarShadows()
                } else {
                    val hScale = (1f - bounceY * 0.35f).coerceIn(0.65f, 1f)
                    beginTexturedShadows(faceAtlas.shadowJeepTexId)
                    drawBatchedTexturedShadow(
                        x = state.introJeepX + shadowSlantX * 0.35f,
                        z = shadowSlantZ * 0.35f,
                        scaleX = 3.85f * hScale,
                        scaleZ = 2.10f * hScale,
                        alpha = 0.85f * hScale,
                        yOffset = 0.026f,
                        rotYDeg = 0f,
                    )
                    endTexturedShadows()
                }
            }
            useProgram(litShader.programId)
            // 1. Painted glossy jeepney body
            GLES20.glUniform1f(litShader.uVehicleSheenLoc, activeVehicleGlossy)
            drawLitMesh(jm.body, state.introJeepX, bounceY, 0f, rotYDeg = 0f, scale = jeepScale)
            GLES20.glUniform1f(litShader.uVehicleSheenLoc, 0.0f)

            // 2. Seated clay/vinyl-toy Manong Driver & chibi pasahero inside the cabin!
            jm.occupants?.let { occ ->
                GLES20.glUniform1f(litShader.uToySheenLoc, activeCharacterGlossy)
                drawLitMesh(occ, state.introJeepX, bounceY, 0f, rotYDeg = 0f, scale = jeepScale)
                GLES20.glUniform1f(litShader.uToySheenLoc, 0.0f)
            }
        }

        // 3. Transparent glass pass: background roadside windows/lamps first, then jeepney glass over occupants!
        val nearGlass = bg?.nearGlass
        val jeepGlass = jm?.glass
        if (nearGlass != null || jeepGlass != null) {
            beginGlassPass(todSkyColor[0], todSkyColor[1], todSkyColor[2], 0.55f)
            if (bg != null && nearGlass != null) {
                val nearScroll = ((t * 7.20f) % bg.nearPeriod + bg.nearPeriod) % bg.nearPeriod
                for (k in -1..1) {
                    drawGlassMesh(nearGlass, -nearScroll + k * bg.nearPeriod, 0f, 0f)
                }
            }
            if (jeepGlass != null) {
                drawGlassMesh(jeepGlass, state.introJeepX, bounceY, 0f, rotYDeg = 0f, scale = jeepScale)
            }
            endGlassPass()
        }
    }

    private fun drawCreatorScene(state: GameUiState, t: Float, usePlanarShadows: Boolean, usePlanarMovers: Boolean) {
        pedestalMesh?.let { drawLitMesh(it, 0f, 0f, 0f) }
        cloudMesh?.let { cm ->
            val c1x = -3.2f + sin(t * 0.4f) * 0.35f
            if (isSphereInFrustum(c1x, 3.25f, -5.8f, 1.5f)) {
                drawLitMesh(cm, c1x, 3.25f, -5.8f, scale = 0.62f)
            }
            val c2x = 3.1f + cos(t * 0.35f) * 0.3f
            if (isSphereInFrustum(c2x, 2.9f, -6.2f, 1.4f)) {
                drawLitMesh(cm, c2x, 2.9f, -6.2f, scale = 0.55f)
            }
        }
        playerRig?.let { rig ->
            val bob = sin(t * 2.8f) * 0.04f
            val hop = if (state.playerHopTimer > 0f) abs(sin(state.playerHopTimer * 13f)) * 0.55f else 0f
            val yawDeg = Math.toDegrees(state.creatorYaw.toDouble()).toFloat()
            if (usePlanarShadows) {
                if (usePlanarMovers && playerPlanarShadow != null) {
                    beginPlanarShadows()
                    playerPlanarShadow?.let { sm ->
                        drawPlanarShadowMesh(
                            mesh = sm,
                            x = 0f,
                            groundY = 0.138f,
                            z = 0f,
                            rotYDeg = shadowAzimuthDeg,
                            scaleX = 1.08f,
                            scaleZ = 1.08f,
                            hoverOffset = hop * 0.65f,
                            alpha = 0.42f,
                        )
                    }
                    endPlanarShadows()
                } else {
                    val hScale = (1f - hop * 0.28f).coerceIn(0.60f, 1f)
                    beginTexturedShadows(faceAtlas.shadowChibiTexId)
                    drawBatchedTexturedShadow(
                        x = shadowDirX * (0.48f + hop * 0.4f),
                        z = shadowDirZ * (0.48f + hop * 0.4f),
                        scaleX = 1.08f * hScale,
                        scaleZ = 1.56f * hScale,
                        alpha = 0.85f * hScale,
                        yOffset = 0.138f,
                        rotYDeg = fallbackQuadAzimuthDeg,
                    )
                    endTexturedShadows()
                }
            }
            useProgram(litShader.programId)
            drawChibiRig(
                rig = rig,
                x = 0f,
                y = 0.14f + bob + hop,
                z = 0f,
                rotYDeg = yawDeg,
                scale = 1.08f,
                walkCycle = 0f,
                isMoving = false,
                expression = state.playerExpression,
                blinking = (t % 3.4f) > 3.24f,
                talking = false,
            )
        }
    }

    private fun drawHouseInteriorScene(state: GameUiState, t: Float, usePlanarShadows: Boolean) {
        val hi = houseInterior ?: return
        // Warm cozy indoor lighting
        GLES20.glUniform1f(litShader.uFogDensityLoc, 0.08f)
        drawLitMesh(hi.opaque, 0f, 0f, 0f)

        // Soft grounded contact shadows under Pinsan Miguel & player
        if (usePlanarShadows) {
            beginTexturedShadows(faceAtlas.shadowChibiTexId)
            drawBatchedTexturedShadow(
                x = HouseInteriorMeshes.MIGUEL_X,
                z = HouseInteriorMeshes.MIGUEL_Z,
                scaleX = 1.05f,
                scaleZ = 1.05f,
                alpha = 0.55f,
                yOffset = 0.075f,
                rotYDeg = 0f,
            )
            drawBatchedTexturedShadow(
                x = state.playerX,
                z = state.playerZ,
                scaleX = 1.05f,
                scaleZ = 1.05f,
                alpha = 0.55f,
                yOffset = 0.075f,
                rotYDeg = 0f,
            )
            endTexturedShadows()
        }

        // Pinsan Miguel standing warmly in the sala welcoming you
        npcRigs[NpcId.MIGUEL]?.let { mRig ->
            val dx = state.playerX - HouseInteriorMeshes.MIGUEL_X
            val dz = state.playerZ - HouseInteriorMeshes.MIGUEL_Z
            val yaw = Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
            val blink = ((t + 1.1f) % 3.8f) > 3.64f
            drawChibiRig(
                rig = mRig,
                x = HouseInteriorMeshes.MIGUEL_X,
                y = 0.05f,
                z = HouseInteriorMeshes.MIGUEL_Z,
                rotYDeg = yaw,
                scale = 1.0f,
                walkCycle = 0f,
                isMoving = false,
                expression = Expression.HAPPY,
                blinking = blink,
                talking = state.dialogue != null && (t * 8f).toInt() % 2 == 0,
            )
        }

        // Articulated 3D Chibi Player walking freely around bedroom & sala
        playerRig?.let { rig ->
            val hop = if (state.playerHopTimer > 0f) abs(sin(state.playerHopTimer * 12f)) * 0.65f else 0f
            val yaw = Math.toDegrees(state.playerFacing.toDouble()).toFloat()
            val blink = ((t + 0.6f) % 3.5f) > 3.34f
            drawChibiRig(
                rig = rig,
                x = state.playerX,
                y = 0.05f + hop,
                z = state.playerZ,
                rotYDeg = yaw,
                scale = 1.0f,
                walkCycle = state.playerWalkCycle,
                isMoving = state.playerMoving,
                expression = state.playerExpression,
                blinking = blink,
                talking = false,
            )
        }

        hi.glass?.let { gm ->
            beginGlassPass(0.86f, 0.93f, 1.0f, 0.35f)
            drawGlassMesh(gm, 0f, 0f, 0f)
            endGlassPass()
        }
    }

    private fun drawTownPlazaScene(state: GameUiState, t: Float, usePlanarShadows: Boolean) {
        val tp = townPlaza ?: return
        GLES20.glUniform1f(litShader.uFogDensityLoc, 0.14f)
        drawLitMesh(tp.opaque, 0f, 0f, 0f)

        // Soft contact shadows under Rizal monument, 2 standby NPCs, and player
        if (usePlanarShadows) {
            beginTexturedShadows(faceAtlas.shadowChibiTexId)
            drawBatchedTexturedShadow(0f, 0f, 4.1f, 4.1f, 0.38f, 0.088f, 0f)
            drawBatchedTexturedShadow(TownPlazaMeshes.NPC_ROSA_X, TownPlazaMeshes.NPC_ROSA_Z, 1.02f, 1.02f, 0.50f, 0.088f, 0f)
            drawBatchedTexturedShadow(TownPlazaMeshes.NPC_BERTING_X, TownPlazaMeshes.NPC_BERTING_Z, 1.02f, 1.02f, 0.50f, 0.088f, 0f)
            drawBatchedTexturedShadow(state.playerX, state.playerZ, 1.04f, 1.04f, 0.52f, 0.088f, 0f)
            endTexturedShadows()
        }

        // Standby NPC 1: Aling Rosa (reusing soft pastel Bebang rig)
        npcRigs[NpcId.BEBANG]?.let { rig ->
            val yaw = Math.toDegrees(atan2((state.playerX - TownPlazaMeshes.NPC_ROSA_X).toDouble(), (state.playerZ - TownPlazaMeshes.NPC_ROSA_Z).toDouble())).toFloat()
            drawChibiRig(
                rig = rig,
                x = TownPlazaMeshes.NPC_ROSA_X,
                y = 0.06f,
                z = TownPlazaMeshes.NPC_ROSA_Z,
                rotYDeg = yaw,
                scale = 0.96f,
                walkCycle = 0f,
                isMoving = false,
                expression = Expression.HAPPY,
                blinking = ((t + 0.9f) % 3.7f) > 3.54f,
                talking = state.dialogue?.speaker?.startsWith("Aling Rosa") == true && (t * 8f).toInt() % 2 == 0,
            )
        }

        // Standby NPC 2: Mang Berting (reusing soft pastel Cardo rig)
        npcRigs[NpcId.CARDO]?.let { rig ->
            val yaw = Math.toDegrees(atan2((state.playerX - TownPlazaMeshes.NPC_BERTING_X).toDouble(), (state.playerZ - TownPlazaMeshes.NPC_BERTING_Z).toDouble())).toFloat()
            drawChibiRig(
                rig = rig,
                x = TownPlazaMeshes.NPC_BERTING_X,
                y = 0.06f,
                z = TownPlazaMeshes.NPC_BERTING_Z,
                rotYDeg = yaw,
                scale = 0.98f,
                walkCycle = 0f,
                isMoving = false,
                expression = Expression.HAPPY,
                blinking = ((t + 2.1f) % 4.0f) > 3.84f,
                talking = state.dialogue?.speaker?.startsWith("Mang Berting") == true && (t * 8f).toInt() % 2 == 0,
            )
        }

        // Player chibi walking around Town Plaza
        playerRig?.let { rig ->
            val hop = if (state.playerHopTimer > 0f) abs(sin(state.playerHopTimer * 12f)) * 0.65f else 0f
            val yaw = Math.toDegrees(state.playerFacing.toDouble()).toFloat()
            drawChibiRig(
                rig = rig,
                x = state.playerX,
                y = 0.06f + hop,
                z = state.playerZ,
                rotYDeg = yaw,
                scale = 1.0f,
                walkCycle = state.playerWalkCycle,
                isMoving = state.playerMoving,
                expression = state.playerExpression,
                blinking = ((t + 0.4f) % 3.4f) > 3.24f,
                talking = false,
            )
        }

        // Transparent glass lantern panes on vintage Spanish-era lamp posts
        tp.glass?.let { gm ->
            beginGlassPass(1.0f, 0.96f, 0.84f, 0.48f)
            drawGlassMesh(gm, 0f, 0f, 0f)
            endGlassPass()
        }
    }

    private fun smoothDistanceVisibility(d2: Float, fadeStart: Float, fadeStartSq: Float, cullRadius: Float, cullSq: Float): Float {
        if (d2 > cullSq) return 0f
        if (d2 <= fadeStartSq) return 1f
        val dist = sqrt(d2)
        val u = ((cullRadius - dist) / (cullRadius - fadeStart)).coerceIn(0f, 1f)
        return u * u * (3f - 2f * u)
    }

    private fun drawPlayScene(
        state: GameUiState,
        t: Float,
        fogR: Float,
        fogG: Float,
        fogB: Float,
        cloudAmt: Float,
        usePlanarShadows: Boolean,
        usePlanarMovers: Boolean,
    ) {
        val world = state.world ?: return
        val px = state.playerX
        val pz = state.playerZ

        // 1. Static diorama terrain + frustum- & distance-culled landmark chunks
        val sw = staticWorld
        if (sw != null) {
            drawLitMesh(sw.terrainMesh, 0f, 0f, 0f)
            val chunks = sw.chunks
            for (i in 0 until chunks.size) {
                val chunk = chunks[i]
                val dx = chunk.centerX - px
                val dz = chunk.centerZ - pz
                if (abs(dx) <= chunk.halfExtentX + DETAIL_CULL_RADIUS &&
                    abs(dz) <= chunk.halfExtentZ + DETAIL_CULL_RADIUS &&
                    isBoxInFrustum(chunk.centerX, 2.5f, chunk.centerZ, chunk.halfExtentX, 4.5f, chunk.halfExtentZ)
                ) {
                    drawLitMesh(chunk.mesh, 0f, 0f, 0f)
                }
            }

            // Compute distance + frustum visibility once per frame for all small props
            val props = sw.smallProps
            if (smallPropVis.size < props.size) {
                smallPropVis = FloatArray(props.size)
            }
            for (i in 0 until props.size) {
                val prop = props[i]
                val dx = prop.x - px
                val dz = prop.z - pz
                val d2 = dx * dx + dz * dz
                if (d2 > SMALL_PROP_CULL_RADIUS_SQ ||
                    !isSphereInFrustum(prop.x, 1.15f * prop.scale, prop.z, prop.boundingRadius)
                ) {
                    smallPropVis[i] = 0f
                } else {
                    smallPropVis[i] = smoothDistanceVisibility(
                        d2,
                        SMALL_PROP_FADE_START,
                        SMALL_PROP_FADE_START_SQ,
                        SMALL_PROP_CULL_RADIUS,
                        SMALL_PROP_CULL_RADIUS_SQ,
                    )
                }
            }
        }

        // Compute distance + frustum visibility once per frame for active world items
        val items = world.items
        if (itemVis.size < items.size) {
            itemVis = FloatArray(items.size)
        }
        for (i in 0 until items.size) {
            val it = items[i]
            if (!it.active) {
                itemVis[i] = 0f
                continue
            }
            val dx = it.x - px
            val dz = it.z - pz
            val d2 = dx * dx + dz * dz
            if (d2 > ITEM_CULL_RADIUS_SQ || !isSphereInFrustum(it.x, 0.55f, it.z, 1.15f)) {
                itemVis[i] = 0f
            } else {
                itemVis[i] = smoothDistanceVisibility(
                    d2,
                    ITEM_FADE_START,
                    ITEM_FADE_START_SQ,
                    ITEM_CULL_RADIUS,
                    ITEM_CULL_RADIUS_SQ,
                )
            }
        }

        val ph = state.playerHouse
        val editLift = if (ph.editMode) 0.14f + sin(t * 5f) * 0.05f else 0f
        val obbW = ph.obbHalfW
        val obbD = ph.obbHalfD
        val houseDx = ph.x - px
        val houseDz = ph.z - pz
        val houseVisible = houseDx * houseDx + houseDz * houseDz <= 34f * 34f &&
            isSphereInFrustum(ph.x, 2.0f, ph.z, 4.6f)

        val houseD2 = houseDx * houseDx + houseDz * houseDz
        val buildings = world.buildings
        var playerOnBridge = false
        for (i in 0 until buildings.size) {
            val b = buildings[i]
            if (b.kind == BuildingKind.WOODEN_BRIDGE &&
                abs(px - b.x) <= WorldBuilder.BRIDGE_HALF_WIDTH * b.scale &&
                abs(pz - b.z) <= 5.4f * b.scale
            ) {
                playerOnBridge = true
                break
            }
        }

        val parkedJeeps = world.parkedJeeps
        val vehicles = state.vehicles
        val npcs = world.npcs
        val trees = world.trees

        // 2A. Garden bed AO contact (always subtle) + Optional Silhouette Alpha Cards (disabled when Real-Time Shadows ON or Planar Shadows OFF)
        var boundTexId = faceAtlas.shadowTexId
        beginTexturedShadows(boundTexId)

        // Garden soil beds keep a subtle grounded AO pad
        for (i in 0 until buildings.size) {
            val b = buildings[i]
            if (b.kind != BuildingKind.GARDEN_PLOT) continue
            val dx = b.x - px
            val dz = b.z - pz
            if (dx * dx + dz * dz <= DETAIL_CULL_RADIUS_SQ &&
                isSphereInFrustum(b.x, 1.0f * b.scale, b.z, b.radius * b.scale + 1.8f)
            ) {
                drawBatchedTexturedShadow(b.x, b.z, 4.65f * b.scale, 3.75f * b.scale, alpha = 0.22f, yOffset = 0.064f)
            }
        }

        if (usePlanarShadows) {
        // Distant / Low / Auto-scaled Buildings & Arch -> crisp architectural silhouette alpha cards
        for (i in 0 until buildings.size) {
            val b = buildings[i]
            val targetTex: Int
            val sx: Float
            val sz: Float
            val alpha: Float
            val slantMul: Float
            when (b.kind) {
                BuildingKind.BAHAY_KUBO -> {
                    targetTex = faceAtlas.shadowNipaHutTexId
                    sx = 3.65f * b.scale; sz = 3.45f * b.scale; alpha = 0.80f; slantMul = 0.45f
                }
                BuildingKind.SARI_SARI -> {
                    targetTex = faceAtlas.shadowHouseTexId
                    sx = 3.45f * b.scale; sz = 3.30f * b.scale; alpha = 0.82f; slantMul = 0.48f
                }
                BuildingKind.CONCRETE_HOUSE -> {
                    targetTex = faceAtlas.shadowHouseTexId
                    sx = 3.65f * b.scale; sz = 3.25f * b.scale; alpha = 0.82f; slantMul = 0.50f
                }
                BuildingKind.BARANGAY_HALL -> {
                    targetTex = faceAtlas.shadowHallTexId
                    sx = 5.45f * b.scale; sz = 4.35f * b.scale; alpha = 0.84f; slantMul = 0.55f
                }
                BuildingKind.MINI_STALL -> {
                    targetTex = faceAtlas.shadowStallTexId
                    sx = 2.35f * b.scale; sz = 1.65f * b.scale; alpha = 0.78f; slantMul = 0.35f
                }
                BuildingKind.PARADAHAN_ARCH -> {
                    targetTex = faceAtlas.shadowStallTexId
                    sx = 5.85f * b.scale; sz = 0.95f * b.scale; alpha = 0.76f; slantMul = 0.60f
                }
                else -> continue
            }
            val dx = b.x - px
            val dz = b.z - pz
            val d2 = dx * dx + dz * dz
            if (d2 > DETAIL_CULL_RADIUS_SQ || !isSphereInFrustum(b.x, 1.5f * b.scale, b.z, b.radius * b.scale + 2.2f)) continue
            if (usePlanarMovers && d2 <= STRUCTURE_PLANAR_RADIUS_SQ) continue

            if (boundTexId != targetTex) {
                boundTexId = targetTex
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, boundTexId)
            }
            val groundY = resolveStructureShadowGroundY(b.x, b.z)
            drawBatchedTexturedShadow(
                x = b.x + shadowSlantX * slantMul * b.scale,
                z = b.z + shadowSlantZ * slantMul * b.scale,
                scaleX = sx,
                scaleZ = sz,
                alpha = alpha,
                yOffset = groundY,
            )
        }

        // Distant / Low / Auto-scaled Player House & Flanking Yard Postes
        if (houseVisible && (!usePlanarMovers || houseD2 > STRUCTURE_PLANAR_RADIUS_SQ)) {
            if (boundTexId != faceAtlas.shadowHouseTexId) {
                boundTexId = faceAtlas.shadowHouseTexId
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, boundTexId)
            }
            val houseShadowAlpha = if (ph.editMode) 0.62f else 0.84f
            drawBatchedTexturedShadow(
                x = ph.x + shadowSlantX * 0.48f,
                z = ph.z + shadowSlantZ * 0.48f,
                scaleX = obbW * 1.62f,
                scaleZ = obbD * 1.68f,
                alpha = houseShadowAlpha,
                yOffset = 0.066f,
                rotYDeg = ph.yawDeg,
            )
            if (ph.posteStyle != YardPosteStyle.NONE) {
                if (boundTexId != faceAtlas.shadowPoleFinialTexId) {
                    boundTexId = faceAtlas.shadowPoleFinialTexId
                    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, boundTexId)
                }
                val yawRad = Math.toRadians(ph.yawDeg.toDouble())
                val cosY = cos(yawRad).toFloat()
                val sinY = sin(yawRad).toFloat()
                val pScale = if (ph.posteStyle == YardPosteStyle.SOLAR_MODERN) 0.72f else 0.96f
                for (side in -1..1 step 2) {
                    val lx = 1.55f * side
                    val lz = 2.68f
                    val wx = ph.x + lx * cosY + lz * sinY
                    val wz = ph.z - lx * sinY + lz * cosY
                    drawBatchedTexturedShadow(
                        x = wx + shadowDirX * 0.56f * pScale,
                        z = wz + shadowDirZ * 0.56f * pScale,
                        scaleX = 0.52f * pScale,
                        scaleZ = 1.38f * pScale,
                        alpha = 0.78f,
                        yOffset = 0.066f,
                        rotYDeg = fallbackQuadAzimuthDeg,
                    )
                }
            }
        }

        // Distant / Low / Auto-scaled Banderita Corner Poles
        for (i in 0 until BANDERITA_POLE_X.size) {
            val bx = BANDERITA_POLE_X[i]
            val bz = BANDERITA_POLE_Z[i]
            val dx = bx - px
            val dz = bz - pz
            val d2 = dx * dx + dz * dz
            if (d2 > DETAIL_CULL_RADIUS_SQ || !isSphereInFrustum(bx, 2.2f, bz, 2.0f)) continue
            if (usePlanarMovers && d2 <= STRUCTURE_PLANAR_RADIUS_SQ) continue

            if (boundTexId != faceAtlas.shadowPoleFinialTexId) {
                boundTexId = faceAtlas.shadowPoleFinialTexId
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, boundTexId)
            }
            val groundY = resolveStructureShadowGroundY(bx, bz)
            drawBatchedTexturedShadow(
                x = bx + shadowDirX * 0.88f,
                z = bz + shadowDirZ * 0.88f,
                scaleX = 0.60f,
                scaleZ = 1.95f,
                alpha = 0.78f,
                yOffset = groundY,
                rotYDeg = fallbackQuadAzimuthDeg,
            )
        }

        // Distant / Low / Auto-scaled Large Trees -> coconut palm / leafy canopy silhouette alpha cards
        for (i in 0 until trees.size) {
            val tr = trees[i]
            val targetTex: Int
            val sx: Float
            val sz: Float
            val shift: Float
            val alpha: Float
            when (tr.kind) {
                TreeKind.COCONUT -> {
                    targetTex = faceAtlas.shadowCoconutTexId
                    sx = 2.05f * tr.scale; sz = 2.65f * tr.scale; shift = 0.82f; alpha = 0.76f
                }
                TreeKind.MANGO -> {
                    targetTex = faceAtlas.shadowLeafTreeTexId
                    sx = 2.30f * tr.scale; sz = 2.70f * tr.scale; shift = 0.65f; alpha = 0.80f
                }
                TreeKind.NARRA -> {
                    targetTex = faceAtlas.shadowLeafTreeTexId
                    sx = 2.95f * tr.scale; sz = 3.25f * tr.scale; shift = 0.72f; alpha = 0.82f
                }
                TreeKind.BANANA -> {
                    targetTex = faceAtlas.shadowLeafTreeTexId
                    sx = 1.85f * tr.scale; sz = 2.15f * tr.scale; shift = 0.48f; alpha = 0.76f
                }
                else -> continue
            }
            val dx = tr.x - px
            val dz = tr.z - pz
            val d2 = dx * dx + dz * dz
            if (d2 > DETAIL_CULL_RADIUS_SQ || !isSphereInFrustum(tr.x, 2.1f * tr.scale, tr.z, 2.8f * tr.scale)) continue
            if (usePlanarMovers && d2 <= STRUCTURE_PLANAR_RADIUS_SQ) continue

            if (boundTexId != targetTex) {
                boundTexId = targetTex
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, boundTexId)
            }
            val groundY = resolveStructureShadowGroundY(tr.x, tr.z)
            drawBatchedTexturedShadow(
                x = tr.x + shadowDirX * shift * tr.scale,
                z = tr.z + shadowDirZ * shift * tr.scale,
                scaleX = sx,
                scaleZ = sz,
                alpha = alpha,
                yOffset = groundY,
                rotYDeg = fallbackQuadAzimuthDeg,
            )
        }

        // Distant / Low / Auto-scaled Small Props -> posts, signs, benches, stalls, bamboo & bushes silhouette cards
        if (sw != null) {
            val props = sw.smallProps
            for (i in 0 until props.size) {
                val vis = smallPropVis[i]
                if (vis <= 0.02f) continue
                val prop = props[i]
                val dx = prop.x - px
                val dz = prop.z - pz
                val d2 = dx * dx + dz * dz
                if (usePlanarMovers && d2 <= STRUCTURE_PLANAR_RADIUS_SQ) continue

                val sMul = 0.35f + 0.65f * vis
                val targetTex: Int
                val sx: Float
                val sz: Float
                val rot: Float
                val shift: Float
                val alpha: Float
                when (prop.category) {
                    SmallPropCategory.LAMP_POST -> {
                        targetTex = faceAtlas.shadowLampPostTexId
                        sx = 0.85f * prop.scale * sMul; sz = 1.68f * prop.scale * sMul
                        rot = fallbackQuadAzimuthDeg; shift = 0.68f * prop.scale; alpha = 0.78f
                    }
                    SmallPropCategory.SIGNPOST -> {
                        targetTex = faceAtlas.shadowSignpostTexId
                        sx = 0.95f * prop.scale * sMul; sz = 1.48f * prop.scale * sMul
                        rot = fallbackQuadAzimuthDeg; shift = 0.56f * prop.scale; alpha = 0.76f
                    }
                    SmallPropCategory.BAMBOO -> {
                        targetTex = faceAtlas.shadowBambooTexId
                        sx = 1.35f * prop.scale * sMul; sz = 1.95f * prop.scale * sMul
                        rot = fallbackQuadAzimuthDeg; shift = 0.62f * prop.scale; alpha = 0.76f
                    }
                    SmallPropCategory.BENCH -> {
                        targetTex = faceAtlas.shadowBenchTexId
                        sx = 1.85f * prop.scale * sMul; sz = 0.85f * prop.scale * sMul
                        rot = 0f; shift = 0.18f * prop.scale; alpha = 0.76f
                    }
                    SmallPropCategory.FISHBALL_CART -> {
                        targetTex = faceAtlas.shadowStallTexId
                        sx = 1.75f * prop.scale * sMul; sz = 1.25f * prop.scale * sMul
                        rot = 0f; shift = 0.25f * prop.scale; alpha = 0.80f
                    }
                    SmallPropCategory.BUSH, SmallPropCategory.FLOWER_POT -> {
                        targetTex = faceAtlas.shadowBushTexId
                        sx = prop.shadowScaleX * sMul * 1.15f; sz = prop.shadowScaleZ * sMul * 1.15f
                        rot = 0f; shift = 0.12f * prop.scale; alpha = 0.74f
                    }
                }
                if (boundTexId != targetTex) {
                    boundTexId = targetTex
                    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, boundTexId)
                }
                val groundY = resolveStructureShadowGroundY(prop.x, prop.z)
                drawBatchedTexturedShadow(
                    x = prop.x + shadowDirX * shift,
                    z = prop.z + shadowDirZ * shift,
                    scaleX = sx,
                    scaleZ = sz,
                    alpha = alpha * vis,
                    yOffset = groundY,
                    rotYDeg = rot,
                )
            }
        }

        // 2B. Silhouette Alpha Fallback Cards for Trash + Distant/Low/Auto-Scaled Movers (zero circular blobs!)

        // Trash items always use crisp silhouette cards
        for (i in 0 until items.size) {
            val vis = itemVis[i]
            if (vis <= 0.02f) continue
            val it = items[i]
            if (it.kind == ItemKind.TRASH) {
                if (boundTexId != faceAtlas.shadowTrashTexId) {
                    boundTexId = faceAtlas.shadowTrashTexId
                    GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, boundTexId)
                }
                val tScale = 0.62f * (0.4f + 0.6f * vis)
                drawBatchedTexturedShadow(
                    x = it.x + shadowDirX * 0.06f,
                    z = it.z + shadowDirZ * 0.06f,
                    scaleX = tScale,
                    scaleZ = tScale,
                    alpha = 0.85f * vis,
                    yOffset = 0.068f,
                    rotYDeg = (it.x * 37f) % 360f,
                )
            }
        }

        // Distant / Low / Auto-scaled Mangoes -> crisp mango+leaf silhouette alpha card
        for (i in 0 until items.size) {
            val vis = itemVis[i]
            if (vis <= 0.02f) continue
            val it = items[i]
            if (it.kind != ItemKind.MANGO) continue
            val dx = it.x - px
            val dz = it.z - pz
            val d2 = dx * dx + dz * dz
            if (usePlanarMovers && d2 <= PLANAR_SHADOW_RADIUS_SQ) continue

            if (boundTexId != faceAtlas.shadowMangoTexId) {
                boundTexId = faceAtlas.shadowMangoTexId
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, boundTexId)
            }
            val bob = sin(t * 3.8f + it.x) * 0.14f
            val hover = (bob + 0.28f).coerceAtLeast(0.05f)
            val hMul = (1f - hover * 0.22f).coerceIn(0.68f, 1f)
            val mScale = 0.56f * hMul * (0.4f + 0.6f * vis)
            drawBatchedTexturedShadow(
                x = it.x + shadowSlantX * hover * 0.55f,
                z = it.z + shadowSlantZ * hover * 0.55f,
                scaleX = mScale,
                scaleZ = mScale * 1.18f,
                alpha = 0.84f * hMul * vis,
                yOffset = 0.068f,
                rotYDeg = fallbackQuadAzimuthDeg,
            )
        }

        // Distant / Low / Auto-scaled Parked Jeepneys -> crisp jeepney silhouette alpha card
        for (i in 0 until parkedJeeps.size) {
            val j = parkedJeeps[i]
            val dx = j.x - px
            val dz = j.z - pz
            val d2 = dx * dx + dz * dz
            if (d2 > DETAIL_CULL_RADIUS_SQ || !isSphereInFrustum(j.x, 0.9f, j.z, 2.3f)) continue
            if (usePlanarMovers && d2 <= PLANAR_SHADOW_RADIUS_SQ) continue

            if (boundTexId != faceAtlas.shadowJeepTexId) {
                boundTexId = faceAtlas.shadowJeepTexId
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, boundTexId)
            }
            val prox = smoothDistanceVisibility(d2, 16f, 256f, DETAIL_CULL_RADIUS, DETAIL_CULL_RADIUS_SQ)
            drawBatchedTexturedShadow(
                x = j.x + shadowSlantX * 0.30f,
                z = j.z + shadowSlantZ * 0.30f,
                scaleX = 2.65f,
                scaleZ = 1.48f,
                alpha = 0.78f + 0.14f * prox,
                yOffset = 0.146f,
                rotYDeg = 0f,
            )
        }

        // Distant / Low / Auto-scaled Moving Vehicles -> jeepney / tricycle silhouette alpha cards
        for (i in 0 until vehicles.size) {
            val v = vehicles[i]
            val dx = v.x - px
            val dz = v.z - pz
            val d2 = dx * dx + dz * dz
            if (d2 > DETAIL_CULL_RADIUS_SQ || !isSphereInFrustum(v.x, 0.9f, v.z, 2.3f)) continue
            if (usePlanarMovers && d2 <= PLANAR_SHADOW_RADIUS_SQ) continue

            val targetTex = if (v.isTricycle) faceAtlas.shadowTricycleTexId else faceAtlas.shadowJeepTexId
            if (boundTexId != targetTex) {
                boundTexId = targetTex
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, boundTexId)
            }
            val rotY = if (v.speed >= 0) 0f else 180f
            val bounce = abs(sin(t * 14f + v.id)) * 0.05f
            val hMul = (1f - bounce * 2.2f).coerceIn(0.84f, 1f)
            val prox = 0.74f + 0.26f * smoothDistanceVisibility(d2, 16f, 256f, DETAIL_CULL_RADIUS, DETAIL_CULL_RADIUS_SQ)
            if (v.isTricycle) {
                drawBatchedTexturedShadow(
                    x = v.x + shadowSlantX * 0.20f,
                    z = v.z + shadowSlantZ * 0.20f,
                    scaleX = 1.32f * hMul,
                    scaleZ = 1.12f * hMul,
                    alpha = 0.84f * hMul * prox,
                    yOffset = 0.146f,
                    rotYDeg = rotY,
                )
            } else {
                drawBatchedTexturedShadow(
                    x = v.x + shadowSlantX * 0.30f,
                    z = v.z + shadowSlantZ * 0.30f,
                    scaleX = 2.55f * hMul,
                    scaleZ = 1.42f * hMul,
                    alpha = 0.85f * hMul * prox,
                    yOffset = 0.146f,
                    rotYDeg = rotY,
                )
            }
        }

        // Distant / Low / Auto-scaled NPCs -> species-matched chibi/animal silhouette alpha cards
        for (idx in 0 until npcs.size) {
            val npc = npcs[idx]
            if (npc.hidden) continue
            val dx = px - npc.x
            val dz = pz - npc.z
            val d2 = dx * dx + dz * dz
            if (d2 > DETAIL_CULL_RADIUS_SQ || !isSphereInFrustum(npc.x, 1.3f, npc.z, 1.5f)) continue
            if (usePlanarMovers && d2 <= PLANAR_SHADOW_RADIUS_SQ) continue
            val rig = npcRigs[npc.id] ?: continue

            val texId = faceAtlas.getSilhouetteShadowTexture(rig.species)
            if (boundTexId != texId) {
                boundTexId = texId
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, boundTexId)
            }
            val hop = if (npc.hopTimer > 0f) abs(sin(npc.hopTimer * 14f)) * 0.65f else 0f
            val shake = if (npc.shakeTimer > 0f) sin(npc.shakeTimer * 32f) * 0.14f else 0f
            val hMul = (1f - hop * 0.28f).coerceIn(0.52f, 1f)
            val prox = 0.72f + 0.28f * smoothDistanceVisibility(d2, 16f, 256f, DETAIL_CULL_RADIUS, DETAIL_CULL_RADIUS_SQ)
            val sx = npc.x + shake
            val groundY = resolveMoverShadowGroundY(sx, npc.z, onBridge = false)
            drawBatchedTexturedShadow(
                x = sx + shadowDirX * (0.44f + hop * 0.42f),
                z = npc.z + shadowDirZ * (0.44f + hop * 0.42f),
                scaleX = 1.02f * hMul,
                scaleZ = 1.46f * hMul,
                alpha = 0.86f * hMul * prox,
                yOffset = groundY,
                rotYDeg = fallbackQuadAzimuthDeg,
            )
        }

        // Low / Auto-scaled Player -> crisp chibi silhouette alpha card fallback
        if (!usePlanarMovers) {
            if (boundTexId != faceAtlas.shadowChibiTexId) {
                boundTexId = faceAtlas.shadowChibiTexId
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, boundTexId)
            }
            val hop = if (state.playerHopTimer > 0f) abs(sin(state.playerHopTimer * 12f)) * 0.72f else 0f
            val walkStretch = if (state.playerMoving) 1f + abs(sin(state.playerWalkCycle)) * 0.06f else 1f
            val hMul = (1f - hop * 0.28f).coerceIn(0.52f, 1f)
            val groundY = resolveMoverShadowGroundY(px, pz, playerOnBridge)
            drawBatchedTexturedShadow(
                x = px + shadowDirX * (0.44f + hop * 0.42f),
                z = pz + shadowDirZ * (0.44f + hop * 0.42f),
                scaleX = 1.00f * hMul,
                scaleZ = 1.44f * hMul * walkStretch,
                alpha = 0.88f * hMul,
                yOffset = groundY,
                rotYDeg = fallbackQuadAzimuthDeg,
            )
        }

        } // end if (usePlanarShadows)

        endTexturedShadows()

        // 2C. Projected / Planar Silhouette Shadows for Close Structures, Trees, Posts & Movers
        if (usePlanarMovers) {
            beginPlanarShadows()

            // Close Buildings & Welcome Arch
            for (i in 0 until buildings.size) {
                val b = buildings[i]
                val shadowMesh = when (b.kind) {
                    BuildingKind.BAHAY_KUBO -> bahayKuboPlanarShadow
                    BuildingKind.SARI_SARI -> sariSariPlanarShadow
                    BuildingKind.CONCRETE_HOUSE -> concreteHousePlanarShadow
                    BuildingKind.BARANGAY_HALL -> barangayHallPlanarShadow
                    BuildingKind.MINI_STALL -> miniStallPlanarShadow
                    BuildingKind.PARADAHAN_ARCH -> paradahanArchPlanarShadow
                    else -> null
                } ?: continue
                val dx = b.x - px
                val dz = b.z - pz
                if (dx * dx + dz * dz > STRUCTURE_PLANAR_RADIUS_SQ ||
                    !isSphereInFrustum(b.x, 1.5f * b.scale, b.z, b.radius * b.scale + 2.2f)
                ) continue

                drawPlanarShadowMesh(
                    mesh = shadowMesh,
                    x = b.x,
                    groundY = resolveStructureShadowGroundY(b.x, b.z),
                    z = b.z,
                    rotYDeg = 0f,
                    scaleX = b.scale,
                    scaleZ = b.scale,
                    hoverOffset = 0f,
                    alpha = 0.36f,
                    heightScale = b.scale,
                )
            }

            // Close Player House & Flanking Yard Postes
            if (houseVisible && houseD2 <= STRUCTURE_PLANAR_RADIUS_SQ) {
                playerHousePlanarShadow?.let { hShadow ->
                    drawPlanarShadowMesh(
                        mesh = hShadow,
                        x = ph.x,
                        groundY = 0.066f,
                        z = ph.z,
                        rotYDeg = ph.yawDeg,
                        scaleX = 1f,
                        scaleZ = 1f,
                        hoverOffset = editLift * 0.6f,
                        alpha = if (ph.editMode) 0.28f else 0.37f,
                    )
                }
                if (ph.posteStyle != YardPosteStyle.NONE) {
                    val pShadow = if (ph.posteStyle == YardPosteStyle.CAPIZ_POST) {
                        capizPostPlanarShadow
                    } else {
                        poleFinialPlanarShadow
                    }
                    if (pShadow != null) {
                        val yawRad = Math.toRadians(ph.yawDeg.toDouble())
                        val cosY = cos(yawRad).toFloat()
                        val sinY = sin(yawRad).toFloat()
                        val hScale = if (ph.posteStyle == YardPosteStyle.SOLAR_MODERN) 0.56f else 0.82f
                        for (side in -1..1 step 2) {
                            val lx = 1.55f * side
                            val lz = 2.68f
                            val wx = ph.x + lx * cosY + lz * sinY
                            val wz = ph.z - lx * sinY + lz * cosY
                            drawPlanarShadowMesh(
                                mesh = pShadow,
                                x = wx,
                                groundY = 0.066f,
                                z = wz,
                                rotYDeg = shadowAzimuthDeg,
                                scaleX = 1f,
                                scaleZ = 1f,
                                hoverOffset = editLift * 0.6f,
                                alpha = 0.36f,
                                heightScale = hScale,
                            )
                        }
                    }
                }
            }

            // Close Banderita Corner Poles
            val bPoleShadow = poleFinialPlanarShadow
            if (bPoleShadow != null) {
                for (i in 0 until BANDERITA_POLE_X.size) {
                    val bx = BANDERITA_POLE_X[i]
                    val bz = BANDERITA_POLE_Z[i]
                    val dx = bx - px
                    val dz = bz - pz
                    if (dx * dx + dz * dz > STRUCTURE_PLANAR_RADIUS_SQ ||
                        !isSphereInFrustum(bx, 2.2f, bz, 2.0f)
                    ) continue
                    drawPlanarShadowMesh(
                        mesh = bPoleShadow,
                        x = bx,
                        groundY = resolveStructureShadowGroundY(bx, bz),
                        z = bz,
                        rotYDeg = shadowAzimuthDeg,
                        scaleX = 1.1f,
                        scaleZ = 1.1f,
                        hoverOffset = 0f,
                        alpha = 0.35f,
                        heightScale = 1.15f,
                    )
                }
            }

            // Close Large Trees (Coconut Palms, Mango, Narra, Banana)
            for (i in 0 until trees.size) {
                val tr = trees[i]
                val shadowMesh = when (tr.kind) {
                    TreeKind.COCONUT -> coconutPlanarShadow
                    TreeKind.MANGO -> mangoTreePlanarShadow
                    TreeKind.NARRA -> narraPlanarShadow
                    TreeKind.BANANA -> bananaPlanarShadow
                    else -> null
                } ?: continue
                val dx = tr.x - px
                val dz = tr.z - pz
                if (dx * dx + dz * dz > STRUCTURE_PLANAR_RADIUS_SQ ||
                    !isSphereInFrustum(tr.x, 2.1f * tr.scale, tr.z, 2.8f * tr.scale)
                ) continue

                drawPlanarShadowMesh(
                    mesh = shadowMesh,
                    x = tr.x,
                    groundY = resolveStructureShadowGroundY(tr.x, tr.z),
                    z = tr.z,
                    rotYDeg = shadowAzimuthDeg,
                    scaleX = tr.scale,
                    scaleZ = tr.scale,
                    hoverOffset = 0f,
                    alpha = 0.34f,
                    heightScale = tr.scale,
                )
            }

            // Close Small Props (Lamp Posts, Signposts, Benches, Carts, Bamboo, Bushes, Flower Pots)
            if (sw != null) {
                val props = sw.smallProps
                for (i in 0 until props.size) {
                    val vis = smallPropVis[i]
                    if (vis <= 0.02f) continue
                    val prop = props[i]
                    val dx = prop.x - px
                    val dz = prop.z - pz
                    if (dx * dx + dz * dz > STRUCTURE_PLANAR_RADIUS_SQ) continue

                    val shadowMesh: ColorMesh?
                    val rotDeg: Float
                    val alpha: Float
                    when (prop.category) {
                        SmallPropCategory.LAMP_POST -> {
                            shadowMesh = lampPostPlanarShadow; rotDeg = shadowAzimuthDeg; alpha = 0.36f
                        }
                        SmallPropCategory.SIGNPOST -> {
                            shadowMesh = signpostPlanarShadow; rotDeg = shadowAzimuthDeg; alpha = 0.35f
                        }
                        SmallPropCategory.BAMBOO -> {
                            shadowMesh = bambooPlanarShadow; rotDeg = shadowAzimuthDeg; alpha = 0.34f
                        }
                        SmallPropCategory.BENCH -> {
                            shadowMesh = benchPlanarShadow; rotDeg = 0f; alpha = 0.36f
                        }
                        SmallPropCategory.FISHBALL_CART -> {
                            shadowMesh = fishballCartPlanarShadow; rotDeg = 0f; alpha = 0.38f
                        }
                        SmallPropCategory.BUSH -> {
                            shadowMesh = bushPlanarShadow; rotDeg = 0f; alpha = 0.33f
                        }
                        SmallPropCategory.FLOWER_POT -> {
                            shadowMesh = flowerPotPlanarShadow; rotDeg = 0f; alpha = 0.32f
                        }
                    }
                    if (shadowMesh != null) {
                        val sMul = prop.scale * (0.25f + 0.75f * vis)
                        drawPlanarShadowMesh(
                            mesh = shadowMesh,
                            x = prop.x,
                            groundY = resolveStructureShadowGroundY(prop.x, prop.z),
                            z = prop.z,
                            rotYDeg = rotDeg,
                            scaleX = sMul,
                            scaleZ = sMul,
                            hoverOffset = 0f,
                            alpha = alpha * vis,
                            heightScale = sMul,
                        )
                    }
                }
            }

            // Floating Mangoes within planar distance
            val mangoShadow = mangoPlanarShadow
            if (mangoShadow != null) {
                for (i in 0 until items.size) {
                    val vis = itemVis[i]
                    if (vis <= 0.02f) continue
                    val it = items[i]
                    if (it.kind != ItemKind.MANGO) continue
                    val dx = it.x - px
                    val dz = it.z - pz
                    if (dx * dx + dz * dz > PLANAR_SHADOW_RADIUS_SQ) continue

                    val bob = sin(t * 3.8f + it.x) * 0.14f
                    val hover = (bob + 0.16f).coerceAtLeast(0.02f)
                    val mScale = 0.86f * (0.45f + 0.55f * vis)
                    drawPlanarShadowMesh(
                        mesh = mangoShadow,
                        x = it.x,
                        groundY = 0.068f,
                        z = it.z,
                        rotYDeg = shadowAzimuthDeg,
                        scaleX = mScale,
                        scaleZ = mScale,
                        hoverOffset = hover,
                        alpha = 0.36f * vis,
                    )
                }
            }

            // Parked Jeepneys within planar distance
            val jeepShadow = jeepPlanarShadow
            if (jeepShadow != null) {
                for (i in 0 until parkedJeeps.size) {
                    val j = parkedJeeps[i]
                    val dx = j.x - px
                    val dz = j.z - pz
                    val d2 = dx * dx + dz * dz
                    if (d2 > PLANAR_SHADOW_RADIUS_SQ || !isSphereInFrustum(j.x, 0.9f, j.z, 2.3f)) continue
                    drawPlanarShadowMesh(
                        mesh = jeepShadow,
                        x = j.x,
                        groundY = 0.146f,
                        z = j.z,
                        rotYDeg = 0f,
                        scaleX = 0.92f,
                        scaleZ = 0.92f,
                        hoverOffset = 0f,
                        alpha = 0.40f,
                    )
                }
            }

            // Moving Traffic Jeepneys & Tricycles within planar distance
            val triShadow = tricyclePlanarShadow
            for (i in 0 until vehicles.size) {
                val v = vehicles[i]
                val dx = v.x - px
                val dz = v.z - pz
                val d2 = dx * dx + dz * dz
                if (d2 > PLANAR_SHADOW_RADIUS_SQ || !isSphereInFrustum(v.x, 0.9f, v.z, 2.3f)) continue
                val rotY = if (v.speed >= 0) 0f else 180f
                val bounce = abs(sin(t * 14f + v.id)) * 0.05f
                if (v.isTricycle) {
                    if (triShadow != null) {
                        drawPlanarShadowMesh(
                            mesh = triShadow,
                            x = v.x,
                            groundY = 0.146f,
                            z = v.z,
                            rotYDeg = rotY,
                            scaleX = 0.92f,
                            scaleZ = 0.92f,
                            hoverOffset = bounce * 0.8f,
                            alpha = 0.39f,
                        )
                    }
                } else if (jeepShadow != null) {
                    drawPlanarShadowMesh(
                        mesh = jeepShadow,
                        x = v.x,
                        groundY = 0.146f,
                        z = v.z,
                        rotYDeg = rotY,
                        scaleX = 0.88f,
                        scaleZ = 0.88f,
                        hoverOffset = bounce * 0.8f,
                        alpha = 0.40f,
                    )
                }
            }

            // Close NPCs -> projected species-matched planar silhouettes (Cardo horns, Bebang hen, Bogart ears/tail, Miguel)
            for (idx in 0 until npcs.size) {
                val npc = npcs[idx]
                if (npc.hidden) continue
                val dx = px - npc.x
                val dz = pz - npc.z
                val d2 = dx * dx + dz * dz
                if (d2 > PLANAR_SHADOW_RADIUS_SQ || !isSphereInFrustum(npc.x, 1.3f, npc.z, 1.5f)) continue
                val rig = npcRigs[npc.id] ?: continue
                val shadowMesh = chibiPlanarShadows[rig.species] ?: continue
                val hop = if (npc.hopTimer > 0f) abs(sin(npc.hopTimer * 14f)) * 0.65f else 0f
                val shake = if (npc.shakeTimer > 0f) sin(npc.shakeTimer * 32f) * 0.14f else 0f
                val sx = npc.x + shake
                val groundY = resolveMoverShadowGroundY(sx, npc.z, onBridge = false)
                drawPlanarShadowMesh(
                    mesh = shadowMesh,
                    x = sx,
                    groundY = groundY,
                    z = npc.z,
                    rotYDeg = shadowAzimuthDeg,
                    scaleX = 1.0f,
                    scaleZ = 1.0f,
                    hoverOffset = hop * 0.65f,
                    alpha = 0.40f,
                )
            }

            // Player -> projected planar silhouette mesh with subtle walk-stride stretch & hop lift
            playerPlanarShadow?.let { pShadow ->
                val hop = if (state.playerHopTimer > 0f) abs(sin(state.playerHopTimer * 12f)) * 0.72f else 0f
                val walkStride = if (state.playerMoving) 1f + abs(sin(state.playerWalkCycle)) * 0.08f else 1f
                val walkSway = if (state.playerMoving) sin(state.playerWalkCycle) * 4.5f else 0f
                val groundY = resolveMoverShadowGroundY(px, pz, playerOnBridge)
                drawPlanarShadowMesh(
                    mesh = pShadow,
                    x = px,
                    groundY = groundY,
                    z = pz,
                    rotYDeg = shadowAzimuthDeg + walkSway,
                    scaleX = 1.0f,
                    scaleZ = walkStride,
                    hoverOffset = hop * 0.65f,
                    alpha = 0.42f,
                )
            }

            endPlanarShadows()
        }

        // 3. Draw all 3D lit clay geometry
        useProgram(litShader.programId)

        // Small distance- & frustum-culled environmental props (flowers, bushes, bamboo, lamps, signs, benches, cart)
        if (sw != null) {
            val props = sw.smallProps
            for (i in 0 until props.size) {
                val vis = smallPropVis[i]
                if (vis <= 0.02f) continue
                val prop = props[i]
                drawLitMesh(prop.mesh, prop.x, 0f, prop.z, scale = prop.scale * (0.20f + 0.80f * vis))
            }
        }

        // Upgradeable concrete player house & editable modular yard
        if (houseVisible) {
            if (ph.editMode) {
                editGridPad?.let { drawLitMesh(it, ph.x, 0.02f, ph.z, rotYDeg = ph.yawDeg) }
            }
            playerYardMesh?.let { drawLitMesh(it, ph.x, editLift, ph.z, rotYDeg = ph.yawDeg) }
            playerHouseMesh?.let { drawLitMesh(it, ph.x, editLift, ph.z, rotYDeg = ph.yawDeg) }
        }

        // Banderitas high over the Paradahan road & flanking the north plaza
        if (isBoxInFrustum(0f, 3.6f, -10.15f, 9.0f, 2.0f, 4.5f)) {
            banderitasMesh?.let { drawLitMesh(it, 0f, 0f, 0f) }
        }

        // Parked Jeepneys at Paradahan (glossy automotive clearcoat sheen on painted bodies!)
        GLES20.glUniform1f(litShader.uVehicleSheenLoc, activeVehicleGlossy)
        for (i in 0 until parkedJeeps.size) {
            val j = parkedJeeps[i]
            val dx = j.x - px
            val dz = j.z - pz
            if (dx * dx + dz * dz <= DETAIL_CULL_RADIUS_SQ && isSphereInFrustum(j.x, 1.0f, j.z, 2.4f)) {
                jeepMeshes[j.key]?.let { jm ->
                    drawLitMesh(jm.body, j.x, 0.13f, j.z, rotYDeg = 0f, scale = 0.92f)
                }
            }
        }

        // Passing highway traffic (jeepneys & tricycles with clearcoat gloss)
        for (i in 0 until vehicles.size) {
            val v = vehicles[i]
            val dx = v.x - px
            val dz = v.z - pz
            if (dx * dx + dz * dz > DETAIL_CULL_RADIUS_SQ) continue
            if (!isSphereInFrustum(v.x, 1.0f, v.z, 2.4f)) continue
            val rotY = if (v.speed >= 0) 0f else 180f
            val bounce = abs(sin(t * 14f + v.id)) * 0.05f
            if (v.isTricycle) {
                tricycleMesh?.let { drawLitMesh(it.body, v.x, 0.13f + bounce, v.z, rotYDeg = rotY, scale = 0.92f) }
            } else {
                trafficJeepMesh?.let { drawLitMesh(it.body, v.x, 0.13f + bounce, v.z, rotYDeg = rotY, scale = 0.88f) }
            }
        }
        GLES20.glUniform1f(litShader.uVehicleSheenLoc, 0.0f)

        // Clay-glossy Manong Driver & chibi pasahero seated inside moving highway jeepneys
        trafficJeepMesh?.occupants?.let { occ ->
            GLES20.glUniform1f(litShader.uToySheenLoc, activeCharacterGlossy)
            for (i in 0 until vehicles.size) {
                val v = vehicles[i]
                if (v.isTricycle) continue
                val dx = v.x - px
                val dz = v.z - pz
                if (dx * dx + dz * dz > DETAIL_CULL_RADIUS_SQ) continue
                if (!isSphereInFrustum(v.x, 1.0f, v.z, 2.4f)) continue
                val rotY = if (v.speed >= 0) 0f else 180f
                val bounce = abs(sin(t * 14f + v.id)) * 0.05f
                drawLitMesh(occ, v.x, 0.13f + bounce, v.z, rotYDeg = rotY, scale = 0.88f)
            }
            GLES20.glUniform1f(litShader.uToySheenLoc, 0.0f)
        }

        // World items (mangoes, trash, swimming fish shadows) with smooth distance reveal
        for (i in 0 until items.size) {
            val vis = itemVis[i]
            if (vis <= 0.02f) continue
            val it = items[i]
            val revealScale = 0.25f + 0.75f * vis
            when (it.kind) {
                ItemKind.MANGO -> {
                    val bob = sin(t * 3.8f + it.x) * 0.14f
                    mangoMesh?.let { m ->
                        drawLitMesh(m, it.x, bob * vis, it.z, rotYDeg = (t * 45f) % 360f, scale = revealScale)
                    }
                }
                ItemKind.TRASH -> {
                    trashMesh?.let { tr ->
                        drawLitMesh(tr, it.x, 0f, it.z, rotYDeg = (it.x * 37f) % 360f, scale = revealScale)
                    }
                }
                ItemKind.FISH_SPOT -> {
                    fishShadowMesh?.let { fs ->
                        drawLitMesh(
                            fs,
                            it.x,
                            0.055f,
                            it.z,
                            rotYDeg = Math.toDegrees(it.swimPhase.toDouble()).toFloat(),
                            scale = revealScale,
                        )
                    }
                }
            }
        }

        // 4. Animated translucent ocean/creek water surface with shoreline foam & gentle ripples
        waterMesh?.let { wm ->
            drawAnimatedWater(
                mesh = wm,
                time = t,
                shallowColor = world.key.waterColor,
                deepColor = world.key.waterDeepColor,
                fogR = fogR,
                fogG = fogG,
                fogB = fogB,
                fogDensity = 0.90f,
                cloudAmt = cloudAmt,
            )
        }

        // Restore litShader once for horizon clouds, breadcrumbs, bobber, chibis & particles
        useProgram(litShader.programId)

        // Soft drifting puffy miniature clouds along the upper horizon synced to passing shadow wind
        cloudMesh?.let { cm ->
            for (i in 0..3) {
                val cx = (((i * 22f + t * (2.4f + (i % 2) * 0.35f)) % 84f) + 84f) % 84f - 42f
                val cy = 7.8f + (i % 2) * 1.1f
                val cz = -21.5f + i * 1.4f
                if (isSphereInFrustum(cx, cy, cz, 2.5f)) {
                    drawLitMesh(cm, cx, cy, cz, scale = 1.25f)
                }
            }
        }

        // Golden waypoint breadcrumb spheres
        if (state.waypoint.active) {
            dotMesh?.let { dm ->
                val wx = state.waypoint.x
                val wz = state.waypoint.z
                for (i in 1..8) {
                    val u = i.toFloat() / 9f
                    val bx = px + (wx - px) * u
                    val bz = pz + (wz - pz) * u
                    val by = 0.35f + sin(t * 5f - i * 0.65f) * 0.14f
                    if (isSphereInFrustum(bx, by, bz, 0.35f)) {
                        drawLitMesh(dm, bx, by, bz, scale = 0.22f, tint = waypointGoldColor)
                    }
                }
            }
        }

        // Fishing bobber
        state.fishing?.let { f ->
            val bobY = 0.15f + sin(t * 8f) * (if (f.jerkTimer > 0f) 0.22f else 0.05f)
            if (isSphereInFrustum(f.castX, bobY, f.castZ, 0.4f)) {
                bobberMesh?.let { drawLitMesh(it, f.castX, bobY, f.castZ, scale = 0.24f) }
            }
        }

        // NPCs with expressive blinking/talking faces
        for (idx in 0 until npcs.size) {
            val npc = npcs[idx]
            if (npc.hidden) continue
            val dx = px - npc.x
            val dz = pz - npc.z
            val d2 = dx * dx + dz * dz
            if (d2 > DETAIL_CULL_RADIUS_SQ) continue
            if (!isSphereInFrustum(npc.x, 1.3f, npc.z, 1.5f)) continue
            val rig = npcRigs[npc.id] ?: continue
            val hop = if (npc.hopTimer > 0f) abs(sin(npc.hopTimer * 14f)) * 0.65f else 0f
            val shake = if (npc.shakeTimer > 0f) sin(npc.shakeTimer * 32f) * 0.14f else 0f
            val yaw = if (npc.isMoving) {
                Math.toDegrees(npc.facing.toDouble()).toFloat()
            } else {
                Math.toDegrees(atan2(dx.toDouble(), dz.toDouble())).toFloat()
            }
            val blink = ((t + idx * 1.15f) % 3.9f) > 3.74f
            drawChibiRig(
                rig = rig,
                x = npc.x + shake,
                y = hop,
                z = npc.z,
                rotYDeg = yaw,
                scale = 1.0f,
                walkCycle = npc.walkCycle,
                isMoving = npc.isMoving,
                expression = npc.expression,
                blinking = blink,
                talking = npc.talkTimer > 0f && (t * 9f).toInt() % 2 == 0,
            )
        }

        // Articulated 3D Chibi Player (gently lifted onto the wooden bridge deck when crossing Malaking Sapa)
        playerRig?.let { rig ->
            val groundY = if (playerOnBridge) 0.39f else 0f
            val hop = if (state.playerHopTimer > 0f) abs(sin(state.playerHopTimer * 12f)) * 0.72f else 0f
            val yaw = Math.toDegrees(state.playerFacing.toDouble()).toFloat()
            val blink = ((t + 0.6f) % 3.5f) > 3.34f
            drawChibiRig(
                rig = rig,
                x = px,
                y = groundY + hop,
                z = pz,
                rotYDeg = yaw,
                scale = 1.0f,
                walkCycle = state.playerWalkCycle,
                isMoving = state.playerMoving,
                expression = state.playerExpression,
                blinking = blink,
                talking = false,
            )
        }

        // 5. Transparent Glass Pass (windows, windshields, display cases, headlight domes & glowing streetlamp covers)
        beginGlassPass(fogR, fogG, fogB, 0.95f)
        if (sw != null) {
            val chunks = sw.chunks
            for (i in 0 until chunks.size) {
                val chunk = chunks[i]
                val gm = chunk.glassMesh ?: continue
                val dx = chunk.centerX - px
                val dz = chunk.centerZ - pz
                if (abs(dx) <= chunk.halfExtentX + DETAIL_CULL_RADIUS &&
                    abs(dz) <= chunk.halfExtentZ + DETAIL_CULL_RADIUS &&
                    isBoxInFrustum(chunk.centerX, 2.5f, chunk.centerZ, chunk.halfExtentX, 4.5f, chunk.halfExtentZ)
                ) {
                    drawGlassMesh(gm, 0f, 0f, 0f)
                }
            }
            val props = sw.smallProps
            for (i in 0 until props.size) {
                val vis = smallPropVis[i]
                if (vis <= 0.02f) continue
                val prop = props[i]
                val gm = prop.glassMesh ?: continue
                drawGlassMesh(gm, prop.x, 0f, prop.z, scale = prop.scale * (0.20f + 0.80f * vis))
            }
        }
        if (houseVisible) {
            playerYardGlassMesh?.let { drawGlassMesh(it, ph.x, editLift, ph.z, rotYDeg = ph.yawDeg) }
            playerHouseGlassMesh?.let { drawGlassMesh(it, ph.x, editLift, ph.z, rotYDeg = ph.yawDeg) }
        }
        for (i in 0 until parkedJeeps.size) {
            val j = parkedJeeps[i]
            val dx = j.x - px
            val dz = j.z - pz
            if (dx * dx + dz * dz <= DETAIL_CULL_RADIUS_SQ && isSphereInFrustum(j.x, 1.0f, j.z, 2.4f)) {
                jeepMeshes[j.key]?.glass?.let { gm ->
                    drawGlassMesh(gm, j.x, 0.13f, j.z, rotYDeg = 0f, scale = 0.92f)
                }
            }
        }
        for (i in 0 until vehicles.size) {
            val v = vehicles[i]
            val dx = v.x - px
            val dz = v.z - pz
            if (dx * dx + dz * dz > DETAIL_CULL_RADIUS_SQ) continue
            if (!isSphereInFrustum(v.x, 1.0f, v.z, 2.4f)) continue
            val rotY = if (v.speed >= 0) 0f else 180f
            val bounce = abs(sin(t * 14f + v.id)) * 0.05f
            if (v.isTricycle) {
                tricycleMesh?.glass?.let { gm -> drawGlassMesh(gm, v.x, 0.13f + bounce, v.z, rotYDeg = rotY, scale = 0.92f) }
            } else {
                trafficJeepMesh?.glass?.let { gm -> drawGlassMesh(gm, v.x, 0.13f + bounce, v.z, rotYDeg = rotY, scale = 0.88f) }
            }
        }
        endGlassPass()

        // Burst particles (indexed loop + frustum culled)
        dotMesh?.let { dm ->
            val particles = state.particles
            for (i in 0 until particles.size) {
                val p = particles[i]
                if (!isSphereInFrustum(p.x, p.y, p.z, 0.3f)) continue
                val s = (p.life / p.maxLife).coerceIn(0.05f, 1f) * 0.18f
                drawLitMesh(dm, p.x, p.y, p.z, scale = s, tint = p.color)
            }
        }
    }

    private fun drawChibiRig(
        rig: ChibiRig3D,
        x: Float,
        y: Float,
        z: Float,
        rotYDeg: Float,
        scale: Float,
        walkCycle: Float,
        isMoving: Boolean,
        expression: Expression,
        blinking: Boolean,
        talking: Boolean,
    ) {
        val bob = if (isMoving) abs(sin(walkCycle)) * 0.12f * scale else 0f
        val swingDeg = if (isMoving) sin(walkCycle) * 32f else 0f
        val baseY = y + 0.36f * scale + bob

        useProgram(litShader.programId)
        GLES20.glUniform1f(litShader.uToySheenLoc, activeCharacterGlossy)

        // Torso
        drawLitMesh(rig.torso, x, baseY, z, rotYDeg, scale)

        // Arms & Legs swinging from shoulders/hips
        val rad = Math.toRadians(rotYDeg.toDouble())
        val cosR = cos(rad).toFloat()
        val sinR = sin(rad).toFloat()
        val shoulderX = 0.44f * scale
        val hipX = 0.18f * scale

        drawLitMesh(rig.leftArm, x - cosR * shoulderX, baseY + 0.78f * scale, z + sinR * shoulderX, rotYDeg, scale, rotXDeg = -swingDeg)
        drawLitMesh(rig.rightArm, x + cosR * shoulderX, baseY + 0.78f * scale, z - sinR * shoulderX, rotYDeg, scale, rotXDeg = swingDeg)
        drawLitMesh(rig.leftLeg, x - cosR * hipX, baseY + 0.02f * scale, z + sinR * hipX, rotYDeg, scale, rotXDeg = swingDeg)
        drawLitMesh(rig.rightLeg, x + cosR * hipX, baseY + 0.02f * scale, z - sinR * hipX, rotYDeg, scale, rotXDeg = -swingDeg)

        // Big expressive Chibi Head
        val headY = baseY + 1.38f * scale
        drawLitMesh(rig.head, x, headY, z, rotYDeg, scale)
        GLES20.glUniform1f(litShader.uToySheenLoc, 0.0f)

        // Curved dynamic expressive face patch wrapped tightly around the 3D head
        val faceTex = faceAtlas.getFaceTexture(rig.species, expression, blinking, talking)
        val patch = facePatches[rig.species] ?: return
        GLES20.glEnable(GLES20.GL_CULL_FACE)
        GLES20.glCullFace(GLES20.GL_BACK)
        GLES20.glDepthMask(false)
        drawCurvedFacePatch(patch, faceTex, x, headY, z, rotYDeg, scale, alpha = 1f)
        GLES20.glDepthMask(true)
        GLES20.glDisable(GLES20.GL_CULL_FACE)
    }

    private fun drawLitMesh(
        mesh: ColorMesh,
        x: Float,
        y: Float,
        z: Float,
        rotYDeg: Float = 0f,
        scale: Float = 1f,
        rotXDeg: Float = 0f,
        tint: Color = Color.White,
    ) {
        useProgram(litShader.programId)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (rotYDeg != 0f) Matrix.rotateM(modelMatrix, 0, rotYDeg, 0f, 1f, 0f)
        if (rotXDeg != 0f) Matrix.rotateM(modelMatrix, 0, rotXDeg, 1f, 0f, 0f)
        if (scale != 1f) Matrix.scaleM(modelMatrix, 0, scale, scale, scale)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(litShader.uModelLoc, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(litShader.uMvpLoc, 1, false, mvpMatrix, 0)
        GLES20.glUniform4f(litShader.uTintLoc, tint.red, tint.green, tint.blue, tint.alpha)
        mesh.draw(litShader.aPosLoc, litShader.aNormLoc, litShader.aColorLoc)
    }

    private fun drawCurvedFacePatch(
        patch: CurvedFacePatch,
        texId: Int,
        x: Float,
        y: Float,
        z: Float,
        rotYDeg: Float,
        scale: Float,
        alpha: Float,
    ) {
        useProgram(texShader.programId)
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (rotYDeg != 0f) Matrix.rotateM(modelMatrix, 0, rotYDeg, 0f, 1f, 0f)
        if (scale != 1f) Matrix.scaleM(modelMatrix, 0, scale, scale, scale)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(texShader.uMvpLoc, 1, false, mvpMatrix, 0)
        GLES20.glUniform1f(texShader.uAlphaLoc, alpha)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, texId)
        GLES20.glUniform1i(texShader.uTexLoc, 0)
        patch.draw(texShader.aPosLoc, texShader.aUvLoc)
    }

    private fun drawAnimatedWater(
        mesh: WaterUvMesh,
        time: Float,
        shallowColor: Color,
        deepColor: Color,
        fogR: Float,
        fogG: Float,
        fogB: Float,
        fogDensity: Float,
        cloudAmt: Float,
    ) {
        GLES20.glDepthMask(false)
        useProgram(waterShader.programId)
        GLES20.glUniformMatrix4fv(waterShader.uMvpLoc, 1, false, vpMatrix, 0)
        GLES20.glUniform1f(waterShader.uTimeLoc, time)
        GLES20.glUniform3f(waterShader.uShallowColorLoc, shallowColor.red, shallowColor.green, shallowColor.blue)
        GLES20.glUniform3f(waterShader.uDeepColorLoc, deepColor.red, deepColor.green, deepColor.blue)
        GLES20.glUniform3f(waterShader.uFogColorLoc, fogR, fogG, fogB)
        GLES20.glUniform3f(waterShader.uDayTintLoc, todDayTint[0], todDayTint[1], todDayTint[2])
        GLES20.glUniform1f(waterShader.uFogDensityLoc, fogDensity)
        GLES20.glUniform1f(waterShader.uCloudShadowLoc, cloudAmt)
        GLES20.glUniform1f(waterShader.uCloudScaleLoc, activeCloudScale)
        GLES20.glUniform1f(waterShader.uCloudSpeedLoc, activeCloudSpeed)
        mesh.draw(waterShader.aPosLoc, waterShader.aUvLoc)
        GLES20.glDepthMask(true)
    }

    private fun beginGlassPass(fogR: Float, fogG: Float, fogB: Float, fogDensity: Float) {
        GLES20.glEnable(GLES20.GL_BLEND)
        GLES20.glBlendFunc(GLES20.GL_SRC_ALPHA, GLES20.GL_ONE_MINUS_SRC_ALPHA)
        GLES20.glDepthMask(false)
        useProgram(glassShader.programId)
        GLES20.glUniform3f(glassShader.uSunDirLoc, todSunDir[0], todSunDir[1], todSunDir[2])
        GLES20.glUniform3f(glassShader.uSunColorLoc, todSunColor[0], todSunColor[1], todSunColor[2])
        GLES20.glUniform3f(glassShader.uSkyHemiLoc, todSkyHemi[0], todSkyHemi[1], todSkyHemi[2])
        GLES20.glUniform3f(glassShader.uFogColorLoc, fogR, fogG, fogB)
        GLES20.glUniform3f(glassShader.uDayTintLoc, todDayTint[0], todDayTint[1], todDayTint[2])
        GLES20.glUniform1f(glassShader.uFogDensityLoc, fogDensity)
        GLES20.glUniform3f(glassShader.uViewDirLoc, activeViewDirX, activeViewDirY, activeViewDirZ)
        GLES20.glUniform1f(glassShader.uOpacityScaleLoc, activeGlassOpacity)
    }

    private fun drawGlassMesh(
        mesh: ColorMesh,
        x: Float,
        y: Float,
        z: Float,
        rotYDeg: Float = 0f,
        scale: Float = 1f,
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (rotYDeg != 0f) Matrix.rotateM(modelMatrix, 0, rotYDeg, 0f, 1f, 0f)
        if (scale != 1f) Matrix.scaleM(modelMatrix, 0, scale, scale, scale)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(glassShader.uModelLoc, 1, false, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(glassShader.uMvpLoc, 1, false, mvpMatrix, 0)
        mesh.draw(glassShader.aPosLoc, glassShader.aNormLoc, glassShader.aColorLoc)
    }

    private fun endGlassPass() {
        GLES20.glDepthMask(true)
        if (glassShader.aPosLoc >= 0) GLES20.glDisableVertexAttribArray(glassShader.aPosLoc)
        if (glassShader.aNormLoc >= 0) GLES20.glDisableVertexAttribArray(glassShader.aNormLoc)
        if (glassShader.aColorLoc >= 0) GLES20.glDisableVertexAttribArray(glassShader.aColorLoc)
    }

    private fun beginTexturedShadows(initialTexId: Int) {
        GLES20.glDepthMask(false)
        GLES20.glEnable(GLES20.GL_POLYGON_OFFSET_FILL)
        GLES20.glPolygonOffset(-1.5f, -3.0f)
        useProgram(texShader.programId)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, initialTexId)
        GLES20.glUniform1i(texShader.uTexLoc, 0)
        shadowQuad.bindAttribs(texShader.aPosLoc, texShader.aUvLoc)
    }

    private fun drawBatchedTexturedShadow(
        x: Float,
        z: Float,
        scaleX: Float,
        scaleZ: Float,
        alpha: Float = 0.80f,
        yOffset: Float = 0.068f,
        rotYDeg: Float = 0f,
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, yOffset, z)
        if (rotYDeg != 0f) Matrix.rotateM(modelMatrix, 0, rotYDeg, 0f, 1f, 0f)
        Matrix.scaleM(modelMatrix, 0, scaleX, 1f, scaleZ)
        Matrix.multiplyMM(mvpMatrix, 0, vpMatrix, 0, modelMatrix, 0)

        GLES20.glUniformMatrix4fv(texShader.uMvpLoc, 1, false, mvpMatrix, 0)
        GLES20.glUniform1f(texShader.uAlphaLoc, alpha)
        shadowQuad.drawBoundOnly()
    }

    private fun endTexturedShadows() {
        shadowQuad.unbindAttribs()
        if (texShader.aPosLoc >= 0) GLES20.glDisableVertexAttribArray(texShader.aPosLoc)
        if (texShader.aUvLoc >= 0) GLES20.glDisableVertexAttribArray(texShader.aUvLoc)
        GLES20.glDisable(GLES20.GL_POLYGON_OFFSET_FILL)
        GLES20.glDepthMask(true)
    }

    private fun beginPlanarShadows() {
        GLES20.glDepthMask(false)
        GLES20.glEnable(GLES20.GL_POLYGON_OFFSET_FILL)
        GLES20.glPolygonOffset(-1.5f, -3.0f)
        useProgram(planarShadowShader.programId)
        GLES20.glUniformMatrix4fv(planarShadowShader.uVpLoc, 1, false, vpMatrix, 0)
        GLES20.glUniform2f(planarShadowShader.uShadowSlantLoc, shadowSlantX, shadowSlantZ)
        GLES20.glUniform2f(planarShadowShader.uShadowDirNormLoc, shadowDirX, shadowDirZ)
        GLES20.glUniform3f(planarShadowShader.uShadowColorLoc, shadowTintR, shadowTintG, shadowTintB)
    }

    private fun drawPlanarShadowMesh(
        mesh: ColorMesh,
        x: Float,
        groundY: Float,
        z: Float,
        rotYDeg: Float,
        scaleX: Float,
        scaleZ: Float,
        hoverOffset: Float,
        alpha: Float,
        heightScale: Float = 1f,
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, 0f, z)
        if (rotYDeg != 0f) Matrix.rotateM(modelMatrix, 0, rotYDeg, 0f, 1f, 0f)
        if (scaleX != 1f || scaleZ != 1f) Matrix.scaleM(modelMatrix, 0, scaleX, 1f, scaleZ)

        GLES20.glUniformMatrix4fv(planarShadowShader.uModelLoc, 1, false, modelMatrix, 0)
        GLES20.glUniform1f(planarShadowShader.uGroundYLoc, groundY)
        GLES20.glUniform1f(planarShadowShader.uHoverOffsetLoc, hoverOffset)
        GLES20.glUniform1f(planarShadowShader.uHeightScaleLoc, heightScale)
        GLES20.glUniform1f(planarShadowShader.uShadowAlphaLoc, alpha)
        mesh.draw(planarShadowShader.aPosLoc, planarShadowShader.aNormLoc, planarShadowShader.aColorLoc)
    }

    private fun endPlanarShadows() {
        if (planarShadowShader.aPosLoc >= 0) GLES20.glDisableVertexAttribArray(planarShadowShader.aPosLoc)
        if (planarShadowShader.aNormLoc >= 0) GLES20.glDisableVertexAttribArray(planarShadowShader.aNormLoc)
        if (planarShadowShader.aColorLoc >= 0) GLES20.glDisableVertexAttribArray(planarShadowShader.aColorLoc)
        GLES20.glDisable(GLES20.GL_POLYGON_OFFSET_FILL)
        GLES20.glDepthMask(true)
    }

    private fun renderShadowMapPass(state: GameUiState, world: BarangayWorld, t: Float) {
        val sx = todSunDir[0]
        val sy = todSunDir[1].coerceAtLeast(0.45f)
        val sz = todSunDir[2]
        val len = sqrt(sx * sx + sy * sy + sz * sz).coerceAtLeast(1e-4f)
        val lx = sx / len
        val ly = sy / len
        val lz = sz / len

        val cx = state.camX
        val cz = state.camZ
        Matrix.orthoM(lightProjMatrix, 0, -21f, 21f, -19f, 19f, 2f, 56f)
        Matrix.setLookAtM(
            lightViewMatrix, 0,
            cx + lx * 26f, ly * 26f, cz + lz * 26f,
            cx, 0f, cz,
            0f, 1f, 0f,
        )
        Matrix.multiplyMM(lightVpMatrix, 0, lightProjMatrix, 0, lightViewMatrix, 0)

        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, shadowFbo)
        GLES20.glViewport(0, 0, SHADOW_MAP_SIZE, SHADOW_MAP_SIZE)
        GLES20.glDisable(GLES20.GL_BLEND)
        GLES20.glEnable(GLES20.GL_DEPTH_TEST)
        GLES20.glDepthMask(true)
        GLES20.glClearColor(1f, 1f, 1f, 1f)
        GLES20.glClear(GLES20.GL_COLOR_BUFFER_BIT or GLES20.GL_DEPTH_BUFFER_BIT)
        GLES20.glEnable(GLES20.GL_POLYGON_OFFSET_FILL)
        GLES20.glPolygonOffset(2.0f, 4.0f)

        useProgram(shadowMapShader.programId)

        // Static world chunks (buildings, trees, poles, arches — skip flat ground terrainMesh to prevent acne)
        val sw = staticWorld
        if (sw != null) {
            val chunks = sw.chunks
            for (i in 0 until chunks.size) {
                val ch = chunks[i]
                if (abs(ch.centerX - cx) <= ch.halfExtentX + 24f &&
                    abs(ch.centerZ - cz) <= ch.halfExtentZ + 22f
                ) {
                    drawDepthMesh(ch.mesh, 0f, 0f, 0f)
                }
            }
            val props = sw.smallProps
            for (i in 0 until props.size) {
                val prop = props[i]
                val dx = prop.x - cx
                val dz = prop.z - cz
                if (dx * dx + dz * dz <= 22f * 22f) {
                    drawDepthMesh(prop.mesh, prop.x, 0f, prop.z, scale = prop.scale)
                }
            }
        }

        // Player house & modular yard postes/fences
        val ph = state.playerHouse
        val hdx = ph.x - cx
        val hdz = ph.z - cz
        if (hdx * hdx + hdz * hdz <= 26f * 26f) {
            val editLift = if (ph.editMode) 0.14f + sin(t * 5f) * 0.05f else 0f
            playerYardMesh?.let { drawDepthMesh(it, ph.x, editLift, ph.z, rotYDeg = ph.yawDeg) }
            playerHouseMesh?.let { drawDepthMesh(it, ph.x, editLift, ph.z, rotYDeg = ph.yawDeg) }
        }

        // Banderita poles & flags
        banderitasMesh?.let { drawDepthMesh(it, 0f, 0f, 0f) }

        // Parked Jeepneys
        val parkedJeeps = world.parkedJeeps
        for (i in 0 until parkedJeeps.size) {
            val j = parkedJeeps[i]
            val dx = j.x - cx
            val dz = j.z - cz
            if (dx * dx + dz * dz <= 24f * 24f) {
                jeepMeshes[j.key]?.let { jm ->
                    drawDepthMesh(jm.body, j.x, 0.13f, j.z, rotYDeg = 0f, scale = 0.92f)
                }
            }
        }

        // Moving highway vehicles
        val vehicles = state.vehicles
        for (i in 0 until vehicles.size) {
            val v = vehicles[i]
            val dx = v.x - cx
            val dz = v.z - cz
            if (dx * dx + dz * dz <= 24f * 24f) {
                val rotY = if (v.speed >= 0) 0f else 180f
                val bounce = abs(sin(t * 14f + v.id)) * 0.05f
                if (v.isTricycle) {
                    tricycleMesh?.let { drawDepthMesh(it.body, v.x, 0.13f + bounce, v.z, rotYDeg = rotY, scale = 0.92f) }
                } else {
                    trafficJeepMesh?.let { drawDepthMesh(it.body, v.x, 0.13f + bounce, v.z, rotYDeg = rotY, scale = 0.88f) }
                }
            }
        }

        // Mangoes & trash
        val items = world.items
        for (i in 0 until items.size) {
            val it = items[i]
            if (!it.active) continue
            val dx = it.x - cx
            val dz = it.z - cz
            if (dx * dx + dz * dz > 22f * 22f) continue
            when (it.kind) {
                ItemKind.MANGO -> {
                    val bob = sin(t * 3.8f + it.x) * 0.14f
                    mangoMesh?.let { m -> drawDepthMesh(m, it.x, bob, it.z, rotYDeg = (t * 45f) % 360f) }
                }
                ItemKind.TRASH -> {
                    trashMesh?.let { tr -> drawDepthMesh(tr, it.x, 0f, it.z, rotYDeg = (it.x * 37f) % 360f) }
                }
                ItemKind.FISH_SPOT -> {}
            }
        }

        // NPCs
        val npcs = world.npcs
        val px = state.playerX
        val pz = state.playerZ
        for (i in 0 until npcs.size) {
            val npc = npcs[i]
            if (npc.hidden) continue
            val dx = npc.x - cx
            val dz = npc.z - cz
            if (dx * dx + dz * dz > 22f * 22f) continue
            val rig = npcRigs[npc.id] ?: continue
            val hop = if (npc.hopTimer > 0f) abs(sin(npc.hopTimer * 14f)) * 0.65f else 0f
            val shake = if (npc.shakeTimer > 0f) sin(npc.shakeTimer * 32f) * 0.14f else 0f
            val yaw = Math.toDegrees(atan2((px - npc.x).toDouble(), (pz - npc.z).toDouble())).toFloat()
            drawChibiDepth(rig, npc.x + shake, hop, npc.z, yaw, 1.0f, 0f, false)
        }

        // Player
        playerRig?.let { rig ->
            var playerOnBridge = false
            val buildings = world.buildings
            for (i in 0 until buildings.size) {
                val b = buildings[i]
                if (b.kind == BuildingKind.WOODEN_BRIDGE &&
                    abs(px - b.x) <= WorldBuilder.BRIDGE_HALF_WIDTH * b.scale &&
                    abs(pz - b.z) <= 5.4f * b.scale
                ) {
                    playerOnBridge = true
                    break
                }
            }
            val groundY = if (playerOnBridge) 0.39f else 0f
            val hop = if (state.playerHopTimer > 0f) abs(sin(state.playerHopTimer * 12f)) * 0.72f else 0f
            val yaw = Math.toDegrees(state.playerFacing.toDouble()).toFloat()
            drawChibiDepth(rig, px, groundY + hop, pz, yaw, 1.0f, state.playerWalkCycle, state.playerMoving)
        }

        if (shadowMapShader.aPosLoc >= 0) GLES20.glDisableVertexAttribArray(shadowMapShader.aPosLoc)
        GLES20.glDisable(GLES20.GL_POLYGON_OFFSET_FILL)
        GLES20.glEnable(GLES20.GL_BLEND)
    }

    private fun drawDepthMesh(
        mesh: ColorMesh,
        x: Float,
        y: Float,
        z: Float,
        rotYDeg: Float = 0f,
        scale: Float = 1f,
        rotXDeg: Float = 0f,
    ) {
        Matrix.setIdentityM(modelMatrix, 0)
        Matrix.translateM(modelMatrix, 0, x, y, z)
        if (rotYDeg != 0f) Matrix.rotateM(modelMatrix, 0, rotYDeg, 0f, 1f, 0f)
        if (rotXDeg != 0f) Matrix.rotateM(modelMatrix, 0, rotXDeg, 1f, 0f, 0f)
        if (scale != 1f) Matrix.scaleM(modelMatrix, 0, scale, scale, scale)
        Matrix.multiplyMM(shadowMvpMatrix, 0, lightVpMatrix, 0, modelMatrix, 0)
        GLES20.glUniformMatrix4fv(shadowMapShader.uLightMvpLoc, 1, false, shadowMvpMatrix, 0)
        mesh.drawPositionOnly(shadowMapShader.aPosLoc)
    }

    private fun drawChibiDepth(
        rig: ChibiRig3D,
        x: Float,
        y: Float,
        z: Float,
        rotYDeg: Float,
        scale: Float,
        walkCycle: Float,
        isMoving: Boolean,
    ) {
        val bob = if (isMoving) abs(sin(walkCycle)) * 0.12f * scale else 0f
        val swingDeg = if (isMoving) sin(walkCycle) * 32f else 0f
        val baseY = y + 0.36f * scale + bob
        drawDepthMesh(rig.torso, x, baseY, z, rotYDeg, scale)
        val rad = Math.toRadians(rotYDeg.toDouble())
        val cosR = cos(rad).toFloat()
        val sinR = sin(rad).toFloat()
        val shoulderX = 0.44f * scale
        val hipX = 0.18f * scale
        drawDepthMesh(rig.leftArm, x - cosR * shoulderX, baseY + 0.78f * scale, z + sinR * shoulderX, rotYDeg, scale, rotXDeg = -swingDeg)
        drawDepthMesh(rig.rightArm, x + cosR * shoulderX, baseY + 0.78f * scale, z - sinR * shoulderX, rotYDeg, scale, rotXDeg = swingDeg)
        drawDepthMesh(rig.leftLeg, x - cosR * hipX, baseY + 0.02f * scale, z + sinR * hipX, rotYDeg, scale, rotXDeg = swingDeg)
        drawDepthMesh(rig.rightLeg, x + cosR * hipX, baseY + 0.02f * scale, z - sinR * hipX, rotYDeg, scale, rotXDeg = -swingDeg)
        drawDepthMesh(rig.head, x, baseY + 1.38f * scale, z, rotYDeg, scale)
    }

    fun screenToGround(sx: Float, sy: Float): Pair<Float, Float>? =
        Math3D.unprojectToGround(sx, sy, lastVpMatrix, viewportW, viewportH, 0f)
}
