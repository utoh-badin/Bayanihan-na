package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

object IslaColors {
    val SkySunny = Color(0xFFDDF3FF)
    val SkyGloomy = Color(0xFF97A5B0)
    val SkyFiesta = Color(0xFFFFEFC9)
    val CreamVeil = Color(0xFFFFF9EF)
    val White = Color(0xFFFFFFFF)
    val TextPrimary = Color(0xFF2A2F35)
    val TextMuted = Color(0xFF65707D)
    val SoftSurface = Color(0xFFF2F5F7)
    val SoftBorder = Color(0xFFE5ECEF)

    val Bayanihan = Color(0xFF2BB673)
    val BayanihanDark = Color(0xFF1E8E58)
    val Gold = Color(0xFFF59E0B)
    val GoldWarm = Color(0xFFFBBF24)
    val AmberDark = Color(0xFFB45309)
    val AmberSurface = Color(0xFFFFFBF0)
    val Selfish = Color(0xFFE05A5A)
    val SelfishSurface = Color(0xFFFFF0F0)
    val SelfishText = Color(0xFFB83B3B)
    val Teal = Color(0xFF0EA5A5)
    val Coral = Color(0xFFEE6C4D)
    val Mint = Color(0xFF16A374)
    val TrackLeft = Color(0xFFF3D6D6)
    val TrackMid = Color(0xFFEDEFF2)
    val TrackRight = Color(0xFFCDEEDD)
    val DotMuted = Color(0xFFB7C0CA)
    val DarkPill = Color(0xFF2A2F35)
}

val FredokaFontFamily = FontFamily(
    Font(R.font.fredoka, FontWeight.Medium),
    Font(R.font.fredoka, FontWeight.SemiBold),
    Font(R.font.fredoka, FontWeight.Bold),
)

val JakartaFontFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
)

private val IslaLightColorScheme = lightColorScheme(
    primary = IslaColors.Bayanihan,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFCDEEDD),
    onPrimaryContainer = Color(0xFF0D472B),
    secondary = IslaColors.Teal,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD0F4F4),
    onSecondaryContainer = Color(0xFF064B4B),
    tertiary = IslaColors.Gold,
    onTertiary = Color.White,
    background = IslaColors.SkySunny,
    onBackground = IslaColors.TextPrimary,
    surface = IslaColors.White,
    onSurface = IslaColors.TextPrimary,
    surfaceVariant = IslaColors.SoftSurface,
    onSurfaceVariant = IslaColors.TextMuted,
    error = IslaColors.Selfish,
    onError = Color.White,
    outline = IslaColors.SoftBorder,
)

val IslaTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FredokaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FredokaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FredokaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
    ),
    titleSmall = TextStyle(
        fontFamily = FredokaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = JakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = JakartaFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 19.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = JakartaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = JakartaFontFamily,
        fontWeight = FontWeight.Bold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = JakartaFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 10.sp,
        lineHeight = 12.sp,
    ),
)

val IslaShapes = Shapes(
    small = RoundedCornerShape(16.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(32.dp),
    extraLarge = RoundedCornerShape(999.dp),
)

@Composable
fun IslaBayanihanTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = IslaLightColorScheme,
        typography = IslaTypography,
        shapes = IslaShapes,
        content = content,
    )
}
