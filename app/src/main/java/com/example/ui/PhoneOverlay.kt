package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonetizationOn
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.Phishing
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Recycling
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.ChatThread
import com.example.game.ChatThreadId
import com.example.game.GameUiState
import com.example.game.PhoneApp
import com.example.game.PhoneCallState
import com.example.game.QuestStatus
import com.example.ui.theme.FredokaFontFamily
import com.example.ui.theme.IslaColors
import com.example.ui.theme.JakartaFontFamily

/**
 * Side HUD phone button revealed immediately after Cousin Miguel hands over the new phone,
 * with a brief "Phone unlocked" callout + subtle bounce/pulse ring, then rings after ~1 minute of free roam.
 */
@Composable
fun PhoneHudButton(
    callState: PhoneCallState,
    unreadCount: Int,
    ringAlertVisible: Boolean,
    unlockCalloutVisible: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isRinging = callState == PhoneCallState.RINGING
    val showUnlockCue = unlockCalloutVisible && !isRinging
    val transition = rememberInfiniteTransition(label = "phone_ring")
    val ringScale by transition.animateFloat(
        initialValue = 1f,
        targetValue = if (isRinging) 1.13f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 480, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "ringScale",
    )
    val ringWiggle by transition.animateFloat(
        initialValue = if (isRinging) -9f else 0f,
        targetValue = if (isRinging) 9f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 220, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "ringWiggle",
    )
    val unlockBounceY by transition.animateFloat(
        initialValue = 0f,
        targetValue = if (showUnlockCue) -5f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 520, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "unlockBounceY",
    )
    val pulseProgress by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "unlockPulse",
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        AnimatedVisibility(
            visible = showUnlockCue,
            enter = fadeIn(tween(220)) + scaleIn(initialScale = 0.85f),
            exit = fadeOut(tween(260)) + scaleOut(targetScale = 0.88f),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .offset(y = unlockBounceY.dp * 0.4f)
                    .clickable(onClick = onClick)
                    .testTag("phone_unlock_callout"),
            ) {
                Surface(
                    modifier = Modifier.shadow(8.dp, RoundedCornerShape(14.dp)),
                    shape = RoundedCornerShape(14.dp),
                    color = Color.White,
                ) {
                    Row(
                        modifier = Modifier
                            .border(1.5.dp, Color(0xFF0EA5A5), RoundedCornerShape(14.dp))
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            Icons.Filled.PhoneAndroid,
                            contentDescription = null,
                            tint = Color(0xFF0EA5A5),
                            modifier = Modifier.size(15.dp),
                        )
                        Column {
                            Text(
                                text = "Phone unlocked",
                                fontFamily = FredokaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = IslaColors.TextPrimary,
                                lineHeight = 12.sp,
                            )
                            Text(
                                text = "Tap to open",
                                fontFamily = JakartaFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                fontSize = 9.sp,
                                color = IslaColors.Teal,
                                lineHeight = 10.sp,
                            )
                        }
                    }
                }
                // Crisp right-pointing triangle arrow aimed at the phone icon
                Canvas(
                    modifier = Modifier
                        .size(width = 8.dp, height = 14.dp)
                        .offset(x = (-1).dp),
                ) {
                    val arrow = Path().apply {
                        moveTo(0f, 0f)
                        lineTo(size.width, size.height * 0.5f)
                        lineTo(0f, size.height)
                        close()
                    }
                    drawPath(arrow, color = Color(0xFF0EA5A5))
                    val inner = Path().apply {
                        moveTo(0f, 2f)
                        lineTo(size.width - 2f, size.height * 0.5f)
                        lineTo(0f, size.height - 2f)
                        close()
                    }
                    drawPath(inner, color = Color.White)
                }
            }
        }

        AnimatedVisibility(
            visible = isRinging && ringAlertVisible,
            enter = fadeIn() + scaleIn(initialScale = 0.85f),
            exit = fadeOut() + scaleOut(targetScale = 0.85f),
        ) {
            Surface(
                modifier = Modifier
                    .shadow(8.dp, RoundedCornerShape(16.dp))
                    .clickable(onClick = onClick)
                    .testTag("phone_ring_callout"),
                shape = RoundedCornerShape(16.dp),
                color = Color.White,
            ) {
                Row(
                    modifier = Modifier
                        .border(1.5.dp, IslaColors.Gold, RoundedCornerShape(16.dp))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        Icons.Filled.Call,
                        contentDescription = null,
                        tint = IslaColors.Bayanihan,
                        modifier = Modifier.size(16.dp),
                    )
                    Column {
                        Text(
                            text = "Bzzzt—ring!",
                            fontFamily = FredokaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 11.sp,
                            color = IslaColors.TextPrimary,
                            lineHeight = 12.sp,
                        )
                        Text(
                            text = "Tumatawag si Pinsan!",
                            fontFamily = JakartaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 9.5.sp,
                            color = IslaColors.Teal,
                            lineHeight = 11.sp,
                        )
                    }
                }
            }
        }

        Box(
            contentAlignment = Alignment.TopEnd,
            modifier = Modifier.offset(y = if (showUnlockCue) unlockBounceY.dp else 0.dp),
        ) {
            // Subtle expanding pulse ring halo when phone is newly unlocked or ringing
            if (showUnlockCue || isRinging) {
                val haloColor = if (isRinging) IslaColors.Gold else Color(0xFF0EA5A5)
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .scale(1.0f + pulseProgress * 0.42f)
                        .border(
                            width = 2.5.dp,
                            color = haloColor.copy(alpha = (1f - pulseProgress) * 0.72f),
                            shape = RoundedCornerShape(20.dp),
                        ),
                )
            }
            Surface(
                modifier = Modifier
                    .size(52.dp)
                    .scale(if (isRinging) ringScale else 1f)
                    .rotate(if (isRinging) ringWiggle else 0f)
                    .shadow(10.dp, RoundedCornerShape(18.dp))
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onClick)
                    .testTag("phone_hud_button"),
                shape = RoundedCornerShape(18.dp),
                color = if (isRinging) IslaColors.Bayanihan else Color(0xFF0EA5A5),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(2.dp, Color.White, RoundedCornerShape(18.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = if (isRinging) Icons.Filled.Call else Icons.Filled.PhoneAndroid,
                        contentDescription = if (isRinging) "Answer Cousin Miguel's call" else "Open Phone",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
            if (unreadCount > 0 || isRinging) {
                Box(
                    modifier = Modifier
                        .offset(x = 2.dp, y = (-2).dp)
                        .size(20.dp)
                        .shadow(3.dp, CircleShape)
                        .background(if (isRinging) Color(0xFFEF4444) else IslaColors.Gold, CircleShape)
                        .border(1.5.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = if (isRinging) "!" else unreadCount.coerceAtMost(9).toString(),
                        fontFamily = FredokaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = Color.White,
                    )
                }
            }
        }
    }
}

