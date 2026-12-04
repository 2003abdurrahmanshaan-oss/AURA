package com.aura.player.ui.main

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aura.player.data.settings.SettingsRepository
import com.aura.player.design.AuraColors
import com.aura.player.design.components.AuraPillTabs
import com.aura.player.player.PlaybackTimers
import com.aura.player.player.PlayerController
import com.aura.player.player.PlayerStateHolder
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.math.abs

@HiltViewModel
class PlaybackOptionsViewModel @Inject constructor(
    holder: PlayerStateHolder,
    val controller: PlayerController,
    val timers: PlaybackTimers,
    private val settings: SettingsRepository,
) : ViewModel() {
    val playback = holder.state
    val sleep = timers.sleep
    val fadeSeconds get() = settings.settings.value.sleepFadeSec
}

private val SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)
private val SLEEP_MINUTES = listOf(5, 10, 15, 30, 45, 60)

/** Playback speed and sleep timer. */
@Composable
fun PlaybackOptionsDialog(onDismiss: () -> Unit, vm: PlaybackOptionsViewModel = hiltViewModel()) {
    val playback by vm.playback.collectAsStateWithLifecycle()
    val sleep by vm.sleep.collectAsStateWithLifecycle()

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = AuraColors.ElevatedHigh,
        title = { Text("Playback") },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState())) {
                Text("Speed", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                Column(Modifier.horizontalScroll(rememberScrollState())) {
                    AuraPillTabs(
                        items = SPEEDS,
                        selected = SPEEDS.firstOrNull { abs(it - playback.speed) < 0.01f } ?: 1f,
                        label = { if (it == 1f) "1×" else "${it}×" },
                        onSelect = vm.controller::setSpeed,
                    )
                }
                Spacer(Modifier.height(20.dp))
                Text("Sleep timer", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(4.dp))
                if (sleep.active) {
                    val label = if (sleep.endOfTrack) "Stops at the end of this track" else "Stops in ${formatRemaining(sleep.remainingMs)}"
                    Text(label, style = MaterialTheme.typography.bodyMedium, color = AuraColors.Accent)
                    TextButton(vm.timers::cancel) { Text("Cancel timer", color = AuraColors.TextSecondary) }
                } else {
                    Text(
                        if (vm.fadeSeconds > 0) "Music fades out over the last ${vm.fadeSeconds}s (change in Settings)." else "Music stops without fading (change in Settings).",
                        style = MaterialTheme.typography.bodySmall, color = AuraColors.TextSecondary,
                    )
                }
                Spacer(Modifier.height(10.dp))
                Column(Modifier.horizontalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    AuraPillTabs(
                        items = SLEEP_MINUTES, selected = -1, label = { "$it min" },
                        onSelect = { vm.timers.startMinutes(it); onDismiss() },
                    )
                }
                Spacer(Modifier.height(8.dp))
                TextButton({ vm.timers.startEndOfTrack(); onDismiss() }, Modifier.fillMaxWidth()) {
                    Text("Stop after this track", color = AuraColors.Accent)
                }
            }
        },
        confirmButton = { TextButton(onDismiss) { Text("Done", color = AuraColors.Accent) } },
    )
}

private fun formatRemaining(ms: Long): String {
    val total = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(total / 60, total % 60)
}
