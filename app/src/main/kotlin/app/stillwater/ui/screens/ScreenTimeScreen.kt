package app.stillwater.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.heightIn
import app.stillwater.ui.components.PillSegments
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.layout.Spacer
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.stillwater.domain.WeekInsights
import app.stillwater.system.PermissionState
import app.stillwater.ui.components.AppIcon
import app.stillwater.ui.components.BarMeter
import app.stillwater.ui.components.EmptyState
import app.stillwater.ui.components.GroupedCard
import app.stillwater.ui.components.LargeTitle
import app.stillwater.ui.components.ListRow
import app.stillwater.ui.components.LocalBarInset
import app.stillwater.ui.components.RowDivider
import app.stillwater.ui.components.SecondaryButton
import app.stillwater.ui.components.SectionFooter
import app.stillwater.ui.components.SectionHeader
import app.stillwater.ui.components.Skeleton
import app.stillwater.ui.components.SoftCard
import app.stillwater.ui.components.formatDuration
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import java.time.LocalDate
import java.time.format.TextStyle
import java.util.Locale

@Composable
fun ScreenTimeScreen(
    permissions: PermissionState,
    resumeTick: Int,
    onGrantUsage: () -> Unit,
    onMakeIntention: (String) -> Unit,
    vm: ScreenTimeViewModel = hiltViewModel(),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    LaunchedEffect(permissions.usageAccess, resumeTick) { if (permissions.usageAccess) vm.load() }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = LocalBarInset.current + 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item { LargeTitle("Screen time", caption = "Measured on this phone") }
        if (!permissions.usageAccess) {
            item {
                EmptyState(Icons.Outlined.BarChart, "Usage access is off", "Lull reads the app usage Android already records on this phone. Nothing leaves your device.") {
                    SecondaryButton("Allow usage access", onGrantUsage, Modifier.width(240.dp))
                }
            }
            return@LazyColumn
        }
        if (s.loading) {
            item { Skeleton(Modifier.fillMaxWidth().height(250.dp)) }
            item { Skeleton(Modifier.fillMaxWidth().height(120.dp)) }
            item { Skeleton(Modifier.fillMaxWidth().height(180.dp)) }
            return@LazyColumn
        }
        val detail = s.detail
        item {
            SoftCard(Modifier.fillMaxWidth()) {
                Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    val sel = s.selected
                    val noData = detail == null || (detail.totalMs == 0L && detail.pickups == 0 && s.days.firstOrNull { it.date == sel }?.known != true)
                    Text(
                        when {
                            sel == null -> ""
                            sel == LocalDate.now() -> "Today"
                            s.range > 7 -> sel.format(java.time.format.DateTimeFormatter.ofPattern("EEE d MMM"))
                            else -> sel.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault())
                        },
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (noData) Text("No data", style = MaterialTheme.typography.displayMedium)
                    else app.stillwater.ui.components.AnimatedDuration(detail?.totalMs ?: 0, MaterialTheme.typography.displayMedium)
                    Text(
                        if (noData) "Android no longer has this day, and Lull wasn't there to save it."
                        else (if ((detail?.pickups ?: 0) > 0) "${detail?.pickups} ${if (detail?.pickups == 1) "pickup" else "pickups"} · " else "") + (if (s.knownDays < s.days.size) "average of ${s.knownDays} ${if (s.knownDays == 1) "day" else "days"}: " else "${s.range}-day average: ") + formatDuration(s.averageMs),
                        style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (s.goalMinutes > 0) {
                        val goalMs = s.goalMinutes * 60_000L
                        val total = detail?.totalMs ?: 0
                        BarMeter(total.toFloat() / goalMs, color = if (total > goalMs) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary, height = 8.dp)
                        Text(
                            if (total > goalMs) "${formatDuration(total - goalMs)} over the ${formatDuration(goalMs)} goal" else "${formatDuration(goalMs - total)} left of the ${formatDuration(goalMs)} goal",
                            style = MaterialTheme.typography.bodyMedium, color = if (total > goalMs) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    run {
                val ranges = listOf(7, 30, 90)
                PillSegments(ranges.size, { i -> val r = ranges[i]; s.range == r }, { i -> val r = ranges[i]; vm.setRange(r) }, { i -> val r = ranges[i]; "$r days" })
            }
                    RangeChart(s.days, s.selected, vm::select)
                    if (s.knownDays < s.days.size) Text(
                        "A dash is a day with no record. Older days fill in as Lull saves them.",
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        s.insights?.takeIf { it.thisWeekMs > 0 && it.knownDays > 0 }?.let { ins -> item { Insights(ins) } }
        if (detail?.live != false) {
            item { SectionHeader(if (s.selected == LocalDate.now()) "Today by hour" else "By hour") }
            item { SoftCard(Modifier.fillMaxWidth()) { HourChart(detail?.hourly ?: LongArray(24), Modifier.padding(16.dp)) } }
        } else item { SectionFooter("Hour-by-hour detail is kept only while Android still has the day.") }
        val apps = detail?.perApp.orEmpty().filter { it.ms >= 60_000 }
        item { SectionHeader("Apps", trailing = { if (apps.isNotEmpty()) Text("${apps.size}", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(end = 8.dp)) }) }
        if (apps.isEmpty()) item { SectionFooter("No app used for a minute or more on this day.") }
        else item {
            val top = apps.first().ms
            var all by remember { mutableStateOf(false) }
            val shown = if (all) apps.take(30) else apps.take(8)
            GroupedCard {
                shown.forEachIndexed { i, a ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).padding(start = 16.dp, end = 8.dp, top = 10.dp, bottom = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                        AppIcon(a.pkg, 40.dp)
                        Spacer(Modifier.width(14.dp))
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(a.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, modifier = Modifier.weight(1f))
                                Text(formatDuration(a.ms), style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            BarMeter(a.ms.toFloat() / top, height = 6.dp)
                        }
                        Spacer(Modifier.width(6.dp))
                        TextButton(onClick = { onMakeIntention(a.pkg) }) { Text("Limit", style = MaterialTheme.typography.titleSmall) }
                    }
                    if (i < shown.lastIndex) RowDivider(startInset = 70.dp)
                }
                if (apps.size > 8) { RowDivider(); ListRow(if (all) "Show fewer" else "Show all ${minOf(apps.size, 30)}", onClick = { all = !all }) }
            }
        }
    }
}

@Composable
private fun Insights(i: WeekInsights) {
    val dayName = { d: app.stillwater.domain.DayTotal -> d.date.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.getDefault()) }
    val change = i.changePercent
    Column {
        SectionHeader("This week")
        Spacer(Modifier.height(8.dp))
        GroupedCard {
            if (change != null) ListRow(
                title = when { change < 0 -> "Down ${-change}% on last week"; change > 0 -> "Up $change% on last week"; else -> "Same as last week" },
                subtitle = "${formatDuration(i.thisWeekMs)} this week, ${formatDuration(i.lastWeekMs)} last week",
                trailing = {
                    // An arrow carries the direction too, so it never depends on colour.
                    Icon(
                        when { change == 0 -> Icons.Outlined.Remove; change < 0 -> Icons.Outlined.ArrowDownward; else -> Icons.Outlined.ArrowUpward }, null,
                        tint = if (change < 0) app.stillwater.ui.theme.LocalExtras.current.success else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                },
            )
            if (change == null) ListRow("Total so far", trailing = { Text(formatDuration(i.thisWeekMs), color = MaterialTheme.colorScheme.onSurfaceVariant) })
            i.bestDay?.let { RowDivider(); ListRow("Lightest day", trailing = { Text("${dayName(it)}, ${formatDuration(it.ms)}", color = MaterialTheme.colorScheme.onSurfaceVariant) }) }
            i.busiestDay?.let { RowDivider(); ListRow("Busiest day", trailing = { Text("${dayName(it)}, ${formatDuration(it.ms)}", color = MaterialTheme.colorScheme.onSurfaceVariant) }) }
            if (i.goalDays > 0) { RowDivider(); ListRow("Under goal", trailing = { Text("${i.daysUnderGoal} of ${i.goalDays} days", color = MaterialTheme.colorScheme.onSurfaceVariant) }) }
        }
    }
}

@Composable
private fun RangeChart(days: List<app.stillwater.domain.HistoryDay>, selected: LocalDate?, onSelect: (LocalDate) -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    val dim = MaterialTheme.colorScheme.primary.copy(alpha = 0.32f)
    val missing = MaterialTheme.colorScheme.outline
    val max = (days.maxOfOrNull { it.totalMs } ?: 1L).coerceAtLeast(1L)
    val n = days.size.coerceAtLeast(1)
    val dense = n > 14
    val known = days.count { it.known }
    Column(Modifier.semantics { contentDescription = "Chart of the last ${days.size} days, $known with data. Tap a bar to see that day." }) {
        Canvas(
            Modifier.fillMaxWidth().height(110.dp).pointerInput(days) {
                detectTapGestures { p -> days.getOrNull((p.x / (size.width / n)).toInt())?.let { onSelect(it.date) } }
            },
        ) {
            val slot = size.width / n
            days.forEachIndexed { i, d ->
                val bw = slot * (if (dense) 0.7f else 0.5f)
                val x = i * slot + (slot - bw) / 2
                if (!d.known) {
                    // A day with no record is a short dash, so it never reads as a day of zero use.
                    drawRoundRect(missing.copy(alpha = if (d.date == selected) 1f else 0.55f), Offset(x, size.height - 4f), Size(bw, 3f), CornerRadius(1.5f))
                } else {
                    val h = (size.height * (d.totalMs.toFloat() / max)).coerceAtLeast(6f)
                    drawRoundRect(if (d.date == selected) accent else dim, Offset(x, size.height - h), Size(bw, h), CornerRadius(bw / 2.5f))
                }
            }
        }
        if (!dense) {
            Row(Modifier.fillMaxWidth()) {
                days.forEach { d ->
                    Text(
                        d.date.dayOfWeek.getDisplayName(TextStyle.NARROW, Locale.getDefault()), Modifier.weight(1f), textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.labelMedium, color = if (d.date == selected) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        } else {
            val f = java.time.format.DateTimeFormatter.ofPattern("d MMM")
            Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                listOf(days.first().date.format(f), days[days.size / 2].date.format(f), "Today").forEach {
                    Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun HourChart(hourly: LongArray, modifier: Modifier = Modifier) {
    val accent = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.surfaceVariant
    val max = (hourly.maxOrNull() ?: 1L).coerceAtLeast(60_000L)
    Column(modifier.semantics { contentDescription = "Screen time by hour of day" }) {
        Canvas(Modifier.fillMaxWidth().height(64.dp)) {
            val slot = size.width / 24
            for (h in 0 until 24) {
                drawRoundRect(track, Offset(h * slot + slot * 0.15f, 0f), Size(slot * 0.7f, size.height), CornerRadius(5f))
                val bh = size.height * (hourly[h].toFloat() / max)
                if (bh > 0) drawRoundRect(accent, Offset(h * slot + slot * 0.15f, size.height - bh.coerceAtLeast(4f)), Size(slot * 0.7f, bh.coerceAtLeast(4f)), CornerRadius(5f))
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            listOf("12 AM", "6 AM", "12 PM", "6 PM").forEach { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
}
