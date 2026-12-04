package com.aura.player.ui.main

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.aura.player.audio.SpectrumBus
import com.aura.player.data.settings.AppSettings
import com.aura.player.data.settings.DoubleTapAction
import com.aura.player.data.settings.LocalAppSettings
import com.aura.player.data.settings.NowPlayingLayout
import com.aura.player.design.components.artworkShape
import com.aura.player.design.AuraColors
import com.aura.player.design.components.AuraArtwork
import com.aura.player.design.components.AuraIconButton
import com.aura.player.design.components.AuraSlider
import com.aura.player.domain.model.formatDuration
import com.aura.player.player.PlaybackUiState
import com.aura.player.player.PlayerController

/**
 * Now Playing. Gestures: swipe down to minimise, swipe the artwork left/right to change track,
 * double-tap the artwork to favorite. Full-screen mode hides the controls and system bars (tap to exit).
 * Sleep timer and audio-output shortcuts arrive with the Phase 6 features they open.
 */
@Composable
fun NowPlayingScreen(
    state: PlaybackUiState,
    controller: PlayerController,
    spectrum: SpectrumBus,
    onUpdateSettings: ((AppSettings) -> AppSettings) -> Unit,
    isFavorite: Boolean,
    onToggleFavorite: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenLyrics: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onClose: () -> Unit,
) {
    val now = state.current ?: return
    var dragProgress by remember { mutableStateOf<Float?>(null) }
    var dragDown by remember { mutableFloatStateOf(0f) }
    var dragSide by remember { mutableFloatStateOf(0f) }
    var immersive by rememberSaveable { mutableStateOf(false) }
    var showOptions by remember { mutableStateOf(false) }
    val settings = LocalAppSettings.current
    val showVisualizer = settings.visualizerOn
    val style = VisualizerStyle.entries[settings.visualizerStyle.coerceIn(0, VisualizerStyle.entries.size - 1)]
    val cover = settings.layout == NowPlayingLayout.Cover
    val anim = settings.animations
    val artShape = if (cover) RoundedCornerShape(0.dp, 0.dp, 36.dp, 36.dp) else artworkShape(RoundedCornerShape(32.dp))
    val progress = dragProgress ?: state.progress
    val shownPosition = (progress * state.durationMs).toLong()

    // System bars are hidden only while full-screen mode is on, and always restored.
    val view = LocalView.current
    DisposableEffect(immersive) {
        val window = view.context.findActivity()?.window
        val bars = window?.let { WindowCompat.getInsetsController(it, view) }
        if (immersive) {
            bars?.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            bars?.hide(WindowInsetsCompat.Type.systemBars())
        }
        onDispose { bars?.show(WindowInsetsCompat.Type.systemBars()) }
    }

    // Artwork gently shrinks while paused and springs back on play.
    val artScale by animateFloatAsState(if (state.isPlaying || !anim) 1f else 0.9f, spring(dampingRatio = 0.7f, stiffness = 300f), label = "artScale")

    Box(
        Modifier
            .fillMaxSize()
            .background(AuraColors.Background)
            .pointerInput(settings.swipeDownMinimize) {
                if (!settings.swipeDownMinimize) return@pointerInput
                detectVerticalDragGestures(
                    onDragEnd = { if (dragDown > 150f) onClose(); dragDown = 0f },
                    onDragCancel = { dragDown = 0f },
                ) { _, amount -> dragDown += amount }
            }
            .then(
                if (immersive) Modifier.clickable(
                    interactionSource = remember { MutableInteractionSource() }, indication = null,
                ) { immersive = false } else Modifier,
            ),
    ) {
        // Dynamic blurred artwork background (blur applies on Android 12+; older versions get the dimmed image).
        AsyncImage(
            model = now.artworkUri, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().then(if (settings.blurBackground) Modifier.blur(64.dp) else Modifier).alpha(0.55f),
        )
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(0f to Color(0x66090B10), 0.55f to Color(0xCC090B10), 1f to AuraColors.Background),
            ),
        )

        Column(
            Modifier
                .fillMaxSize()
                .padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 8.dp)
                .padding(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 20.dp),
        ) {
            val side = Modifier.padding(horizontal = 24.dp)
            AnimatedVisibility(!immersive, enter = fadeIn(tween(200)), exit = fadeOut(tween(150))) {
                Row(side.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    AuraIconButton(Icons.Rounded.KeyboardArrowDown, "Minimise player", onClose)
                    Text(
                        "NOW PLAYING", style = MaterialTheme.typography.labelSmall, color = AuraColors.TextSecondary,
                        textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                    )
                    AuraIconButton(Icons.Rounded.Fullscreen, "Full-screen mode", { immersive = true })
                }
            }

            Spacer(Modifier.weight(0.6f))

            Box(
                (if (cover) Modifier else side)
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .scale(artScale)
                    .shadow(36.dp, artShape, ambientColor = AuraColors.Accent, spotColor = AuraColors.Accent)
                    .pointerInput(settings.doubleTap) {
                        if (settings.doubleTap == DoubleTapAction.None) return@pointerInput
                        detectTapGestures(onDoubleTap = {
                            if (settings.doubleTap == DoubleTapAction.Favorite) onToggleFavorite() else controller.togglePlay()
                        })
                    }
                    .pointerInput(settings.swipeTracks) {
                        if (!settings.swipeTracks) return@pointerInput
                        detectHorizontalDragGestures(
                            onDragEnd = {
                                if (dragSide < -110f) controller.next() else if (dragSide > 110f) controller.previous()
                                dragSide = 0f
                            },
                            onDragCancel = { dragSide = 0f },
                        ) { _, amount -> dragSide += amount }
                    },
            ) {
                AnimatedContent(
                    targetState = now.artworkUri,
                    transitionSpec = { fadeIn(tween(if (anim) 350 else 0)) togetherWith fadeOut(tween(if (anim) 350 else 0)) },
                    label = "artwork",
                ) { uri -> AuraArtwork(uri, Modifier.fillMaxSize(), artShape, now.title) }
            }

            Spacer(Modifier.weight(0.5f))

            Row(side.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(now.title, style = MaterialTheme.typography.headlineMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Spacer(Modifier.height(4.dp))
                    Text(now.artist, style = MaterialTheme.typography.titleMedium, color = AuraColors.Accent, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(now.album, style = MaterialTheme.typography.bodyMedium, color = AuraColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                AnimatedVisibility(!immersive) {
                    ControlButton(
                        if (isFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        if (isFavorite) "Remove from favorites" else "Add to favorites",
                        tint = if (isFavorite) AuraColors.Accent else AuraColors.TextSecondary,
                        onClick = onToggleFavorite,
                    )
                }
            }

            // Optional live visualizer (tap it to change style). Always shown in full-screen mode if enabled.
            AnimatedVisibility(showVisualizer, enter = fadeIn(tween(200)), exit = fadeOut(tween(150))) {
                Column {
                    Spacer(Modifier.height(14.dp))
                    SpectrumVisualizer(
                        bus = spectrum,
                        active = state.isPlaying && showVisualizer,
                        style = style,
                        modifier = side
                            .fillMaxWidth()
                            .height(56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() }, indication = null,
                            ) { onUpdateSettings { it.copy(visualizerStyle = style.next().ordinal) } },
                    )
                }
            }

            AnimatedVisibility(!immersive, enter = fadeIn(tween(200)), exit = fadeOut(tween(150))) {
                Column(side.animateContentSize()) {
                    Spacer(Modifier.height(14.dp))
                    AuraSlider(
                        value = progress,
                        onValueChange = { dragProgress = it },
                        onValueChangeFinished = {
                            dragProgress?.let(controller::seekToFraction)
                            dragProgress = null
                        },
                    )
                    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(formatDuration(shownPosition), style = MaterialTheme.typography.labelMedium, color = AuraColors.TextSecondary)
                        Text(formatDuration(state.durationMs), style = MaterialTheme.typography.labelMedium, color = AuraColors.TextSecondary)
                    }
                    Spacer(Modifier.height(10.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        ControlButton(
                            Icons.Rounded.Shuffle, if (state.shuffle) "Shuffle on" else "Shuffle off",
                            tint = if (state.shuffle) AuraColors.Accent else AuraColors.TextSecondary, onClick = controller::toggleShuffle,
                        )
                        ControlButton(Icons.Rounded.SkipPrevious, "Previous", size = 40.dp, onClick = controller::previous)
                        Box(
                            Modifier
                                .size(76.dp)
                                .shadow(24.dp, CircleShape, ambientColor = AuraColors.Accent, spotColor = AuraColors.Accent)
                                .background(Brush.linearGradient(listOf(AuraColors.Accent, AuraColors.AccentSecondary)), CircleShape)
                                .clickable(role = Role.Button, onClick = controller::togglePlay),
                            contentAlignment = Alignment.Center,
                        ) {
                            AnimatedContent(state.isPlaying, transitionSpec = { fadeIn(tween(150)) togetherWith fadeOut(tween(150)) }, label = "playPause") { playing ->
                                Icon(
                                    if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    if (playing) "Pause" else "Play",
                                    tint = AuraColors.OnAccent, modifier = Modifier.size(40.dp),
                                )
                            }
                        }
                        ControlButton(Icons.Rounded.SkipNext, "Next", size = 40.dp, onClick = controller::next)
                        ControlButton(
                            if (state.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                            when (state.repeatMode) {
                                Player.REPEAT_MODE_ALL -> "Repeat all"
                                Player.REPEAT_MODE_ONE -> "Repeat one"
                                else -> "Repeat off"
                            },
                            tint = if (state.repeatMode == Player.REPEAT_MODE_OFF) AuraColors.TextSecondary else AuraColors.Accent,
                            onClick = controller::cycleRepeat,
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)) {
                        ControlButton(Icons.Rounded.Lyrics, "Lyrics", tint = AuraColors.TextSecondary, onClick = onOpenLyrics)
                        ControlButton(
                            Icons.Rounded.Equalizer, if (showVisualizer) "Hide visualizer" else "Show visualizer",
                            tint = if (showVisualizer) AuraColors.Accent else AuraColors.TextSecondary,
                            onClick = { onUpdateSettings { it.copy(visualizerOn = !it.visualizerOn) } },
                        )
                        ControlButton(Icons.Rounded.GraphicEq, "Open equalizer", tint = AuraColors.TextSecondary, onClick = onOpenEqualizer)
                        ControlButton(Icons.Rounded.Timer, "Speed and sleep timer", tint = AuraColors.TextSecondary, onClick = { showOptions = true })
                        ControlButton(Icons.Rounded.QueueMusic, "Open queue", tint = AuraColors.TextSecondary, onClick = onOpenQueue)
                    }
                }
            }
            Spacer(Modifier.weight(0.3f))
        }
    }
    if (showOptions) PlaybackOptionsDialog(onDismiss = { showOptions = false })
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
private fun ControlButton(
    icon: ImageVector,
    description: String,
    onClick: () -> Unit,
    tint: Color = AuraColors.TextPrimary,
    size: Dp = 28.dp,
) {
    Box(
        Modifier.size(52.dp).clip(CircleShape).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = tint, modifier = Modifier.size(size))
    }
}
