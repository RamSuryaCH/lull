package app.stillwater.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.ui.draw.clip
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Spa
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.unit.sp
import app.stillwater.ui.components.AppStack
import app.stillwater.ui.components.DayMark
import app.stillwater.ui.components.FocusArt
import app.stillwater.ui.components.RingMeter
import app.stillwater.ui.components.ShortcutTile
import app.stillwater.ui.components.StatChip
import app.stillwater.ui.components.TopApps
import app.stillwater.ui.components.WeekStrip
import androidx.compose.animation.togetherWith
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import app.stillwater.ui.components.PillSegments
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.stillwater.data.db.AppIntention
import app.stillwater.data.usage.InstalledApp
import app.stillwater.domain.IntentionProgress
import app.stillwater.domain.IntentionType
import app.stillwater.domain.TimedOpens
import app.stillwater.system.PermissionState
import app.stillwater.ui.components.AppIcon
import app.stillwater.ui.components.BarMeter
import app.stillwater.ui.components.EmptyState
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
import app.stillwater.ui.components.SoftCard
import app.stillwater.ui.components.formatDuration
import app.stillwater.ui.components.formatMinutes
import app.stillwater.ui.components.pressable
import app.stillwater.ui.components.rememberHaptics
import app.stillwater.ui.theme.ContinuousShape
import app.stillwater.ui.theme.LocalExtras
import java.time.LocalDate
import java.time.format.DateTimeFormatter

