package app.stillwater.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.clickable
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import app.stillwater.ui.components.PillSegments
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.stillwater.data.repo.StartResult
import app.stillwater.data.usage.InstalledApp
import app.stillwater.domain.BlockMode
import app.stillwater.domain.SessionState
import app.stillwater.ui.components.AppIcon
import app.stillwater.ui.components.EmptyState
import app.stillwater.ui.components.Glyphs
import app.stillwater.ui.components.GroupedCard
import app.stillwater.ui.components.HoldToEndButton
import app.stillwater.ui.components.ListRow
import app.stillwater.ui.components.PrimaryButton
import app.stillwater.ui.components.RingMeter
import app.stillwater.ui.components.RowDivider
import app.stillwater.ui.components.SecondaryButton
import app.stillwater.ui.components.SectionFooter
import app.stillwater.ui.components.SectionHeader
import app.stillwater.ui.components.SheetHeader
import app.stillwater.ui.components.formatClock
import app.stillwater.ui.components.formatMinutes
import app.stillwater.ui.components.rememberHaptics
import app.stillwater.ui.theme.ContinuousShape
import app.stillwater.ui.theme.LocalExtras
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SessionSetupScreen(apps: List<InstalledApp>, onBack: () -> Unit, onStarted: () -> Unit, vm: SessionViewModel = hiltViewModel()) {
    var name by remember { mutableStateOf("") }
    var minutes by remember { mutableStateOf(25) }
    var mode by remember { mutableStateOf(BlockMode.BLOCK_LIST) }
    var packages by remember { mutableStateOf(setOf<String>()) }
    var beast by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    var confirmBeast by remember { mutableStateOf(false) }
    var groupId by remember { mutableStateOf("") }
    val groups by vm.groups.collectAsStateWithLifecycle()
    val haptics = rememberHaptics()

    fun start() = vm.start(name, minutes, beast, mode, packages.toList(), groupId) {
        when (it) {
            is StartResult.Started -> { haptics.confirm(); onStarted() }
            StartResult.AlreadyActive -> error = "A session is already running."
            StartResult.InvalidDuration -> error = "Choose between 1 minute and 24 hours."
            StartResult.NothingSelected -> error = "Choose at least one app to block."
        }
    }

    Column(Modifier.fillMaxSize()) {
        SheetHeader("New session", onCancel = onBack, actionLabel = null)
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (groups.isNotEmpty()) {
                SectionHeader("From a group")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.padding(horizontal = 4.dp)) {
                    groups.forEach { g ->
                        FilterChip(
                            groupId == g.id, { groupId = g.id; packages = g.packages.toSet(); mode = BlockMode.BLOCK_LIST; if (name.isBlank()) name = g.name },
                            label = { Text(g.name) }, shape = ContinuousShape(10.dp),
                            leadingIcon = { Icon(Glyphs.of(g.emoji), null, Modifier.size(FilterChipDefaults.IconSize)) },
                            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = MaterialTheme.colorScheme.primaryContainer, selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer, selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer),
                        )
                    }
                }
            }
            GroupedCard {
                TextField(
                    name, { name = it.take(app.stillwater.domain.InputLimits.NAME_MAX) }, singleLine = true, placeholder = { Text("Name (optional)") }, modifier = Modifier.fillMaxWidth(),
                    colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent, focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
                )
            }

            SectionHeader("Duration")
            GroupedCard {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(formatMinutes(minutes), style = MaterialTheme.typography.headlineMedium.copy(fontFeatureSettings = "tnum"), modifier = Modifier.weight(1f))
                        IconButton(onClick = { minutes = (minutes - 5).coerceAtLeast(5) }, enabled = minutes > 5) { Icon(Icons.Outlined.Remove, "Shorter by 5 minutes") }
                        IconButton(onClick = { minutes = (minutes + 5).coerceAtMost(24 * 60) }) { Icon(Icons.Outlined.Add, "Longer by 5 minutes") }
                    }
                    run {
                val options = listOf(15, 25, 45, 60, 90)
                PillSegments(options.size, { i -> val m = options[i]; minutes == m }, { i -> val m = options[i]; minutes = m }, { i -> val m = options[i]; "$m" })
            }
                }
            }
            SectionFooter("Minutes. Use the buttons for any length.")

            SectionHeader("Blocking")
            run {
                val opts = listOf(BlockMode.BLOCK_LIST to "Block these", BlockMode.ALLOW_LIST to "Allow only these")
                PillSegments(opts.size, { i -> val (m, label) = opts[i]; mode == m }, { i -> val (m, label) = opts[i]; mode = m }, { i -> val (m, label) = opts[i]; label })
            }
            GroupedCard {
                ListRow(
                    "Apps", chevron = true, onClick = { picking = true },
                    trailing = {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                            packages.take(3).forEach { AppIcon(it, 24.dp) }
                            Spacer(Modifier.width(10.dp))
                            Text(if (packages.isEmpty()) "None" else "${packages.size}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                        }
                    },
                )
            }
            SectionFooter(if (mode == BlockMode.BLOCK_LIST) "Only these apps are blocked." else "Everything except these apps is blocked. Phone, Settings and your launcher always work.")

            GroupedCard { ListRow("Beast Mode", subtitle = "No ending early. One emergency exit a week.", trailing = { Switch(beast, { beast = it }) }) }
            error?.let { Text(it, Modifier.padding(horizontal = 20.dp), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            Spacer(Modifier.height(8.dp))
        }
        Column(Modifier.navigationBarsPadding().padding(horizontal = 16.dp, vertical = 12.dp)) {
            PrimaryButton("Start session", { error = null; if (beast) confirmBeast = true else start() })
        }
    }

    if (picking) AppPickerSheet(
        apps = apps, initial = packages, multi = true, title = if (mode == BlockMode.BLOCK_LIST) "Apps to block" else "Apps to allow",
        onDone = { packages = it; picking = false }, onDismiss = { picking = false },
    )
    if (confirmBeast) AlertDialog(
        onDismissRequest = { confirmBeast = false },
        title = { Text("Start in Beast Mode?") },
        text = { Text("You won't be able to end this ${formatMinutes(minutes)} session early, except with your weekly emergency exit. Phone and Settings still work.") },
        confirmButton = { TextButton(onClick = { confirmBeast = false; start() }) { Text("Start") } },
        dismissButton = { TextButton(onClick = { confirmBeast = false }) { Text("Cancel") } },
    )
}

