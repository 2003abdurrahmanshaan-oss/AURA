package com.aura.player.design

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

@Immutable
data class AuraSpacing(
    val xs: Dp = 4.dp,
    val sm: Dp = 8.dp,
    val md: Dp = 16.dp,
    val lg: Dp = 24.dp,
    val xl: Dp = 32.dp,
    /** Horizontal gutter used by every screen. */
    val screen: Dp = 20.dp,
)

val LocalAuraSpacing = compositionLocalOf { AuraSpacing() }

/** Height of the floating mini-player + navigation bar, so screens can pad their content. */
val LocalBottomBarPadding = compositionLocalOf { 0.dp }
