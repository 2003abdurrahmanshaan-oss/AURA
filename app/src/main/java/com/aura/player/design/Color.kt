package com.aura.player.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import com.aura.player.data.settings.AppSettings
import com.aura.player.data.settings.ThemeChoice

@Immutable
data class AuraPalette(
    val background: Color,
    val backgroundSecondary: Color,
    val elevated: Color,
    val elevatedHigh: Color,
    val accent: Color,
    val accentSecondary: Color,
    val onAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val hairline: Color,
    val scrim: Color,
    val isLight: Boolean = false,
)

val LocalAuraPalette = staticCompositionLocalOf { AuraPalettes.AmoledBlack }

/** AURA colour tokens. They follow the active theme (and can be overridden per screen, e.g. the player). */
object AuraColors {
    val Background: Color @Composable get() = LocalAuraPalette.current.background
    val BackgroundSecondary: Color @Composable get() = LocalAuraPalette.current.backgroundSecondary
    val Elevated: Color @Composable get() = LocalAuraPalette.current.elevated
    val ElevatedHigh: Color @Composable get() = LocalAuraPalette.current.elevatedHigh
    val Accent: Color @Composable get() = LocalAuraPalette.current.accent
    val AccentSecondary: Color @Composable get() = LocalAuraPalette.current.accentSecondary
    val OnAccent: Color @Composable get() = LocalAuraPalette.current.onAccent
    val TextPrimary: Color @Composable get() = LocalAuraPalette.current.textPrimary
    val TextSecondary: Color @Composable get() = LocalAuraPalette.current.textSecondary
    val Hairline: Color @Composable get() = LocalAuraPalette.current.hairline
    val Scrim: Color @Composable get() = LocalAuraPalette.current.scrim
}

object AuraPalettes {
    private fun dark(bg: Long, sec: Long, el: Long, hi: Long, a: Long, b: Long) = AuraPalette(
        background = Color(0xFF000000 or bg), backgroundSecondary = Color(0xFF000000 or sec),
        elevated = Color(0xFF000000 or el), elevatedHigh = Color(0xFF000000 or hi),
        accent = Color(0xFF000000 or a), accentSecondary = Color(0xFF000000 or b),
        onAccent = Color(0xFF1B1038), textPrimary = Color(0xFFF5F5F7), textSecondary = Color(0xFF929AAA),
        hairline = Color(0x14FFFFFF), scrim = Color(0xE6000000 or bg),
    )

    /** The spec default: AMOLED dark, lavender + sky accents. */
    val AmoledBlack = dark(0x090B10, 0x11151C, 0x191E28, 0x232A3A, 0xB69AFF, 0x83B7FF)
    val Midnight = dark(0x0A1022, 0x111A33, 0x18233F, 0x22304F, 0x8EA2FF, 0x6FD6FF)
    val Charcoal = dark(0x121316, 0x1A1C20, 0x23262B, 0x2E3238, 0xC7CBD6, 0x9AA3B5)
    val Lavender = dark(0x120E1C, 0x1A1429, 0x231B36, 0x2F2447, 0xC8A6FF, 0xFFA6E7)
    val OceanBlue = dark(0x06121C, 0x0C1C2B, 0x122A3F, 0x1B3A55, 0x5CC8FF, 0x4D8DFF)
    val Sunset = dark(0x17100F, 0x221515, 0x2D1D1C, 0x3A2625, 0xFF9D6E, 0xFF6E9A)
    val Light = AuraPalette(
        background = Color(0xFFF6F6F9), backgroundSecondary = Color(0xFFFFFFFF),
        elevated = Color(0xFFEDEEF3), elevatedHigh = Color(0xFFE1E3EA),
        accent = Color(0xFF6C4BD8), accentSecondary = Color(0xFF2F6FDB), onAccent = Color.White,
        textPrimary = Color(0xFF101114), textSecondary = Color(0xFF5C6272),
        hairline = Color(0x14000000), scrim = Color(0xE6F6F6F9), isLight = true,
    )

    private fun hsv(h: Float, s: Float, v: Float) = Color(android.graphics.Color.HSVToColor(floatArrayOf(((h % 360f) + 360f) % 360f, s, v)))

    private fun custom(hue: Float) = AuraPalette(
        background = hsv(hue, 0.45f, 0.07f), backgroundSecondary = hsv(hue, 0.40f, 0.10f),
        elevated = hsv(hue, 0.35f, 0.15f), elevatedHigh = hsv(hue, 0.30f, 0.21f),
        accent = hsv(hue, 0.45f, 1f), accentSecondary = hsv(hue + 40f, 0.5f, 1f),
        onAccent = Color(0xFF1B1038), textPrimary = Color(0xFFF5F5F7), textSecondary = Color(0xFFA0A0B0),
        hairline = Color(0x14FFFFFF), scrim = hsv(hue, 0.45f, 0.07f).copy(alpha = 0.9f),
    )

    fun withAccent(p: AuraPalette, accent: Color): AuraPalette {
        val hsv = FloatArray(3)
        android.graphics.Color.colorToHSV(accent.toArgb(), hsv)
        hsv[0] = (hsv[0] + 35f) % 360f
        return p.copy(
            accent = accent,
            accentSecondary = Color(android.graphics.Color.HSVToColor(hsv)),
            onAccent = if (accent.luminance() > 0.45f) Color(0xFF14101F) else Color.White,
        )
    }

    fun build(s: AppSettings): AuraPalette {
        val base = when (s.theme) {
            ThemeChoice.AmoledBlack -> AmoledBlack
            ThemeChoice.Midnight -> Midnight
            ThemeChoice.Charcoal -> Charcoal
            ThemeChoice.Lavender -> Lavender
            ThemeChoice.OceanBlue -> OceanBlue
            ThemeChoice.Sunset -> Sunset
            ThemeChoice.Light -> Light
            ThemeChoice.Custom -> custom(s.customHue)
        }
        return s.accentArgb?.let { withAccent(base, Color(it)) } ?: base
    }
}
