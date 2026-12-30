package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Phishing
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import kotlin.math.roundToInt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.CaughtFish
import com.example.game.CharacterPreset
import com.example.game.ChoiceStyle
import com.example.game.DialoguePage
import com.example.game.DialogueState
import com.example.game.FishingStage
import com.example.game.FishingState
import com.example.game.GameCatalog
import com.example.game.GameUiState
import com.example.game.GraphicsQuality
import com.example.game.OnboardingState
import com.example.game.PlayerGender
import com.example.game.ResolutionScaleMode
import com.example.ui.theme.FredokaFontFamily
import com.example.ui.theme.IslaColors
import com.example.ui.theme.JakartaFontFamily
import kotlin.math.hypot
import kotlin.math.roundToInt

@Composable
fun IntroTitlePill(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.shadow(8.dp, RoundedCornerShape(999.dp)),
        shape = RoundedCornerShape(999.dp),
        color = IslaColors.White,
    ) {
        Text(
            text = "Isla Bayanihan",
            fontFamily = FredokaFontFamily,
            fontWeight = FontWeight.Bold,
            fontSize = 18.sp,
            color = IslaColors.TextPrimary,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 10.dp),
        )
    }
}

@Composable
fun TopStatusHud(
    state: GameUiState,
    stackVertically: Boolean,
    tight: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val meterPct = state.bayanihan.coerceIn(0, 100)
    val animatedPct by animateFloatAsState(targetValue = meterPct / 100f, animationSpec = spring(), label = "meter")
    val thumbColor = when {
        state.isVisitor -> Color(0xFFD97706)
        meterPct >= 70 -> IslaColors.Bayanihan
        meterPct <= 30 -> IslaColors.Selfish
        else -> IslaColors.Gold
    }

    val brgyPill = @Composable {
        Surface(
            modifier = Modifier.shadow(4.dp, RoundedCornerShape(999.dp)),
            shape = RoundedCornerShape(999.dp),
            color = IslaColors.White.copy(alpha = 0.94f),
        ) {
            Row(
                modifier = Modifier.padding(
                    horizontal = if (tight) 8.dp else 10.dp,
                    vertical = if (tight) 3.5.dp else 4.5.dp,
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (tight) 4.dp else 5.dp),
            ) {
                Text(
                    text = if (tight) state.theme.shortLabel else state.theme.displayName,
                    fontFamily = FredokaFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = if (tight) 10.sp else 11.sp,
                    color = IslaColors.TextPrimary,
                    maxLines = 1,
                )
                if (state.isVisitor) {
                    Text("·", color = IslaColors.DotMuted, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                    Text("Visitor", fontFamily = JakartaFontFamily, fontSize = 9.sp, fontWeight = FontWeight.Bold, color = IslaColors.AmberDark)
                }
                Text("·", color = IslaColors.DotMuted, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                Text(
                    text = state.zoneName,
                    fontFamily = JakartaFontFamily,
                    fontSize = if (tight) 9.sp else 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = IslaColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false),
                )
                Text("·", color = IslaColors.DotMuted, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                Text(
                    text = state.formattedTime,
                    fontFamily = JakartaFontFamily,
                    fontSize = if (tight) 9.sp else 10.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = IslaColors.TextMuted,
                    maxLines = 1,
                )
            }
        }
    }

    val meterPill = @Composable {
        Surface(
            modifier = Modifier
                .shadow(4.dp, RoundedCornerShape(999.dp))
                .then(
                    if (state.isVisitor) Modifier.border(1.5.dp, Color(0x47D97706), RoundedCornerShape(999.dp))
                    else Modifier
                ),
            shape = RoundedCornerShape(999.dp),
            color = if (state.isVisitor) IslaColors.AmberSurface else IslaColors.White.copy(alpha = 0.94f),
        ) {
            Row(
                modifier = Modifier
                    .widthIn(min = if (tight) 144.dp else 166.dp, max = if (tight) 186.dp else 214.dp)
                    .padding(horizontal = if (tight) 8.dp else 10.dp, vertical = if (tight) 3.5.dp else 4.5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (tight) 4.dp else 6.dp),
            ) {
                Text(
                    text = if (state.isVisitor) "Pride" else "Selfish",
                    fontFamily = JakartaFontFamily,
                    fontSize = if (tight) 8.5.sp else 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (state.isVisitor) Color(0xFF9A3412) else IslaColors.Selfish,
                )
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(if (tight) 7.dp else 8.dp)
                        .background(
                            Brush.horizontalGradient(listOf(IslaColors.TrackLeft, IslaColors.TrackMid, IslaColors.TrackRight)),
                            RoundedCornerShape(999.dp),
                        ),
                    contentAlignment = Alignment.CenterStart,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedPct.coerceAtLeast(0.04f))
                            .fillMaxHeight()
                            .background(
                                Brush.horizontalGradient(listOf(IslaColors.Selfish, IslaColors.Gold, IslaColors.Bayanihan)),
                                RoundedCornerShape(999.dp),
                            ),
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedPct.coerceIn(0.06f, 0.96f)),
                        contentAlignment = Alignment.CenterEnd,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(if (tight) 10.dp else 12.dp)
                                .shadow(2.dp, CircleShape)
                                .background(Color.White, CircleShape)
                                .border(2.5.dp, thumbColor, CircleShape),
                        )
                    }
                }
                Text(
                    text = if (state.isVisitor) "Trade" else "Bayanihan",
                    fontFamily = JakartaFontFamily,
                    fontSize = if (tight) 8.5.sp else 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = if (state.isVisitor) IslaColors.AmberDark else IslaColors.Bayanihan,
                )
                Text(
                    text = "$meterPct%",
                    fontFamily = JakartaFontFamily,
                    fontSize = if (tight) 9.sp else 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = IslaColors.TextPrimary,
                )
            }
        }
    }

    if (stackVertically) {
        Column(
            modifier = modifier,
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(if (tight) 3.dp else 5.dp),
        ) {
            brgyPill()
            meterPill()
        }
    } else {
        Row(
            modifier = modifier,
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            brgyPill()
            meterPill()
        }
    }
}

