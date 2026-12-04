package com.aura.player.ui.common

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aura.player.design.AuraColors
import com.aura.player.design.components.AuraArtwork

/** Shared list row (songs, albums, artists, playlists, queue items). */
@Composable
fun MediaRow(
    artwork: String?,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    circular: Boolean = false,
    highlight: Boolean = false,
    onClick: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AuraArtwork(
            artwork, Modifier.size(54.dp),
            if (circular) CircleShape else MaterialTheme.shapes.small, title,
        )
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(
                title, style = MaterialTheme.typography.titleMedium,
                color = if (highlight) AuraColors.Accent else AuraColors.TextPrimary,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle, style = MaterialTheme.typography.bodySmall, color = AuraColors.TextSecondary,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        trailing?.invoke()
    }
}