@Composable
fun HomeScreen(
    apps: List<InstalledApp>,
    permissions: PermissionState,
    onOpenSettings: () -> Unit,
    onStartSession: () -> Unit,
    onOpenSession: () -> Unit,
    onOpenSchedules: () -> Unit = {},
    onOpenGroups: () -> Unit = {},
    onOpenUsage: () -> Unit = {},
    onSessionStarted: () -> Unit = {},
    prefillPkg: String? = null,
    onPrefillConsumed: () -> Unit = {},
    vm: HomeViewModel = hiltViewModel(),
) {
    val s by vm.state.collectAsStateWithLifecycle()
    var adding by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf<AppIntention?>(null) }
    var prefill by remember { mutableStateOf<String?>(null) }
    val notice by vm.notice.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val haptics = rememberHaptics()

    LaunchedEffect(Unit) {
        vm.removed.collect { gone ->
            val r = snackbar.showSnackbar("${gone.appName} removed", actionLabel = "Undo", duration = SnackbarDuration.Long)
            if (r == SnackbarResult.ActionPerformed) { haptics.tick(); vm.undoDelete(gone) }
        }
    }
    LaunchedEffect(prefillPkg, s.loaded, s.intentions) {
        val p = prefillPkg
        if (p != null && s.loaded) {
            val existing = s.intentions.firstOrNull { it.intention.packageName == p }
            if (existing != null) editing = existing.intention else { prefill = p; adding = true }
            onPrefillConsumed()
        }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = LocalBarInset.current + 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                val tints = LocalExtras.current.palette
                Row(Modifier.fillMaxWidth().padding(top = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    StatChip(Icons.Rounded.Spa, "${s.streak.current}", tints.sun, "${s.streak.current} still days in a row")
                    StatChip(Icons.Rounded.Timer, formatMinutes(s.weeklyXp), tints.sky, "Focused ${formatMinutes(s.weeklyXp)} this week")
                    Spacer(Modifier.weight(1f))
                    IconButton(onClick = onOpenSettings) { Icon(Icons.Outlined.Settings, "Settings") }
                }
            }
            item {
                Column(Modifier.padding(start = 4.dp, top = 4.dp)) {
                    Text(LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, d MMMM")), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(greeting(), style = MaterialTheme.typography.displayLarge)
                }
            }
            item {
                val today = LocalDate.now()
                val byDate = remember(s.days) { s.days.associateBy { LocalDate.parse(it.date) } }
                WeekStrip(today, markOf = { d ->
                    val r = byDate[d]
                    when {
                        r?.completed == true -> DayMark.DONE
                        r?.freezeUsed == true -> DayMark.REST
                        d == today -> DayMark.TODAY
                        d.isAfter(today) -> DayMark.FUTURE
                        else -> DayMark.MISSED
                    }
                })
            }
            if (!permissions.coreReady) item {
                SoftCard(Modifier.fillMaxWidth().pressable(onClick = onOpenSettings), LocalExtras.current.warningContainer) {
                    Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.WarningAmber, null, tint = LocalExtras.current.onWarningContainer)
                        Spacer(Modifier.width(12.dp))
                        Column {
                            Text("Blocking is off", style = MaterialTheme.typography.titleMedium, color = LocalExtras.current.onWarningContainer)
                            Text(
                                buildString {
                                    if (!permissions.usageAccess) append("Usage access is off. ")
                                    if (!permissions.overlay) append("Display over other apps is off. ")
                                    append("Tap to fix.")
                                },
                                style = MaterialTheme.typography.bodyMedium, color = LocalExtras.current.onWarningContainer,
                            )
                        }
                    }
                }
            }
            if (s.lockUntil > System.currentTimeMillis()) item {
                SoftCard(Modifier.fillMaxWidth(), MaterialTheme.colorScheme.primaryContainer) {
                    Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Outlined.Lock, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
                        Spacer(Modifier.width(10.dp))
                        Text("Locked until ${lockLabel(s.lockUntil)}. Rules can be tightened, not loosened.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimaryContainer)
                    }
                }
            }
            if (s.unseenRewards.isNotEmpty()) item {
                val minutes = s.unseenRewards.sumOf { it.xp }
                val extras = LocalExtras.current
                SoftCard(Modifier.fillMaxWidth(), extras.successContainer) {
                    Row(Modifier.padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        app.stillwater.ui.components.BloomBadge(extras.onSuccessContainer, size = 36.dp)
                        Spacer(Modifier.width(12.dp))
                        Column(Modifier.weight(1f)) {
                            Text(if (minutes > 0) "Focused for ${formatMinutes(minutes)}" else "Limits kept", style = MaterialTheme.typography.titleMedium, color = extras.onSuccessContainer)
                            Text(s.unseenRewards.take(3).joinToString(" · ") { it.reason.substringAfter(": ") }, style = MaterialTheme.typography.bodyMedium, color = extras.onSuccessContainer, maxLines = 2)
                        }
                        TextButton(onClick = vm::dismissRewards) { Text("OK", color = extras.onSuccessContainer) }
                    }
                }
            }
            item { FocusCard(s, vm, onStartSession, onOpenSession, onSessionStarted) }
            item { Summary(s, onSetGoal = onOpenSettings, onOpenUsage = onOpenUsage) }
            item {
                val t = LocalExtras.current.palette
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ShortcutTile(Icons.Rounded.Bedtime, "Schedules", "Block apps at set times", t.lilac, Modifier.weight(1f), onOpenSchedules)
                    ShortcutTile(Icons.Rounded.Apps, "Focus groups", "Save sets of apps", t.peach, Modifier.weight(1f), onOpenGroups)
                }
            }

            item {
                SectionHeader("Intentions", trailing = { TextButton(onClick = { adding = true }) { Text("Add") } })
            }
            if (s.loaded && s.intentions.isEmpty()) item {
                SoftCard(Modifier.fillMaxWidth().pressable { adding = true }) {
                    Row(Modifier.padding(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        if (s.topApps.isNotEmpty()) AppStack(s.topApps.map { it.first }, size = 34.dp) else IconTile(Icons.Outlined.Timer)
                        Spacer(Modifier.width(10.dp))
                        Column(Modifier.weight(1f)) {
                            Text("Limit an app", style = MaterialTheme.typography.titleMedium)
                            Text("Cap how often or how long it opens.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Box(Modifier.size(36.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary), contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.Add, "Add", tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(20.dp))
                        }
                    }
                }
            } else if (s.intentions.isNotEmpty()) item {
                GroupedCard {
                    s.intentions.forEachIndexed { i, row ->
                        IntentionRowView(row) { editing = row.intention }
                        if (i < s.intentions.lastIndex) RowDivider(startInset = 70.dp)
                    }
                }
                SectionFooter("Limits reset at midnight.")
            }
        }
        SnackbarHost(snackbar, Modifier.align(Alignment.BottomCenter).padding(bottom = LocalBarInset.current + 8.dp))
    }

    NoticeDialog(notice, vm::clearNotice)
    if (adding) IntentionSheet(
        apps = apps, existing = null, initialPkg = prefill, takenPackages = s.intentions.map { it.intention.packageName }.toSet(),
        onSave = { pkg, name, type, limit, pause, minutes -> vm.addIntention(pkg, name, type, limit, pause, minutes); adding = false; prefill = null },
        onDelete = null, onDismiss = { adding = false; prefill = null },
    )
    editing?.let { cur ->
        IntentionSheet(
            apps = apps, existing = cur, takenPackages = emptySet(),
            onSave = { _, _, type, limit, pause, minutes -> vm.updateIntention(cur.copy(type = type, limitValue = limit, pauseSeconds = pause, minutesPerOpen = minutes)); editing = null },
            onDelete = { vm.deleteIntention(cur); editing = null }, onDismiss = { editing = null },
        )
    }
}