@Composable
fun ActiveSessionScreen(onBack: () -> Unit, onNew: () -> Unit, vm: SessionViewModel = hiltViewModel()) {
    val session by vm.active.collectAsStateWithLifecycle()
    val history by vm.history.collectAsStateWithLifecycle()
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var confirmEmergency by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    val emergencyAvailable by vm.emergencyAvailable.collectAsStateWithLifecycle()
    val haptics = rememberHaptics()
    val extras = LocalExtras.current

    LaunchedEffect(session?.id) {
        // Keeps ticking for as long as the screen is open. If the time is up it asks for the session to be settled, but it
        // never stops: when the phone's date is changed by hand the deadline is moved a moment later, and the timer must follow.
        var lastSettle = 0L
        while (true) {
            now = System.currentTimeMillis()
            val s = session
            if (s != null && now >= s.goalAt && now - lastSettle > 2_000) { lastSettle = now; vm.settle() }
            delay(500)
        }
    }

    Column(Modifier.fillMaxSize()) {
        SheetHeader("Focus", onCancel = onBack, actionLabel = null, cancelLabel = "Back")
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            val s = session
            if (s == null) {
                EmptyState(Icons.Outlined.Timer, "No session running", "Start one to block distracting apps for a set time.") { SecondaryButton("Start a session", onNew, Modifier.width(220.dp)) }
            } else {
                val total = s.goalAt - s.startedAt
                val left = (s.goalAt - now).coerceAtLeast(0)
                val bg = MaterialTheme.colorScheme.primary
                val fg = MaterialTheme.colorScheme.onPrimary
                androidx.compose.foundation.layout.Box(Modifier.fillMaxWidth().clip(MaterialTheme.shapes.large).background(bg)) {
                    app.stillwater.ui.components.FocusArt(fg, Modifier.matchParentSize())
                    Column(Modifier.fillMaxWidth().padding(vertical = 28.dp, horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(18.dp)) {
                        if (s.packages.isNotEmpty()) app.stillwater.ui.components.AppStack(s.packages, size = 28.dp, ring = bg)
                        RingMeter(
                            1f - left.toFloat() / total, Modifier.size(250.dp).semantics { contentDescription = "${formatClock(left / 1000)} remaining" },
                            stroke = 12.dp, color = fg, track = fg.copy(alpha = 0.18f),
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(formatClock(left / 1000), style = MaterialTheme.typography.displayMedium.copy(fontFeatureSettings = "tnum"), color = fg)
                                Text(s.name, style = MaterialTheme.typography.bodyLarge, color = fg.copy(alpha = 0.8f), maxLines = 1)
                            }
                        }
                        Text(
                            "${s.packages.size} app${if (s.packages.size == 1) "" else "s"} ${if (s.mode == BlockMode.BLOCK_LIST) "blocked" else "allowed, all others blocked"} · ${s.blockedCount} attempt${if (s.blockedCount == 1) "" else "s"} stopped",
                            style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center, color = fg.copy(alpha = 0.85f),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            listOf(5, 15, 30).forEach { m ->
                                Text(
                                    "+$m min", style = MaterialTheme.typography.titleSmall, color = fg,
                                    modifier = Modifier.clip(androidx.compose.foundation.shape.CircleShape).border(1.dp, fg.copy(alpha = 0.5f), androidx.compose.foundation.shape.CircleShape)
                                        .clickable { vm.extend(m) { ok -> if (ok) haptics.confirm() else haptics.reject(); message = if (ok) null else "Can't extend this session." } }
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                )
                            }
                        }
                    }
                }
                if (s.beastMode) {
                    app.stillwater.ui.components.Pill("Beast Mode · can't be ended early", extras.warningContainer, extras.onWarningContainer)
                    TextButton(onClick = { confirmEmergency = true }, enabled = emergencyAvailable, colors = androidx.compose.material3.ButtonDefaults.textButtonColors(disabledContentColor = LocalExtras.current.label3)) { Text(if (emergencyAvailable) "Use emergency exit" else "Emergency exit used this week") }
                } else {
                    HoldToEndButton("Hold to end session", Modifier.fillMaxWidth()) {
                        vm.giveUp { ok -> haptics.confirm(); if (!ok) message = "This session can't be ended." }
                    }
                }
                message?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodyMedium) }
            }
            if (history.isNotEmpty()) {
                Column(Modifier.fillMaxWidth()) {
                    SectionHeader("Recent")
                    Spacer(Modifier.height(8.dp))
                    GroupedCard {
                        history.forEachIndexed { i, h ->
                            ListRow(
                                title = h.name,
                                subtitle = "${formatMinutes(h.durationMin)}${if (h.beastMode) " · Beast Mode" else ""}",
                                trailing = {
                                    if (h.state == SessionState.COMPLETED) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Icon(Icons.Outlined.CheckCircle, null, tint = extras.success); Text("Completed", color = extras.success, style = MaterialTheme.typography.bodyMedium)
                                    } else Text("Ended early", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium)
                                },
                            )
                            if (i < history.lastIndex) RowDivider()
                        }
                    }
                }
            }
        }
    }
    if (confirmEmergency) AlertDialog(
        onDismissRequest = { confirmEmergency = false },
        title = { Text("Use your emergency exit?") },
        text = { Text("This ends the session now. You get one emergency exit a week, so it stays available when you really need it.") },
        confirmButton = { TextButton(onClick = { confirmEmergency = false; vm.emergencyExit { ok -> if (!ok) message = "The emergency exit isn't available." } }) { Text("End session", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirmEmergency = false }) { Text("Keep going") } },
    )
}
