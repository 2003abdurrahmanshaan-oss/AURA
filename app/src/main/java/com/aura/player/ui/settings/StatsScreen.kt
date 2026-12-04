package com.aura.player.ui.settings

import android.text.format.DateUtils
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowBack
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.aura.player.data.UserDataRepository
import com.aura.player.design.Aura
import com.aura.player.design.AuraColors
import com.aura.player.design.LocalBottomBarPadding
import com.aura.player.design.components.AuraCard
import com.aura.player.design.components.AuraIconButton
import com.aura.player.domain.model.Song
import com.aura.player.domain.repository.MusicRepository
import com.aura.player.ui.common.ConfirmDialog
import com.aura.player.ui.common.MediaRow
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import javax.inject.Inject

data class StatsUiState(
    val totalPlays: Int = 0,
    val uniqueSongs: Int = 0,
    val listeningMinutes: Long = 0,
    val topSongs: List<Pair<Song, Int>> = emptyList(),
    val topArtists: List<Pair<String, Int>> = emptyList(),
    val topAlbums: List<Pair<String, Int>> = emptyList(),
    val perDay: List<Pair<String, Int>> = emptyList(),
    val history: List<Pair<Song, Long>> = emptyList(),
)

@HiltViewModel
class StatsViewModel @Inject constructor(
    music: MusicRepository,
    private val userData: UserDataRepository,
) : ViewModel() {

    private val zone = ZoneId.systemDefault()
    private val weekAgo = LocalDate.now(zone).minusDays(6).atStartOfDay(zone).toInstant().toEpochMilli()

    val state: StateFlow<StatsUiState> = combine(
        music.observeLibrary(), userData.allPlayCounts, userData.playTimesSince(weekAgo), userData.recentPlays(50),
    ) { songs, counts, weekTimes, recent ->
        val byId = songs.associateBy { it.id }
        val known = counts.filter { it.songId in byId }
        val total = known.sumOf { it.plays }
        val minutes = known.sumOf { c -> c.plays * (byId[c.songId]?.durationMs ?: 0L) } / 60_000L

        val today = LocalDate.now(zone)
        val perDayCounts = weekTimes.groupingBy { Instant.ofEpochMilli(it).atZone(zone).toLocalDate() }.eachCount()
        val perDay = (6 downTo 0).map { back ->
            val d = today.minusDays(back.toLong())
            d.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()) to (perDayCounts[d] ?: 0)
        }

        StatsUiState(
            totalPlays = total,
            uniqueSongs = known.size,
            listeningMinutes = minutes,
            topSongs = known.sortedByDescending { it.plays }.take(10).mapNotNull { c -> byId[c.songId]?.let { it to c.plays } },
            topArtists = known.groupBy { byId[it.songId]!!.artist }.mapValues { e -> e.value.sumOf { it.plays } }
                .entries.sortedByDescending { it.value }.take(5).map { it.key to it.value },
            topAlbums = known.groupBy { byId[it.songId]!!.album }.mapValues { e -> e.value.sumOf { it.plays } }
                .entries.sortedByDescending { it.value }.take(5).map { it.key to it.value },
            perDay = perDay,
            history = recent.mapNotNull { r -> byId[r.songId]?.let { it to r.playedAt } },
        )
    }.flowOn(Dispatchers.Default).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), StatsUiState())

    fun clearHistory() { viewModelScope.launch { userData.clearHistory() } }
}

