package com.skdevstudio.crazyclock.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import com.skdevstudio.crazyclock.data.SettingsRepository
import com.skdevstudio.crazyclock.data.ThemeMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.skdevstudio.crazyclock.R

/** The colours of one appearance (light or dark). */
class Palette(
    val primary: Color,
    val onPrimary: Color,
    val primaryDeep: Color,
    val primarySoft: Color,
    val button: Color,
    val onButton: Color,
    val background: Color,
    val surface: Color,
    val surfaceDim: Color,
    val border: Color,
    val text: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val isDark: Boolean,
)

private val SunsetOrange = Color(0xFFFF6B35)

/** Light mode: white screens, black buttons, orange highlights. */
val LightPalette = Palette(
    primary = SunsetOrange,
    onPrimary = Color.White,
    primaryDeep = Color(0xFFE5501C),   // orange text that stays readable on white
    primarySoft = Color(0xFFFFEEE6),
    button = Color(0xFF141414),
    onButton = Color.White,
    background = Color(0xFFEEEBE7),   // soft warm grey, so the white cards stand out
    surface = Color.White,
    surfaceDim = Color(0xFFE6E2DD),
    border = Color(0xFFDFD9D3),
    text = Color(0xFF141414),
    textSecondary = Color(0xFF5C5752),
    textMuted = Color(0xFF8A847E),
    isDark = false,
)

/** Dark mode: black screens, white buttons, orange highlights. */
val DarkPalette = Palette(
    primary = SunsetOrange,
    onPrimary = Color.White,
    primaryDeep = Color(0xFFFF8A5C),   // slightly lighter orange text on black
    primarySoft = Color(0xFF2E1C14),
    button = Color.White,
    onButton = Color(0xFF0B0B0B),
    background = Color(0xFF0B0B0B),
    surface = Color(0xFF181818),
    surfaceDim = Color(0xFF242424),
    border = Color(0xFF2A2A2A),
    text = Color(0xFFF5F5F5),
    textSecondary = Color(0xFFB3B3B3),
    textMuted = Color(0xFF8C8C8C),
    isDark = true,
)

/**
 * Crazy Clock brand: black and white with one sunset-orange accent, in light and dark mode.
 * The ringing and success screens are full orange in both modes. [CrazyClockTheme] switches
 * the palette; everything reads colours from here, including drawing code.
 */
object Brand {
    var palette by mutableStateOf(DarkPalette)
        internal set

    val Primary get() = palette.primary            // orange: highlights, selected items, ringing screen
    val OnPrimary get() = palette.onPrimary
    val PrimaryDeep get() = palette.primaryDeep    // orange text
    val PrimarySoft get() = palette.primarySoft    // tinted backgrounds for selected items
    val Button get() = palette.button              // main buttons: white in dark mode, black in light
    val OnButton get() = palette.onButton

    val Background get() = palette.background
    val Surface get() = palette.surface
    val SurfaceDim get() = palette.surfaceDim
    val Border get() = palette.border

    val Text get() = palette.text
    val TextSecondary get() = palette.textSecondary
    val TextMuted get() = palette.textMuted

    val Alert = Color(0xFFE5484D)                  // form warnings only
}

/** One spacing scale for the whole app. Use these instead of one-off numbers. */
object Space {
    val xs = 4.dp
    val s = 8.dp
    val m = 12.dp
    val l = 16.dp
    val xl = 24.dp
    val xxl = 32.dp
    /** Side margin of every screen. */
    val page = 20.dp
}

/** Outfit: a clean, modern geometric font (SIL Open Font License). */
val AppFont = FontFamily(
    Font(R.font.outfit_extralight, FontWeight.ExtraLight),
    Font(R.font.outfit_light, FontWeight.Light),
    Font(R.font.outfit_regular, FontWeight.Normal),
    Font(R.font.outfit_medium, FontWeight.Medium),
    Font(R.font.outfit_semibold, FontWeight.SemiBold),
    Font(R.font.outfit_bold, FontWeight.Bold),
    Font(R.font.outfit_bold, FontWeight.ExtraBold),
)

private fun colorScheme(p: Palette) = (if (p.isDark) darkColorScheme() else lightColorScheme()).copy(
    primary = p.primary,
    onPrimary = p.onPrimary,
    primaryContainer = p.primarySoft,
    onPrimaryContainer = p.primaryDeep,
    secondary = p.textSecondary,
    background = p.background,
    onBackground = p.text,
    surface = p.surface,
    onSurface = p.text,
    surfaceVariant = p.surfaceDim,
    onSurfaceVariant = p.textSecondary,
    surfaceContainerLow = p.surface,
    surfaceContainer = p.surface,
    surfaceContainerHigh = p.surfaceDim,
    outline = p.border,
    error = Brand.Alert,
)

private fun style(size: Int, weight: FontWeight, spacing: Double = 0.0, line: Int? = null) = TextStyle(
    fontFamily = AppFont,
    fontSize = size.sp,
    fontWeight = weight,
    letterSpacing = spacing.em,
    lineHeight = line?.sp ?: (size * 1.35).sp,
)

// Big times are thin and elegant; titles are medium-bold; body text is light and calm.
private val BrandTypography = Typography(
    displayLarge = style(72, FontWeight.ExtraLight, -0.04, 76),
    displayMedium = style(40, FontWeight.Light, -0.02, 44),
    displaySmall = style(32, FontWeight.Light, -0.02, 38),
    headlineLarge = style(32, FontWeight.SemiBold, -0.02, 38),
    headlineMedium = style(22, FontWeight.Medium, -0.01, 28),
    titleLarge = style(18, FontWeight.Medium, -0.01),
    titleMedium = style(16, FontWeight.Medium),
    bodyLarge = style(15, FontWeight.Normal, line = 22),
    bodyMedium = style(13, FontWeight.Normal, line = 19),
    labelLarge = style(15, FontWeight.Medium),
    labelMedium = style(12, FontWeight.Medium, 0.08),
)

@Composable
fun CrazyClockTheme(content: @Composable () -> Unit) {
    val context = LocalContext.current
    val mode by remember { SettingsRepository(context).themeMode }.collectAsState(initial = null)
    val dark = when (mode) {
        ThemeMode.LIGHT -> false
        ThemeMode.AUTO -> isSystemInDarkTheme()
        else -> true // dark by default, also while the setting is still loading
    }
    val palette = if (dark) DarkPalette else LightPalette
    if (Brand.palette !== palette) Brand.palette = palette
    MaterialTheme(colorScheme = colorScheme(palette), typography = BrandTypography, content = content)
}