@Composable
fun TopActionButtons(
    muted: Boolean,
    graphicsQuality: GraphicsQuality,
    fxaaEnabled: Boolean,
    autoResolutionEnabled: Boolean,
    resolutionScalePct: Int,
    onToggleMute: () -> Unit,
    onSelectGraphics: (GraphicsQuality) -> Unit,
    onOpenGraphicsSettings: () -> Unit,
    onOpenJournal: () -> Unit,
    onReset: () -> Unit,
    buttonDiameter: Dp = 36.dp,
    modifier: Modifier = Modifier,
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val iconSize = if (buttonDiameter <= 32.dp) 16.dp else 18.dp

    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(0.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(
            onClick = onOpenJournal,
            modifier = Modifier.testTag("journal_button"),
        ) {
            Box(
                modifier = Modifier
                    .size(buttonDiameter)
                    .shadow(4.dp, CircleShape)
                    .background(IslaColors.White.copy(alpha = 0.94f), CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.MenuBook,
                    contentDescription = "Fish collection journal",
                    tint = IslaColors.Teal,
                    modifier = Modifier.size(iconSize),
                )
            }
        }

        Box {
            IconButton(
                onClick = { menuExpanded = true },
                modifier = Modifier.testTag("more_menu_button"),
            ) {
                Box(
                    modifier = Modifier
                        .size(buttonDiameter)
                        .shadow(4.dp, CircleShape)
                        .background(IslaColors.White.copy(alpha = 0.94f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "More options menu",
                        tint = IslaColors.TextPrimary,
                        modifier = Modifier.size(iconSize),
                    )
                }
            }

            DropdownMenu(
                expanded = menuExpanded,
                onDismissRequest = { menuExpanded = false },
                containerColor = IslaColors.White,
                shape = RoundedCornerShape(20.dp),
                modifier = Modifier
                    .widthIn(min = 218.dp, max = 252.dp)
                    .testTag("game_overflow_menu"),
            ) {
                // Sound Toggle Row
                DropdownMenuItem(
                    onClick = onToggleMute,
                    modifier = Modifier.testTag("menu_audio_toggle"),
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .background(
                                    if (muted) Color(0xFFF1F5F9) else Color(0xFFE8F8F0),
                                    CircleShape,
                                ),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (muted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = "Toggle sound",
                                tint = if (muted) IslaColors.TextMuted else IslaColors.Bayanihan,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    },
                    text = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Sound",
                                fontFamily = FredokaFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = IslaColors.TextPrimary,
                            )
                            Text(
                                text = if (muted) "MUTED" else "ON",
                                fontFamily = JakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = if (muted) IslaColors.TextMuted else IslaColors.Bayanihan,
                                modifier = Modifier
                                    .background(
                                        if (muted) Color(0xFFF1F5F9) else Color(0xFFE8F8F0),
                                        RoundedCornerShape(999.dp),
                                    )
                                    .padding(horizontal = 8.dp, vertical = 2.dp),
                            )
                        }
                    },
                )

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    color = IslaColors.SoftBorder,
                )

                // Graphics Quality Selector (Low -> Med -> High)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = null,
                                tint = IslaColors.Teal,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "Graphics",
                                fontFamily = FredokaFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 12.5.sp,
                                color = IslaColors.TextPrimary,
                            )
                        }
                        Text(
                            text = graphicsQuality.subtitle,
                            fontFamily = JakartaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 9.5.sp,
                            color = IslaColors.TextMuted,
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color(0xFFF1F5F9), RoundedCornerShape(12.dp))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        GraphicsQuality.entries.forEach { quality ->
                            val selected = graphicsQuality == quality
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .minimumInteractiveComponentSize()
                                    .height(34.dp)
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(if (selected) IslaColors.Teal else Color.Transparent)
                                    .clickable { onSelectGraphics(quality) }
                                    .testTag("gfx_quality_${quality.id}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = quality.label,
                                    fontFamily = FredokaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = if (selected) Color.White else IslaColors.TextPrimary,
                                )
                            }
                        }
                    }
                }

                // Detailed Graphics Settings (FXAA + Dynamic Resolution Scaling)
                DropdownMenuItem(
                    onClick = {
                        menuExpanded = false
                        onOpenGraphicsSettings()
                    },
                    modifier = Modifier.testTag("menu_graphics_settings"),
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .background(Color(0xFFE0F7FA), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = "Open graphics settings",
                                tint = IslaColors.Teal,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    },
                    text = {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = "Display & FPS",
                                fontFamily = FredokaFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 13.sp,
                                color = IslaColors.TextPrimary,
                            )
                            val resBadge = if (autoResolutionEnabled) "Auto" else "$resolutionScalePct%"
                            Text(
                                text = if (fxaaEnabled) "$resBadge · AA" else resBadge,
                                fontFamily = JakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                color = IslaColors.Teal,
                                modifier = Modifier
                                    .background(Color(0xFFE0F7FA), RoundedCornerShape(999.dp))
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                            )
                        }
                    },
                )

                HorizontalDivider(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    color = IslaColors.SoftBorder,
                )

                // Restart Barangay Journey
                DropdownMenuItem(
                    onClick = {
                        menuExpanded = false
                        onReset()
                    },
                    modifier = Modifier.testTag("menu_reset_button"),
                    leadingIcon = {
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .background(IslaColors.SelfishSurface, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = "Restart barangay journey",
                                tint = IslaColors.SelfishText,
                                modifier = Modifier.size(16.dp),
                            )
                        }
                    },
                    text = {
                        Text(
                            text = "Restart",
                            fontFamily = FredokaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = IslaColors.SelfishText,
                        )
                    },
                )
            }
        }
    }
}

@Composable
fun InventoryCard(
    state: GameUiState,
    showLabels: Boolean,
    horizontal: Boolean = false,
    tight: Boolean = false,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier.shadow(6.dp, RoundedCornerShape(if (horizontal) 999.dp else 18.dp)),
        shape = RoundedCornerShape(if (horizontal) 999.dp else 18.dp),
        color = IslaColors.White,
    ) {
        if (horizontal) {
            Row(
                modifier = Modifier.padding(
                    horizontal = if (tight) 7.dp else 9.dp,
                    vertical = if (tight) 3.dp else 4.dp,
                ),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(if (tight) 5.dp else 8.dp),
            ) {
                InvRow("🥭", "Mangoes", state.mangoes, false, state.bumpRow == "mango", tight = tight)
                InvRow("🐟", "Fish", state.fishCount, false, state.bumpRow == "fish", tight = tight)
                InvRow("♻️", "Cleaned", state.trashCleaned, false, state.bumpRow == "trash", tight = tight)
                InvRow("🪙", "Coins", state.coins, false, state.bumpRow == "coins", prefix = "₱", tight = tight)
            }
        } else {
            Column(
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                InvRow("🥭", "Mangoes", state.mangoes, showLabels, state.bumpRow == "mango", tight = true)
                InvRow("🐟", "Fish", state.fishCount, showLabels, state.bumpRow == "fish", tight = true)
                InvRow("♻️", "Cleaned", state.trashCleaned, showLabels, state.bumpRow == "trash", tight = true)
                InvRow("🪙", "Coins", state.coins, showLabels, state.bumpRow == "coins", prefix = "₱", tight = true)
            }
        }
    }
}

@Composable
private fun InvRow(
    icon: String,
    label: String,
    count: Int,
    showLabel: Boolean,
    bumped: Boolean,
    prefix: String = "",
    tight: Boolean = false,
) {
    val scale by animateFloatAsState(if (bumped) 1.18f else 1f, animationSpec = spring(), label = "bump")
    Row(
        modifier = Modifier.scale(scale),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(if (tight) 3.dp else 4.dp),
    ) {
        Text(icon, fontSize = if (tight) 10.5.sp else 11.5.sp)
        if (showLabel) {
            Text(label, fontFamily = JakartaFontFamily, fontSize = 10.sp, fontWeight = FontWeight.SemiBold, color = IslaColors.TextMuted)
        }
        Text(
            text = "$prefix$count",
            fontFamily = FredokaFontFamily,
            fontSize = if (tight) 10.5.sp else 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = IslaColors.TextPrimary,
        )
    }
}

@Composable
fun StarterQuestCard(
    ob: OnboardingState,
    mangoes: Int,
    fishCount: Int,
    trashCleaned: Int,
    onToggleCollapse: () -> Unit,
    tight: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val gathered = ob.questGathered || mangoes >= 1 || fishCount >= 1
    val trashCur = trashCleaned.coerceAtMost(3)
    val bebangReady = !ob.subBebangDone && trashCur >= 3
    val doneCount = (if (gathered) 1 else 0) + (if (ob.subAmbagDone) 1 else 0) + (if (ob.subBebangDone) 1 else 0) + (if (ob.subCardoDone) 1 else 0)

    Surface(
        modifier = modifier
            .shadow(4.dp, RoundedCornerShape(16.dp))
            .widthIn(min = if (tight) 114.dp else 126.dp, max = if (tight) 154.dp else 178.dp)
            .testTag("starter_quest_card"),
        shape = RoundedCornerShape(16.dp),
        color = IslaColors.White.copy(alpha = 0.94f),
    ) {
        Column(modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.5.dp)) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleCollapse),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "QUEST",
                    fontFamily = FredokaFontFamily,
                    fontSize = 9.5.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFFD97706),
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = "$doneCount/4",
                        fontFamily = FredokaFontFamily,
                        fontSize = 9.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = IslaColors.TextMuted,
                    )
                    Icon(
                        imageVector = if (ob.questCollapsed) Icons.Filled.KeyboardArrowDown else Icons.Filled.KeyboardArrowUp,
                        contentDescription = "Toggle quest list",
                        tint = IslaColors.TextMuted,
                        modifier = Modifier.size(14.dp),
                    )
                }
            }
            if (!ob.questCollapsed) {
                Spacer(Modifier.height(4.dp))
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    QuestRow("Mangga o Isda", if (gathered) "1/1" else "0/1", gathered, false)
                    QuestRow("Ambag o stash", if (ob.subAmbagDone) "1/1" else "0/1", ob.subAmbagDone, false)
                    QuestRow("Bebang · Kalat", if (ob.subBebangDone) "3/3" else if (bebangReady) "Balik!" else "$trashCur/3", ob.subBebangDone, bebangReady)
                    QuestRow("Cardo · Status", if (ob.subCardoDone) "1/1" else "0/1", ob.subCardoDone, false)
                }
                if (ob.debriefPending) {
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "Balik kay Miguel!",
                        fontFamily = JakartaFontFamily,
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = IslaColors.Teal,
                    )
                }
            }
        }
    }
}

