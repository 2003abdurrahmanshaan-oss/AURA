package com.aura.player.ui.settings

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aura.player.data.settings.ArtShape
import com.aura.player.data.settings.DoubleTapAction
import com.aura.player.data.settings.FontChoice
import com.aura.player.data.settings.NowPlayingLayout
import com.aura.player.data.settings.ThemeChoice
import com.aura.player.design.Aura
import com.aura.player.design.AuraColors
import com.aura.player.design.LocalBottomBarPadding
import com.aura.player.design.components.AuraCard
import com.aura.player.design.components.AuraEmptyState
import com.aura.player.design.components.AuraPillTabs
import com.aura.player.design.components.AuraSecondaryButton
import com.aura.player.design.components.AuraSectionHeader
import com.aura.player.design.components.AuraSlider
import com.aura.player.ui.common.AudioPermissionState
import com.aura.player.ui.library.LibraryTab
import kotlin.math.roundToInt

private val ACCENTS: List<Int?> = listOf(
    null, 0xFFB69AFF.toInt(), 0xFF83B7FF.toInt(), 0xFF5CC8FF.toInt(), 0xFF7AE7A8.toInt(),
    0xFFFFD166.toInt(), 0xFFFF9D6E.toInt(), 0xFFFF6E9A.toInt(), 0xFFE0E0E6.toInt(),
)

@Composable
fun SettingsScreen(
    permission: AudioPermissionState,
    onRescan: () -> Unit,
    onOpenStats: () -> Unit,
    onOpenLibraryTools: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val s by viewModel.settings.collectAsStateWithLifecycle()
    val spacing = Aura.spacing
    val context = LocalContext.current
    val version = remember(context) {
        runCatching { context.packageManager.getPackageInfo(context.packageName, 0).versionName }.getOrNull() ?: "—"
    }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) viewModel.export(uri) { ok ->
            Toast.makeText(context, if (ok) "Backup saved" else "Backup failed", Toast.LENGTH_SHORT).show()
        }
    }
    val restoreLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) viewModel.restore(uri) { msg ->
            Toast.makeText(context, msg ?: "That isn't an AURA backup file", Toast.LENGTH_LONG).show()
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 12.dp)
            .padding(bottom = LocalBottomBarPadding.current + 24.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(horizontal = spacing.screen))

        Group("Appearance") {
            ChoiceRow("Theme", ThemeChoice.entries, s.theme, { it.label }) { v -> viewModel.update { it.copy(theme = v) } }
            if (s.theme == ThemeChoice.Custom) {
                SliderRow("Background hue", "${s.customHue.roundToInt()}°", s.customHue, 0f..360f) { v -> viewModel.update { it.copy(customHue = v) } }
            }
            Label("Accent color")
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                ACCENTS.forEach { argb ->
                    val selected = s.accentArgb == argb
                    Box(
                        Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(
                                if (argb == null) Brush.linearGradient(listOf(AuraColors.Accent, AuraColors.AccentSecondary))
                                else Brush.linearGradient(listOf(Color(argb), Color(argb))),
                            )
                            .then(if (selected) Modifier.border(2.dp, AuraColors.TextPrimary, CircleShape) else Modifier)
                            .clickable { viewModel.update { it.copy(accentArgb = argb) } },
                        contentAlignment = Alignment.Center,
                    ) { if (argb == null) Text("A", style = MaterialTheme.typography.labelSmall, color = AuraColors.OnAccent) }
                }
            }
            SwitchRow("Colors from artwork", "The player follows the cover's colors.", s.dynamicColors) { v -> viewModel.update { it.copy(dynamicColors = v) } }
            ChoiceRow("Font", FontChoice.entries, s.font, { it.label }) { v -> viewModel.update { it.copy(font = v) } }
            ChoiceRow("Artwork shape", ArtShape.entries, s.artShape, { it.label }) { v -> viewModel.update { it.copy(artShape = v) } }
            SwitchRow("Background blur", "Blurred artwork behind the player.", s.blurBackground) { v -> viewModel.update { it.copy(blurBackground = v) } }
            SwitchRow("Animations", "Turn off for instant transitions.", s.animations) { v -> viewModel.update { it.copy(animations = v) } }
        }

        Group("Library") {
            ChoiceRow("Default tab", LibraryTab.entries, LibraryTab.entries.firstOrNull { it.name == s.libraryTab } ?: LibraryTab.Songs, { it.label }) { v ->
                viewModel.update { it.copy(libraryTab = v.name) }
            }
            ChoiceRow("Albums & artists view", listOf(false, true), s.libraryGrid, { if (it) "Grid" else "List" }) { v -> viewModel.update { it.copy(libraryGrid = v) } }
            Text(
                if (permission.granted) "Audio access: granted" else "Audio access: not granted",
                style = MaterialTheme.typography.bodyMedium,
                color = if (permission.granted) AuraColors.AccentSecondary else AuraColors.TextSecondary,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                if (permission.granted) AuraSecondaryButton("Rescan", onRescan) else AuraSecondaryButton("Allow access", permission.request)
                AuraSecondaryButton("App settings", permission.openAppSettings)
            }
            NavRow("Folders & duplicates", "Exclude folders, find duplicate songs", onOpenLibraryTools)
        }

        Group("Player") {
            ChoiceRow("Now Playing layout", NowPlayingLayout.entries, s.layout, { it.label }) { v -> viewModel.update { it.copy(layout = v) } }
            ChoiceRow("Double-tap artwork", DoubleTapAction.entries, s.doubleTap, { it.label }) { v -> viewModel.update { it.copy(doubleTap = v) } }
            SwitchRow("Swipe artwork to change track", null, s.swipeTracks) { v -> viewModel.update { it.copy(swipeTracks = v) } }
            SwitchRow("Swipe down to minimize", null, s.swipeDownMinimize) { v -> viewModel.update { it.copy(swipeDownMinimize = v) } }
            SwitchRow("Mini-player progress line", null, s.miniProgress) { v -> viewModel.update { it.copy(miniProgress = v) } }
            SwitchRow("Mini-player next button", null, s.miniNext) { v -> viewModel.update { it.copy(miniNext = v) } }
        }

        Group("Playback") {
            SliderRow(
                "Fade between tracks", if (s.trackFadeSec == 0) "Off" else "${s.trackFadeSec}s", s.trackFadeSec.toFloat(), 0f..12f,
            ) { v -> viewModel.update { it.copy(trackFadeSec = v.roundToInt()) } }
            Hint("Fades out the end of a song and fades the next one in. It isn't an overlapping crossfade.")
            SliderRow(
                "Sleep timer fade-out", if (s.sleepFadeSec == 0) "Off" else "${s.sleepFadeSec}s", s.sleepFadeSec.toFloat(), 0f..60f,
            ) { v -> viewModel.update { it.copy(sleepFadeSec = (v / 5f).roundToInt() * 5) } }
            Hint("Speed and the sleep timer are in the player (timer button).")
        }

        Group("Insights") {
            NavRow("Statistics & history", "Top songs, artists, listening time", onOpenStats)
        }

        Group("Backup & restore") {
            Hint("Saves favorites, playlists, history, lyrics, info edits and settings to a file you choose. Restoring merges it into what's here.")
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                AuraSecondaryButton("Back up", { exportLauncher.launch("aura-backup.json") })
                AuraSecondaryButton("Restore", { restoreLauncher.launch(arrayOf("*/*")) })
            }
        }

        Group("About") {
            Text("AURA", style = MaterialTheme.typography.titleMedium)
            Text("Feel Every Frequency", style = MaterialTheme.typography.bodyMedium, color = AuraColors.TextSecondary)
            Text("Version $version", style = MaterialTheme.typography.bodySmall, color = AuraColors.TextSecondary)
        }
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Spacer(Modifier.height(26.dp))
    AuraSectionHeader(title)
    Spacer(Modifier.height(12.dp))
    AuraCard(Modifier.padding(horizontal = Aura.spacing.screen).fillMaxWidth()) {
        Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) { content() }
    }
}