@Composable
fun StatsScreen(onBack: () -> Unit, viewModel: StatsViewModel = hiltViewModel()) {
    val s by viewModel.state.collectAsStateWithLifecycle()
    var confirmClear by remember { mutableStateOf(false) }
    val gutter = Aura.spacing.screen

    Column(Modifier.fillMaxSize().padding(top = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 12.dp)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = gutter), verticalAlignment = Alignment.CenterVertically) {
            AuraIconButton(Icons.Rounded.ArrowBack, "Back", onBack)
            Text("Statistics", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(start = 14.dp).weight(1f))
        }
        LazyColumn(
            contentPadding = PaddingValues(start = gutter, end = gutter, top = 16.dp, bottom = LocalBottomBarPadding.current + 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Stat("Plays", "${s.totalPlays}", Modifier.weight(1f))
                    Stat("Songs", "${s.uniqueSongs}", Modifier.weight(1f))
                    Stat("Listened", formatMinutes(s.listeningMinutes), Modifier.weight(1f))
                }
                Text(
                    "Listening time is estimated: each play counts the full song length.",
                    style = MaterialTheme.typography.bodySmall, color = AuraColors.TextSecondary,
                    modifier = Modifier.padding(top = 8.dp),
                )
            }
            item { WeekChart(s.perDay) }
            if (s.topSongs.isNotEmpty()) {
                item { Heading("Top songs") }
                items(s.topSongs, key = { "t${it.first.id}" }) { (song, plays) ->
                    MediaRow(song.artworkUri, song.title, "${song.artist} · $plays plays")
                }
            }
            if (s.topArtists.isNotEmpty()) {
                item { Heading("Top artists") }
                items(s.topArtists, key = { "a${it.first}" }) { (name, plays) -> MediaRow(null, name, "$plays plays", circular = true) }
            }
            if (s.topAlbums.isNotEmpty()) {
                item { Heading("Top albums") }
                items(s.topAlbums, key = { "b${it.first}" }) { (name, plays) -> MediaRow(null, name, "$plays plays") }
            }
            item {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Box1("Playback history", Modifier.weight(1f))
                    if (s.history.isNotEmpty()) TextButton({ confirmClear = true }) { Text("Clear", color = AuraColors.TextSecondary) }
                }
            }
            if (s.history.isEmpty()) {
                item { Text("Nothing played yet.", style = MaterialTheme.typography.bodyMedium, color = AuraColors.TextSecondary) }
            }
            items(s.history, key = { "h${it.first.id}-${it.second}" }) { (song, at) ->
                MediaRow(
                    song.artworkUri, song.title,
                    "${song.artist} · ${DateUtils.getRelativeTimeSpanString(at, System.currentTimeMillis(), DateUtils.MINUTE_IN_MILLIS)}",
                )
            }
        }
    }

    if (confirmClear) {
        ConfirmDialog("Clear history?", "This also resets Most played and Top artists.", "Clear",
            { confirmClear = false }) { confirmClear = false; viewModel.clearHistory() }
    }
}

@Composable
private fun Box1(text: String, modifier: Modifier) = Text(text, style = MaterialTheme.typography.titleLarge, modifier = modifier)

@Composable
private fun Heading(text: String) = Text(text, style = MaterialTheme.typography.titleLarge, modifier = Modifier.padding(top = 8.dp))

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    AuraCard(modifier) {
        Column(Modifier.padding(14.dp)) {
            Text(value, style = MaterialTheme.typography.headlineMedium, color = AuraColors.Accent, maxLines = 1)
            Text(label, style = MaterialTheme.typography.bodySmall, color = AuraColors.TextSecondary)
        }
    }
}

@Composable
private fun WeekChart(perDay: List<Pair<String, Int>>) {
    val barColor = AuraColors.Accent
    val dimColor = AuraColors.ElevatedHigh
    val max = (perDay.maxOfOrNull { it.second } ?: 0).coerceAtLeast(1)
    AuraCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text("Last 7 days", style = MaterialTheme.typography.titleMedium)
            Spacer(Modifier.height(12.dp))
            Canvas(Modifier.fillMaxWidth().height(110.dp)) {
                val n = perDay.size.coerceAtLeast(1)
                val slot = size.width / n
                perDay.forEachIndexed { i, (_, count) ->
                    val h = (count.toFloat() / max) * size.height
                    drawRoundRect(dimColor, Offset(i * slot + slot * 0.2f, 0f), Size(slot * 0.6f, size.height), CornerRadius(slot * 0.2f))
                    if (count > 0) drawRoundRect(barColor, Offset(i * slot + slot * 0.2f, size.height - h), Size(slot * 0.6f, h), CornerRadius(slot * 0.2f))
                }
            }
            Row(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                perDay.forEach { (label, count) ->
                    Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text("$count", style = MaterialTheme.typography.labelMedium, color = AuraColors.TextPrimary)
                        Text(label, style = MaterialTheme.typography.labelMedium, color = AuraColors.TextSecondary)
                    }
                }
            }
        }
    }
}

private fun formatMinutes(min: Long): String = if (min >= 60) "${min / 60}h ${min % 60}m" else "${min}m"