@Composable
private fun QuestRow(label: String, count: String, done: Boolean, ready: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f),
        ) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .background(
                        color = when {
                            done -> IslaColors.Bayanihan
                            ready -> Color(0xFFFEF3C7)
                            else -> Color.Transparent
                        },
                        shape = CircleShape,
                    )
                    .border(
                        width = 1.8.dp,
                        color = when {
                            done -> IslaColors.Bayanihan
                            ready -> IslaColors.Gold
                            else -> Color(0xFFCBD5E1)
                        },
                        shape = CircleShape,
                    ),
                contentAlignment = Alignment.Center,
            ) {
                if (done) {
                    Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(9.dp))
                } else if (ready) {
                    Text("!", fontSize = 9.sp, fontWeight = FontWeight.Bold, color = IslaColors.AmberDark)
                }
            }
            Text(
                text = label,
                fontFamily = JakartaFontFamily,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                color = when {
                    done -> IslaColors.Bayanihan
                    ready -> IslaColors.AmberDark
                    else -> IslaColors.TextPrimary
                },
                textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = count,
            fontFamily = JakartaFontFamily,
            fontSize = 8.5.sp,
            fontWeight = FontWeight.Bold,
            color = if (done) IslaColors.Bayanihan else if (ready) IslaColors.AmberDark else IslaColors.TextMuted,
        )
    }
}

@Composable
fun ToastPill(message: String?, modifier: Modifier = Modifier) {
    AnimatedVisibility(
        visible = message != null,
        enter = fadeIn() + scaleIn(initialScale = 0.9f),
        exit = fadeOut() + scaleOut(targetScale = 0.9f),
        modifier = modifier,
    ) {
        Surface(
            modifier = Modifier.shadow(6.dp, RoundedCornerShape(999.dp)),
            shape = RoundedCornerShape(999.dp),
            color = IslaColors.White.copy(alpha = 0.95f),
        ) {
            Text(
                text = message.orEmpty(),
                fontFamily = FredokaFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.5.sp,
                color = IslaColors.TextPrimary,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
            )
        }
    }
}

private fun splitDialogueChunk(text: String, maxChars: Int): List<String> {
    val normalized = text.trim().replace("\r\n", "\n")
    if (normalized.isEmpty()) return listOf("")
    if (normalized.contains('\n')) {
        val lines = normalized.lines().map { it.trim() }.filter { it.isNotEmpty() }
        if (lines.size <= 3 && lines.all { it.length <= 54 }) return listOf(lines.joinToString("\n"))
        return lines.chunked(3).map { it.joinToString("\n") }
    }
    val clean = normalized.replace(Regex("\\s+"), " ")
    if (clean.length <= maxChars) return listOf(clean)

    val out = mutableListOf<String>()
    var remaining = clean
    while (remaining.length > maxChars) {
        val slice = remaining.substring(0, maxChars + 1)
        // Prefer breaking at sentence boundary if reasonably far into the chunk
        val sentenceBreak = maxOf(
            slice.lastIndexOf(". "),
            slice.lastIndexOf("! "),
            slice.lastIndexOf("? "),
            slice.lastIndexOf("—"),
        )
        val cut = when {
            sentenceBreak >= maxChars / 2 -> sentenceBreak + 1
            else -> {
                val space = slice.lastIndexOf(' ')
                if (space > 0) space else maxChars
            }
        }
        out.add(remaining.substring(0, cut).trim())
        remaining = remaining.substring(cut).trim()
    }
    if (remaining.isNotEmpty()) out.add(remaining)
    return out
}