@Composable
private fun Label(text: String) = Text(text, style = MaterialTheme.typography.titleMedium)

@Composable
private fun Hint(text: String) = Text(text, style = MaterialTheme.typography.bodySmall, color = AuraColors.TextSecondary)

@Composable
private fun <T> ChoiceRow(label: String, items: List<T>, selected: T, name: (T) -> String, onSelect: (T) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Label(label)
        Box(Modifier.horizontalScroll(rememberScrollState())) { AuraPillTabs(items, selected, name, onSelect) }
    }
}

@Composable
private fun SwitchRow(title: String, subtitle: String?, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (subtitle != null) Hint(subtitle)
        }
        Switch(
            checked = checked, onCheckedChange = onChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = AuraColors.OnAccent, checkedTrackColor = AuraColors.Accent,
                uncheckedThumbColor = AuraColors.TextSecondary, uncheckedTrackColor = AuraColors.ElevatedHigh,
            ),
        )
    }
}

@Composable
private fun SliderRow(label: String, valueText: String, value: Float, range: ClosedFloatingPointRange<Float>, onChange: (Float) -> Unit) {
    Column {
        Row(Modifier.fillMaxWidth()) {
            Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(valueText, style = MaterialTheme.typography.labelLarge, color = AuraColors.Accent)
        }
        AuraSlider(value, onChange, valueRange = range)
    }
}

@Composable
private fun NavRow(title: String, subtitle: String, onClick: () -> Unit) {
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick)) {
        Text(title, style = MaterialTheme.typography.titleMedium, color = AuraColors.Accent)
        Hint(subtitle)
    }
}
