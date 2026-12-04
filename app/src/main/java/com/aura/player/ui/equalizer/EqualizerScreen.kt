package com.aura.player.ui.equalizer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.aura.player.audio.EqPresets
import com.aura.player.design.Aura
import com.aura.player.design.AuraColors
import com.aura.player.design.LocalBottomBarPadding
import com.aura.player.design.components.AuraCard
import com.aura.player.design.components.AuraSecondaryButton
import com.aura.player.design.components.AuraSlider
import com.aura.player.ui.common.TextInputDialog
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun EqualizerScreen(viewModel: EqualizerViewModel = hiltViewModel()) {
    val s by viewModel.settings.collectAsStateWithLifecycle()
    val caps by viewModel.capabilities.collectAsStateWithLifecycle()
    val status by viewModel.status.collectAsStateWithLifecycle()
    val custom by viewModel.customPresets.collectAsStateWithLifecycle()
    var saving by remember { mutableStateOf(false) }
    val gutter = Aura.spacing.screen
    val dim = if (s.enabled) 1f else 0.45f

    Column(
        Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 12.dp)
            .padding(bottom = LocalBottomBarPadding.current + 24.dp),
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = gutter), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Equalizer", style = MaterialTheme.typography.displaySmall)
                Text(statusLine(caps.probed, status), style = MaterialTheme.typography.bodySmall, color = AuraColors.TextSecondary)
            }
            Switch(
                checked = s.enabled,
                onCheckedChange = viewModel::setEnabled,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = AuraColors.OnAccent, checkedTrackColor = AuraColors.Accent,
                    uncheckedThumbColor = AuraColors.TextSecondary, uncheckedTrackColor = AuraColors.Elevated,
                ),
            )
        }

        val unsupported = buildList {
            if (caps.probed && !caps.equalizer) add("Equalizer bands (also sub-bass, mid-bass, treble)")
            if (caps.probed && !caps.bassBoost) add("Bass boost")
            if (caps.probed && !caps.virtualizer) add("Stereo widening")
            if (caps.probed && !caps.limiter) add("Limiter")
        }
        if (unsupported.isNotEmpty()) {
            Text(
                "Not supported on this device: ${unsupported.joinToString(", ")}.",
                style = MaterialTheme.typography.bodySmall, color = AuraColors.TextSecondary,
                modifier = Modifier.padding(horizontal = gutter, vertical = 8.dp),
            )
        }
        if (!s.enabled) {
            Text(
                "Turn the switch on to hear your changes.",
                style = MaterialTheme.typography.bodySmall, color = AuraColors.Accent,
                modifier = Modifier.padding(horizontal = gutter, vertical = 4.dp),
            )
        }

        Spacer(Modifier.height(14.dp))

        // ---- Presets ----
        LazyRow(
            contentPadding = PaddingValues(horizontal = gutter),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            items(EqPresets.builtIn, key = { it.name }) { p ->
                PresetChip(p.name, s.presetName == p.name) { viewModel.applyBuiltIn(p) }
            }
            item("custom") { PresetChip("Custom", s.presetName == "Custom") {} }
            items(custom, key = { "c-${it.name}" }) { p ->
                PresetChip(p.name, s.presetName == p.name) { viewModel.applyCustom(p) }
            }
        }
        Spacer(Modifier.height(12.dp))
        Row(Modifier.padding(horizontal = gutter), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AuraSecondaryButton("Save preset", { saving = true })
            AuraSecondaryButton("Reset", viewModel::reset)
            if (custom.any { it.name == s.presetName }) {
                AuraSecondaryButton("Delete preset", { viewModel.deletePreset(s.presetName) })
            }
        }

        // ---- Bands ----
        if (caps.equalizer) {
            Spacer(Modifier.height(20.dp))
            AuraCard(Modifier.padding(horizontal = gutter).fillMaxWidth().alpha(dim)) {
                Column(Modifier.padding(vertical = 16.dp)) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                        caps.bandFreqsHz.forEachIndexed { i, hz ->
                            val db = s.bandLevelsMb.getOrElse(i) { 0 } / 100f
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("%+.0f".format(db), style = MaterialTheme.typography.labelMedium, color = AuraColors.Accent)
                                Spacer(Modifier.height(6.dp))
                                VerticalBandSlider(
                                    value = db,
                                    min = caps.minLevelMb / 100f,
                                    max = caps.maxLevelMb / 100f,
                                    onChange = { viewModel.setBand(i, caps.bandFreqsHz.size, it) },
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(freqLabel(hz), style = MaterialTheme.typography.labelMedium, color = AuraColors.TextSecondary)
                            }
                        }
                    }
                }
            }
        }

        // ---- Tone & effects ----
        Spacer(Modifier.height(20.dp))
        AuraCard(Modifier.padding(horizontal = gutter).fillMaxWidth()) {
            Column(Modifier.padding(18.dp).alpha(dim), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LabeledSlider("Preamp", "%+.1f dB".format(s.preampDb), s.preampDb, -12f..12f) { v -> viewModel.update { it.copy(preampDb = v) } }
                if (caps.bassBoost) {
                    LabeledSlider("Bass boost", "${s.bassBoost / 10}%", s.bassBoost.toFloat(), 0f..1000f) { v ->
                        viewModel.update { it.copy(bassBoost = v.roundToInt(), presetName = "Custom") }
                    }
                }
                if (caps.equalizer) {
                    LabeledSlider("Sub-bass", "%+.1f dB".format(s.subBassDb), s.subBassDb, 0f..8f) { v -> viewModel.update { it.copy(subBassDb = v) } }
                    LabeledSlider("Mid-bass punch", "%+.1f dB".format(s.midBassDb), s.midBassDb, 0f..8f) { v -> viewModel.update { it.copy(midBassDb = v) } }
                    LabeledSlider("Treble", "%+.1f dB".format(s.trebleDb), s.trebleDb, -6f..6f) { v -> viewModel.update { it.copy(trebleDb = v) } }
                }
                if (caps.virtualizer) {
                    LabeledSlider("Stereo widening", "${s.stereoWidth / 10}%", s.stereoWidth.toFloat(), 0f..1000f) { v ->
                        viewModel.update { it.copy(stereoWidth = v.roundToInt()) }
                    }
                    Text(
                        "Works best on headphones; some devices apply little or no effect on the speaker.",
                        style = MaterialTheme.typography.bodySmall, color = AuraColors.TextSecondary,
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        AuraCard(Modifier.padding(horizontal = gutter).fillMaxWidth()) {
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                LabeledSlider("Balance", balanceLabel(s.balance), s.balance, -1f..1f) { v -> viewModel.update { it.copy(balance = if (abs(v) < 0.03f) 0f else v) } }
                if (caps.limiter) {
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text("Limiter", style = MaterialTheme.typography.titleMedium)
                            Text(
                                "Stops boosted bass and EQ gain from clipping.",
                                style = MaterialTheme.typography.bodySmall, color = AuraColors.TextSecondary,
                            )
                        }
                        Switch(
                            checked = s.limiter,
                            onCheckedChange = { on -> viewModel.update { it.copy(limiter = on) } },
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = AuraColors.OnAccent, checkedTrackColor = AuraColors.Accent,
                                uncheckedThumbColor = AuraColors.TextSecondary, uncheckedTrackColor = AuraColors.Elevated,
                            ),
                        )
                    }
                }
            }
        }
        Text(
            "Balance and the limiter work even when the equalizer switch is off.",
            style = MaterialTheme.typography.bodySmall, color = AuraColors.TextSecondary, textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth().padding(20.dp),
        )
    }

    if (saving) {
        TextInputDialog(
            title = "Save preset", initial = "My preset", confirmLabel = "Save",
            onDismiss = { saving = false },
            onConfirm = { saving = false; viewModel.savePreset(it) },
        )
    }
}