private fun paginateDialogue(dialogue: DialogueState, maxChars: Int): List<DialoguePage> {
    val rawPages = dialogue.pages?.takeIf { it.isNotEmpty() }
        ?: listOf(DialoguePage(dialogue.text, dialogue.speaker, dialogue.badgeColor))
    val result = mutableListOf<DialoguePage>()
    for (page in rawPages) {
        val speaker = page.speaker ?: dialogue.speaker
        val badge = page.badgeColor ?: dialogue.badgeColor
        splitDialogueChunk(page.text, maxChars).forEach { chunk ->
            result.add(DialoguePage(chunk, speaker, badge))
        }
    }
    return result.ifEmpty { listOf(DialoguePage(dialogue.text, dialogue.speaker, dialogue.badgeColor)) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DialogueCard(
    dialogue: DialogueState,
    landscape: Boolean = true,
    modifier: Modifier = Modifier,
) {
    val maxCharsPerPage = if (landscape) 128 else 92
    val pages = remember(dialogue.speaker, dialogue.text, dialogue.pages, landscape) {
        paginateDialogue(dialogue, maxCharsPerPage)
    }
    var pageIndex by remember(dialogue.speaker, dialogue.text, dialogue.pages) {
        mutableStateOf(0)
    }
    val safeIndex = pageIndex.coerceIn(0, pages.lastIndex)
    val currentPage = pages[safeIndex]
    val hasNextPage = safeIndex < pages.lastIndex
    val activeSpeaker = currentPage.speaker ?: dialogue.speaker
    val activeBadge = currentPage.badgeColor ?: dialogue.badgeColor

    Box(modifier = modifier.widthIn(max = if (landscape) 640.dp else 540.dp).fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 11.dp)
                .shadow(14.dp, RoundedCornerShape(26.dp))
                .clip(RoundedCornerShape(26.dp))
                .clickable(enabled = hasNextPage) {
                    pageIndex = (safeIndex + 1).coerceAtMost(pages.lastIndex)
                }
                .testTag("dialogue_card"),
            shape = RoundedCornerShape(26.dp),
            color = IslaColors.White,
        ) {
            Column(
                modifier = Modifier.padding(
                    start = 18.dp,
                    end = 18.dp,
                    top = if (landscape) 20.dp else 26.dp,
                    bottom = if (landscape) 14.dp else 18.dp,
                ),
            ) {
                Text(
                    text = currentPage.text,
                    fontFamily = JakartaFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = if (landscape) 13.5.sp else 14.5.sp,
                    lineHeight = if (landscape) 21.sp else 23.sp,
                    color = IslaColors.TextPrimary,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(Modifier.height(if (landscape) 11.dp else 14.dp))
                if (hasNextPage) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 38.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            pages.forEachIndexed { idx, _ ->
                                val isCurrent = idx == safeIndex
                                Box(
                                    modifier = Modifier
                                        .size(width = if (isCurrent) 16.dp else 6.dp, height = 6.dp)
                                        .background(
                                            if (isCurrent) activeBadge else Color(0xFFCBD5E1),
                                            RoundedCornerShape(999.dp),
                                        ),
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = IslaColors.SoftSurface,
                            modifier = Modifier.testTag("dialogue_next_page"),
                        ) {
                            Text(
                                text = "Tap para magpatuloy ▸",
                                fontFamily = FredokaFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = if (landscape) 11.sp else 11.5.sp,
                                color = IslaColors.TextPrimary,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                            )
                        }
                    }
                } else {
                    if (pages.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp),
                            horizontalArrangement = Arrangement.Start,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                pages.forEachIndexed { idx, _ ->
                                    val isCurrent = idx == safeIndex
                                    Box(
                                        modifier = Modifier
                                            .size(width = if (isCurrent) 16.dp else 6.dp, height = 6.dp)
                                            .background(
                                                if (isCurrent) activeBadge else Color(0xFFCBD5E1),
                                                RoundedCornerShape(999.dp),
                                            ),
                                    )
                                }
                            }
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        dialogue.choices.forEachIndexed { idx, choice ->
                            val bg = when (choice.style) {
                                ChoiceStyle.PRIMARY -> IslaColors.Bayanihan
                                ChoiceStyle.WARM -> IslaColors.Gold
                                ChoiceStyle.SELFISH -> IslaColors.SelfishSurface
                                ChoiceStyle.DARK -> IslaColors.DarkPill
                                ChoiceStyle.DEFAULT -> IslaColors.SoftSurface
                            }
                            val fg = when (choice.style) {
                                ChoiceStyle.PRIMARY, ChoiceStyle.WARM, ChoiceStyle.DARK -> Color.White
                                ChoiceStyle.SELFISH -> IslaColors.SelfishText
                                ChoiceStyle.DEFAULT -> IslaColors.TextPrimary
                            }
                            Button(
                                onClick = choice.onClick,
                                enabled = choice.enabled,
                                shape = RoundedCornerShape(999.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = bg,
                                    contentColor = fg,
                                    disabledContainerColor = bg.copy(alpha = 0.45f),
                                    disabledContentColor = fg.copy(alpha = 0.55f),
                                ),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .heightIn(min = if (landscape) 42.dp else 48.dp)
                                    .testTag("dialogue_choice_$idx"),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Text(choice.label, fontFamily = JakartaFontFamily, fontWeight = FontWeight.Bold, fontSize = if (landscape) 12.5.sp else 13.sp)
                                    if (choice.sub != null) {
                                        Text(
                                            text = choice.sub,
                                            fontFamily = JakartaFontFamily,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 10.sp,
                                            color = fg.copy(alpha = 0.85f),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        // Floating colored speaker badge (updates dynamically per page)
        Box(
            modifier = Modifier
                .padding(start = 18.dp)
                .shadow(5.dp, RoundedCornerShape(999.dp))
                .background(activeBadge, RoundedCornerShape(999.dp))
                .padding(horizontal = 13.dp, vertical = 4.dp),
        ) {
            Text(
                text = activeSpeaker,
                fontFamily = FredokaFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.sp,
                color = Color.White,
            )
        }
    }
}

@Composable
fun CharacterCreatorCard(
    state: GameUiState,
    onNameChange: (String) -> Unit,
    onGenderChange: (PlayerGender) -> Unit,
    onPresetSelect: (String) -> Unit,
    onRotate: (Float) -> Unit,
    onBack: () -> Unit,
    onConfirm: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val presets = GameCatalog.presetsFor(state.playerGender)
    Box(modifier = modifier.widthIn(max = 436.dp).fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 12.dp)
                .shadow(16.dp, RoundedCornerShape(26.dp))
                .testTag("creator_card"),
            shape = RoundedCornerShape(26.dp),
            color = IslaColors.White,
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(start = 14.dp, end = 14.dp, top = 16.dp, bottom = 10.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                // Row 1: Compact drag hint + 3D spin buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "I-drag para i-ikot ang 3D chibi!",
                        fontFamily = JakartaFontFamily,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = IslaColors.Teal,
                        modifier = Modifier
                            .background(Color(0xFFEBF9F8), RoundedCornerShape(999.dp))
                            .padding(horizontal = 10.dp, vertical = 4.dp),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFF1F5F7))
                                .clickable { onRotate(-0.55f) }
                                .testTag("creator_spin_left"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("⟲", fontSize = 15.sp, color = IslaColors.TextPrimary, fontWeight = FontWeight.Bold)
                        }
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(0xFFF1F5F7))
                                .clickable { onRotate(0.55f) }
                                .testTag("creator_spin_right"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text("⟳", fontSize = 15.sp, color = IslaColors.TextPrimary, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                // Row 2: Compact Name pill + Babae/Lalaki toggle side-by-side (saves ~68dp!)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1.12f)
                            .height(40.dp)
                            .background(Color(0xFFF8FBFC), RoundedCornerShape(999.dp))
                            .border(1.5.dp, IslaColors.SoftBorder, RoundedCornerShape(999.dp))
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = "Name:",
                            fontFamily = FredokaFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = IslaColors.TextMuted,
                        )
                        BasicTextField(
                            value = state.playerName,
                            onValueChange = onNameChange,
                            singleLine = true,
                            textStyle = TextStyle(
                                fontFamily = FredokaFontFamily,
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = IslaColors.TextPrimary,
                            ),
                            cursorBrush = SolidColor(IslaColors.Teal),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("creator_name_input"),
                        )
                    }
                    Row(
                        modifier = Modifier
                            .weight(0.96f)
                            .height(40.dp)
                            .background(Color(0xFFF1F5F7), RoundedCornerShape(999.dp))
                            .padding(3.dp),
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        PlayerGender.entries.forEach { g ->
                            val active = state.playerGender == g
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxHeight()
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(if (active) Color.White else Color.Transparent)
                                    .clickable { onGenderChange(g) }
                                    .testTag("gender_${g.id}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = g.label,
                                    fontFamily = FredokaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 12.sp,
                                    color = when {
                                        active && g == PlayerGender.BABAE -> Color(0xFFC23B5E)
                                        active && g == PlayerGender.LALAKI -> Color(0xFF0C7EA3)
                                        else -> IslaColors.TextMuted
                                    },
                                )
                            }
                        }
                    }
                }

                // Row 3: Compact 2x2 Ready-Made Preset Chips
                Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    for (rowIdx in 0..1) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            presets.drop(rowIdx * 2).take(2).forEach { p ->
                                PresetChip(
                                    preset = p,
                                    selected = p.id == state.playerPresetId,
                                    onClick = { onPresetSelect(p.id) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }

                // Row 4: Always-visible Back & Sakay & Baba! confirm button
                Row(
                    modifier = Modifier.padding(top = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Button(
                        onClick = onBack,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF1F5F7), contentColor = IslaColors.TextPrimary),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        modifier = Modifier.height(42.dp).testTag("creator_back_button"),
                    ) {
                        Text("Back", fontFamily = JakartaFontFamily, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                    }
                    Button(
                        onClick = onConfirm,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = IslaColors.Bayanihan, contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .testTag("creator_confirm_button"),
                    ) {
                        Text("Sakay & Baba!", fontFamily = FredokaFontFamily, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .padding(start = 16.dp)
                .shadow(5.dp, RoundedCornerShape(999.dp))
                .background(IslaColors.Teal, RoundedCornerShape(999.dp))
                .padding(horizontal = 12.dp, vertical = 4.dp),
        ) {
            Text(
                text = "Sakay Check-In · ${state.theme.displayName}",
                fontFamily = FredokaFontFamily,
                fontSize = 11.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
            )
        }
    }
}

@Composable
private fun PresetChip(
    preset: CharacterPreset,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .background(if (selected) Color(0xFFF1FBF6) else Color(0xFFF9FBFC))
            .border(1.8.dp, if (selected) IslaColors.Bayanihan else Color(0xFFEBF0F3), RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 5.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(preset.name, fontFamily = FredokaFontFamily, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, color = IslaColors.TextPrimary)
            Row {
                preset.swatches.forEachIndexed { idx, sw ->
                    Box(
                        modifier = Modifier
                            .offset(x = (-idx * 3).dp)
                            .size(10.dp)
                            .background(sw, CircleShape)
                            .border(1.2.dp, Color.White, CircleShape),
                    )
                }
            }
        }
        Text(preset.sub, fontFamily = JakartaFontFamily, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, color = IslaColors.TextMuted)
    }
}

@Composable
fun VirtualJoystick(
    onMove: (Float, Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    var knobX by remember { mutableStateOf(0f) }
    var knobY by remember { mutableStateOf(0f) }
    val maxR = 22f

    Box(
        modifier = modifier
            .size(80.dp)
            .shadow(6.dp, CircleShape)
            .background(Color.White.copy(alpha = 0.78f), CircleShape)
            .pointerInput(Unit) {
                detectDragGestures(
                    onDragStart = { },
                    onDragEnd = {
                        knobX = 0f
                        knobY = 0f
                        onMove(0f, 0f)
                    },
                    onDragCancel = {
                        knobX = 0f
                        knobY = 0f
                        onMove(0f, 0f)
                    },
                    onDrag = { change, dragAmount ->
                        change.consume()
                        var nx = knobX + dragAmount.x * 0.36f
                        var ny = knobY + dragAmount.y * 0.36f
                        val d = hypot(nx, ny)
                        if (d > maxR) {
                            nx = (nx / d) * maxR
                            ny = (ny / d) * maxR
                        }
                        knobX = nx
                        knobY = ny
                        onMove(nx / maxR, ny / maxR)
                    },
                )
            }
            .testTag("virtual_joystick"),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .offset { IntOffset(knobX.dp.toPx().roundToInt(), knobY.dp.toPx().roundToInt()) }
                .size(36.dp)
                .shadow(3.dp, CircleShape)
                .background(Color.White, CircleShape)
                .border(2.5.dp, IslaColors.Bayanihan, CircleShape),
        )
    }
}

@Composable
fun InteractActionButton(
    ready: Boolean,
    isFishing: Boolean,
    onClick: () -> Unit,
    buttonSize: Dp = 56.dp,
    modifier: Modifier = Modifier,
) {
    val safeSize = buttonSize.coerceAtLeast(48.dp)
    Surface(
        modifier = modifier
            .size(safeSize)
            .shadow(8.dp, CircleShape)
            .clickable(onClick = onClick)
            .testTag("interact_action_button"),
        shape = CircleShape,
        color = when {
            isFishing -> Color(0xFF0EA5A5)
            ready -> IslaColors.Bayanihan
            else -> IslaColors.White.copy(alpha = 0.92f)
        },
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = if (isFishing) Icons.Filled.Phishing else Icons.Filled.ChatBubble,
                contentDescription = "Interact",
                tint = if (ready || isFishing) Color.White else IslaColors.TextPrimary,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = if (isFishing) "Hila" else "Act",
                fontFamily = FredokaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                lineHeight = 11.sp,
                color = if (ready || isFishing) Color.White else IslaColors.TextPrimary,
            )
        }
    }
}

@Composable
fun FishingHudCard(
    fishing: FishingState,
    onAction: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .shadow(14.dp, RoundedCornerShape(28.dp))
            .widthIn(min = 264.dp, max = 310.dp)
            .testTag("fishing_hud_card"),
        shape = RoundedCornerShape(28.dp),
        color = IslaColors.White,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(9.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = fishing.statusText,
                    fontFamily = FredokaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = when (fishing.stage) {
                        FishingStage.BITE -> Color(0xFFE63946)
                        FishingStage.REEL -> IslaColors.Teal
                        else -> IslaColors.TextPrimary
                    },
                )
                Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                    repeat(fishing.hitsNeeded) { idx ->
                        Box(
                            modifier = Modifier
                                .size(11.dp)
                                .background(
                                    color = when {
                                        idx < fishing.hits -> IslaColors.Bayanihan
                                        idx < fishing.misses -> IslaColors.Selfish
                                        else -> Color(0xFFE2E8F0)
                                    },
                                    shape = CircleShape,
                                ),
                        )
                    }
                }
            }

            // Timing Track
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(18.dp)
                    .clip(RoundedCornerShape(999.dp))
                    .background(Color(0xFFEDF2F7)),
            ) {
                if (fishing.stage == FishingStage.REEL) {
                    val zoneLeft = size.width * fishing.zoneStart
                    val zoneW = size.width * fishing.zoneWidth
                    drawRect(
                        color = IslaColors.Bayanihan,
                        topLeft = Offset(zoneLeft, 0f),
                        size = androidx.compose.ui.geometry.Size(zoneW, size.height),
                    )
                    val mx = size.width * fishing.markerPos
                    drawRect(
                        color = IslaColors.DarkPill,
                        topLeft = Offset(mx - 5f, 0f),
                        size = androidx.compose.ui.geometry.Size(10f, size.height),
                    )
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = onAction,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = when (fishing.stage) {
                            FishingStage.BITE -> Color(0xFFE63946)
                            FishingStage.REEL -> IslaColors.Bayanihan
                            else -> IslaColors.Teal
                        },
                        contentColor = Color.White,
                    ),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("fishing_action_button"),
                ) {
                    Text(fishing.actionLabel, fontFamily = FredokaFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                }
                Button(
                    onClick = onCancel,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = IslaColors.SoftSurface, contentColor = IslaColors.TextMuted),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Cancel fishing", modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@Composable
fun CatchRevealCard(
    caught: CaughtFish,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val sp = caught.species
    Box(modifier = modifier.widthIn(max = 460.dp).fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 10.dp)
                .shadow(18.dp, RoundedCornerShape(26.dp))
                .testTag("catch_reveal_card"),
            shape = RoundedCornerShape(26.dp),
            color = IslaColors.White,
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 128.dp, height = 84.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(Brush.verticalGradient(listOf(Color(0xFFE0F5FF), Color(0xFFBAE6FD)))),
                    contentAlignment = Alignment.Center,
                ) {
                    FishIllustration(sp, modifier = Modifier.size(width = 112.dp, height = 62.dp))
                }
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Nahuli mo: ${sp.name}!",
                        fontFamily = FredokaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp,
                        color = IslaColors.TextPrimary,
                    )
                    Text(
                        text = "${caught.lengthCm} cm  ·  Trade Value: ₱${sp.value}",
                        fontFamily = JakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 11.5.sp,
                        color = Color(0xFF0F766E),
                    )
                    Text(
                        text = sp.quip,
                        fontFamily = JakartaFontFamily,
                        fontSize = 11.5.sp,
                        color = Color(0xFF4B5C6B),
                        maxLines = 2,
                    )
                    Spacer(Modifier.height(2.dp))
                    Button(
                        onClick = onDismiss,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = IslaColors.Teal, contentColor = Color.White),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 6.dp),
                        modifier = Modifier.height(40.dp).testTag("catch_ok_button"),
                    ) {
                        Text("Astig!", fontFamily = FredokaFontFamily, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                    }
                }
            }
        }
        Box(
            modifier = Modifier
                .padding(start = 18.dp)
                .shadow(5.dp, RoundedCornerShape(999.dp))
                .background(sp.rarityColor, RoundedCornerShape(999.dp))
                .padding(horizontal = 12.dp, vertical = 3.dp),
        ) {
            Text(sp.rarity.uppercase(), fontFamily = FredokaFontFamily, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = Color.White)
        }
    }
}