private fun greeting(): String {
    val h = java.time.LocalTime.now().hour
    return when { h < 12 -> "Good morning"; h < 18 -> "Good afternoon"; else -> "Good evening" }
}

/** Today's screen time: big figure and a goal ring, then the three apps that took the most. */
@Composable
private fun Summary(s: HomeState, onSetGoal: () -> Unit, onOpenUsage: () -> Unit) {
    val goalMs = s.goalMinutes * 60_000L
    val over = goalMs > 0 && s.screenTimeTodayMs > goalMs
    val description = "Screen time today ${formatDuration(s.screenTimeTodayMs)}" + (if (goalMs > 0) " of a ${formatDuration(goalMs)} goal" else "")
    SoftCard(Modifier.fillMaxWidth().pressable(onClick = onOpenUsage)) {
        Column(Modifier.padding(horizontal = 20.dp, vertical = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.semantics(mergeDescendants = true) { contentDescription = description }, verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("Screen time today", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    app.stillwater.ui.components.AnimatedDuration(s.screenTimeTodayMs, MaterialTheme.typography.displayMedium.copy(fontSize = 52.sp, lineHeight = 56.sp))
                    if (goalMs > 0) Text(
                        if (over) "${formatDuration(s.screenTimeTodayMs - goalMs)} over goal" else "${formatDuration(goalMs - s.screenTimeTodayMs)} left",
                        style = MaterialTheme.typography.bodyMedium, color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                    ) else TextButton(onClick = onSetGoal, contentPadding = PaddingValues(0.dp)) { Text("Set a daily goal", style = MaterialTheme.typography.titleSmall) }
                }
                if (goalMs > 0) RingMeter(s.screenTimeTodayMs.toFloat() / goalMs, Modifier.size(84.dp), stroke = 10.dp, color = if (over) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary) {
                    Text("${(s.screenTimeTodayMs * 100 / goalMs).coerceAtMost(999)}%", style = MaterialTheme.typography.titleSmall.copy(fontFeatureSettings = "tnum"))
                }
            }
            if (s.topApps.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant, thickness = 0.5.dp)
                Text("Most used", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                TopApps(s.topApps, s.topApps.maxOf { it.third })
            }
        }
    }
}

