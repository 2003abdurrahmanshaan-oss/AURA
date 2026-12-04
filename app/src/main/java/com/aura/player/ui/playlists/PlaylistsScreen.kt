package com.aura.player.ui.playlists

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Box
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.NewReleases
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aura.player.design.Aura
import com.aura.player.design.AuraColors
import com.aura.player.design.LocalBottomBarPadding
import com.aura.player.design.components.AuraIconButton
import com.aura.player.ui.common.MediaRow
import com.aura.player.ui.common.TextInputDialog

@Composable
fun PlaylistsScreen(onOpen: (String) -> Unit, viewModel: PlaylistsViewModel = hiltViewModel()) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    var creating by remember { mutableStateOf(false) }
    val gutter = Aura.spacing.screen

    Column(Modifier.fillMaxSize().padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 12.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = gutter), verticalAlignment = Alignment.CenterVertically) {
            Text("Playlists", style = MaterialTheme.typography.displaySmall, modifier = Modifier.weight(1f))
            AuraIconButton(Icons.Rounded.Add, "New playlist", { creating = true })
        }
        Spacer(Modifier.height(12.dp))
        LazyColumn(contentPadding = PaddingValues(start = gutter, end = gutter, bottom = LocalBottomBarPadding.current + 24.dp)) {
            item { SmartRow(Icons.Rounded.Favorite, "Favorites", state.favorites) { onOpen("fav") } }
            item { SmartRow(Icons.Rounded.History, "Recently played", state.recent) { onOpen("recent") } }
            item { SmartRow(Icons.Rounded.TrendingUp, "Most played", state.top) { onOpen("top") } }
            item { SmartRow(Icons.Rounded.NewReleases, "Recently added", state.added) { onOpen("added") } }
            item {
                Text(
                    "YOUR PLAYLISTS", style = MaterialTheme.typography.labelSmall, color = AuraColors.Accent,
                    modifier = Modifier.padding(top = 22.dp, bottom = 6.dp),
                )
            }
            if (state.playlists.isEmpty()) {
                item {
                    Text(
                        "No playlists yet. Tap + to create one, or add songs from any song's menu.",
                        style = MaterialTheme.typography.bodyMedium, color = AuraColors.TextSecondary,
                        modifier = Modifier.padding(vertical = 8.dp),
                    )
                }
            }
            items(state.playlists, key = { it.id }) { p ->
                MediaRow(p.artworkUri, p.name, "${p.count} songs", onClick = { onOpen("p-${p.id}") })
            }
        }
    }

    if (creating) {
        TextInputDialog(
            title = "New playlist", initial = "", confirmLabel = "Create",
            onDismiss = { creating = false },
            onConfirm = { creating = false; viewModel.create(it) },
        )
    }
}

@Composable
private fun SmartRow(icon: ImageVector, title: String, count: Int, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(54.dp)
                .clip(MaterialTheme.shapes.small)
                .background(Brush.linearGradient(listOf(AuraColors.Accent.copy(0.30f), AuraColors.AccentSecondary.copy(0.16f)))),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = AuraColors.Accent)
        }
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text("$count songs", style = MaterialTheme.typography.bodySmall, color = AuraColors.TextSecondary)
        }
    }
}