@Composable
fun FishJournalModal(
    discoveredIds: Set<String>,
    fishBagCount: Int,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .widthIn(max = 620.dp)
            .fillMaxWidth(0.92f)
            .shadow(22.dp, RoundedCornerShape(26.dp))
            .testTag("fish_journal_modal"),
        shape = RoundedCornerShape(26.dp),
        color = IslaColors.White,
    ) {
        Column(modifier = Modifier.padding(horizontal = 18.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Isda Journal", fontFamily = FredokaFontFamily, fontWeight = FontWeight.Bold, fontSize = 18.sp, color = IslaColors.TextPrimary)
                    Text("${discoveredIds.size}/${GameCatalog.FISH_TYPES.size} caught · $fishBagCount in bag", fontFamily = JakartaFontFamily, fontSize = 11.5.sp, color = IslaColors.TextMuted)
                }
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.Close, contentDescription = "Close journal", tint = IslaColors.TextPrimary)
                }
            }
            LazyVerticalGrid(
                columns = GridCells.Fixed(4),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.heightIn(max = 220.dp),
            ) {
                items(GameCatalog.FISH_TYPES) { sp ->
                    val found = discoveredIds.contains(sp.id)
                    Column(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .background(if (found) Color(0xFFF0F9FF) else Color(0xFFF8FAFC))
                            .border(1.5.dp, if (found) sp.rarityColor.copy(alpha = 0.45f) else IslaColors.SoftBorder, RoundedCornerShape(14.dp))
                            .padding(6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        FishIllustration(
                            species = sp,
                            silhouetteOnly = !found,
                            modifier = Modifier.size(width = 76.dp, height = 36.dp),
                        )
                        Text(
                            text = if (found) sp.name else "???",
                            fontFamily = FredokaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.5.sp,
                            color = if (found) IslaColors.TextPrimary else IslaColors.TextMuted,
                            maxLines = 1,
                        )
                        Text(
                            text = if (found) "${sp.rarity} · ₱${sp.value}" else sp.habitat.replaceFirstChar { it.uppercase() },
                            fontFamily = JakartaFontFamily,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = if (found) sp.rarityColor else IslaColors.TextMuted,
                            maxLines = 1,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun GraphicsSectionHeader(title: String) {
    Text(
        text = title.uppercase(),
        fontFamily = JakartaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 10.5.sp,
        letterSpacing = 0.8.sp,
        color = IslaColors.TextMuted,
        modifier = Modifier.padding(top = 4.dp, start = 2.dp),
    )
}

@Composable
private fun GraphicsToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    accentColor: Color,
    onToggle: () -> Unit,
    rowTag: String,
    toggleTag: String,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xFFF8FAFC))
            .border(
                width = 1.dp,
                color = if (checked) accentColor.copy(alpha = 0.35f) else IslaColors.SoftBorder,
                shape = RoundedCornerShape(16.dp),
            )
            .clickable(onClick = onToggle)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(rowTag),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .padding(end = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = title,
                fontFamily = FredokaFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = IslaColors.TextPrimary,
            )
            Text(
                text = subtitle,
                fontFamily = JakartaFontFamily,
                fontSize = 10.5.sp,
                color = IslaColors.TextMuted,
                lineHeight = 13.sp,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = { onToggle() },
            colors = SwitchDefaults.colors(
                checkedThumbColor = Color.White,
                checkedTrackColor = accentColor,
                uncheckedThumbColor = Color.White,
                uncheckedTrackColor = Color(0xFFCBD5E1),
                uncheckedBorderColor = Color.Transparent,
            ),
            modifier = Modifier.testTag(toggleTag),
        )
    }
}

@Composable
private fun GraphicsSliderCard(
    title: String,
    badgeText: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    leftLabel: String,
    rightLabel: String,
    accentColor: Color,
    steps: Int = 0,
    enabled: Boolean = true,
    helperText: String? = null,
    badgeTag: String,
    sliderTag: String,
    onValueChange: (Float) -> Unit,
    onValueChangeFinished: () -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(if (enabled) Color(0xFFFFFFFF) else Color(0xFFF1F5F9))
            .border(1.dp, IslaColors.SoftBorder, RoundedCornerShape(14.dp))
            .padding(horizontal = 11.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = title,
                fontFamily = FredokaFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 12.2.sp,
                color = if (enabled) IslaColors.TextPrimary else IslaColors.TextMuted,
            )
            Text(
                text = badgeText,
                fontFamily = JakartaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = if (enabled) accentColor else IslaColors.TextMuted,
                modifier = Modifier
                    .background(
                        if (enabled) accentColor.copy(alpha = 0.12f) else Color(0xFFE2E8F0),
                        RoundedCornerShape(999.dp),
                    )
                    .padding(horizontal = 7.dp, vertical = 2.dp)
                    .testTag(badgeTag),
            )
        }
        Slider(
            value = value.coerceIn(valueRange.start, valueRange.endInclusive),
            onValueChange = onValueChange,
            onValueChangeFinished = onValueChangeFinished,
            valueRange = valueRange,
            steps = steps,
            enabled = enabled,
            colors = SliderDefaults.colors(
                thumbColor = accentColor,
                activeTrackColor = accentColor,
                inactiveTrackColor = Color(0xFFCBD5E1),
                activeTickColor = Color.White.copy(alpha = 0.6f),
                inactiveTickColor = Color(0xFF94A3B8).copy(alpha = 0.45f),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag(sliderTag),
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = leftLabel,
                fontFamily = JakartaFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 9.sp,
                color = IslaColors.TextMuted,
            )
            Text(
                text = rightLabel,
                fontFamily = JakartaFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 9.sp,
                color = IslaColors.TextMuted,
            )
        }
        if (helperText != null) {
            Text(
                text = helperText,
                fontFamily = JakartaFontFamily,
                fontSize = 9.sp,
                color = IslaColors.TextMuted,
                modifier = Modifier.padding(top = 1.dp),
            )
        }
    }
}