private fun statusLine(probed: Boolean, st: com.aura.player.audio.EffectStatus): String {
    if (!probed) return "Checking what this device supports…"
    if (!st.engineRunning) return "Effects connect when the player starts."
    val active = buildList {
        if (st.equalizer) add("Equalizer")
        if (st.bassBoost) add("Bass boost")
        if (st.virtualizer) add("Stereo widening")
        if (st.preampBoost) add("Preamp")
        if (st.limiter) add("Limiter")
    }
    return if (active.isEmpty()) "No effects active" else "Active: ${active.joinToString(", ")}"
}

private fun freqLabel(hz: Int) = if (hz >= 1000) "%.1fk".format(hz / 1000f).replace(".0k", "k") else "$hz"

private fun balanceLabel(b: Float): String = when {
    abs(b) < 0.03f -> "Center"
    b < 0 -> "L ${(-b * 100).roundToInt()}%"
    else -> "R ${(b * 100).roundToInt()}%"
}

@Composable
private fun PresetChip(name: String, selected: Boolean, onClick: () -> Unit) {
    Text(
        name,
        style = MaterialTheme.typography.labelLarge,
        color = if (selected) AuraColors.Accent else AuraColors.TextSecondary,
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) AuraColors.Accent.copy(alpha = 0.18f) else AuraColors.Elevated)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp),
    )
}