/**
 * Full cozy Nintendo/Animal Crossing-style smartphone modal with Home Grid,
 * BarangayChat, Notes (Quest Log), Inventory, and Gallery.
 * Tapping outside the phone frame or pressing X cleanly returns to the diorama.
 */
@Composable
fun PhoneOverlay(
    state: GameUiState,
    compact: Boolean,
    onClose: () -> Unit,
    onOpenApp: (PhoneApp) -> Unit,
    onSelectNotesTab: (Int) -> Unit,
    onOpenThread: (ChatThreadId) -> Unit,
    onCloseThread: () -> Unit,
    onAnswerCall: () -> Unit,
    onAdvanceThread: (ChatThreadId) -> Unit,
    onSendBogartReply: () -> Unit,
    onConfirmBogartQuest: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val phone = state.phone
    val frameWidth = if (compact) 340.dp else 400.dp
    val frameMaxHeight = if (compact) 520.dp else 360.dp

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0x520F172A))
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClose,
            ),
        contentAlignment = Alignment.Center,
    ) {
        // Smartphone bezel (consumes inner taps so only tapping outside closes!)
        Surface(
            modifier = Modifier
                .widthIn(max = frameWidth)
                .fillMaxWidth(0.92f)
                .heightIn(min = 290.dp, max = frameMaxHeight)
                .shadow(22.dp, RoundedCornerShape(32.dp))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .testTag("phone_overlay"),
            shape = RoundedCornerShape(32.dp),
            color = Color(0xFFFFFBF2),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(3.5.dp, Color(0xFF0EA5A5), RoundedCornerShape(32.dp)),
            ) {
                // Top smartphone status bar + navigation header
                PhoneStatusBar(
                    timeText = state.formattedTime,
                    app = phone.activeApp,
                    threadTitle = phone.threads.firstOrNull { it.id == phone.activeThreadId }?.senderName,
                    onBack = {
                        when {
                            phone.activeApp == PhoneApp.CHAT && phone.activeThreadId != null -> onCloseThread()
                            phone.activeApp != PhoneApp.HOME -> onOpenApp(PhoneApp.HOME)
                            else -> onClose()
                        }
                    },
                    onHome = { onOpenApp(PhoneApp.HOME) },
                    onClose = onClose,
                )

                // Active screen body
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFFF4FBF8), Color(0xFFFFF8EC)),
                            ),
                        ),
                ) {
                    when (phone.activeApp) {
                        PhoneApp.HOME -> PhoneHomeGrid(
                            state = state,
                            onOpenApp = onOpenApp,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        PhoneApp.CHAT -> PhoneChatApp(
                            state = state,
                            onOpenThread = onOpenThread,
                            onAnswerCall = onAnswerCall,
                            onAdvanceThread = onAdvanceThread,
                            onSendBogartReply = onSendBogartReply,
                            onConfirmBogartQuest = onConfirmBogartQuest,
                        )
                        PhoneApp.NOTES -> PhoneNotesApp(
                            state = state,
                            onSelectTab = onSelectNotesTab,
                        )
                        PhoneApp.INVENTORY -> PhoneInventoryApp(state = state)
                        PhoneApp.GALLERY -> PhoneGalleryApp(state = state)
                    }
                }

                // Bottom home bar pill (tapping goes Home or closes on Home)
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color(0xFFFFFBF2))
                        .padding(vertical = 7.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 88.dp, height = 5.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(Color(0xFFCBD5E1))
                            .clickable {
                                if (phone.activeApp == PhoneApp.HOME) onClose()
                                else onOpenApp(PhoneApp.HOME)
                            },
                    )
                }
            }
        }
    }
}

