package com.aura.player.ui.main

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.aura.player.data.LyricsSource
import com.aura.player.design.AuraColors
import com.aura.player.design.components.AuraEmptyState
import com.aura.player.design.components.AuraIconButton
import com.aura.player.design.components.AuraSecondaryButton
import com.aura.player.player.PlaybackUiState
import com.aura.player.player.PlayerController
import kotlin.math.abs

/** Full-screen lyrics: synced (auto-scroll + highlight, tap a line to seek) or plain, with sync adjust, edit, import and export. */
@Composable
fun LyricsScreen(
    state: PlaybackUiState,
    controller: PlayerController,
    onClose: () -> Unit,
    viewModel: LyricsViewModel = hiltViewModel(),
) {
    val now = state.current ?: return
    val lyrics by viewModel.lyrics.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var menuOpen by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.import(uri) { ok ->
            Toast.makeText(context, if (ok) "Lyrics imported" else "Couldn't read that file", Toast.LENGTH_SHORT).show()
        }
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("text/plain")) { uri ->
        if (uri != null) viewModel.export(uri) { ok ->
            Toast.makeText(context, if (ok) "Lyrics exported" else "Export failed", Toast.LENGTH_SHORT).show()
        }
    }

    Box(Modifier.fillMaxSize().background(AuraColors.Background)) {
        AsyncImage(
            model = now.artworkUri, contentDescription = null, contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().blur(70.dp).alpha(0.35f),
        )
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x99090B10), AuraColors.Background))))

        Column(Modifier.fillMaxSize().padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 8.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                AuraIconButton(Icons.Rounded.KeyboardArrowDown, "Close lyrics", onClose)
                Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                    Text(now.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(now.artist, style = MaterialTheme.typography.bodySmall, color = AuraColors.TextSecondary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                Box {
                    AuraIconButton(Icons.Rounded.MoreVert, "Lyrics options", { menuOpen = true })
                    DropdownMenu(menuOpen, { menuOpen = false }, containerColor = AuraColors.ElevatedHigh) {
                        MenuItem("Import .lrc / .txt") { menuOpen = false; importLauncher.launch(arrayOf("*/*")) }
                        MenuItem("Write / edit lyrics") { menuOpen = false; editing = true }
                        if (lyrics?.source != null && lyrics?.source != LyricsSource.None) {
                            MenuItem("Export as .lrc") { menuOpen = false; exportLauncher.launch("${now.title}.lrc") }
                        }
                        if (lyrics?.source == LyricsSource.Saved) {
                            MenuItem("Remove saved lyrics") { menuOpen = false; viewModel.delete() }
                        }
                    }
                }
            }

            val data = lyrics
            when {
                data == null -> Box(Modifier.fillMaxSize())
                data.source == LyricsSource.None -> AuraEmptyState(
                    icon = Icons.Rounded.Lyrics,
                    title = "No lyrics found",
                    message = "This file has no embedded lyrics (MP3 and FLAC tags are checked). Import a .lrc or .txt file, or write them yourself.",
                    primaryAction = "Import lyrics file" to { importLauncher.launch(arrayOf("*/*")) },
                    secondaryAction = "Write lyrics" to { editing = true },
                )
                data.parsed.isSynced -> {
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
                    ) {
                        SyncChip("−0.5s") { viewModel.adjustOffset(-500) }
                        Text(
                            "Sync ${"%+.1f".format(data.offsetMs / 1000f)}s",
                            style = MaterialTheme.typography.labelMedium, color = AuraColors.TextSecondary,
                            modifier = Modifier.padding(horizontal = 14.dp),
                        )
                        SyncChip("+0.5s") { viewModel.adjustOffset(500) }
                    }
                    SyncedLyrics(
                        lines = data.parsed.lines,
                        positionMs = state.positionMs - data.offsetMs,
                        offsetMs = data.offsetMs,
                        onSeek = controller::seekToMs,
                    )
                }
                else -> Text(
                    data.parsed.plain,
                    style = MaterialTheme.typography.titleMedium.copy(lineHeight = 28.sp),
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 28.dp, vertical = 16.dp)
                        .padding(bottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding() + 24.dp),
                )
            }
        }
    }

    if (editing) {
        var text by remember { mutableStateOf(lyrics?.raw ?: "") }
        AlertDialog(
            onDismissRequest = { editing = false },
            containerColor = AuraColors.ElevatedHigh,
            title = { Text("Lyrics") },
            text = {
                TextField(
                    value = text, onValueChange = { text = it },
                    placeholder = { Text("Plain text, or LRC like [00:12.50]First line", color = AuraColors.TextSecondary) },
                    minLines = 8, maxLines = 12,
                    colors = TextFieldDefaults.colors(
                        focusedContainerColor = AuraColors.Elevated, unfocusedContainerColor = AuraColors.Elevated,
                        focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent,
                        cursorColor = AuraColors.Accent,
                    ),
                )
            },
            confirmButton = { TextButton({ editing = false; viewModel.save(text) }) { Text("Save", color = AuraColors.Accent) } },
            dismissButton = { TextButton({ editing = false }) { Text("Cancel", color = AuraColors.TextSecondary) } },
        )
    }
}

@Composable
private fun MenuItem(text: String, onClick: () -> Unit) {
    DropdownMenuItem(text = { Text(text, color = AuraColors.TextPrimary) }, onClick = onClick)
}

@Composable
private fun SyncChip(label: String, onClick: () -> Unit) {
    Text(
        label, style = MaterialTheme.typography.labelLarge, color = AuraColors.Accent,
        modifier = Modifier
            .clip(CircleShape)
            .background(AuraColors.Accent.copy(alpha = 0.15f))
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
}

@Composable
private fun SyncedLyrics(
    lines: List<com.aura.player.domain.model.LyricLine>,
    positionMs: Long,
    offsetMs: Long,
    onSeek: (Long) -> Unit,
) {
    val listState = rememberLazyListState()
    val activeIndex by remember(lines) {
        derivedStateOf { lines.indexOfLast { it.timeMs <= positionMs }.coerceAtLeast(0) }
    }
    // Keep the current line about a third of the way down, unless the user is scrolling by hand.
    LaunchedEffect(activeIndex, lines) {
        if (!listState.isScrollInProgress) {
            listState.animateScrollToItem(activeIndex, -listState.layoutInfo.viewportSize.height / 3)
        }
    }
    LazyColumn(
        state = listState,
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            horizontal = 28.dp, vertical = 120.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        itemsIndexed(lines) { index, line ->
            val active = index == activeIndex
            val color by animateColorAsState(if (active) AuraColors.TextPrimary else AuraColors.TextSecondary, label = "lyricColor")
            val alpha by animateFloatAsState(if (active) 1f else if (abs(index - activeIndex) < 3) 0.7f else 0.45f, label = "lyricAlpha")
            Text(
                text = line.text.ifBlank { "♪" },
                color = color,
                fontSize = if (active) 26.sp else 20.sp,
                fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                lineHeight = if (active) 34.sp else 28.sp,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .alpha(alpha)
                    .clickable { onSeek(line.timeMs + offsetMs) },
            )
        }
    }
}
