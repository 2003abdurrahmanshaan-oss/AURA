package com.aura.player.design.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.aura.player.design.Aura
import com.aura.player.data.settings.ArtShape
import com.aura.player.data.settings.LocalAppSettings
import com.aura.player.design.AuraColors

/** App-wide background: AMOLED base with a faint accent glow in the top corner. */
@Composable
fun AuraBackground(modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .fillMaxSize()
            .background(AuraColors.Background)
            .background(
                Brush.radialGradient(
                    colors = listOf(AuraColors.Accent.copy(alpha = 0.10f), Color.Transparent),
                    center = androidx.compose.ui.geometry.Offset(120f, 0f),
                    radius = 1100f,
                ),
            ),
    ) { content() }
}

/** The artwork shape the user picked in Settings (Rounded keeps each screen's own corner radius). */
@Composable
fun artworkShape(default: Shape): Shape = when (LocalAppSettings.current.artShape) {
    ArtShape.Rounded -> default
    ArtShape.Square -> RoundedCornerShape(6.dp)
    ArtShape.Circle -> CircleShape
}

/** Artwork with a graceful placeholder underneath; the image fades in over it when it loads. */
@Composable
fun AuraArtwork(
    model: Any?,
    modifier: Modifier = Modifier,
    shape: Shape = MaterialTheme.shapes.medium,
    contentDescription: String? = null,
) {
    Box(
        modifier
            .clip(artworkShape(shape))
            .background(Brush.linearGradient(listOf(AuraColors.Elevated, AuraColors.ElevatedHigh))),
    ) {
        Icon(
            imageVector = Icons.Rounded.MusicNote,
            contentDescription = null,
            tint = AuraColors.TextSecondary.copy(alpha = 0.45f),
            modifier = Modifier.align(Alignment.Center).fillMaxSize(0.34f),
        )
        if (model != null) {
            AsyncImage(
                model = model,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}

@Composable
fun AuraSectionHeader(title: String, modifier: Modifier = Modifier) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onBackground,
        modifier = modifier.padding(horizontal = Aura.spacing.screen),
    )
}

/** Round, glassy icon button used in headers. */
@Composable
fun AuraIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = AuraColors.TextPrimary,
) {
    Box(
        modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(AuraColors.Elevated)
            .border(BorderStroke(1.dp, AuraColors.Hairline), CircleShape)
            .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription, tint = tint, modifier = Modifier.size(22.dp))
    }
}

/** Pill-style segmented tabs (Songs / Albums / Artists). */
@Composable
fun <T> AuraPillTabs(
    items: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { item ->
            val isSelected = item == selected
            val bg by animateColorAsState(
                if (isSelected) AuraColors.Accent.copy(alpha = 0.18f) else AuraColors.Elevated, label = "tabBg",
            )
            val fg by animateColorAsState(
                if (isSelected) AuraColors.Accent else AuraColors.TextSecondary, label = "tabFg",
            )
            Box(
                Modifier
                    .clip(CircleShape)
                    .background(bg)
                    .clickable(role = Role.Tab) { onSelect(item) }
                    .padding(horizontal = 18.dp, vertical = 9.dp),
            ) {
                Text(label(item), style = MaterialTheme.typography.labelLarge, color = fg)
            }
        }
    }
}

@Composable
fun AuraPrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .height(48.dp)
            .clip(CircleShape)
            .background(Brush.horizontalGradient(listOf(AuraColors.Accent, AuraColors.AccentSecondary)))
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 28.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = AuraColors.OnAccent)
    }
}

@Composable
fun AuraSecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .height(48.dp)
            .clip(CircleShape)
            .background(AuraColors.Elevated)
            .border(BorderStroke(1.dp, AuraColors.Hairline), CircleShape)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 24.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, style = MaterialTheme.typography.labelLarge, color = AuraColors.TextPrimary)
    }
}

/** Rounded elevated surface. */
@Composable
fun AuraCard(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(24.dp),
    content: @Composable () -> Unit,
) {
    Box(
        modifier
            .clip(shape)
            .background(AuraColors.Elevated)
            .border(BorderStroke(1.dp, AuraColors.Hairline), shape),
    ) { content() }
}

/** Thin accent slider; will drive the seek bar and equalizer bands in later phases. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AuraSlider(
    value: Float,
    onValueChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    valueRange: ClosedFloatingPointRange<Float> = 0f..1f,
    onValueChangeFinished: (() -> Unit)? = null,
) {
    Slider(
        value = value,
        onValueChange = onValueChange,
        onValueChangeFinished = onValueChangeFinished,
        valueRange = valueRange,
        modifier = modifier,
        colors = SliderDefaults.colors(
            thumbColor = AuraColors.TextPrimary,
            activeTrackColor = AuraColors.Accent,
            inactiveTrackColor = AuraColors.ElevatedHigh,
            activeTickColor = Color.Transparent,
            inactiveTickColor = Color.Transparent,
        ),
        thumb = {
            Box(Modifier.size(16.dp).clip(CircleShape).background(AuraColors.TextPrimary))
        },
    )
}

@Composable
fun AuraEmptyState(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    primaryAction: Pair<String, () -> Unit>? = null,
    secondaryAction: Pair<String, () -> Unit>? = null,
) {
    Column(
        modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .size(84.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(AuraColors.Accent.copy(0.22f), AuraColors.AccentSecondary.copy(0.12f)))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = AuraColors.Accent, modifier = Modifier.size(38.dp))
        }
        Spacer(Modifier.height(20.dp))
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(8.dp))
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            color = AuraColors.TextSecondary,
            textAlign = TextAlign.Center,
        )
        if (primaryAction != null) {
            Spacer(Modifier.height(24.dp))
            AuraPrimaryButton(primaryAction.first, primaryAction.second)
        }
        if (secondaryAction != null) {
            Spacer(Modifier.height(10.dp))
            AuraSecondaryButton(secondaryAction.first, secondaryAction.second)
        }
    }
}

@Composable
fun AuraTitleSubtitle(title: String, subtitle: String, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(
            subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = AuraColors.TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
