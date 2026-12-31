package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.HomeWork
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.game.GamePhase
import com.example.game.GameUiState
import com.example.game.GameViewModel
import com.example.game.TownSpokeKey
import com.example.ui.CatchRevealCard
import com.example.ui.CharacterCreatorCard
import com.example.ui.DialogueCard
import com.example.ui.DioramaWorld
import com.example.ui.FishJournalModal
import com.example.ui.FishingHudCard
import com.example.ui.GraphicsSettingsModal
import com.example.ui.HouseEditBar
import com.example.ui.HouseManageCard
import com.example.ui.InteractActionButton
import com.example.ui.IntroTitlePill
import com.example.ui.InventoryCard
import com.example.ui.MinimapGlobe
import com.example.ui.PhoneHudButton
import com.example.ui.PhoneOverlay
import com.example.ui.StarterQuestCard
import com.example.ui.ToastPill
import com.example.ui.TopActionButtons
import com.example.ui.TopStatusHud
import com.example.ui.theme.FredokaFontFamily
import com.example.ui.theme.IslaBayanihanTheme
import com.example.ui.theme.IslaColors

class MainActivity : ComponentActivity() {
    private val viewModel: GameViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            IslaBayanihanTheme {
                val state by viewModel.uiState.collectAsStateWithLifecycle()
                IslaBayanihanApp(
                    state = state,
                    viewModel = viewModel,
                )
            }
        }
    }
}

