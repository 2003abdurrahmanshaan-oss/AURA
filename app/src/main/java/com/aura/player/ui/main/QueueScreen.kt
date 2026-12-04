package com.aura.player.ui.main

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import com.aura.player.design.AuraColors
import com.aura.player.design.components.AuraEmptyState
import com.aura.player.design.components.AuraIconButton
import com.aura.player.player.NowPlaying
import com.aura.player.player.PlaybackUiState
import com.aura.player.player.PlayerController
import com.aura.player.ui.common.ConfirmDialog
import com.aura.player.ui.common.MediaRow
import com.aura.player.ui.common.TextInputDialog
import com.aura.player.ui.common.rememberDragReorder

/** Queue: drag the handle to reorder, tap to jump, remove, clear, or save as a playlist. */
@Composable
fun QueueScreen(
    state: PlaybackUiState,
    controller: PlayerController,
    onClose: () -> Unit,
    onSaveAsPlaylist: (String, List<Long>) -> Unit,
) {
    var saving by remember { mutableStateOf(false) }
    var clearing by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()
    // Local copy so rows move live while dragging; the real queue is updated once on drop.
    var order by remember(state.queue) { mutableStateOf(state.queue) }
    val reorder = rememberDragReorder(
        listState = listState,
        onMove = { from, to -> order = order.toMutableList().apply { add(to, removeAt(from)) } },
        onDrop = { start, end -> controller.moveInQueue(start, end) },
    )
    val keys = remember(order) { stableKeys(order) }
    LaunchedEffect(Unit) { listState.scrollToItem(state.currentIndex.coerceIn(0, (state.queue.size - 1).coerceAtLeast(0))) }

    Column(
        Modifier
            .fillMaxSize()
            .background(AuraColors.Background)
            .padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 8.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
            AuraIconButton(Icons.Rounded.KeyboardArrowDown, "Close queue", onClose)
            Column(Modifier.weight(1f).padding(start = 14.dp)) {
                Text("Queue", style = MaterialTheme.typography.headlineMedium)
                Text("${state.queue.size} songs · drag ≡ to reorder", style = MaterialTheme.typography.bodySmall, color = AuraColors.TextSecondary)
            }
            AuraIconButton(Icons.Rounded.PlaylistAdd, "Save queue as playlist", { saving = true })
            Spacer(Modifier.width(10.dp))
            AuraIconButton(Icons.Rounded.DeleteSweep, "Clear queue", { clearing = true })
        }

        if (order.isEmpty()) {
            AuraEmptyState(Icons.Rounded.PlaylistAdd, "Queue is empty", "Add songs with “Play next” or “Add to queue”.")
        } else {
            LazyColumn(
                state = listState,
                contentPadding = PaddingValues(
                    start = 20.dp, end = 12.dp, top = 12.dp,
                    bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp,
                ),
            ) {
                itemsIndexed(order, key = { index, _ -> keys[index] }) { index, item ->
                    val dragging = reorder.draggingIndex == index
                    MediaRow(
                        modifier = reorder.rowModifier(index).then(if (dragging) Modifier.background(AuraColors.Elevated) else Modifier),
                        artwork = item.artworkUri,
                        title = item.title,
                        subtitle = if (reorder.draggingIndex == null && index == state.currentIndex) "Now playing · ${item.artist}" else item.artist,
                        highlight = reorder.draggingIndex == null && index == state.currentIndex,
                        onClick = { controller.skipToQueueItem(index) },
                        trailing = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    Modifier.size(40.dp).then(reorder.handleModifier(index)),
                                    contentAlignment = Alignment.Center,
                                ) { Icon(Icons.Rounded.DragHandle, "Drag to reorder", tint = AuraColors.TextSecondary) }
                                QueueItemMenu(index, order.size, controller)
                            }
                        },
                    )
                }
            }
        }
    }

    if (saving) {
        TextInputDialog(
            title = "Save queue as playlist", initial = "My queue", confirmLabel = "Save",
            onDismiss = { saving = false },
            onConfirm = { name ->
                saving = false
                onSaveAsPlaylist(name, state.queue.mapNotNull { it.mediaId.toLongOrNull() })
            },
        )
    }
    if (clearing) {
        ConfirmDialog(
            title = "Clear queue?", message = "Playback will stop and all upcoming songs are removed.",
            confirmLabel = "Clear", onDismiss = { clearing = false },
            onConfirm = { clearing = false; controller.clearQueue(); onClose() },
        )
    }
}

/** The same song can be queued twice, so keys carry an occurrence counter. */
private fun stableKeys(items: List<NowPlaying>): List<String> {
    val seen = HashMap<String, Int>()
    return items.map { item ->
        val n = seen.merge(item.mediaId, 1, Int::plus) ?: 1
        "${item.mediaId}#$n"
    }
}

@Composable
private fun QueueItemMenu(index: Int, size: Int, controller: PlayerController) {
    var open by remember { mutableStateOf(false) }
    Box {
        Box(Modifier.size(40.dp).clip(CircleShape).clickable { open = true }, contentAlignment = Alignment.Center) {
            Icon(Icons.Rounded.MoreVert, "Queue item options", tint = AuraColors.TextSecondary)
        }
        DropdownMenu(open, { open = false }, containerColor = AuraColors.ElevatedHigh) {
            if (index > 0) DropdownMenuItem(
                text = { Text("Move up", color = AuraColors.TextPrimary) },
                onClick = { open = false; controller.moveInQueue(index, index - 1) },
            )
            if (index < size - 1) DropdownMenuItem(
                text = { Text("Move down", color = AuraColors.TextPrimary) },
                onClick = { open = false; controller.moveInQueue(index, index + 1) },
            )
            DropdownMenuItem(
                text = { Text("Remove from queue", color = AuraColors.TextPrimary) },
                onClick = { open = false; controller.removeFromQueue(index) },
            )
        }
    }
}