@Composable
private fun PhoneStatusBar(
    timeText: String,
    app: PhoneApp,
    threadTitle: String?,
    onBack: () -> Unit,
    onHome: () -> Unit,
    onClose: () -> Unit,
) {
    val title = when {
        app == PhoneApp.CHAT && threadTitle != null -> threadTitle
        app == PhoneApp.CHAT -> "BarangayChat"
        app == PhoneApp.NOTES -> "Notes"
        app == PhoneApp.INVENTORY -> "Inventory"
        app == PhoneApp.GALLERY -> "Gallery"
        else -> "Isla Phone"
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(Color(0xFF0EA5A5))
            .padding(horizontal = 10.dp, vertical = 6.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = timeText,
                fontFamily = JakartaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = Color.White.copy(alpha = 0.92f),
            )
            // Subtle speaker notch pill
            Box(
                modifier = Modifier
                    .size(width = 46.dp, height = 6.dp)
                    .background(Color(0xFF0B7A7A), RoundedCornerShape(999.dp)),
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Icon(
                    Icons.Filled.Wifi,
                    contentDescription = "Barangay signal",
                    tint = Color.White,
                    modifier = Modifier.size(12.dp),
                )
                Box(
                    modifier = Modifier
                        .size(width = 16.dp, height = 8.dp)
                        .border(1.dp, Color.White, RoundedCornerShape(2.dp))
                        .padding(1.5.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(0.82f)
                            .background(Color(0xFF86EFAC), RoundedCornerShape(1.dp)),
                    )
                }
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (app != PhoneApp.HOME) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("phone_back_button"),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                } else {
                    Spacer(Modifier.width(8.dp))
                }
                Text(
                    text = title,
                    fontFamily = FredokaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                if (app != PhoneApp.HOME) {
                    IconButton(
                        onClick = onHome,
                        modifier = Modifier.testTag("phone_home_button"),
                    ) {
                        Icon(
                            Icons.Filled.Home,
                            contentDescription = "Phone Home",
                            tint = Color.White,
                            modifier = Modifier.size(19.dp),
                        )
                    }
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("phone_close_button"),
                ) {
                    Icon(
                        Icons.Filled.Close,
                        contentDescription = "Close phone",
                        tint = Color.White,
                        modifier = Modifier.size(20.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun PhoneHomeGrid(
    state: GameUiState,
    onOpenApp: (PhoneApp) -> Unit,
    modifier: Modifier = Modifier,
) {
    val chatUnread = state.phone.threads.count { it.unread } + if (state.phone.callState == PhoneCallState.RINGING) 1 else 0
    val activeQuestBadge = when {
        state.phone.bogartQuestStatus == QuestStatus.ACTIVE -> 1
        state.phone.bogartQuestStatus == QuestStatus.AVAILABLE -> 1
        else -> 0
    }
    val itemKinds = listOf(state.punlaCount, state.gulayCount, state.mangoes, state.fishCount).count { it > 0 }

    Column(
        modifier = modifier
            .padding(horizontal = 18.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (state.phone.callState == PhoneCallState.RINGING) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenApp(PhoneApp.CHAT) }
                    .testTag("phone_home_call_banner"),
                shape = RoundedCornerShape(16.dp),
                color = Color(0xFFFEF3C7),
            ) {
                Row(
                    modifier = Modifier
                        .border(1.dp, IslaColors.Gold, RoundedCornerShape(16.dp))
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(Icons.Filled.Call, contentDescription = null, tint = IslaColors.AmberDark, modifier = Modifier.size(18.dp))
                    Text(
                        text = "Bzzzt—ring! Tumatawag si Pinsan Miguel!",
                        fontFamily = FredokaFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.5.sp,
                        color = IslaColors.TextPrimary,
                    )
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HomeAppTile(
                label = "BarangayChat",
                subtitle = if (chatUnread > 0) "$chatUnread bago" else "Mensahero",
                icon = Icons.AutoMirrored.Filled.Chat,
                tileColor = Color(0xFF2BB673),
                badgeCount = chatUnread,
                onClick = { onOpenApp(PhoneApp.CHAT) },
                testTag = "app_chat",
                modifier = Modifier.weight(1f),
            )
            HomeAppTile(
                label = "Notes",
                subtitle = "Quest Log",
                icon = Icons.Filled.EditNote,
                tileColor = Color(0xFFF59E0B),
                badgeCount = activeQuestBadge,
                onClick = { onOpenApp(PhoneApp.NOTES) },
                testTag = "app_notes",
                modifier = Modifier.weight(1f),
            )
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            HomeAppTile(
                label = "Inventory",
                subtitle = "$itemKinds uri ng item",
                icon = Icons.Filled.Inventory2,
                tileColor = Color(0xFFEE6C4D),
                badgeCount = 0,
                onClick = { onOpenApp(PhoneApp.INVENTORY) },
                testTag = "app_inventory",
                modifier = Modifier.weight(1f),
            )
            HomeAppTile(
                label = "Gallery",
                subtitle = "${state.phone.unlockedMemories.size}/6 alaala",
                icon = Icons.Filled.PhotoLibrary,
                tileColor = Color(0xFF38BDF8),
                badgeCount = 0,
                onClick = { onOpenApp(PhoneApp.GALLERY) },
                testTag = "app_gallery",
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun HomeAppTile(
    label: String,
    subtitle: String,
    icon: ImageVector,
    tileColor: Color,
    badgeCount: Int,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .shadow(4.dp, RoundedCornerShape(20.dp))
            .clip(RoundedCornerShape(20.dp))
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = RoundedCornerShape(20.dp),
        color = Color.White,
    ) {
        Box(modifier = Modifier.padding(vertical = 12.dp, horizontal = 8.dp)) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Box(contentAlignment = Alignment.TopEnd) {
                    Box(
                        modifier = Modifier
                            .size(46.dp)
                            .background(tileColor, RoundedCornerShape(15.dp)),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            icon,
                            contentDescription = label,
                            tint = Color.White,
                            modifier = Modifier.size(26.dp),
                        )
                    }
                    if (badgeCount > 0) {
                        Box(
                            modifier = Modifier
                                .offset(x = 4.dp, y = (-4).dp)
                                .size(18.dp)
                                .background(Color(0xFFEF4444), CircleShape)
                                .border(1.5.dp, Color.White, CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                badgeCount.toString(),
                                fontFamily = FredokaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 9.5.sp,
                                color = Color.White,
                            )
                        }
                    }
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    text = label,
                    fontFamily = FredokaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.5.sp,
                    color = IslaColors.TextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = subtitle,
                    fontFamily = JakartaFontFamily,
                    fontWeight = FontWeight.Medium,
                    fontSize = 9.sp,
                    color = IslaColors.TextMuted,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun PhoneChatApp(
    state: GameUiState,
    onOpenThread: (ChatThreadId) -> Unit,
    onAnswerCall: () -> Unit,
    onAdvanceThread: (ChatThreadId) -> Unit,
    onSendBogartReply: () -> Unit,
    onConfirmBogartQuest: () -> Unit,
) {
    val phone = state.phone
    val activeThread = phone.threads.firstOrNull { it.id == phone.activeThreadId }
    if (activeThread == null) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            phone.threads.forEach { thread ->
                ChatThreadRow(
                    thread = thread,
                    isRinging = thread.id == ChatThreadId.MIGUEL && phone.callState == PhoneCallState.RINGING,
                    onClick = { onOpenThread(thread.id) },
                )
            }
        }
        return
    }

    // Active Messenger-like conversation thread
    val isMiguelRinging = activeThread.id == ChatThreadId.MIGUEL && phone.callState == PhoneCallState.RINGING
    val shownMessages = if (isMiguelRinging) emptyList() else activeThread.messages.take(activeThread.revealedCount)
    val hasMorePages = !isMiguelRinging && activeThread.revealedCount < activeThread.messages.size

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (isMiguelRinging) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .shadow(4.dp, RoundedCornerShape(18.dp)),
                shape = RoundedCornerShape(18.dp),
                color = Color(0xFFECFDF5),
            ) {
                Column(
                    modifier = Modifier
                        .border(1.5.dp, IslaColors.Bayanihan, RoundedCornerShape(18.dp))
                        .padding(14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .background(activeThread.badgeColor, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
                    }
                    Text(
                        text = "Bzzzt—ring!\nUy, tumatawag si Pinsan!\nSilipin natin ang balita niya.",
                        fontFamily = JakartaFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        lineHeight = 17.sp,
                        color = IslaColors.TextPrimary,
                        textAlign = TextAlign.Center,
                    )
                    Button(
                        onClick = onAnswerCall,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = IslaColors.Bayanihan),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("answer_miguel_call_button"),
                    ) {
                        Icon(Icons.Filled.Call, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Sagutin si Pinsan", fontFamily = FredokaFontFamily, fontSize = 12.5.sp)
                    }
                }
            }
            return@Column
        }

        // Conversation bubbles (2-3 lines max each!)
        shownMessages.forEach { msg ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = if (msg.fromPlayer) Arrangement.End else Arrangement.Start,
            ) {
                Surface(
                    modifier = Modifier
                        .widthIn(max = 265.dp)
                        .clickable(enabled = hasMorePages) { onAdvanceThread(activeThread.id) },
                    shape = RoundedCornerShape(
                        topStart = 16.dp,
                        topEnd = 16.dp,
                        bottomStart = if (msg.fromPlayer) 16.dp else 4.dp,
                        bottomEnd = if (msg.fromPlayer) 4.dp else 16.dp,
                    ),
                    color = if (msg.fromPlayer) IslaColors.Teal else Color.White,
                    shadowElevation = 2.dp,
                ) {
                    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
                        Text(
                            text = msg.text,
                            fontFamily = JakartaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.5.sp,
                            lineHeight = 16.sp,
                            color = if (msg.fromPlayer) Color.White else IslaColors.TextPrimary,
                        )
                        Spacer(Modifier.height(2.dp))
                        Text(
                            text = msg.timeLabel,
                            fontFamily = JakartaFontFamily,
                            fontSize = 8.5.sp,
                            color = if (msg.fromPlayer) Color.White.copy(alpha = 0.78f) else IslaColors.TextMuted,
                        )
                    }
                }
            }
        }

        if (hasMorePages) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                Surface(
                    modifier = Modifier
                        .clickable { onAdvanceThread(activeThread.id) }
                        .testTag("chat_next_page_button"),
                    shape = RoundedCornerShape(999.dp),
                    color = IslaColors.SoftSurface,
                ) {
                    Text(
                        text = "Tap para magpatuloy ▸ (${activeThread.revealedCount}/${activeThread.messages.size})",
                        fontFamily = FredokaFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 11.sp,
                        color = IslaColors.TextPrimary,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
            }
        } else if (activeThread.id == ChatThreadId.BOGART) {
            Spacer(Modifier.height(2.dp))
            if (!activeThread.miniReplySent) {
                Surface(
                    modifier = Modifier
                        .align(Alignment.End)
                        .clickable(onClick = onSendBogartReply)
                        .testTag("bogart_mini_reply_button"),
                    shape = RoundedCornerShape(999.dp),
                    color = Color(0xFFE0F2FE),
                ) {
                    Text(
                        text = "Reply: \"Sige Kuya, papunta na.\"",
                        fontFamily = JakartaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        color = Color(0xFF0369A1),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                    )
                }
            }
            when (phone.bogartQuestStatus) {
                QuestStatus.AVAILABLE, QuestStatus.LOCKED -> {
                    Button(
                        onClick = onConfirmBogartQuest,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = IslaColors.Bayanihan),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("confirm_bogart_quest_button"),
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = "Confirm Quest: Tanim, Ani, Ambag",
                            fontFamily = FredokaFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Text(
                        text = "Pwede mo ring isara muna at i-confirm anytime.",
                        fontFamily = JakartaFontFamily,
                        fontSize = 9.5.sp,
                        color = IslaColors.TextMuted,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                QuestStatus.ACTIVE -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFECFDF5),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Quest Active · Silipin ang Notes para sa progress!",
                            fontFamily = FredokaFontFamily,
                            fontSize = 11.sp,
                            color = IslaColors.Bayanihan,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
                        )
                    }
                }
                QuestStatus.COMPLETED -> {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = Color(0xFFFEF3C7),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "✓ Quest Completed! (+₱60 · +12 Bayanihan)",
                            fontFamily = FredokaFontFamily,
                            fontSize = 11.sp,
                            color = IslaColors.AmberDark,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.padding(vertical = 8.dp, horizontal = 10.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ChatThreadRow(
    thread: ChatThread,
    isRinging: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .shadow(2.dp, RoundedCornerShape(16.dp))
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .testTag("chat_thread_${thread.id.name.lowercase()}"),
        shape = RoundedCornerShape(16.dp),
        color = if (isRinging) Color(0xFFECFDF5) else Color.White,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = if (isRinging) 1.5.dp else 0.dp,
                    color = if (isRinging) IslaColors.Bayanihan else Color.Transparent,
                    shape = RoundedCornerShape(16.dp),
                )
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .background(thread.badgeColor, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = thread.avatarTag,
                    fontFamily = FredokaFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = Color.White,
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = thread.senderName,
                        fontFamily = FredokaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp,
                        color = IslaColors.TextPrimary,
                        maxLines = 1,
                    )
                    Text(
                        text = thread.timeLabel,
                        fontFamily = JakartaFontFamily,
                        fontSize = 9.sp,
                        color = IslaColors.TextMuted,
                    )
                }
                Text(
                    text = thread.preview,
                    fontFamily = JakartaFontFamily,
                    fontWeight = if (thread.unread || isRinging) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 10.sp,
                    color = if (isRinging) IslaColors.Bayanihan else IslaColors.TextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (thread.unread || isRinging) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .background(if (isRinging) Color(0xFFEF4444) else IslaColors.Bayanihan, CircleShape),
                )
            }
        }
    }
}

@Composable
private fun PhoneNotesApp(
    state: GameUiState,
    onSelectTab: (Int) -> Unit,
) {
    val tab = state.phone.notesTab
    val p = state.phone
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Tab switcher: Active | Completed | Goals
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(Color(0xFFE2E8F0), RoundedCornerShape(999.dp))
                .padding(3.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            listOf("Active", "Completed", "Goals").forEachIndexed { idx, label ->
                val selected = tab == idx
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(999.dp))
                        .background(if (selected) Color.White else Color.Transparent)
                        .clickable { onSelectTab(idx) }
                        .padding(vertical = 7.dp)
                        .testTag("notes_tab_$idx"),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        fontFamily = FredokaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.5.sp,
                        color = if (selected) IslaColors.TextPrimary else IslaColors.TextMuted,
                        maxLines = 1,
                    )
                }
            }
        }

        when (tab) {
            0 -> {
                if (p.bogartQuestStatus == QuestStatus.ACTIVE) {
                    QuestNoteCard(
                        title = "Tanim, Ani, Ambag · Kuya Bogart",
                        accent = Color(0xFF16A374),
                        lines = listOf(
                            Triple("Magtanim ng punla sa Taniman", p.bogartPlanted, if (p.bogartPlanted) "1/1" else "0/1"),
                            Triple("Mag-ani ng sariwang gulay", p.bogartHarvested, if (p.bogartHarvested) "1/1" else "0/1"),
                            Triple("Mag-ambag ng item sa barangay", p.bogartAmbagDone, if (p.bogartAmbagDone) "1/1" else "0/1"),
                        ),
                    )
                } else if (p.bogartQuestStatus == QuestStatus.AVAILABLE) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "May bagong quest sa BarangayChat!\nBuksan ang chat ni Kuya Bogart para i-confirm anytime.",
                            fontFamily = JakartaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = IslaColors.TextPrimary,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                } else {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = "Walang active quest ngayon. Mag-ikot muna sa barangay!",
                            fontFamily = JakartaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 11.sp,
                            color = IslaColors.TextMuted,
                            modifier = Modifier.padding(12.dp),
                        )
                    }
                }
            }
            1 -> {
                if (state.onboarding.questDone || state.onboarding.debriefDone) {
                    QuestNoteCard(
                        title = "Chapter 1 · Unang Ikot sa Barangay",
                        accent = IslaColors.Teal,
                        lines = listOf(
                            Triple("Pumitas ng mangga o mangisda", true, "1/1"),
                            Triple("Mag-ambag sa kapitbahay", true, "1/1"),
                            Triple("Linisin ang tapat ni Aling Bebang", true, "3/3"),
                            Triple("Mag-check-in kay Kapitan Cardo", true, "1/1"),
                        ),
                    )
                }
                if (p.bogartQuestStatus == QuestStatus.COMPLETED) {
                    QuestNoteCard(
                        title = "Tanim, Ani, Ambag · Kuya Bogart",
                        accent = Color(0xFF16A374),
                        lines = listOf(
                            Triple("Naitanim, naani, at na-ambag!", true, "3/3"),
                        ),
                    )
                }
            }
            else -> {
                // Barangay Goals (civic beautification with Kapitan Cardo + Bayanihan Points meter!)
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.White,
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "Kapitan Cardo · ${state.theme.displayName}",
                            fontFamily = FredokaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            color = Color(0xFF2B59C3),
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = "Bayanihan Points",
                                fontFamily = JakartaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp,
                                color = IslaColors.TextPrimary,
                            )
                            Text(
                                text = "${state.bayanihan}% / 100%",
                                fontFamily = FredokaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.5.sp,
                                color = IslaColors.Bayanihan,
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(12.dp)
                                .background(Color(0xFFE2E8F0), RoundedCornerShape(999.dp)),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxHeight()
                                    .fillMaxWidth((state.bayanihan / 100f).coerceIn(0f, 1f))
                                    .background(
                                        Brush.horizontalGradient(listOf(IslaColors.Teal, IslaColors.Bayanihan)),
                                        RoundedCornerShape(999.dp),
                                    ),
                            )
                        }
                        Text(
                            text = if (state.bayanihan >= 75) {
                                "Fiesta Ready! Makulay ang banderitas sa buong barangay."
                            } else {
                                "Mag-ambag at maglinis para maabot ang 75% Fiesta Goal!"
                            },
                            fontFamily = JakartaFontFamily,
                            fontSize = 10.sp,
                            color = IslaColors.TextMuted,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuestNoteCard(
    title: String,
    accent: Color,
    lines: List<Triple<String, Boolean, String>>,
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = Color.White,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = title,
                fontFamily = FredokaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 12.sp,
                color = accent,
            )
            lines.forEach { (label, done, count) ->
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
                                .size(15.dp)
                                .background(if (done) accent else Color.Transparent, CircleShape)
                                .border(1.5.dp, if (done) accent else Color(0xFFCBD5E1), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (done) {
                                Icon(Icons.Filled.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(10.dp))
                            }
                        }
                        Text(
                            text = label,
                            fontFamily = JakartaFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            fontSize = 10.5.sp,
                            color = if (done) IslaColors.TextMuted else IslaColors.TextPrimary,
                            textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Text(
                        text = count,
                        fontFamily = FredokaFontFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 10.sp,
                        color = if (done) accent else IslaColors.TextMuted,
                    )
                }
            }
        }
    }
}