@Composable
private fun IslaBayanihanApp(
    state: GameUiState,
    viewModel: GameViewModel,
) {
    var liveFps by remember { mutableIntStateOf(60) }
    var liveScalePct by remember { mutableIntStateOf(100) }

    // Handle Android back button gracefully inside modals/sub-screens
    BackHandler(
        enabled = state.phone.isOpen ||
            state.showGraphicsPanel ||
            state.showJournal ||
            state.showHousePanel ||
            state.playerHouse.editMode ||
            state.fishing != null ||
            state.catchReveal != null ||
            state.phase == GamePhase.CREATOR ||
            state.phase == GamePhase.TOWN_SPOKE ||
            state.phase == GamePhase.TOWN_PLAZA
    ) {
        when {
            state.phone.isOpen -> viewModel.closePhone()
            state.showGraphicsPanel -> viewModel.toggleGraphicsPanel(false)
            state.showJournal -> viewModel.toggleJournal(false)
            state.playerHouse.editMode -> viewModel.cancelHouseEditMode()
            state.showHousePanel -> viewModel.toggleHousePanel(false)
            state.catchReveal != null -> viewModel.closeCatchReveal()
            state.fishing != null -> viewModel.cancelFishing()
            state.phase == GamePhase.TOWN_SPOKE -> viewModel.exitTownSpoke()
            state.phase == GamePhase.TOWN_PLAZA -> viewModel.exitTownPlaza()
            state.phase == GamePhase.CREATOR -> viewModel.startIntroDialogue()
        }
    }

    val veilAlpha by animateFloatAsState(
        targetValue = state.transitionAlpha,
        animationSpec = tween(durationMillis = 360),
        label = "veil",
    )

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 900.dp
        val isNarrow = maxWidth < 580.dp
        val isShort = maxHeight < 400.dp
        val tightHud = isNarrow || isShort
        val stackStatus = !isWide || isShort
        val compact = maxWidth < 680.dp
        val globeSize = when {
            tightHud -> 58.dp
            isWide -> 78.dp
            else -> 68.dp
        }
        val topBtnSize = if (tightHud) 32.dp else 36.dp
        val actBtnSize = if (tightHud) 50.dp else 56.dp

        // Full-bleed live OpenGL ES 3D miniature diorama
        DioramaWorld(
            state = state,
            onTapWorld = viewModel::walkToWorldPoint,
            onJoystickMove = viewModel::setJoystick,
            onOrbitCamera = viewModel::rotateCamera,
            onRotateCreator = viewModel::rotateCreator,
            onGraphicsMetrics = { fps, scalePct ->
                liveFps = fps
                liveScalePct = scalePct
            },
            renderStateProvider = { viewModel.liveRenderState },
            modifier = Modifier.fillMaxSize(),
        )

        // Safe-area HUD container
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = if (tightHud) 6.dp else 10.dp, vertical = 4.dp),
        ) {
            if (state.phase == GamePhase.INTRO || state.phase == GamePhase.CREATOR) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IntroTitlePill()
                    TopActionButtons(
                        muted = state.muted,
                        graphicsQuality = state.graphicsQuality,
                        fxaaEnabled = state.fxaaEnabled,
                        autoResolutionEnabled = state.autoResolutionEnabled,
                        resolutionScalePct = state.resolutionScalePct,
                        onToggleMute = viewModel::toggleMute,
                        onSelectGraphics = viewModel::setGraphicsQuality,
                        onOpenGraphicsSettings = { viewModel.toggleGraphicsPanel(true) },
                        onOpenJournal = { viewModel.toggleJournal(true) },
                        onReset = viewModel::resetProgress,
                        buttonDiameter = topBtnSize,
                    )
                }
            } else if (state.phase == GamePhase.PLAY) {
                // Smart non-overlapping Top HUD adapting gracefully across compact phones, landscape phones & tablets
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    // Top Left Inventory Pill + Collapsible Starter Quest Chip
                    Column(
                        horizontalAlignment = Alignment.Start,
                    ) {
                        InventoryCard(
                            state = state,
                            showLabels = false,
                            horizontal = !isNarrow,
                            tight = tightHud,
                        )
                        if (!state.isVisitor && state.onboarding.questActive && !state.onboarding.questDone) {
                            Spacer(Modifier.height(if (tightHud) 4.dp else 5.dp))
                            StarterQuestCard(
                                ob = state.onboarding,
                                mangoes = state.mangoes,
                                fishCount = state.fishCount,
                                trashCleaned = state.trashCleaned,
                                onToggleCollapse = viewModel::toggleQuestCollapsed,
                                tight = tightHud,
                            )
                        }
                    }

                    // Top Center Status & Bayanihan Meter (flexibly fills available center lane without overlapping wings)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = if (tightHud) 4.dp else 8.dp),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        TopStatusHud(
                            state = state,
                            stackVertically = stackStatus,
                            tight = tightHud,
                        )
                    }

                    // Top Right Journal + 3-Dot Overflow Menu + Orbiting Mini-Planet Globe
                    Column(
                        horizontalAlignment = Alignment.End,
                    ) {
                        TopActionButtons(
                            muted = state.muted,
                            graphicsQuality = state.graphicsQuality,
                            fxaaEnabled = state.fxaaEnabled,
                            autoResolutionEnabled = state.autoResolutionEnabled,
                            resolutionScalePct = state.resolutionScalePct,
                            onToggleMute = viewModel::toggleMute,
                            onSelectGraphics = viewModel::setGraphicsQuality,
                            onOpenGraphicsSettings = { viewModel.toggleGraphicsPanel(true) },
                            onOpenJournal = { viewModel.toggleJournal(true) },
                            onReset = viewModel::resetProgress,
                            buttonDiameter = topBtnSize,
                        )
                        Spacer(Modifier.height(if (tightHud) 1.dp else 2.dp))
                        MinimapGlobe(
                            world = state.world,
                            playerX = state.playerX,
                            playerZ = state.playerZ,
                            playerHouse = state.playerHouse,
                            waypoint = state.waypoint,
                            elapsed = state.elapsedTime,
                            globeSize = globeSize,
                            modifier = Modifier.padding(end = 4.dp),
                        )
                    }
                }

                // Floating Toast Pill positioned cleanly below the adaptive Top Status HUD
                ToastPill(
                    message = state.toastMessage,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = if (stackStatus) (if (tightHud) 68.dp else 76.dp) else 44.dp),
                )

                // Virtual Touch Controls & Pocket-Ring Phone Icon (hidden during dialogues/phone/modals/house panel/edit mode/cutscene)
                val cutsceneActive = state.onboarding.morningCutsceneStep in setOf("walking_out", "shout", "miguel_approach") ||
                    state.onboarding.phoneGiftCutsceneStep == "call_back"
                val hudControlsAllowed = state.dialogue == null && !state.phone.isOpen && state.catchReveal == null && !state.showJournal && !state.showHousePanel && !state.showGraphicsPanel && !state.playerHouse.editMode && !cutsceneActive
                if (hudControlsAllowed && state.phone.iconVisible) {
                    PhoneHudButton(
                        callState = state.phone.callState,
                        unreadCount = state.phone.totalUnread,
                        ringAlertVisible = state.phone.ringAlertVisible,
                        unlockCalloutVisible = state.phone.unlockCalloutVisible,
                        onClick = { viewModel.openPhone() },
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 8.dp, bottom = actBtnSize + 18.dp),
                    )
                }
                if (hudControlsAllowed) {
                    InteractActionButton(
                        ready = state.interactTarget != null,
                        isFishing = state.fishing != null,
                        onClick = viewModel::triggerPrimaryAction,
                        buttonSize = actBtnSize,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 6.dp, bottom = 6.dp),
                    )
                }

                // Minimalist Fishing Challenge HUD
                state.fishing?.let { fishing ->
                    FishingHudCard(
                        fishing = fishing,
                        onAction = viewModel::handleFishingAction,
                        onCancel = viewModel::cancelFishing,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .padding(bottom = 14.dp),
                    )
                }
            } else if (state.phase == GamePhase.HOUSE_INTERIOR) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IntroTitlePill()
                    TopActionButtons(
                        muted = state.muted,
                        graphicsQuality = state.graphicsQuality,
                        fxaaEnabled = state.fxaaEnabled,
                        autoResolutionEnabled = state.autoResolutionEnabled,
                        resolutionScalePct = state.resolutionScalePct,
                        onToggleMute = viewModel::toggleMute,
                        onSelectGraphics = viewModel::setGraphicsQuality,
                        onOpenGraphicsSettings = { viewModel.toggleGraphicsPanel(true) },
                        onOpenJournal = { viewModel.toggleJournal(true) },
                        onReset = viewModel::resetProgress,
                        buttonDiameter = topBtnSize,
                    )
                }

                ToastPill(
                    message = state.toastMessage,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 48.dp),
                )

                if (state.dialogue == null && !state.phone.isOpen && state.catchReveal == null && !state.showJournal && !state.showHousePanel && !state.showGraphicsPanel) {
                    if (state.phone.iconVisible) {
                        PhoneHudButton(
                            callState = state.phone.callState,
                            unreadCount = state.phone.totalUnread,
                            ringAlertVisible = state.phone.ringAlertVisible,
                            unlockCalloutVisible = state.phone.unlockCalloutVisible,
                            onClick = { viewModel.openPhone() },
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 8.dp, bottom = actBtnSize + 18.dp),
                        )
                    }
                    InteractActionButton(
                        ready = state.interactTarget != null,
                        isFishing = false,
                        onClick = viewModel::triggerPrimaryAction,
                        buttonSize = actBtnSize,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 6.dp, bottom = 6.dp),
                    )
                }
            } else if (state.phase == GamePhase.TOWN_PLAZA) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = Color.White.copy(alpha = 0.92f),
                        shadowElevation = 4.dp,
                        modifier = Modifier.border(1.dp, Color(0xFFE0C8AE), RoundedCornerShape(999.dp)),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Storefront,
                                contentDescription = "Town Plaza",
                                tint = Color(0xFFE07A5F),
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Column {
                                Text(
                                    text = "Town Plaza · Bayan",
                                    fontFamily = FredokaFontFamily,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = IslaColors.TextPrimary,
                                    lineHeight = 13.sp,
                                )
                                Text(
                                    text = "Commercial Zone Only",
                                    fontFamily = FredokaFontFamily,
                                    fontSize = 8.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = Color(0xFF9C6644),
                                    lineHeight = 9.5.sp,
                                )
                            }
                        }
                    }

                    TopActionButtons(
                        muted = state.muted,
                        graphicsQuality = state.graphicsQuality,
                        fxaaEnabled = state.fxaaEnabled,
                        autoResolutionEnabled = state.autoResolutionEnabled,
                        resolutionScalePct = state.resolutionScalePct,
                        onToggleMute = viewModel::toggleMute,
                        onSelectGraphics = viewModel::setGraphicsQuality,
                        onOpenGraphicsSettings = { viewModel.toggleGraphicsPanel(true) },
                        onOpenJournal = { viewModel.toggleJournal(true) },
                        onReset = viewModel::resetProgress,
                        buttonDiameter = topBtnSize,
                    )
                }

                ToastPill(
                    message = state.toastMessage,
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .padding(top = 52.dp),
                )

                if (state.dialogue == null && !state.phone.isOpen && state.catchReveal == null && !state.showJournal && !state.showHousePanel && !state.showGraphicsPanel) {
                    // Quick commercial-zone build check + Paradahan return shortcut
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(top = 52.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .shadow(3.dp, RoundedCornerShape(999.dp))
                                .background(Color.White.copy(alpha = 0.90f), RoundedCornerShape(999.dp))
                                .border(1.dp, Color(0xFFE0C8AE), RoundedCornerShape(999.dp))
                                .clickable { viewModel.exitTownPlaza() }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("plaza_return_button")
                                .semantics { contentDescription = "Balik sa Paradahan" },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = null,
                                tint = IslaColors.TextPrimary,
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Paradahan",
                                fontFamily = FredokaFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = IslaColors.TextPrimary,
                            )
                        }
                        Row(
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .shadow(3.dp, RoundedCornerShape(999.dp))
                                .background(Color(0xFFFFF5EE), RoundedCornerShape(999.dp))
                                .border(1.dp, Color(0xFFE0A48F), RoundedCornerShape(999.dp))
                                .clickable { viewModel.tryBuildHouseInPlaza() }
                                .padding(horizontal = 10.dp, vertical = 6.dp)
                                .testTag("plaza_build_house_button")
                                .semantics { contentDescription = "Subukan magtayo ng bahay" },
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.HomeWork,
                                contentDescription = null,
                                tint = Color(0xFFB55D43),
                                modifier = Modifier.size(14.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(
                                text = "Tayo Bahay",
                                fontFamily = FredokaFontFamily,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color(0xFF964A34),
                            )
                        }
                    }

                    if (state.phone.iconVisible) {
                        PhoneHudButton(
                            callState = state.phone.callState,
                            unreadCount = state.phone.totalUnread,
                            ringAlertVisible = state.phone.ringAlertVisible,
                            unlockCalloutVisible = state.phone.unlockCalloutVisible,
                            onClick = { viewModel.openPhone() },
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(end = 8.dp, bottom = actBtnSize + 18.dp),
                        )
                    }
                    InteractActionButton(
                        ready = state.interactTarget != null,
                        isFishing = false,
                        onClick = viewModel::triggerPrimaryAction,
                        buttonSize = actBtnSize,
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 6.dp, bottom = 6.dp),
                    )
                }
            } else if (state.phase == GamePhase.TOWN_SPOKE) {
                val spoke = state.activeTownSpoke ?: TownSpokeKey.MALL
                val accent = Color(spoke.accentHex)
                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.Center,
                ) {
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        color = Color(0xFFFFFBF4),
                        shadowElevation = 10.dp,
                        modifier = Modifier
                            .widthIn(max = 420.dp)
                            .padding(horizontal = 16.dp)
                            .border(2.dp, accent.copy(alpha = 0.55f), RoundedCornerShape(24.dp)),
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 24.dp, vertical = 22.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = accent.copy(alpha = 0.16f),
                            ) {
                                Text(
                                    text = spoke.gateLabel,
                                    fontFamily = FredokaFontFamily,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = accent,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                                )
                            }
                            Spacer(Modifier.height(12.dp))
                            Icon(
                                imageVector = Icons.Outlined.Storefront,
                                contentDescription = spoke.title,
                                tint = accent,
                                modifier = Modifier.size(40.dp),
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = spoke.statusText,
                                fontFamily = FredokaFontFamily,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = IslaColors.TextPrimary,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = spoke.subtitle,
                                fontFamily = FredokaFontFamily,
                                fontSize = 11.5.sp,
                                color = IslaColors.TextMuted,
                                textAlign = TextAlign.Center,
                            )
                            Spacer(Modifier.height(18.dp))
                            Button(
                                onClick = viewModel::exitTownSpoke,
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = accent),
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("spoke_back_to_plaza_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp),
                                )
                                Spacer(Modifier.width(6.dp))
                                Text(
                                    text = "Balik sa Plaza",
                                    fontFamily = FredokaFontFamily,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                }
            }

            // Character Creator Overlay (docked cleanly below top-right buttons in landscape)
            AnimatedVisibility(
                visible = state.phase == GamePhase.CREATOR,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(if (compact) Alignment.BottomCenter else Alignment.CenterEnd)
                    .padding(
                        top = if (compact) 0.dp else 44.dp,
                        bottom = 2.dp,
                        end = if (compact) 0.dp else 8.dp,
                    ),
            ) {
                CharacterCreatorCard(
                    state = state,
                    onNameChange = viewModel::updatePlayerName,
                    onGenderChange = viewModel::setPlayerGender,
                    onPresetSelect = viewModel::selectPreset,
                    onRotate = viewModel::rotateCreator,
                    onBack = viewModel::startIntroDialogue,
                    onConfirm = viewModel::confirmCharacterCreator,
                )
            }

            // Minimalist Curved White Dialogue Card
            AnimatedVisibility(
                visible = state.dialogue != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp),
            ) {
                state.dialogue?.let { dlg ->
                    DialogueCard(dialogue = dlg, landscape = !compact)
                }
            }

            // Catch Reveal Popup Card
            AnimatedVisibility(
                visible = state.catchReveal != null,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(bottom = 8.dp),
            ) {
                state.catchReveal?.let { caught ->
                    CatchRevealCard(
                        caught = caught,
                        onDismiss = viewModel::closeCatchReveal,
                    )
                }
            }

            // Upgradeable Concrete Player House & Yard Modal
            if (state.showHousePanel) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x380F172A)),
                    contentAlignment = Alignment.Center,
                ) {
                    HouseManageCard(
                        house = state.playerHouse,
                        coins = state.coins,
                        bayanihan = state.bayanihan,
                        onUpgrade = viewModel::upgradePlayerHouse,
                        onCyclePoste = viewModel::cycleYardPoste,
                        onCycleHarang = viewModel::cycleYardHarang,
                        onCycleHalaman = viewModel::cycleYardHalaman,
                        onEnterEditMode = viewModel::enterHouseEditMode,
                        onClose = { viewModel.toggleHousePanel(false) },
                        onEnterHouse = {
                            viewModel.toggleHousePanel(false)
                            viewModel.enterHouseInterior()
                        },
                    )
                }
            }

            // Edit Placement Mode slim bottom snap-to-grid toolbar
            if (state.playerHouse.editMode) {
                HouseEditBar(
                    house = state.playerHouse,
                    onNudge = viewModel::nudgeHouse,
                    onRotate = viewModel::rotateHouse,
                    onSave = viewModel::saveHousePlacement,
                    onCancel = viewModel::cancelHouseEditMode,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 8.dp),
                )
            }

            // Fish Journal Modal Overlay
            if (state.showJournal) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x440F172A)),
                    contentAlignment = Alignment.Center,
                ) {
                    FishJournalModal(
                        discoveredIds = state.discoveredFishIds,
                        fishBagCount = state.fishCount,
                        onClose = { viewModel.toggleJournal(false) },
                    )
                }
            }

            // Graphics Settings Modal Overlay (FXAA + Dynamic Resolution Scaling + Live FPS)
            if (state.showGraphicsPanel) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x440F172A)),
                    contentAlignment = Alignment.Center,
                ) {
                    GraphicsSettingsModal(
                        graphicsQuality = state.graphicsQuality,
                        autoResolutionEnabled = state.autoResolutionEnabled,
                        resolutionScalePct = state.resolutionScalePct,
                        realtimeShadowsEnabled = state.realtimeShadowsEnabled,
                        planarShadowsEnabled = state.planarShadowsEnabled,
                        globalIlluminationEnabled = state.globalIlluminationEnabled,
                        cloudShadowsEnabled = state.cloudShadowsEnabled,
                        surfaceDetailEnabled = state.surfaceDetailEnabled,
                        characterGlossyPct = state.characterGlossyPct,
                        vehicleGlossyPct = state.vehicleGlossyPct,
                        glassOpacityPct = state.glassOpacityPct,
                        cloudShadowIntensityPct = state.cloudShadowIntensityPct,
                        cloudShadowScalePct = state.cloudShadowScalePct,
                        cloudShadowSpeedPct = state.cloudShadowSpeedPct,
                        fxaaEnabled = state.fxaaEnabled,
                        tiltShiftEnabled = state.tiltShiftEnabled,
                        liveFps = liveFps,
                        liveScalePct = liveScalePct,
                        onSelectGraphics = viewModel::setGraphicsQuality,
                        onToggleAutoResolution = viewModel::toggleAutoResolution,
                        onChangeResolutionScalePct = { pct -> viewModel.setResolutionScalePct(pct, showFeedback = false) },
                        onCommitResolutionScale = viewModel::commitResolutionScale,
                        onToggleRealtimeShadows = viewModel::toggleRealtimeShadows,
                        onTogglePlanarShadows = viewModel::togglePlanarShadows,
                        onToggleGlobalIllumination = viewModel::toggleGlobalIllumination,
                        onToggleCloudShadows = viewModel::toggleCloudShadows,
                        onToggleSurfaceDetail = viewModel::toggleSurfaceDetail,
                        onChangeCharacterGlossyPct = viewModel::setCharacterGlossyPct,
                        onChangeVehicleGlossyPct = viewModel::setVehicleGlossyPct,
                        onChangeGlassOpacityPct = viewModel::setGlassOpacityPct,
                        onChangeCloudShadowIntensityPct = viewModel::setCloudShadowIntensityPct,
                        onChangeCloudShadowScalePct = viewModel::setCloudShadowScalePct,
                        onChangeCloudShadowSpeedPct = viewModel::setCloudShadowSpeedPct,
                        onCommitAdvancedSettings = viewModel::commitAdvancedGraphicsSettings,
                        onResetAdvancedSettings = viewModel::resetAdvancedGraphicsSettings,
                        onToggleFxaa = viewModel::toggleFxaa,
                        onToggleTiltShift = viewModel::toggleTiltShift,
                        onClose = { viewModel.toggleGraphicsPanel(false) },
                    )
                }
            }

            // Nintendo / Animal Crossing-style In-Game Smartphone Overlay
            if (state.phone.isOpen) {
                PhoneOverlay(
                    state = state,
                    compact = compact,
                    onClose = viewModel::closePhone,
                    onOpenApp = viewModel::setPhoneApp,
                    onSelectNotesTab = viewModel::setNotesTab,
                    onOpenThread = viewModel::openChatThread,
                    onCloseThread = viewModel::closeChatThread,
                    onAnswerCall = viewModel::answerMiguelCall,
                    onAdvanceThread = viewModel::advanceChatThread,
                    onSendBogartReply = viewModel::sendBogartMiniReply,
                    onConfirmBogartQuest = viewModel::confirmBogartQuest,
                )
            }
        }

        // Smooth warm cream scene transition veil
        if (veilAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(IslaColors.CreamVeil.copy(alpha = veilAlpha)),
            )
        }
    }
}
