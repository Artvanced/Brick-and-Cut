package com.artvanced.brickline.ui.glass

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.artvanced.brickline.R
import dev.chrisbanes.haze.HazeState

/** Colours of the glass design language. Material3 is only used as technical base. */
@Immutable
data class GlassColors(
    val isDark: Boolean,
    /** Canvas behind the full-bleed content. */
    val canvas: Color,
    val content: Color,
    val contentSecondary: Color,
    val contentTertiary: Color,
    /** Tint laid over the blurred backdrop. */
    val glassTint: Color,
    /** Stronger tint used when no blur is available (API < 31). */
    val glassTintFallback: Color,
    /** Fill of controls that sit on a glass panel (tracks, segments). */
    val glassFill: Color,
    val edgeHighlight: Color,
    val edgeShade: Color,
    val shadow: Color,
    val accent: Color,
    val onAccent: Color,
    val danger: Color,
    val selection: Color,
    val contour: Color,
)

val LightGlassColors = GlassColors(
    isDark = false,
    canvas = Color(0xFFE9ECF2),
    content = Color(0xFF111318),
    contentSecondary = Color(0xFF111318).copy(alpha = 0.62f),
    contentTertiary = Color(0xFF111318).copy(alpha = 0.38f),
    glassTint = Color.White.copy(alpha = 0.55f),
    glassTintFallback = Color(0xFFF7F8FA).copy(alpha = 0.92f),
    glassFill = Color(0xFF111318).copy(alpha = 0.07f),
    edgeHighlight = Color.White.copy(alpha = 0.85f),
    edgeShade = Color.White.copy(alpha = 0.25f),
    shadow = Color(0xFF1B2333).copy(alpha = 0.28f),
    accent = Color(0xFF0A7CFF),
    onAccent = Color.White,
    danger = Color(0xFFE5383B),
    selection = Color(0xFFFF9F0A),
    contour = Color(0xFF0A7CFF),
)

val DarkGlassColors = GlassColors(
    isDark = true,
    canvas = Color(0xFF0B0C10),
    content = Color(0xFFF4F5F8),
    contentSecondary = Color(0xFFF4F5F8).copy(alpha = 0.66f),
    contentTertiary = Color(0xFFF4F5F8).copy(alpha = 0.40f),
    glassTint = Color(0xFF1C1E25).copy(alpha = 0.50f),
    glassTintFallback = Color(0xFF1C1E25).copy(alpha = 0.92f),
    glassFill = Color.White.copy(alpha = 0.10f),
    edgeHighlight = Color.White.copy(alpha = 0.30f),
    edgeShade = Color.White.copy(alpha = 0.06f),
    shadow = Color.Black.copy(alpha = 0.55f),
    accent = Color(0xFF3D9BFF),
    onAccent = Color.White,
    danger = Color(0xFFFF5257),
    selection = Color(0xFFFFB340),
    contour = Color(0xFF52B4FF),
)

val InterFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semibold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
)

@Immutable
data class GlassTypography(
    val title: TextStyle,
    val headline: TextStyle,
    val body: TextStyle,
    val label: TextStyle,
    val caption: TextStyle,
    val numeric: TextStyle,
)

private fun interStyle(size: Int, weight: FontWeight, tracking: Double = 0.0) = TextStyle(
    fontFamily = InterFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = (size * 1.35).sp,
    letterSpacing = tracking.em,
)

val DefaultGlassTypography = GlassTypography(
    title = interStyle(24, FontWeight.SemiBold, -0.02),
    headline = interStyle(17, FontWeight.SemiBold, -0.01),
    body = interStyle(15, FontWeight.Normal),
    label = interStyle(13, FontWeight.Medium),
    caption = interStyle(12, FontWeight.Normal, 0.01),
    numeric = interStyle(13, FontWeight.Medium).copy(fontFeatureSettings = "tnum"),
)

val LocalGlassColors = staticCompositionLocalOf { LightGlassColors }
val LocalGlassTypography = staticCompositionLocalOf { DefaultGlassTypography }

/** The backdrop that glass panels blur. Null means "draw tinted glass without blur". */
val LocalHazeState = staticCompositionLocalOf<HazeState?> { null }

object GlassTheme {
    val colors: GlassColors
        @Composable @ReadOnlyComposable get() = LocalGlassColors.current
    val typography: GlassTypography
        @Composable @ReadOnlyComposable get() = LocalGlassTypography.current
}

@Composable
fun GlassTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkGlassColors else LightGlassColors
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = colors.accent, onPrimary = colors.onAccent,
            background = colors.canvas, surface = colors.canvas,
            onBackground = colors.content, onSurface = colors.content, error = colors.danger,
        )
    } else {
        lightColorScheme(
            primary = colors.accent, onPrimary = colors.onAccent,
            background = colors.canvas, surface = colors.canvas,
            onBackground = colors.content, onSurface = colors.content, error = colors.danger,
        )
    }
    val type = DefaultGlassTypography
    MaterialTheme(
        colorScheme = scheme,
        typography = Typography(
            bodyLarge = type.body, bodyMedium = type.body, labelLarge = type.label,
            titleLarge = type.title, titleMedium = type.headline,
        ),
    ) {
        CompositionLocalProvider(
            LocalGlassColors provides colors,
            LocalGlassTypography provides type,
            content = content,
        )
    }
}