@Composable
private fun LabeledSlider(
    label: String,
    valueText: String,
    value: Float,
    range: ClosedFloatingPointRange<Float>,
    onChange: (Float) -> Unit,
) {
    Column {
        Row(Modifier.fillMaxWidth()) {
            Text(label, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Text(valueText, style = MaterialTheme.typography.labelLarge, color = AuraColors.Accent)
        }
        AuraSlider(value = value.coerceIn(range.start, range.endInclusive), onValueChange = onChange, valueRange = range)
    }
}

/** Vertical EQ band slider: drag or tap anywhere on the track. A tick marks 0 dB. */
@Composable
private fun VerticalBandSlider(value: Float, min: Float, max: Float, onChange: (Float) -> Unit) {
    var heightPx by remember { mutableFloatStateOf(1f) }
    fun fromY(y: Float): Float {
        val frac = 1f - (y / heightPx).coerceIn(0f, 1f)
        return (min + frac * (max - min)).roundToInt().toFloat().coerceIn(min, max)
    }
    val trackColor = AuraColors.ElevatedHigh
    val activeColor = AuraColors.Accent
    val tickColor = AuraColors.TextSecondary
    val thumbColor = AuraColors.TextPrimary
    Canvas(
        Modifier
            .width(46.dp)
            .height(190.dp)
            .onSizeChanged { heightPx = it.height.toFloat().coerceAtLeast(1f) }
            .pointerInput(min, max) { detectTapGestures { onChange(fromY(it.y)) } }
            .pointerInput(min, max) {
                detectDragGestures(
                    onDragStart = { onChange(fromY(it.y)) },
                    onDrag = { change, _ -> change.consume(); onChange(fromY(change.position.y)) },
                )
            },
    ) {
        val cx = size.width / 2f
        val track = 6.dp.toPx()
        val pad = 12.dp.toPx()
        val top = pad
        val bottom = size.height - pad
        fun yFor(v: Float) = bottom - ((v - min) / (max - min)) * (bottom - top)
        drawRoundRect(trackColor, Offset(cx - track / 2, top), Size(track, bottom - top), CornerRadius(track / 2))
        val zeroY = yFor(0f)
        val valueY = yFor(value)
        drawRoundRect(
            activeColor,
            Offset(cx - track / 2, minOf(zeroY, valueY)),
            Size(track, abs(zeroY - valueY).coerceAtLeast(1f)),
            CornerRadius(track / 2),
        )
        drawLine(tickColor, Offset(cx - 14.dp.toPx(), zeroY), Offset(cx + 14.dp.toPx(), zeroY), strokeWidth = 1.dp.toPx())
        drawCircle(thumbColor, radius = 10.dp.toPx(), center = Offset(cx, valueY))
    }
}
