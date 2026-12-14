package app.stillwater.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.stillwater.ui.components.PillSegments
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.stillwater.data.usage.InstalledApp
import app.stillwater.domain.BlockMode
import app.stillwater.domain.ScheduleTemplates
import app.stillwater.domain.Weekdays
import app.stillwater.ui.components.AppIcon
import app.stillwater.ui.components.EmptyState
import app.stillwater.ui.components.Glyphs
import app.stillwater.ui.components.GroupedCard
import app.stillwater.ui.components.IconTile
import app.stillwater.ui.components.LargeTitle
import app.stillwater.ui.components.ListRow
import app.stillwater.ui.components.LocalBarInset
import app.stillwater.ui.components.PrimaryButton
import app.stillwater.ui.components.RowDivider
import app.stillwater.ui.components.SecondaryButton
import app.stillwater.ui.components.SectionFooter
import app.stillwater.ui.components.SectionHeader
import app.stillwater.ui.components.SheetHeader
import app.stillwater.ui.components.minutesToClockLabel
import app.stillwater.ui.components.pressable
import app.stillwater.ui.theme.ContinuousShape
import app.stillwater.ui.theme.LocalExtras
import java.time.DayOfWeek
import java.time.Instant
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale

private fun daysLabel(mask: Int): String = when (mask) {
    Weekdays.ALL -> "Every day"
    Weekdays.WEEKDAYS -> "Weekdays"
    Weekdays.WEEKEND -> "Weekends"
    0 -> "No days"
    else -> DayOfWeek.entries.filter { Weekdays.has(mask, it) }.joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
}

