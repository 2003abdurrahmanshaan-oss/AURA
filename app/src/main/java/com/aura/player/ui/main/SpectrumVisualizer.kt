package com.aura.player.ui.main

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.withFrameNanos
import com.aura.player.audio.SpectrumBus
import com.aura.player.design.AuraColors

enum class VisualizerStyle(val label: String) {
    Bars("Bars"), Mirror("Mirror"), Wave("Wave");
    fun next() = entries[(ordinal + 1) % entries.size]
}

/** Draws the live spectrum of the audio that is really playing. Analysis runs only while [active]. */
@Composable
fun SpectrumVisualizer(bus: SpectrumBus, active: Boolean, style: VisualizerStyle, modifier: Modifier = Modifier) {
    val bars = remember { FloatArray(bus.bands) }
    val smooth = remember { FloatArray(bus.bands) }
    var frame by remember { mutableIntStateOf(0) }

    DisposableEffect(active) {
        bus.enabled = active
        onDispose { bus.enabled = false }
    }
    LaunchedEffect(active) {
        if (active) {
            while (true) {
                withFrameNanos {
                    bus.read(bars)
                    for (i in smooth.indices) smooth[i] = if (bars[i] > smooth[i]) bars[i] else smooth[i] * 0.86f
                    frame++
                }
            }
        } else {
            // Let the bars fall smoothly when playback pauses.
            repeat(40) {
                withFrameNanos {
                    for (i in smooth.indices) smooth[i] *= 0.85f
                    frame++
                }
            }
        }
    }

    val accent = AuraColors.Accent
    val accent2 = AuraColors.AccentSecondary
    Canvas(modifier) {
        @Suppress("UNUSED_VARIABLE") val redraw = frame
        val w = size.width
        val h = size.height
        val n = smooth.size
        val slot = w / n
        val brush = Brush.verticalGradient(listOf(accent2, accent), 0f, h)
        when (style) {
            VisualizerStyle.Bars -> for (i in 0 until n) {
                val bh = (smooth[i] * h).coerceAtLeast(3f)
                drawRoundRect(brush, Offset(i * slot + slot * 0.2f, h - bh), Size(slot * 0.6f, bh), CornerRadius(slot * 0.3f))
            }
            VisualizerStyle.Mirror -> for (i in 0 until n) {
                val bh = (smooth[i] * h / 2f).coerceAtLeast(2f)
                drawRoundRect(brush, Offset(i * slot + slot * 0.2f, h / 2f - bh), Size(slot * 0.6f, bh * 2f), CornerRadius(slot * 0.3f))
            }
            VisualizerStyle.Wave -> {
                val path = Path()
                val pts = List(n) { Offset(it * slot + slot / 2f, h - smooth[it] * h * 0.95f - 2f) }
                path.moveTo(0f, h - 2f)
                path.lineTo(pts.first().x, pts.first().y)
                for (i in 1 until n) {
                    val mid = Offset((pts[i - 1].x + pts[i].x) / 2f, (pts[i - 1].y + pts[i].y) / 2f)
                    path.quadraticBezierTo(pts[i - 1].x, pts[i - 1].y, mid.x, mid.y)
                }
                path.lineTo(pts.last().x, pts.last().y)
                drawPath(path, Brush.horizontalGradient(listOf(accent, accent2)),
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
            }
        }
    }
}
