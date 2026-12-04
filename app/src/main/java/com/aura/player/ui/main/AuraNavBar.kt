package com.aura.player.ui.main

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.aura.player.design.AuraColors
import com.aura.player.navigation.AuraDestination

/** Floating pill navigation. The selected item expands to reveal its label. */
@Composable
fun AuraNavBar(
    current: AuraDestination,
    onSelect: (AuraDestination) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier
            .padding(horizontal = 16.dp, vertical = 8.dp)
            .fillMaxWidth()
            .height(66.dp)
            .clip(CircleShape)
            .background(AuraColors.Elevated.copy(alpha = 0.97f))
            .border(BorderStroke(1.dp, AuraColors.Hairline), CircleShape)
            .padding(6.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        AuraDestination.entries.forEach { dest ->
            NavItem(dest, selected = dest == current, onClick = { onSelect(dest) })
        }
    }
}

@Composable
private fun RowScope.NavItem(dest: AuraDestination, selected: Boolean, onClick: () -> Unit) {
    val weight by animateFloatAsState(if (selected) 1.7f else 1f, tween(240), label = "navWeight")
    val bg by animateColorAsState(
        if (selected) AuraColors.Accent.copy(alpha = 0.18f) else androidx.compose.ui.graphics.Color.Transparent,
        label = "navBg",
    )
    val tint by animateColorAsState(
        if (selected) AuraColors.Accent else AuraColors.TextSecondary, label = "navTint",
    )
    Row(
        Modifier
            .weight(weight)
            .height(54.dp)
            .clip(CircleShape)
            .background(bg)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Tab,
                onClick = onClick,
            ),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(dest.icon, contentDescription = dest.label, tint = tint, modifier = Modifier.size(24.dp))
        AnimatedVisibility(
            visible = selected,
            enter = fadeIn(tween(200)) + expandHorizontally(tween(240)),
            exit = fadeOut(tween(120)) + shrinkHorizontally(tween(200)),
        ) {
            Row {
                Spacer(Modifier.width(6.dp))
                Text(
                    dest.label,
                    style = MaterialTheme.typography.labelMedium,
                    color = tint,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                )
            }
        }
    }
}