@Composable
fun GraphicsSettingsModal(
    graphicsQuality: GraphicsQuality,
    autoResolutionEnabled: Boolean,
    resolutionScalePct: Int,
    realtimeShadowsEnabled: Boolean,
    planarShadowsEnabled: Boolean,
    globalIlluminationEnabled: Boolean,
    cloudShadowsEnabled: Boolean,
    surfaceDetailEnabled: Boolean,
    characterGlossyPct: Int,
    vehicleGlossyPct: Int,
    glassOpacityPct: Int,
    cloudShadowIntensityPct: Int,
    cloudShadowScalePct: Int,
    cloudShadowSpeedPct: Int,
    fxaaEnabled: Boolean,
    tiltShiftEnabled: Boolean,
    liveFps: Int,
    liveScalePct: Int,
    onSelectGraphics: (GraphicsQuality) -> Unit,
    onToggleAutoResolution: () -> Unit,
    onChangeResolutionScalePct: (Int) -> Unit,
    onCommitResolutionScale: () -> Unit,
    onToggleRealtimeShadows: () -> Unit,
    onTogglePlanarShadows: () -> Unit,
    onToggleGlobalIllumination: () -> Unit,
    onToggleCloudShadows: () -> Unit,
    onToggleSurfaceDetail: () -> Unit,
    onChangeCharacterGlossyPct: (Int) -> Unit,
    onChangeVehicleGlossyPct: (Int) -> Unit,
    onChangeGlassOpacityPct: (Int) -> Unit,
    onChangeCloudShadowIntensityPct: (Int) -> Unit,
    onChangeCloudShadowScalePct: (Int) -> Unit,
    onChangeCloudShadowSpeedPct: (Int) -> Unit,
    onCommitAdvancedSettings: () -> Unit,
    onResetAdvancedSettings: () -> Unit,
    onToggleFxaa: () -> Unit,
    onToggleTiltShift: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var advancedExpanded by remember { mutableStateOf(false) }

    Surface(
        modifier = modifier
            .widthIn(max = 460.dp)
            .fillMaxWidth(0.92f)
            .heightIn(max = 580.dp)
            .shadow(22.dp, RoundedCornerShape(26.dp))
            .testTag("graphics_settings_modal"),
        shape = RoundedCornerShape(26.dp),
        color = IslaColors.White,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
        ) {
            // Pinned Header + Live FPS & Render Scale Telemetry Pill
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 18.dp, end = 8.dp, top = 10.dp, bottom = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Graphics Settings",
                        fontFamily = FredokaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.5.sp,
                        color = IslaColors.TextPrimary,
                    )
                    Text(
                        text = "$liveScalePct% · $liveFps FPS",
                        fontFamily = JakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = if (liveFps >= 30) IslaColors.Bayanihan else IslaColors.SelfishText,
                        modifier = Modifier
                            .background(
                                if (liveFps >= 30) Color(0xFFE8F8F0) else IslaColors.SelfishSurface,
                                RoundedCornerShape(999.dp),
                            )
                            .padding(horizontal = 8.dp, vertical = 2.dp)
                            .testTag("gfx_live_telemetry"),
                    )
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("gfx_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close graphics settings",
                        tint = IslaColors.TextPrimary,
                    )
                }
            }

            HorizontalDivider(color = IslaColors.SoftBorder)

            // Scrollable Settings Body
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // Quick Preset Section
                GraphicsSectionHeader("Quick Preset")
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFF1F5F9), RoundedCornerShape(14.dp))
                        .padding(4.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    GraphicsQuality.entries.forEach { quality ->
                        val selected = graphicsQuality == quality
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .minimumInteractiveComponentSize()
                                .height(38.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (selected) IslaColors.Teal else Color.Transparent)
                                .clickable { onSelectGraphics(quality) }
                                .testTag("gfx_modal_quality_${quality.id}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = quality.label,
                                fontFamily = FredokaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                color = if (selected) Color.White else IslaColors.TextPrimary,
                            )
                        }
                    }
                }
                Text(
                    text = graphicsQuality.subtitle,
                    fontFamily = JakartaFontFamily,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 10.sp,
                    color = IslaColors.TextMuted,
                    modifier = Modifier.padding(start = 2.dp),
                )

                HorizontalDivider(
                    color = IslaColors.SoftBorder,
                    modifier = Modifier.padding(vertical = 2.dp),
                )

                // Display & Resolution Section
                GraphicsSectionHeader("Display & Resolution")
                GraphicsToggleRow(
                    title = "Auto Dynamic Resolution",
                    subtitle = "Automatically adjusts 3D sharpness to hold smooth FPS",
                    checked = autoResolutionEnabled,
                    accentColor = IslaColors.Bayanihan,
                    onToggle = onToggleAutoResolution,
                    rowTag = "gfx_auto_res_row",
                    toggleTag = "gfx_auto_res_toggle",
                )

                // Reliable Resolution Scale Slider (50% - 100%, 5% steps)
                val sliderValue = (if (autoResolutionEnabled) liveScalePct else resolutionScalePct)
                    .coerceIn(50, 100)
                    .toFloat()
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFFF8FAFC))
                        .border(1.dp, IslaColors.SoftBorder, RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = "Render Resolution",
                            fontFamily = FredokaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 13.sp,
                            color = IslaColors.TextPrimary,
                        )
                        Text(
                            text = if (autoResolutionEnabled) "Auto · $liveScalePct%" else "$resolutionScalePct%",
                            fontFamily = JakartaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = if (autoResolutionEnabled) IslaColors.Bayanihan else IslaColors.Teal,
                            modifier = Modifier
                                .background(
                                    if (autoResolutionEnabled) Color(0xFFE8F8F0) else Color(0xFFE0F7FA),
                                    RoundedCornerShape(999.dp),
                                )
                                .padding(horizontal = 8.dp, vertical = 2.dp)
                                .testTag("gfx_res_value_badge"),
                        )
                    }
                    Slider(
                        value = sliderValue,
                        onValueChange = { raw ->
                            val snapped = ((raw / 5f).roundToInt() * 5).coerceIn(50, 100)
                            onChangeResolutionScalePct(snapped)
                        },
                        onValueChangeFinished = onCommitResolutionScale,
                        valueRange = 50f..100f,
                        steps = 9,
                        colors = SliderDefaults.colors(
                            thumbColor = if (autoResolutionEnabled) IslaColors.Bayanihan else IslaColors.Teal,
                            activeTrackColor = if (autoResolutionEnabled) IslaColors.Bayanihan else IslaColors.Teal,
                            inactiveTrackColor = Color(0xFFCBD5E1),
                            activeTickColor = Color.White.copy(alpha = 0.65f),
                            inactiveTickColor = Color(0xFF94A3B8).copy(alpha = 0.55f),
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("gfx_res_slider"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = "50% Fast",
                            fontFamily = JakartaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 9.5.sp,
                            color = IslaColors.TextMuted,
                        )
                        Text(
                            text = "75% Balanced",
                            fontFamily = JakartaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 9.5.sp,
                            color = IslaColors.TextMuted,
                        )
                        Text(
                            text = "100% Crisp",
                            fontFamily = JakartaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 9.5.sp,
                            color = IslaColors.TextMuted,
                        )
                    }
                    Text(
                        text = if (autoResolutionEnabled) {
                            "Drag the slider to switch to manual lock. HUD stays crisp."
                        } else {
                            "Locked at $resolutionScalePct% 3D scale. HUD icons stay full resolution."
                        },
                        fontFamily = JakartaFontFamily,
                        fontSize = 9.5.sp,
                        color = IslaColors.TextMuted,
                        modifier = Modifier.padding(top = 2.dp),
                    )
                }

                HorizontalDivider(
                    color = IslaColors.SoftBorder,
                    modifier = Modifier.padding(vertical = 2.dp),
                )

                // Lighting & Shadows Section (Real-Time vs Planar are mutually exclusive)
                GraphicsSectionHeader("Lighting & Shadows")
                GraphicsToggleRow(
                    title = "Real-Time Shadows",
                    subtitle = "Live shadow map pass (auto turns off Planar shadows)",
                    checked = realtimeShadowsEnabled,
                    accentColor = IslaColors.Teal,
                    onToggle = onToggleRealtimeShadows,
                    rowTag = "gfx_realtime_shadows_row",
                    toggleTag = "gfx_realtime_shadows_toggle",
                )
                GraphicsToggleRow(
                    title = "Planar Silhouette Shadows",
                    subtitle = "Fast projected shapes (auto turns off Real-Time shadows)",
                    checked = planarShadowsEnabled,
                    accentColor = IslaColors.Bayanihan,
                    onToggle = onTogglePlanarShadows,
                    rowTag = "gfx_planar_shadows_row",
                    toggleTag = "gfx_planar_shadows_toggle",
                )
                GraphicsToggleRow(
                    title = "Global Illumination (GI)",
                    subtitle = "Soft sky & warm ground bounce lighting under eaves",
                    checked = globalIlluminationEnabled,
                    accentColor = IslaColors.Teal,
                    onToggle = onToggleGlobalIllumination,
                    rowTag = "gfx_gi_row",
                    toggleTag = "gfx_gi_toggle",
                )
                GraphicsToggleRow(
                    title = "Drifting Cloud Shadows",
                    subtitle = "Animated pastel cloud patches moving across the island",
                    checked = cloudShadowsEnabled,
                    accentColor = IslaColors.Teal,
                    onToggle = onToggleCloudShadows,
                    rowTag = "gfx_clouds_row",
                    toggleTag = "gfx_clouds_toggle",
                )
                GraphicsToggleRow(
                    title = "Surface Detail & Rim",
                    subtitle = "Subtle clay rim light and warm sunlight terminator",
                    checked = surfaceDetailEnabled,
                    accentColor = IslaColors.Teal,
                    onToggle = onToggleSurfaceDetail,
                    rowTag = "gfx_detail_row",
                    toggleTag = "gfx_detail_toggle",
                )

                HorizontalDivider(
                    color = IslaColors.SoftBorder,
                    modifier = Modifier.padding(vertical = 2.dp),
                )

                // Post-Processing Section
                GraphicsSectionHeader("Post-Processing")
                GraphicsToggleRow(
                    title = "Smooth Soft Edges (FXAA)",
                    subtitle = "Lightweight edge smoothing without MSAA slowdown",
                    checked = fxaaEnabled,
                    accentColor = IslaColors.Bayanihan,
                    onToggle = onToggleFxaa,
                    rowTag = "gfx_fxaa_row",
                    toggleTag = "gfx_fxaa_toggle",
                )
                GraphicsToggleRow(
                    title = "Tilt-Shift Miniature",
                    subtitle = "Toy-diorama depth blur on top & bottom edges",
                    checked = tiltShiftEnabled,
                    accentColor = IslaColors.Teal,
                    onToggle = onToggleTiltShift,
                    rowTag = "gfx_tilt_shift_row",
                    toggleTag = "gfx_tilt_shift_toggle",
                )

                HorizontalDivider(
                    color = IslaColors.SoftBorder,
                    modifier = Modifier.padding(vertical = 2.dp),
                )

                // Collapsible Advanced Dropdown Section (Materials, Glass, Vehicles & Cloud Shadows)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFFF8FAFC))
                        .border(1.dp, if (advancedExpanded) IslaColors.Teal.copy(alpha = 0.45f) else IslaColors.SoftBorder, RoundedCornerShape(16.dp)),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clickable { advancedExpanded = !advancedExpanded }
                            .padding(horizontal = 12.dp, vertical = 10.dp)
                            .testTag("gfx_advanced_dropdown_header"),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(30.dp)
                                    .background(IslaColors.Teal.copy(alpha = 0.12f), RoundedCornerShape(10.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Tune,
                                    contentDescription = "Advanced settings",
                                    tint = IslaColors.Teal,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                            Column {
                                Text(
                                    text = "Advanced",
                                    fontFamily = FredokaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.5.sp,
                                    color = IslaColors.TextPrimary,
                                )
                                Text(
                                    text = "Character gloss, vehicle shine, glass & clouds",
                                    fontFamily = JakartaFontFamily,
                                    fontSize = 9.5.sp,
                                    color = IslaColors.TextMuted,
                                )
                            }
                        }
                        Icon(
                            imageVector = if (advancedExpanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                            contentDescription = if (advancedExpanded) "Collapse advanced settings" else "Expand advanced settings",
                            tint = IslaColors.TextMuted,
                        )
                    }

                    AnimatedVisibility(
                        visible = advancedExpanded,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            HorizontalDivider(color = IslaColors.SoftBorder)

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                GraphicsSectionHeader("Materials & Glass")
                                Row(
                                    modifier = Modifier
                                        .minimumInteractiveComponentSize()
                                        .clip(RoundedCornerShape(999.dp))
                                        .clickable { onResetAdvancedSettings() }
                                        .padding(horizontal = 8.dp, vertical = 4.dp)
                                        .testTag("gfx_advanced_reset_button"),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Refresh,
                                        contentDescription = "Reset advanced settings",
                                        tint = IslaColors.Teal,
                                        modifier = Modifier.size(13.dp),
                                    )
                                    Text(
                                        text = "Reset",
                                        fontFamily = JakartaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 10.sp,
                                        color = IslaColors.Teal,
                                    )
                                }
                            }

                            GraphicsSliderCard(
                                title = "Character Glossy",
                                badgeText = "$characterGlossyPct%",
                                value = characterGlossyPct.toFloat(),
                                valueRange = 0f..100f,
                                steps = 19,
                                leftLabel = "Matte Clay",
                                rightLabel = "Vinyl Gloss",
                                accentColor = IslaColors.Teal,
                                badgeTag = "gfx_char_gloss_badge",
                                sliderTag = "gfx_char_gloss_slider",
                                onValueChange = { raw -> onChangeCharacterGlossyPct(((raw / 5f).roundToInt() * 5).coerceIn(0, 100)) },
                                onValueChangeFinished = onCommitAdvancedSettings,
                            )

                            GraphicsSliderCard(
                                title = "Vehicle Glossy",
                                badgeText = "$vehicleGlossyPct%",
                                value = vehicleGlossyPct.toFloat(),
                                valueRange = 0f..100f,
                                steps = 19,
                                leftLabel = "Satin Paint",
                                rightLabel = "Clearcoat Shine",
                                accentColor = IslaColors.Teal,
                                helperText = "Jeepney & tricycle paint reflection and sun glint",
                                badgeTag = "gfx_vehicle_gloss_badge",
                                sliderTag = "gfx_vehicle_gloss_slider",
                                onValueChange = { raw -> onChangeVehicleGlossyPct(((raw / 5f).roundToInt() * 5).coerceIn(0, 100)) },
                                onValueChangeFinished = onCommitAdvancedSettings,
                            )

                            GraphicsSliderCard(
                                title = "Glass Transparency",
                                badgeText = "$glassOpacityPct%",
                                value = glassOpacityPct.toFloat(),
                                valueRange = 20f..90f,
                                steps = 13,
                                leftLabel = "Crystal Clear",
                                rightLabel = "Tinted Glass",
                                accentColor = IslaColors.Bayanihan,
                                helperText = "Applies to windows, windshields, snack jars & streetlamps",
                                badgeTag = "gfx_glass_opacity_badge",
                                sliderTag = "gfx_glass_opacity_slider",
                                onValueChange = { raw -> onChangeGlassOpacityPct(((raw / 5f).roundToInt() * 5).coerceIn(20, 90)) },
                                onValueChangeFinished = onCommitAdvancedSettings,
                            )

                            HorizontalDivider(color = IslaColors.SoftBorder)
                            GraphicsSectionHeader("Drifting Cloud Shadows")

                            GraphicsSliderCard(
                                title = "Cloud Intensity",
                                badgeText = if (cloudShadowsEnabled) "$cloudShadowIntensityPct%" else "OFF",
                                value = cloudShadowIntensityPct.toFloat(),
                                valueRange = 0f..100f,
                                steps = 19,
                                enabled = cloudShadowsEnabled,
                                leftLabel = "Subtle Pastel",
                                rightLabel = "Rich Contrast",
                                accentColor = Color(0xFF6366F1),
                                helperText = if (cloudShadowsEnabled) {
                                    "Cool blue-purple tint contrast between sun & cloud shade"
                                } else {
                                    "Turn on Drifting Cloud Shadows above to adjust"
                                },
                                badgeTag = "gfx_cloud_intensity_badge",
                                sliderTag = "gfx_cloud_intensity_slider",
                                onValueChange = { raw -> onChangeCloudShadowIntensityPct(((raw / 5f).roundToInt() * 5).coerceIn(0, 100)) },
                                onValueChangeFinished = onCommitAdvancedSettings,
                            )

                            GraphicsSliderCard(
                                title = "Cloud Scale",
                                badgeText = if (cloudShadowsEnabled) "${cloudShadowScalePct}%" else "OFF",
                                value = cloudShadowScalePct.toFloat(),
                                valueRange = 50f..200f,
                                steps = 14,
                                enabled = cloudShadowsEnabled,
                                leftLabel = "Compact",
                                rightLabel = "Giant Billowy",
                                accentColor = Color(0xFF6366F1),
                                helperText = "Larger silhouettes cover multiple houses & plaza at once",
                                badgeTag = "gfx_cloud_scale_badge",
                                sliderTag = "gfx_cloud_scale_slider",
                                onValueChange = { raw -> onChangeCloudShadowScalePct(((raw / 10f).roundToInt() * 10).coerceIn(50, 200)) },
                                onValueChangeFinished = onCommitAdvancedSettings,
                            )

                            GraphicsSliderCard(
                                title = "Cloud Drift Speed",
                                badgeText = if (cloudShadowsEnabled) "${cloudShadowSpeedPct}%" else "OFF",
                                value = cloudShadowSpeedPct.toFloat(),
                                valueRange = 20f..220f,
                                steps = 19,
                                enabled = cloudShadowsEnabled,
                                leftLabel = "Calm Drift",
                                rightLabel = "Breezy",
                                accentColor = Color(0xFF6366F1),
                                badgeTag = "gfx_cloud_speed_badge",
                                sliderTag = "gfx_cloud_speed_slider",
                                onValueChange = { raw -> onChangeCloudShadowSpeedPct(((raw / 10f).roundToInt() * 10).coerceIn(20, 220)) },
                                onValueChangeFinished = onCommitAdvancedSettings,
                            )
                        }
                    }
                }
            }
        }
    }
}
