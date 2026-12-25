package com.sona.assistant

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

// ── Legacy aliases (existing code uses these names) ─────────────
val InkSoft = Color(0xFF12101F)
val Mist = Color(0xFFFDFBF6)

// ── Colour tokens (dark first, AMOLED-optimized) ──────────────────
val Ink = Color(0xFF07060F)        // background
val Surface = Color(0xFF12101F)    // raised surface
val Violet = Color(0xFF7C5CFF)     // primary
val Cyan = Color(0xFF2DE2E6)       // secondary / listening
val Magenta = Color(0xFFFD4DA6)    // thinking
val Amber = Color(0xFFFFB86B)      // speaking (fixed from 7 to 8 hex digits)
val ErrorSoft = Color(0xFFF08A5D)  // soft coral error

// Glass cards: white 8% fill, 1dp border 14%
val GlassFill = Color(0x14FFFFFF)
val GlassBorder = Color(0x23FFFFFF)

// ── Dark colour scheme ─────────────────────────────────────────────
val SonaDarkColorScheme = darkColorScheme(
    primary = Violet,
    onPrimary = Ink,
    secondary = Cyan,
    onSecondary = Ink,
    background = Ink,
    onBackground = Color(0xFFFDFBF6),
    surface = Surface,
    onSurface = Color(0xFFE8E6ED),
    surfaceVariant = Color(0xFF1F2A34),
    onSurfaceVariant = Color(0xFFA9C9CB),
    error = ErrorSoft,
    outline = Color(0xFF7A8B9A),
    scrim = Color.Transparent,
)

// ── Light colour scheme (pearl, gradients at lower saturation) ─────
val SonaLightColorScheme = lightColorScheme(
    primary = Violet,
    onPrimary = Color(0xFF2C1C50),
    secondary = Cyan,
    onSecondary = Color(0xFF050505),
    surface = Color(0xFFFDFBF6),
    onSurface = Color(0xFF0B0B0D),
    error = ErrorSoft,
    onError = Color(0xFFFFFFFF),
    surfaceVariant = Color(0xFFF0F4F7),
    onSurfaceVariant = Color(0xFF37474F),
    outline = Color(0xFF7A8B9A),
    inverseSurface = Color(0xFF333038),
    inverseOnSurface = Color(0xFFFFFFFF),
)

// ── Public API: Material 3 colourScheme objects ────────────────────
object SonaColorScheme {
    val dark = SonaDarkColorScheme
    val light = SonaLightColorScheme
}

// ── Composable theme (dark first, follows system by default) ───────
@Composable
fun SonaTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) SonaDarkColorScheme else SonaLightColorScheme,
        content = content
    )
}