private data class InvSlotData(
    val name: String,
    val desc: String,
    val count: Int,
    val icon: ImageVector,
    val color: Color,
)

@Composable
private fun PhoneInventoryApp(state: GameUiState) {
    val items = listOf(
        InvSlotData("Punla", "Itanim sa Taniman", state.punlaCount, Icons.Filled.Spa, Color(0xFF16A374)),
        InvSlotData("Gulay", "Sariwang ani", state.gulayCount, Icons.Filled.Eco, Color(0xFF4CAF50)),
        InvSlotData("Mangga", "Matamis na bunga", state.mangoes, Icons.Filled.Park, Color(0xFFF59E0B)),
        InvSlotData("Isda", "Huli sa sapa", state.fishCount, Icons.Filled.Phishing, Color(0xFF0EA5A5)),
        InvSlotData("Piso (₱)", "Pambili sa tindahan", state.coins, Icons.Filled.MonetizationOn, Color(0xFFEAB308)),
        InvSlotData("Kalat", "Nalilinis sa purok", state.trashCleaned, Icons.Filled.Recycling, Color(0xFF64748B)),
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                pair.forEach { slot ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color.White,
                        shadowElevation = 2.dp,
                        modifier = Modifier.weight(1f),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Box(contentAlignment = Alignment.TopEnd) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .background(slot.color.copy(alpha = 0.16f), RoundedCornerShape(11.dp)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(slot.icon, contentDescription = slot.name, tint = slot.color, modifier = Modifier.size(19.dp))
                                }
                                Box(
                                    modifier = Modifier
                                        .offset(x = 4.dp, y = (-4).dp)
                                        .background(slot.color, RoundedCornerShape(999.dp))
                                        .padding(horizontal = 5.dp, vertical = 1.dp),
                                ) {
                                    Text(
                                        text = slot.count.toString(),
                                        fontFamily = FredokaFontFamily,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 8.5.sp,
                                        color = Color.White,
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = slot.name,
                                    fontFamily = FredokaFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 11.sp,
                                    color = IslaColors.TextPrimary,
                                    maxLines = 1,
                                )
                                Text(
                                    text = slot.desc,
                                    fontFamily = JakartaFontFamily,
                                    fontSize = 8.5.sp,
                                    color = IslaColors.TextMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private data class MemoryCardData(
    val id: String,
    val title: String,
    val hint: String,
    val skyTop: Color,
    val skyBot: Color,
    val hillColor: Color,
)

@Composable
private fun PhoneGalleryApp(state: GameUiState) {
    val memories = listOf(
        MemoryCardData("arrival", "Unang Biyahe", "Dating sa Isla", Color(0xFFFDE68A), Color(0xFFFDBA74), Color(0xFF4CAF50)),
        MemoryCardData("bahay_ni_pinsan", "Bahay ni Pinsan", "Pasok sa bahay", Color(0xFFBAE6FD), Color(0xFFE0F2FE), Color(0xFF84CC16)),
        MemoryCardData("chapter1", "Chapter 1: Ikot", "Starter Quest", Color(0xFF99F6E4), Color(0xFFFEF3C7), Color(0xFF22C55E)),
        MemoryCardData("sariwang_ani", "Sariwang Ani", "Quest ni Bogart", Color(0xFFBBF7D0), Color(0xFFFEF9C3), Color(0xFF16A34A)),
        MemoryCardData("fiesta", "Fiesta ng Purok", "75% Bayanihan", Color(0xFFFECDD3), Color(0xFFFDE68A), Color(0xFF10B981)),
        MemoryCardData("lakbay_jeep", "Lakbay-Jeep", "Bisitahin iba", Color(0xFFC7D2FE), Color(0xFFE0F2FE), Color(0xFF14B8A6)),
    )
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        memories.chunked(2).forEach { pair ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                pair.forEach { mem ->
                    val unlocked = state.phone.unlockedMemories.contains(mem.id)
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (unlocked) Color.White else Color(0xFFE2E8F0),
                        shadowElevation = if (unlocked) 2.dp else 0.dp,
                        modifier = Modifier.weight(1f),
                    ) {
                        Column(modifier = Modifier.padding(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(1.7f)
                                    .clip(RoundedCornerShape(11.dp)),
                                contentAlignment = Alignment.Center,
                            ) {
                                if (unlocked) {
                                    PostcardIllustration(mem)
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color(0xFFCBD5E1)),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            Icons.Filled.Lock,
                                            contentDescription = "Locked memory",
                                            tint = Color(0xFF64748B),
                                            modifier = Modifier.size(22.dp),
                                        )
                                    }
                                }
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (unlocked) mem.title else "???",
                                fontFamily = FredokaFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 10.sp,
                                color = if (unlocked) IslaColors.TextPrimary else IslaColors.TextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = if (unlocked) "Unlocked!" else mem.hint,
                                fontFamily = JakartaFontFamily,
                                fontSize = 8.5.sp,
                                color = if (unlocked) IslaColors.Bayanihan else IslaColors.TextMuted,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PostcardIllustration(mem: MemoryCardData) {
    Canvas(modifier = Modifier.fillMaxSize()) {
        drawRect(Brush.verticalGradient(listOf(mem.skyTop, mem.skyBot)))
        drawCircle(color = Color(0xFFFFFBEB), radius = size.minDimension * 0.22f, center = Offset(size.width * 0.78f, size.height * 0.28f))
        val hillPath = Path().apply {
            moveTo(0f, size.height)
            lineTo(0f, size.height * 0.65f)
            quadraticTo(size.width * 0.35f, size.height * 0.42f, size.width * 0.68f, size.height * 0.68f)
            quadraticTo(size.width * 0.85f, size.height * 0.56f, size.width, size.height * 0.66f)
            lineTo(size.width, size.height)
            close()
        }
        drawPath(hillPath, color = mem.hillColor)
        drawRoundRect(
            color = Color(0xFFFFF8E7),
            topLeft = Offset(size.width * 0.16f, size.height * 0.46f),
            size = Size(size.width * 0.22f, size.height * 0.26f),
            cornerRadius = CornerRadius(4f, 4f),
        )
        val roof = Path().apply {
            moveTo(size.width * 0.12f, size.height * 0.48f)
            lineTo(size.width * 0.27f, size.height * 0.30f)
            lineTo(size.width * 0.42f, size.height * 0.48f)
            close()
        }
        drawPath(roof, color = Color(0xFFD96B43))
    }
}