@Composable
private fun Stat(label: String, value: String, modifier: Modifier) {
    Column(modifier) {
        Text(value, style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"))
        Text(label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The one big action: a solid brand-colour card with the length, the apps to block, and a Start button. */
@Composable
private fun FocusCard(s: HomeState, vm: HomeViewModel, onSetup: () -> Unit, onOpen: () -> Unit, onStarted: () -> Unit) {
    val haptics = rememberHaptics()
    val bg = MaterialTheme.colorScheme.primary
    val fg = MaterialTheme.colorScheme.onPrimary
    val a = s.activeSession
    if (a != null) {
        Column(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(bg).drawBehind { }.padding(22.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (a.packages.isNotEmpty()) AppStack(a.packages, size = 26.dp, ring = bg)
            Text("Focus is on", style = MaterialTheme.typography.titleMedium, color = fg.copy(alpha = 0.8f))
            Text(a.name, style = MaterialTheme.typography.headlineMedium, color = fg)
            Spacer(Modifier.height(10.dp))
            Button(
                onClick = onOpen, modifier = Modifier.fillMaxWidth().height(58.dp), shape = CircleShape,
                colors = ButtonDefaults.buttonColors(containerColor = fg, contentColor = bg),
            ) { Text("View session", style = MaterialTheme.typography.labelLarge) }
        }
        return
    }
    var selected by remember(s.lastGroupId, s.groups) { mutableStateOf(s.groups.firstOrNull { it.id == s.lastGroupId }?.id ?: s.groups.firstOrNull()?.id) }
    var minutes by remember(s.lastSessionMinutes) { mutableIntStateOf(if (s.lastSessionMinutes in listOf(15, 25, 45, 60)) s.lastSessionMinutes else 25) }
    val group = s.groups.firstOrNull { it.id == selected }
    Box(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(bg)) {
    FocusArt(fg, Modifier.matchParentSize())
    Column(Modifier.fillMaxWidth().padding(22.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Focus", style = MaterialTheme.typography.titleMedium, color = fg.copy(alpha = 0.85f), modifier = Modifier.weight(1f))
            if (group != null && group.packages.isNotEmpty()) AppStack(group.packages, size = 26.dp, ring = bg)
        }
        Row(verticalAlignment = Alignment.Bottom) {
            // The number rolls up or down to the new length, like a counter.
            val reduce = app.stillwater.ui.components.rememberReduceMotion()
            androidx.compose.animation.AnimatedContent(
                minutes, label = "minutes",
                transitionSpec = {
                    val up = targetState > initialState
                    if (reduce) androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(90)) togetherWith androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(90))
                    else (androidx.compose.animation.slideInVertically(app.stillwater.ui.components.Springs.smooth()) { if (up) it else -it } + androidx.compose.animation.fadeIn()) togetherWith
                        (androidx.compose.animation.slideOutVertically(app.stillwater.ui.components.Springs.smooth()) { if (up) -it else it } + androidx.compose.animation.fadeOut())
                },
            ) { m -> Text("$m", style = MaterialTheme.typography.displayMedium, color = fg) }
            Text(" min", style = MaterialTheme.typography.titleLarge, color = fg.copy(alpha = 0.8f), modifier = Modifier.padding(bottom = 10.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf(15, 25, 45, 60).forEach { m -> OnColorPill("$m", minutes == m, bg, fg) { minutes = m } }
        }
        if (s.groups.isNotEmpty()) {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(s.groups, key = { it.id }) { g -> OnColorPill(g.name, selected == g.id, bg, fg) { selected = g.id } }
            }
        }
        Button(
            onClick = { if (s.groups.isEmpty()) onSetup() else vm.quickStart(minutes, selected, onSetup) { haptics.confirm(); onStarted() } },
            modifier = Modifier.fillMaxWidth().height(58.dp), shape = CircleShape,
            colors = ButtonDefaults.buttonColors(containerColor = fg, contentColor = bg),
        ) { Text(if (s.groups.isEmpty()) "Choose apps and start" else "Start", style = MaterialTheme.typography.labelLarge) }
        if (s.groups.isNotEmpty()) TextButton(onClick = onSetup, Modifier.align(Alignment.CenterHorizontally)) { Text("Custom session", color = fg) }
    }
    }
}

/** A selectable pill that sits on the brand-colour card: filled when chosen, outlined in the card's own ink when not. */
@Composable
private fun OnColorPill(text: String, selected: Boolean, bg: androidx.compose.ui.graphics.Color, fg: androidx.compose.ui.graphics.Color, onClick: () -> Unit) {
    Text(
        text, style = MaterialTheme.typography.titleSmall, color = if (selected) bg else fg,
        modifier = Modifier.clip(CircleShape).then(if (selected) Modifier.background(fg) else Modifier.border(1.dp, fg.copy(alpha = 0.5f), CircleShape))
            .clickable(role = androidx.compose.ui.semantics.Role.RadioButton, onClick = onClick).heightIn(min = 40.dp).padding(horizontal = 18.dp, vertical = 10.dp),
    )
}

@Composable
private fun IntentionRowView(row: IntentionRow, onClick: () -> Unit) {
    val i = row.intention
    val extras = LocalExtras.current
    val tint = when { row.exceeded -> MaterialTheme.colorScheme.error; row.fraction > 0.75f -> extras.warning; else -> MaterialTheme.colorScheme.primary }
    Column(Modifier.pressable(onClick = onClick)) {
        ListRow(
            title = i.appName,
            subtitle = IntentionProgress.label(i.type, i.limitValue, row.opens, row.usedMs, i.minutesPerOpen) + if (i.pauseSeconds > 0) " · ${i.pauseSeconds}s pause" else "",
            leading = { AppIcon(i.packageName, 40.dp) },
            trailing = if (row.exceeded) ({ Icon(Icons.Outlined.WarningAmber, "Limit reached", tint = MaterialTheme.colorScheme.error) }) else null,
            chevron = true,
        )
        Box(Modifier.padding(start = 70.dp, end = 16.dp, bottom = 12.dp)) { BarMeter(row.fraction, color = tint) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun IntentionSheet(
    apps: List<InstalledApp>,
    existing: AppIntention?,
    initialPkg: String? = null,
    takenPackages: Set<String>,
    onSave: (pkg: String, name: String, type: IntentionType, limit: Int, pauseSeconds: Int, minutesPerOpen: Int) -> Unit,
    onDelete: (() -> Unit)?,
    onDismiss: () -> Unit,
) {
    var pkg by remember { mutableStateOf(existing?.packageName ?: initialPkg) }
    var name by remember { mutableStateOf(existing?.appName ?: apps.firstOrNull { it.pkg == initialPkg }?.label.orEmpty()) }
    // New intentions start as timed opens: "5 opens a day, 10 minutes each", asked before every open.
    var type by remember { mutableStateOf(existing?.type ?: IntentionType.TIMED_OPENS) }
    var limit by remember { mutableFloatStateOf((existing?.limitValue ?: TimedOpens.DEFAULT_OPENS).toFloat()) }
    var minutes by remember { mutableFloatStateOf((existing?.minutesPerOpen?.takeIf { it > 0 } ?: TimedOpens.DEFAULT_MINUTES).toFloat()) }
    var pause by remember { mutableIntStateOf(existing?.pauseSeconds ?: 0) }
    var picking by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.background,
    ) {
        if (picking) {
            // The picker replaces the form inside this same sheet.
            AppPickerContent(
                apps, setOfNotNull(pkg), multi = false, title = "Choose app", exclude = takenPackages,
                onCancel = { picking = false },
                onDone = { sel -> sel.firstOrNull()?.let { p -> pkg = p; name = apps.firstOrNull { it.pkg == p }?.label ?: p }; picking = false },
            )
        } else Column(Modifier.padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SheetHeader(
                title = if (existing == null) "New intention" else "Edit intention", onCancel = onDismiss,
                actionLabel = if (existing == null) "Add" else "Save", actionEnabled = pkg != null,
                onAction = { pkg?.let { onSave(it, name, type, limit.toInt(), pause, if (type == IntentionType.TIMED_OPENS) minutes.toInt() else 0) } },
            )
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                GroupedCard {
                    ListRow(
                        title = "App", enabled = existing == null,
                        trailing = { pkg?.let { p -> Row(verticalAlignment = Alignment.CenterVertically) { AppIcon(p, 24.dp); Spacer(Modifier.width(8.dp)); Text(name, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant) } } ?: Text("Choose", color = MaterialTheme.colorScheme.primary) },
                        chevron = existing == null, onClick = { picking = true },
                    )
                }
                GroupedCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        run {
                            val opts = listOf(IntentionType.TIMED_OPENS to "Both", IntentionType.OPENS to "Opens", IntentionType.TIME to "Time")
                            PillSegments(
                                opts.size, { i -> type == opts[i].first },
                                { i -> val t = opts[i].first; if (type != t) limit = if (t == IntentionType.TIME) 30f else TimedOpens.DEFAULT_OPENS.toFloat(); type = t },
                                { i -> opts[i].second },
                            )
                        }
                        val v = limit.toInt()
                        Text(
                            when (type) {
                                IntentionType.TIME -> "${formatMinutes(v)} a day"
                                else -> "$v open${if (v == 1) "" else "s"} a day"
                            },
                            style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"),
                        )
                        Slider(
                            value = limit, onValueChange = { limit = it },
                            valueRange = if (type == IntentionType.TIME) 5f..240f else 1f..TimedOpens.OPENS_MAX.toFloat(),
                            steps = if (type == IntentionType.TIME) 46 else TimedOpens.OPENS_MAX - 2,
                            colors = noTicks(),
                        )
                        if (type == IntentionType.TIMED_OPENS) {
                            val m = minutes.toInt()
                            Text("${TimedOpens.minutesText(m)} each time", style = MaterialTheme.typography.headlineSmall.copy(fontFeatureSettings = "tnum"))
                            Slider(value = minutes, onValueChange = { minutes = it }, valueRange = 1f..TimedOpens.MINUTES_MAX.toFloat(), steps = TimedOpens.MINUTES_MAX - 2, colors = noTicks())
                        }
                    }
                }
                SectionFooter(
                    if (type == IntentionType.TIMED_OPENS) "Lull asks before each open. When the ${TimedOpens.minutesText(minutes.toInt())} ${if (minutes.toInt() == 1) "is" else "are"} up, it covers the app. Opens reset at midnight."
                    else "When you pass the limit, Lull covers the app until midnight.",
                )
                GroupedCard {
                    Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Pause before opening", style = MaterialTheme.typography.bodyLarge)
                        run {
                val opts = listOf(0 to "Off", 5 to "5 s", 10 to "10 s", 15 to "15 s")
                PillSegments(opts.size, { i -> val (sec, label) = opts[i]; pause == sec }, { i -> val (sec, label) = opts[i]; pause = sec }, { i -> val (sec, label) = opts[i]; label })
            }
                    }
                }
                SectionFooter("A short breathing screen before the app opens.")
                if (onDelete != null) GroupedCard { ListRow(title = "Delete intention", destructive = true, onClick = onDelete) }
            }
        }
    }
}

/** Sliders here snap to whole numbers shown in the headline above, so a row of tick dots adds only noise. */
@Composable
private fun noTicks() = androidx.compose.material3.SliderDefaults.colors(
    activeTickColor = androidx.compose.ui.graphics.Color.Transparent,
    inactiveTickColor = androidx.compose.ui.graphics.Color.Transparent,
)

internal fun lockLabel(until: Long): String =
    java.time.Instant.ofEpochMilli(until).atZone(java.time.ZoneId.systemDefault())
        .format(DateTimeFormatter.ofPattern("EEE d MMM, h:mm a"))

@Composable
internal fun NoticeDialog(message: String?, onDismiss: () -> Unit) {
    if (message != null) androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss, title = { Text("Locked for now") }, text = { Text(message) },
        confirmButton = { TextButton(onClick = onDismiss) { Text("OK") } },
    )
}
