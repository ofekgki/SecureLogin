package com.example.securelogin.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// ---- Colors ----
object VaultColors {
    val Background = Color(0xFF0A0F1C)      // deep navy
    val BackgroundAlt = Color(0xFF0F1626)
    val Surface = Color(0xFF131A2A)         // charcoal-navy cards
    val SurfaceRaised = Color(0xFF1A2335)
    val Border = Color(0xFF232D42)

    val Emerald = Color(0xFF10B981)
    val EmeraldBright = Color(0xFF34D399)
    val EmeraldDeep = Color(0xFF059669)
    val Blue = Color(0xFF3B82F6)            // active challenge
    val BlueBright = Color(0xFF60A5FA)
    val Danger = Color(0xFFEF4444)
    val Pending = Color(0xFF6B7280)

    val TextPrimary = Color(0xFFE6EAF2)
    val TextSecondary = Color(0xFF94A0B8)
    val TextMuted = Color(0xFF5B6680)
}

private val VaultColorScheme = darkColorScheme(
    primary = VaultColors.Emerald,
    onPrimary = Color(0xFF032118),
    secondary = VaultColors.Blue,
    background = VaultColors.Background,
    onBackground = VaultColors.TextPrimary,
    surface = VaultColors.Surface,
    onSurface = VaultColors.TextPrimary,
    surfaceVariant = VaultColors.SurfaceRaised,
    onSurfaceVariant = VaultColors.TextSecondary,
    outline = VaultColors.Border,
    outlineVariant = VaultColors.Border,
    error = VaultColors.Danger,
    onError = Color.White,
)

// ---- Typography ----
private val Sans = FontFamily.SansSerif

private val VaultTypography = Typography(
    headlineMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 34.sp, letterSpacing = (-0.5).sp),
    titleMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 22.sp),
    titleSmall = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    bodyMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, letterSpacing = 0.3.sp),
    labelMedium = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 12.sp, letterSpacing = 1.2.sp),
    labelSmall = TextStyle(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 11.sp, letterSpacing = 0.5.sp),
)

// ---- Shapes ----
private val VaultShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(24.dp),
)

// ponytail: dark-only by design, no light scheme
@Composable
fun SecretVaultTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = VaultColorScheme,
        typography = VaultTypography,
        shapes = VaultShapes,
        content = content,
    )
}
