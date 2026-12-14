package app.stillwater.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import app.stillwater.data.TimeProvider
import app.stillwater.data.db.XpEvent
import app.stillwater.data.repo.ProgressRepository
import app.stillwater.domain.FocusGrid
import app.stillwater.domain.GridDay
import app.stillwater.ui.components.GroupedCard
import app.stillwater.ui.components.LargeTitle
import app.stillwater.ui.components.ListRow
import app.stillwater.ui.components.LocalBarInset
import app.stillwater.ui.components.RowDivider
import app.stillwater.ui.components.SectionFooter
import app.stillwater.ui.components.SectionHeader
import app.stillwater.ui.components.SoftCard
import app.stillwater.ui.components.FocusGarden
import app.stillwater.ui.components.GardenLegend
import app.stillwater.ui.components.formatMinutes
import dagger.hilt.android.lifecycle.HiltViewModel
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn

private const val WEEKS = 15
private const val GARDEN_WEEKS = 5

data class ProgressState(
    val grid: List<List<GridDay>> = emptyList(),
    val activeDays: Int = 0,
    val weeklyMinutes: Int = 0,
    val totalMinutes: Int = 0,
    val recent: List<XpEvent> = emptyList(),
)

@HiltViewModel
class ProgressViewModel @Inject constructor(private val progress: ProgressRepository, private val time: TimeProvider) : ViewModel() {
    @OptIn(ExperimentalCoroutinesApi::class)
    val state: StateFlow<ProgressState> = time.todayFlow().flatMapLatest { today ->
        val from = today.minusWeeks(WEEKS.toLong())
        combine(progress.gridDays, progress.focusEventsSince(from), progress.weeklyXp(), progress.totalXp, progress.recentXp) { days, events, week, total, recent ->
            val zone = ZoneId.systemDefault()
            val minutes = events.groupBy { Instant.ofEpochMilli(it.createdAt).atZone(zone).toLocalDate() }.mapValues { (_, v) -> v.sumOf { it.xp } }
            val grid = FocusGrid.build(
                today, WEEKS, minutes,
                completed = days.filter { it.completed }.map { LocalDate.parse(it.date) }.toSet(),
                rest = days.filter { it.freezeUsed }.map { LocalDate.parse(it.date) }.toSet(),
            )
            ProgressState(grid, FocusGrid.activeDays(grid), week, total, recent)
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), ProgressState())
}

@Composable
fun ProgressScreen(vm: ProgressViewModel = hiltViewModel()) {
    val s by vm.state.collectAsStateWithLifecycle()
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = LocalBarInset.current + 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { LargeTitle("Progress", caption = "Last $GARDEN_WEEKS weeks") }
        item {
            val garden = remember(s.grid) { s.grid.takeLast(GARDEN_WEEKS) }
            val bloomed = garden.sumOf { w -> w.count { !it.future && it.level > 0 } }
            SoftCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Column {
                        Text("Your garden", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            if (bloomed == 0) "Each plant is a day. Focus to make it bloom." else "$bloomed day${if (bloomed == 1) "" else "s"} in bloom. Each plant grows with the time you focus.",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    var picked by remember { mutableStateOf<LocalDate?>(null) }
                    WeekdayHeader()
                    FocusGarden(garden, picked, { picked = it })
                    DayReadout(garden, picked)
                    GardenLegend()
                }
            }
        }
        item {
            val t = app.stillwater.ui.theme.LocalExtras.current.palette
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TintStat("This week", formatMinutes(s.weeklyMinutes), t.sky, Modifier.weight(1f))
                TintStat("All time", formatMinutes(s.totalMinutes), t.lilac, Modifier.weight(1f))
                TintStat("Active days", "${s.activeDays}", t.peach, Modifier.weight(1f))
            }
            SectionFooter("Focused time from finished sessions and schedules, last $WEEKS weeks for active days.")
        }
        item { SectionHeader("Recent") }
        if (s.recent.isEmpty()) item { SectionFooter("Nothing yet.") }
        else item {
            GroupedCard {
                s.recent.take(12).forEachIndexed { i, e ->
                    ListRow(
                        title = e.reason,
                        subtitle = Instant.ofEpochMilli(e.createdAt).atZone(ZoneId.systemDefault()).format(DateTimeFormatter.ofPattern("d MMM, h:mm a")),
                        trailing = { if (e.xp > 0) Text(formatMinutes(e.xp), style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    )
                    if (i < minOf(s.recent.size, 12) - 1) RowDivider()
                }
            }
        }
    }
}




@Composable
private fun WeekdayHeader() {
    Row(Modifier.fillMaxWidth()) {
        listOf("M", "T", "W", "T", "F", "S", "S").forEach {
            Text(it, Modifier.weight(1f), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
    }
}

@Composable
private fun TintStat(label: String, value: String, tint: app.stillwater.ui.theme.Tint, modifier: Modifier) {
    Column(modifier.clip(MaterialTheme.shapes.medium).background(tint.container).padding(14.dp)) {
        Text(value, style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"), color = tint.content, maxLines = 1)
        Text(label, style = MaterialTheme.typography.bodySmall, color = tint.content.copy(alpha = 0.85f))
    }
}

/** The tapped day in words. Also the text alternative to the picture. */
@Composable
private fun DayReadout(grid: List<List<GridDay>>, picked: LocalDate?) {
    val day = grid.flatten().firstOrNull { it.date == picked }
    val fmt = DateTimeFormatter.ofPattern("EEE d MMM")
    Text(
        when {
            day == null -> "Tap a plant to see its day"
            day.minutes > 0 -> "${day.date.format(fmt)}  ·  ${formatMinutes(day.minutes)} focused"
            day.level > 0 -> "${day.date.format(fmt)}  ·  Intention kept"
            day.rest -> "${day.date.format(fmt)}  ·  Rest day"
            else -> "${day.date.format(fmt)}  ·  Quiet"
        },
        style = MaterialTheme.typography.titleSmall,
        color = if (day == null) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
    )
}