private fun whenLabel(ms: Long): String {
    val dt = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
    val today = java.time.LocalDate.now()
    val day = when (dt.toLocalDate()) { today -> "today"; today.plusDays(1) -> "tomorrow"; else -> dt.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
    return "$day at ${minutesToClockLabel(dt.hour * 60 + dt.minute)}"
}

@Composable
fun SchedulesScreen(onNew: () -> Unit, onTemplate: (Int) -> Unit, onEdit: (String) -> Unit, vm: SchedulesViewModel = hiltViewModel()) {
    val rows by vm.rows.collectAsStateWithLifecycle()
    val notice by vm.notice.collectAsStateWithLifecycle()
    NoticeDialog(notice, vm::clearNotice)
    val extras = LocalExtras.current
    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = LocalBarInset.current + 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            LargeTitle("Schedules", caption = "Automatic blocking", trailing = if (rows.isNullOrEmpty()) null else ({ IconButton(onClick = onNew) { Icon(Icons.Outlined.Add, "New schedule") } }))
        }
        val list = rows
        when {
            list == null -> Unit
            list.isEmpty() -> {
                item {
                    Text("Block distracting apps at set times, every day, without starting a session. Pick one to begin.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(horizontal = 4.dp))
                }
                item { TemplateGrid(onTemplate) }
                item { PrimaryButton("Make your own", onNew, Modifier.fillMaxWidth()) }
            }
            else -> {
                item {
                    GroupedCard {
                        list.forEachIndexed { i, r ->
                            val s = r.schedule
                            Row(Modifier.pressable { onEdit(s.id) }.padding(horizontal = 16.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                val t = tintFor(i)
                                IconTile(Glyphs.of(s.emoji), tint = t.content, container = t.container)
                                Spacer(Modifier.width(14.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(s.name, style = MaterialTheme.typography.bodyLarge)
                                    Text("${minutesToClockLabel(s.startMin)} to ${minutesToClockLabel(s.endMin)} · ${daysLabel(s.weekdays)}", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    when {
                                        !s.enabled -> Text("Off", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        r.activeUntil != null -> app.stillwater.ui.components.Pill("On until ${whenLabel(r.activeUntil)}", extras.successContainer, extras.onSuccessContainer, Modifier.padding(top = 4.dp))
                                        r.nextStart != null -> Text("Next ${whenLabel(r.nextStart)}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Switch(s.enabled, { vm.setEnabled(s.id, it) })
                            }
                            if (i < list.lastIndex) RowDivider(startInset = 66.dp)
                        }
                    }
                    SectionFooter("Schedules block apps even when you haven't started a session.")
                }
                item { SectionHeader("More ideas") }
                item { TemplateGrid(onTemplate) }
            }
        }
    }
}

@Composable
private fun tintFor(i: Int): app.stillwater.ui.theme.Tint {
    val p = LocalExtras.current.palette
    return listOf(p.lilac, p.sun, p.sky, p.peach)[i % 4]
}

/** The starter schedules as a two-column grid of tinted tiles. */
@Composable
private fun TemplateGrid(onTemplate: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        ScheduleTemplates.all.chunked(2).forEachIndexed { r, pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                pair.forEachIndexed { c, t ->
                    val i = r * 2 + c
                    app.stillwater.ui.components.ShortcutTile(
                        Glyphs.of(t.icon), t.name, "${minutesToClockLabel(t.startMin)} to ${minutesToClockLabel(t.endMin)}\n${daysLabel(t.weekdays)}",
                        tintFor(i), Modifier.weight(1f),
                    ) { onTemplate(i) }
                }
                if (pair.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ScheduleEditorScreen(id: String?, apps: List<InstalledApp>, onBack: () -> Unit, template: String? = null, vm: SchedulesViewModel = hiltViewModel()) {
    var loaded by remember { mutableStateOf(id == null) }
    var name by remember { mutableStateOf("") }
    var icon by remember { mutableStateOf("moon") }
    var start by remember { mutableStateOf(21 * 60 + 30) }
    var end by remember { mutableStateOf(7 * 60) }
    var days by remember { mutableStateOf(Weekdays.ALL) }
    var mode by remember { mutableStateOf(BlockMode.BLOCK_LIST) }
    var packages by remember { mutableStateOf(setOf<String>()) }
    var picking by remember { mutableStateOf(false) }
    var timeFor by remember { mutableStateOf<Boolean?>(null) } // true = start, false = end
    var confirmDelete by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val notice by vm.notice.collectAsStateWithLifecycle()

    LaunchedEffect(template) {
        template?.toIntOrNull()?.let { ScheduleTemplates.all.getOrNull(it) }?.let { t -> name = t.name; icon = t.icon; start = t.startMin; end = t.endMin; days = t.weekdays }
    }
    LaunchedEffect(id) {
        if (id != null) vm.load(id)?.let {
            name = it.name; icon = it.emoji; start = it.startMin; end = it.endMin; days = it.weekdays
            mode = it.mode; packages = it.packages.toSet(); loaded = true
        }
    }

    fun save() {
        error = when {
            days == 0 -> "Choose at least one day."
            start == end -> "Start and end can't be the same."
            mode == BlockMode.BLOCK_LIST && packages.isEmpty() -> "Choose at least one app to block."
            else -> null
        }
        if (error == null) vm.save(id, name, icon, start, end, days, mode, packages.toList(), onBack)
    }

    Column(Modifier.fillMaxSize()) {
        SheetHeader(title = if (id == null) "New schedule" else "Edit schedule", onCancel = onBack, actionLabel = "Save", onAction = ::save)
        if (!loaded) return@Column
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (id == null) {
                SectionHeader("Start from")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 4.dp)) {
                    ScheduleTemplates.all.forEach { t ->
                        AssistChip(
                            onClick = { name = t.name; icon = t.icon; start = t.startMin; end = t.endMin; days = t.weekdays },
                            label = { Text(t.name) }, leadingIcon = { Icon(Glyphs.of(t.icon), null, Modifier.size(18.dp)) }, shape = ContinuousShape(10.dp),
                        )
                    }
                }
            }
            GroupedCard {
                TextField(
                    name, { name = it.take(app.stillwater.domain.InputLimits.NAME_MAX) }, singleLine = true, placeholder = { Text("Name") }, modifier = Modifier.fillMaxWidth(),
                    colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent, focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
                )
                RowDivider()
                LazyRow(contentPadding = PaddingValues(12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(Glyphs.all, key = { it.first }) { (key, vector) ->
                        val on = key == icon
                        Box(
                            Modifier.size(44.dp).clip(ContinuousShape(12.dp))
                                .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant)
                                .toggleable(on, role = Role.RadioButton, onValueChange = { icon = key })
                                .semantics { contentDescription = key },
                            contentAlignment = Alignment.Center,
                        ) { Icon(vector, null, tint = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant) }
                    }
                }
            }

            GroupedCard {
                ListRow("Starts", trailing = { Text(minutesToClockLabel(start), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyLarge) }, onClick = { timeFor = true })
                RowDivider()
                ListRow("Ends", trailing = { Text(minutesToClockLabel(end), color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyLarge) }, onClick = { timeFor = false })
            }
            if (end <= start) SectionFooter("Ends the next day.")

            SectionHeader("Repeat")
            Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                DayOfWeek.entries.forEach { d ->
                    val on = Weekdays.has(days, d)
                    val full = d.getDisplayName(TextStyle.FULL, Locale.getDefault())
                    Box(
                        Modifier.size(44.dp).clip(CircleShape)
                            .background(if (on) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface)
                            .toggleable(on, role = Role.Checkbox, onValueChange = { days = Weekdays.toggle(days, d) })
                            .semantics { contentDescription = full },
                        contentAlignment = Alignment.Center,
                    ) { Text(d.getDisplayName(TextStyle.NARROW, Locale.getDefault()), style = MaterialTheme.typography.titleSmall, color = if (on) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface) }
                }
            }

            SectionHeader("Blocking")
            run {
                val opts = listOf(BlockMode.BLOCK_LIST to "Block these", BlockMode.ALLOW_LIST to "Allow only these")
                PillSegments(opts.size, { i -> val (m, label) = opts[i]; mode == m }, { i -> val (m, label) = opts[i]; mode = m }, { i -> val (m, label) = opts[i]; label })
            }
            GroupedCard {
                ListRow(
                    "Apps",
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                            packages.take(3).forEach { AppIcon(it, 24.dp) }
                            Spacer(Modifier.width(10.dp))
                            Text(if (packages.isEmpty()) "None" else "${packages.size}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                        }
                    },
                    chevron = true, onClick = { picking = true },
                )
            }
            SectionFooter(if (mode == BlockMode.BLOCK_LIST) "Only these apps are blocked." else "Everything except these apps is blocked. Phone, Settings and your launcher always work.")
            error?.let { Text(it, Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            if (id != null) GroupedCard { ListRow("Delete schedule", destructive = true, onClick = { confirmDelete = true }) }
        }
    }

    NoticeDialog(notice, vm::clearNotice)
    timeFor?.let { isStart ->
        val init = if (isStart) start else end
        val st = rememberTimePickerState(init / 60, init % 60, is24Hour = false)
        AlertDialog(
            onDismissRequest = { timeFor = null },
            title = { Text(if (isStart) "Start time" else "End time") },
            text = { TimePicker(st) },
            confirmButton = { TextButton(onClick = { val v = st.hour * 60 + st.minute; if (isStart) start = v else end = v; timeFor = null }) { Text("Done") } },
            dismissButton = { TextButton(onClick = { timeFor = null }) { Text("Cancel") } },
        )
    }
    if (picking) AppPickerSheet(
        apps = apps, initial = packages, multi = true,
        title = if (mode == BlockMode.BLOCK_LIST) "Apps to block" else "Apps to allow",
        onDone = { packages = it; picking = false }, onDismiss = { picking = false },
    )
    if (confirmDelete && id != null) AlertDialog(
        onDismissRequest = { confirmDelete = false },
        title = { Text("Delete this schedule?") }, text = { Text("Its history is deleted too. This can't be undone.") },
        confirmButton = { TextButton(onClick = { confirmDelete = false; vm.delete(id, onBack) }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text("Cancel") } },
    )
}
