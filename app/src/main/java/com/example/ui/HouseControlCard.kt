package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.RotateLeft
import androidx.compose.material.icons.automirrored.filled.RotateRight
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.EditLocationAlt
import androidx.compose.material.icons.filled.Fence
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalFlorist
import androidx.compose.material.icons.filled.Upgrade
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.game.PlayerHouseState
import com.example.ui.theme.FredokaFontFamily
import com.example.ui.theme.IslaColors
import com.example.ui.theme.JakartaFontFamily

@Composable
fun HouseManageCard(
    house: PlayerHouseState,
    coins: Int,
    bayanihan: Int,
    onUpgrade: () -> Unit,
    onCyclePoste: () -> Unit,
    onCycleHarang: () -> Unit,
    onCycleHalaman: () -> Unit,
    onEnterEditMode: () -> Unit,
    onClose: () -> Unit,
    onEnterHouse: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val tierInfo = house.tierInfo
    val nextTier = house.nextTier
    val canAfford = nextTier != null && (coins >= nextTier.coinCost || bayanihan >= nextTier.bayanihanReq)

    Surface(
        modifier = modifier
            .widthIn(max = 430.dp)
            .fillMaxWidth(0.92f)
            .shadow(14.dp, RoundedCornerShape(24.dp)),
        shape = RoundedCornerShape(24.dp),
        color = Color.White,
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .background(IslaColors.Teal.copy(alpha = 0.14f), CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Home,
                            contentDescription = "Bahay ni Pinsan",
                            tint = IslaColors.Teal,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    Column {
                        Text(
                            text = "Bahay ni Pinsan · Tier ${tierInfo.level}",
                            fontFamily = FredokaFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = IslaColors.TextPrimary,
                        )
                        Text(
                            text = "${tierInfo.title} · ₱$coins · $bayanihan% Bayanihan",
                            fontFamily = JakartaFontFamily,
                            fontSize = 10.sp,
                            color = IslaColors.TextMuted,
                        )
                    }
                }
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("house_panel_close_button"),
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = "Close house panel",
                        tint = IslaColors.TextMuted,
                    )
                }
            }

            Spacer(Modifier.height(8.dp))

            // Upgrade Tier card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFFF3FAF7), RoundedCornerShape(14.dp))
                    .border(1.dp, IslaColors.Bayanihan.copy(alpha = 0.25f), RoundedCornerShape(14.dp))
                    .padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (nextTier != null) "Next: Tier ${nextTier.level} · ${nextTier.title}" else "Max Tier Achieved!",
                        fontFamily = FredokaFontFamily,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 12.sp,
                        color = IslaColors.TextPrimary,
                    )
                    Text(
                        text = if (nextTier != null) {
                            "${nextTier.desc}\nNeed ₱${nextTier.coinCost} OR ${nextTier.bayanihanReq}% Bayanihan"
                        } else {
                            "Grand concrete veranda unlocked!"
                        },
                        fontFamily = JakartaFontFamily,
                        fontSize = 9.5.sp,
                        lineHeight = 12.sp,
                        color = IslaColors.TextMuted,
                    )
                }
                if (nextTier != null) {
                    Spacer(Modifier.width(8.dp))
                    Button(
                        onClick = onUpgrade,
                        enabled = canAfford,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = IslaColors.Bayanihan,
                            disabledContainerColor = Color(0xFFCBD5E1),
                        ),
                        modifier = Modifier.testTag("house_upgrade_button"),
                    ) {
                        Icon(Icons.Filled.Upgrade, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(3.dp))
                        Text(
                            text = if (bayanihan >= nextTier.bayanihanReq) "Free!" else "₱${nextTier.coinCost}",
                            fontFamily = FredokaFontFamily,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }

            Spacer(Modifier.height(8.dp))

            // Modular Yard Slots: Poste, Harang, Halaman
            Text(
                text = "Outdoor Yard Slots (Tap to cycle)",
                fontFamily = FredokaFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 11.sp,
                color = IslaColors.TextMuted,
            )
            Spacer(Modifier.height(5.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                YardSlotChip(
                    icon = Icons.Filled.Lightbulb,
                    title = "Poste",
                    value = house.posteStyle.label,
                    accent = Color(0xFFF59E0B),
                    onClick = onCyclePoste,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("yard_slot_poste"),
                )
                YardSlotChip(
                    icon = Icons.Filled.Fence,
                    title = "Harang",
                    value = house.harangStyle.label,
                    accent = Color(0xFF8C5D34),
                    onClick = onCycleHarang,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("yard_slot_harang"),
                )
                YardSlotChip(
                    icon = Icons.Filled.LocalFlorist,
                    title = "Halaman",
                    value = house.halamanStyle.label,
                    accent = IslaColors.Bayanihan,
                    onClick = onCycleHalaman,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("yard_slot_halaman"),
                )
            }

            Spacer(Modifier.height(10.dp))

            // Bottom action row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (onEnterHouse != null) {
                    Button(
                        onClick = onEnterHouse,
                        shape = RoundedCornerShape(999.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = IslaColors.Bayanihan),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("house_enter_interior_button"),
                    ) {
                        Icon(Icons.Filled.Home, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Pumasok", fontFamily = FredokaFontFamily, fontSize = 12.sp)
                    }
                }
                Button(
                    onClick = onEnterEditMode,
                    shape = RoundedCornerShape(999.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = IslaColors.Teal),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("house_edit_placement_button"),
                ) {
                    Icon(Icons.Filled.EditLocationAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Move / Rotate", fontFamily = FredokaFontFamily, fontSize = 12.sp)
                }
            }
        }
    }
}

