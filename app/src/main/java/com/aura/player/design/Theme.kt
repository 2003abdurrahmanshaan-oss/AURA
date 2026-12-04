package com.aura.player.design

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.aura.player.data.settings.AppSettings
import com.aura.player.data.settings.LocalAppSettings

fun AuraPalette.toColorScheme(): ColorScheme =
    if (isLight) {
        lightColorScheme(
            primary = accent, onPrimary = onAccent, secondary = accentSecondary, onSecondary = onAccent,
            background = background, onBackground = textPrimary, surface = backgroundSecondary, onSurface = textPrimary,
            surfaceVariant = elevated, onSurfaceVariant = textSecondary, surfaceContainer = elevated,
            surfaceContainerHigh = elevatedHigh, outline = textSecondary, outlineVariant = hairline,
        )
    } else {
        darkColorScheme(
            primary = accent, onPrimary = onAccent, secondary = accentSecondary, onSecondary = onAccent,
            background = background, onBackground = textPrimary, surface = backgroundSecondary, onSurface = textPrimary,
            surfaceVariant = elevated, onSurfaceVariant = textSecondary, surfaceContainer = elevated,
            surfaceContainerHigh = elevatedHigh, outline = textSecondary, outlineVariant = Color(0x1FFFFFFF),
        )
    }

@Composable
fun AuraTheme(settings: AppSettings, content: @Composable () -> Unit) {
    val palette = remember(settings.theme, settings.customHue, settings.accentArgb) { AuraPalettes.build(settings) }
    val view = LocalView.current
    SideEffect {
        view.context.findActivity()?.window?.let { w ->
            WindowCompat.getInsetsController(w, view).apply {
                isAppearanceLightStatusBars = palette.isLight
                isAppearanceLightNavigationBars = palette.isLight
            }
        }
    }
    CompositionLocalProvider(
        LocalAuraSpacing provides AuraSpacing(),
        LocalAuraPalette provides palette,
        LocalAppSettings provides settings,
    ) {
        MaterialTheme(
            colorScheme = palette.toColorScheme(),
            typography = auraTypography(settings.font),
            shapes = AuraShapes,
            content = content,
        )
    }
}

/** Re-themes a subtree (used by the full-screen player, which is always dark and can follow the artwork colour). */
@Composable
fun AuraThemeScope(palette: AuraPalette, content: @Composable () -> Unit) {
    CompositionLocalProvider(LocalAuraPalette provides palette) {
        MaterialTheme(
            colorScheme = palette.toColorScheme(),
            typography = MaterialTheme.typography,
            shapes = MaterialTheme.shapes,
            content = content,
        )
    }
}

object Aura {
    val spacing: AuraSpacing
        @Composable get() = LocalAuraSpacing.current
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}
