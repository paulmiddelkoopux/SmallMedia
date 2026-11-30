package com.smallmedia.yoti.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/** Warm day palette: cream and apricot, honey and terracotta accents. Never black. */
object WarmColors {
    val Cream = Color(0xFFFFF4E6)
    val Apricot = Color(0xFFFFD9B3)
    val Peach = Color(0xFFFFE8D1)
    val Honey = Color(0xFFF2B84B)
    val Terracotta = Color(0xFFD9774B)
    val Cocoa = Color(0xFF5A3E2B)
    val CocoaSoft = Color(0xFF8A6A55)
}

/** Dim amber night palette for bedtime cards. */
object NightColors {
    val Background = Color(0xFF2B1B11)
    val Surface = Color(0xFF3A2618)
    val Amber = Color(0xFFB8732E)
    val Glow = Color(0xFF8C5A2B)
    val Text = Color(0xFFE3C4A0)
}

/** The few colours child screens use; swapped wholesale for bedtime. */
@Immutable
data class ChildPalette(
    val background: Color,
    val surface: Color,
    val accent: Color,
    val glow: Color,
    val text: Color,
    val textSoft: Color,
    val button: Color,
    val buttonIcon: Color,
    val buttonDisabled: Color,
)

val DayPalette = ChildPalette(
    background = WarmColors.Cream,
    surface = WarmColors.Peach,
    accent = WarmColors.Terracotta,
    glow = WarmColors.Honey,
    text = WarmColors.Cocoa,
    textSoft = WarmColors.CocoaSoft,
    button = WarmColors.Terracotta,
    buttonIcon = WarmColors.Cream,
    buttonDisabled = WarmColors.Apricot,
)

val BedtimePalette = ChildPalette(
    background = NightColors.Background,
    surface = NightColors.Surface,
    accent = NightColors.Amber,
    glow = NightColors.Glow,
    text = NightColors.Text,
    textSoft = NightColors.Amber,
    button = NightColors.Surface,
    buttonIcon = NightColors.Amber,
    buttonDisabled = NightColors.Surface,
)

val LocalChildPalette = staticCompositionLocalOf { DayPalette }

private val WarmScheme = lightColorScheme(
    primary = WarmColors.Terracotta,
    onPrimary = WarmColors.Cream,
    secondary = WarmColors.Honey,
    onSecondary = WarmColors.Cocoa,
    background = WarmColors.Cream,
    onBackground = WarmColors.Cocoa,
    surface = WarmColors.Cream,
    onSurface = WarmColors.Cocoa,
    surfaceVariant = WarmColors.Peach,
    onSurfaceVariant = WarmColors.CocoaSoft,
    surfaceTint = WarmColors.Apricot,
)

private val Rounded = FontFamily.SansSerif

private val YotiTypography = Typography(
    displaySmall = TextStyle(fontFamily = Rounded, fontWeight = FontWeight.SemiBold, fontSize = 34.sp, lineHeight = 40.sp),
    headlineMedium = TextStyle(fontFamily = Rounded, fontWeight = FontWeight.SemiBold, fontSize = 28.sp, lineHeight = 34.sp),
    titleMedium = TextStyle(fontFamily = Rounded, fontWeight = FontWeight.Medium, fontSize = 18.sp, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontFamily = Rounded, fontSize = 16.sp, lineHeight = 22.sp),
)

/** Custom warm scheme with dynamic colour deliberately off, so nothing pulls in grey or black. */
@Composable
fun YotiTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = WarmScheme, typography = YotiTypography, content = content)
}