@Composable
private fun YardSlotChip(
    icon: ImageVector,
    title: String,
    value: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .height(54.dp)
            .background(Color(0xFFF8FAFC), RoundedCornerShape(12.dp))
            .border(1.dp, accent.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 5.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = title, tint = accent, modifier = Modifier.size(13.dp))
            Spacer(Modifier.width(3.dp))
            Text(
                text = title,
                fontFamily = FredokaFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = 10.sp,
                color = IslaColors.TextPrimary,
            )
        }
        Text(
            text = value,
            fontFamily = JakartaFontFamily,
            fontSize = 9.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = IslaColors.TextMuted,
            maxLines = 1,
        )
    }
}

@Composable
fun HouseEditBar(
    house: PlayerHouseState,
    onNudge: (Float, Float) -> Unit,
    onRotate: (Float) -> Unit,
    onSave: () -> Unit,
    onCancel: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier
            .shadow(12.dp, RoundedCornerShape(999.dp))
            .border(1.5.dp, IslaColors.Bayanihan.copy(alpha = 0.55f), RoundedCornerShape(999.dp)),
        shape = RoundedCornerShape(999.dp),
        color = Color.White.copy(alpha = 0.96f),
    ) {
        Row(
            modifier = Modifier
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            // Grid nudge arrows (1.0f snap step)
            IconButton(
                onClick = { onNudge(-house.gridSnap, 0f) },
                modifier = Modifier.testTag("house_nudge_left"),
            ) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Move house west", tint = IslaColors.TextPrimary) }
            IconButton(
                onClick = { onNudge(0f, -house.gridSnap) },
                modifier = Modifier.testTag("house_nudge_up"),
            ) { Icon(Icons.Filled.ArrowUpward, contentDescription = "Move house north", tint = IslaColors.TextPrimary) }
            IconButton(
                onClick = { onNudge(0f, house.gridSnap) },
                modifier = Modifier.testTag("house_nudge_down"),
            ) { Icon(Icons.Filled.ArrowDownward, contentDescription = "Move house south", tint = IslaColors.TextPrimary) }
            IconButton(
                onClick = { onNudge(house.gridSnap, 0f) },
                modifier = Modifier.testTag("house_nudge_right"),
            ) { Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Move house east", tint = IslaColors.TextPrimary) }

            Spacer(Modifier.width(4.dp))

            // Rotate yaw (45 deg snaps)
            IconButton(
                onClick = { onRotate(-45f) },
                modifier = Modifier.testTag("house_rotate_left"),
            ) { Icon(Icons.AutoMirrored.Filled.RotateLeft, contentDescription = "Rotate house left", tint = IslaColors.Teal) }
            IconButton(
                onClick = { onRotate(45f) },
                modifier = Modifier.testTag("house_rotate_right"),
            ) { Icon(Icons.AutoMirrored.Filled.RotateRight, contentDescription = "Rotate house right", tint = IslaColors.Teal) }

            // Live snapped coordinates chip
            Column(
                modifier = Modifier.padding(horizontal = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = "X ${house.x.toInt()} · Z ${house.z.toInt()}",
                    fontFamily = FredokaFontFamily,
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold,
                    color = IslaColors.TextPrimary,
                )
                Text(
                    text = "${((house.yawDeg % 360f) + 360f).toInt() % 360}°",
                    fontFamily = JakartaFontFamily,
                    fontSize = 9.sp,
                    color = IslaColors.TextMuted,
                )
            }

            // Cancel & Save
            IconButton(
                onClick = onCancel,
                modifier = Modifier.testTag("house_edit_cancel"),
            ) { Icon(Icons.Filled.Close, contentDescription = "Cancel placement", tint = IslaColors.Selfish) }
            Button(
                onClick = onSave,
                shape = RoundedCornerShape(999.dp),
                colors = ButtonDefaults.buttonColors(containerColor = IslaColors.Bayanihan),
                modifier = Modifier.testTag("house_edit_save"),
            ) {
                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(3.dp))
                Text("Save", fontFamily = FredokaFontFamily, fontSize = 11.5.sp)
            }
        }
    }
}
