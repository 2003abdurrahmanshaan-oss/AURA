package com.aura.player.ui.main

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.aura.player.design.AuraColors
import com.aura.player.design.components.AuraArtwork
import com.aura.player.design.components.AuraTitleSubtitle
import com.aura.player.player.PlaybackUiState

/** Persistent mini-player. Renders nothing until a song is active. */
@Composable
fun MiniPlayer(
    state: PlaybackUiState,
    onTogglePlay: () -> Unit,
    onNext: () -> Unit,
    onOpen: () -> Unit,
    modifier: Modifier = Modifier,
    showProgress: Boolean = true,
    showNext: Boolean = true,
) {
    val song = state.current ?: return
    val shape = RoundedCornerShape(26.dp)
    Column(
        modifier
            .padding(horizontal = 16.dp)
            .fillMaxWidth()
            .clip(shape)
            .background(AuraColors.ElevatedHigh.copy(alpha = 0.97f))
            .border(BorderStroke(1.dp, AuraColors.Hairline), shape)
            .clickable(onClick = onOpen),
    ) {
        Row(
            Modifier.padding(start = 8.dp, end = 6.dp, top = 8.dp, bottom = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AuraArtwork(song.artworkUri, Modifier.size(46.dp), RoundedCornerShape(14.dp))
            AuraTitleSubtitle(song.title, song.artist, Modifier.weight(1f).padding(horizontal = 12.dp))
            MiniButton(if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                if (state.isPlaying) "Pause" else "Play", onTogglePlay)
            if (showNext) MiniButton(Icons.Rounded.SkipNext, "Next", onNext)
        }
        if (showProgress) Box(Modifier.padding(horizontal = 16.dp).padding(bottom = 6.dp).fillMaxWidth().height(2.dp)
            .clip(CircleShape).background(AuraColors.Hairline)) {
            Box(Modifier.fillMaxHeight().fillMaxWidth(state.progress.coerceIn(0f, 1f)).background(AuraColors.Accent))
        }
    }
}

@Composable
private fun MiniButton(icon: androidx.compose.ui.graphics.vector.ImageVector, description: String, onClick: () -> Unit) {
    Box(
        Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, description, tint = AuraColors.TextPrimary, modifier = Modifier.size(26.dp))
    }
}
