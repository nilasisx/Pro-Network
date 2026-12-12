package com.theastramind.pronetwork.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

object ProColors {
    val DeepNavy = Color(0xFF050817)
    val NearBlack = Color(0xFF02040B)
    val DarkBlue = Color(0xFF0B1230)
    val ElectricPurple = Color(0xFF8B35FF)
    val NeonBlue = Color(0xFF20BFFF)
    val SoftViolet = Color(0xFFB68AFF)
    val NeonGreen = Color(0xFF21E89A)
    val SoftAmber = Color(0xFFFFB84D)
    val TextPrimary = Color(0xFFF5F5FF)
    val TextSecondary = Color(0xFF929BBF)
    val ErrorRed = Color(0xFFFF5C7A)
    val GlassBorder = Color(0x33FFFFFF)
    val GlassFill = Color(0xAD0B1230)
}

private val ProDarkColorScheme = darkColorScheme(
    primary = ProColors.ElectricPurple,
    secondary = ProColors.NeonBlue,
    tertiary = ProColors.SoftViolet,
    background = ProColors.DeepNavy,
    surface = ProColors.DarkBlue,
    onPrimary = ProColors.TextPrimary,
    onSecondary = ProColors.DeepNavy,
    onBackground = ProColors.TextPrimary,
    onSurface = ProColors.TextPrimary,
    onSurfaceVariant = ProColors.TextSecondary,
    error = ProColors.ErrorRed
)

private val ProTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        letterSpacing = 0.2.sp,
        color = ProColors.TextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        letterSpacing = 0.15.sp,
        color = ProColors.TextPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = ProColors.TextSecondary
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        letterSpacing = 0.3.sp,
        color = ProColors.TextSecondary
    )
)

@Composable
fun ProNetworkTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ProDarkColorScheme,
        typography = ProTypography,
        content = content
    )
}
