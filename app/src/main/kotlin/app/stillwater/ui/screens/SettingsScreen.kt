package app.stillwater.ui.screens

import android.Manifest
import android.content.Context
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.PhotoCamera
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Alarm
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.stillwater.data.DataExporter
import app.stillwater.data.db.StillwaterDatabase
import app.stillwater.data.prefs.Settings
import app.stillwater.data.prefs.SettingsStore
import app.stillwater.system.BlockingCoordinator
import app.stillwater.system.PermissionState
import app.stillwater.system.Permissions
import app.stillwater.ui.components.GroupedCard
import app.stillwater.ui.components.ListRow
import app.stillwater.ui.components.RowDivider
import app.stillwater.ui.components.SectionFooter
import app.stillwater.ui.components.SectionHeader
import app.stillwater.ui.components.SheetHeader
import app.stillwater.ui.components.formatMinutes
import app.stillwater.ui.components.rememberHaptics
import app.stillwater.ui.theme.LocalExtras
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val db: StillwaterDatabase,
    private val settings: SettingsStore,
    private val coordinator: BlockingCoordinator,
    private val exporter: DataExporter,
    private val appLock: app.stillwater.system.AppLock,
    @ApplicationContext private val context: Context,
) : ViewModel() {
    /** Called only after a successful BiometricPrompt, so turning the lock on or off always proves it's the owner. */
    fun setAppLock(on: Boolean) { viewModelScope.launch { settings.setAppLock(on); appLock.markUnlocked() } }
    fun setAllowCamera(on: Boolean) { viewModelScope.launch { settings.setAllowCamera(on) } }
    fun setGoal(min: Int) { viewModelScope.launch { settings.setDailyGoal(min) } }
    fun lockFor(days: Int) { viewModelScope.launch { settings.extendLock(System.currentTimeMillis(), days * app.stillwater.domain.CommitmentLock.DAY_MS) } }
    fun saveIdeas(text: String) { viewModelScope.launch { settings.setReplacements(text.lines()) } }

    /** Writes the JSON export to the file the user picked. */
    fun export(uri: Uri, onDone: (Boolean) -> Unit) {
        viewModelScope.launch {
            val ok = runCatching {
                val json = exporter.buildJson()
                withContext(Dispatchers.IO) { context.contentResolver.openOutputStream(uri)?.use { it.write(json.toByteArray()) } ?: error("no stream") }
            }.isSuccess
            onDone(ok)
        }
    }

    /** Deletes every local record and returns the app to first-run state. */
    fun resetAll(done: () -> Unit) {
        viewModelScope.launch {
            // The button is disabled while the commitment lock is on; this keeps the rule true if anything else calls it.
            if (app.stillwater.domain.CommitmentLock.isLocked(settings.current().lockUntil, System.currentTimeMillis())) return@launch
            withContext(Dispatchers.IO) { db.clearAllTables() }
            settings.clearAll()
            coordinator.refresh()
            done()
        }
    }
}


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsScreen(
    settings: Settings,
    permissions: PermissionState,
    helper: Permissions,
    onBack: () -> Unit,
    onNotifications: (Boolean) -> Unit,
    onFollowSystem: (Boolean) -> Unit,
    onRefreshPermissions: () -> Unit,
    onPrivacy: () -> Unit,
    onBackgroundHelp: () -> Unit,
    onGroups: () -> Unit,
    vm: SettingsViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    val haptics = rememberHaptics()
    val extras = LocalExtras.current
    var confirmReset by remember { mutableStateOf(false) }
    var lockSheet by remember { mutableStateOf(false) }
    var confirmLockDays by remember { mutableStateOf<Int?>(null) }
    var ideasSheet by remember { mutableStateOf(false) }
    var exportMsg by remember { mutableStateOf<String?>(null) }
    var lockMsg by remember { mutableStateOf<String?>(null) }
    /** With App lock on, sensitive actions ask for the phone's biometrics or screen lock again. */
    fun withAuth(title: String, action: () -> Unit) {
        if (!settings.appLock) return action()
        app.stillwater.system.AppLock.authenticate(context, title, null) { ok, err -> if (ok) action() else if (err != null) lockMsg = err }
    }
    val locked = settings.lockUntil > System.currentTimeMillis()
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { onRefreshPermissions() }
    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
        if (uri != null) vm.export(uri) { ok -> exportMsg = if (ok) "Exported." else "Export failed." }
    }

    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
        }
        Text("Settings", style = MaterialTheme.typography.displayLarge, modifier = Modifier.padding(start = 20.dp, bottom = 4.dp))
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 32.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SectionHeader("Permissions")
            GroupedCard {
                PermissionRow("Usage access", permissions.usageAccess, required = true, icon = Icons.Rounded.BarChart, tint = LocalExtras.current.palette.sky) { helper.open(helper.usageAccessIntent()) }
                RowDivider(startInset = 66.dp)
                PermissionRow("Display over other apps", permissions.overlay, required = true, icon = Icons.Rounded.Layers, tint = LocalExtras.current.palette.lilac) { helper.open(helper.overlayIntent()) }
                RowDivider(startInset = 66.dp)
                PermissionRow("Notifications", permissions.notifications, icon = Icons.Rounded.Notifications, tint = LocalExtras.current.palette.peach) {
                    if (Build.VERSION.SDK_INT >= 33) notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) else helper.open(helper.notificationSettingsIntent())
                }
                RowDivider(startInset = 66.dp)
                PermissionRow("Exact alarms", permissions.exactAlarms, icon = Icons.Rounded.Alarm, tint = LocalExtras.current.palette.sun) { helper.open(helper.exactAlarmIntent()) }
                RowDivider(startInset = 66.dp)
                PermissionRow("Unrestricted battery", permissions.batteryUnrestricted, icon = Icons.Rounded.BatteryChargingFull, tint = LocalExtras.current.palette.sky) { helper.open(helper.batteryIntent()) }
            }
            SectionFooter("Usage access and display over other apps are required for blocking. The others make it more reliable.")

            SectionHeader("Focus")
            GroupedCard {
                StepperRow(
                    icon = Icons.Rounded.Flag, tint = LocalExtras.current.palette.sun,
                    title = "Daily screen-time goal", value = if (settings.dailyGoalMinutes == 0) "None" else formatMinutes(settings.dailyGoalMinutes),
                    onMinus = { vm.setGoal((settings.dailyGoalMinutes - 15).coerceAtLeast(0)) }, minusEnabled = settings.dailyGoalMinutes > 0,
                    onPlus = { vm.setGoal(if (settings.dailyGoalMinutes == 0) 180 else (settings.dailyGoalMinutes + 15).coerceAtMost(600)) }, plusEnabled = settings.dailyGoalMinutes < 600,
                )
                RowDivider(startInset = 66.dp)
                ListRow(
                    "Commitment lock", leading = { Tile(Icons.Rounded.Lock, LocalExtras.current.palette.lilac) },
                    trailing = { Text(if (locked) "Until ${lockLabel(settings.lockUntil)}" else "Off", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyMedium) },
                    chevron = true, onClick = { lockSheet = true },
                )
                RowDivider(startInset = 66.dp)
                ListRow("Focus groups", leading = { Tile(Icons.Rounded.Apps, LocalExtras.current.palette.peach) }, chevron = true, onClick = onGroups)
                RowDivider(startInset = 66.dp)
                ListRow("Always allow Camera", leading = { Tile(Icons.Rounded.PhotoCamera, LocalExtras.current.palette.sky) }, subtitle = "Lets you take a photo or scan a code during a session.", trailing = { Switch(settings.allowCamera, { vm.setAllowCamera(it) }) })
                RowDivider(startInset = 66.dp)
                ListRow(
                    "Instead of scrolling", leading = { Tile(Icons.Rounded.Lightbulb, LocalExtras.current.palette.sun) },
                    trailing = { Text(if (settings.replacements.isEmpty()) "None" else "${settings.replacements.size}", color = MaterialTheme.colorScheme.onSurfaceVariant) },
                    chevron = true, onClick = { ideasSheet = true },
                )
            }
            SectionFooter("The goal never blocks anything. Ideas appear on the shield when an app is blocked.")

            SectionHeader("Privacy")
            GroupedCard {
                ListRow(
                    "App lock", leading = { Tile(Icons.Rounded.Fingerprint, LocalExtras.current.palette.peach) },
                    subtitle = "Ask for your fingerprint, face or screen lock to open Lull, export or delete data. Hides Lull in Recents and screenshots.",
                    trailing = {
                        Switch(settings.appLock, { on ->
                            if (on && !app.stillwater.system.AppLock.canAuthenticate(context)) {
                                lockMsg = "Set up a screen lock in Android settings first."
                            } else {
                                app.stillwater.system.AppLock.authenticate(context, if (on) "Turn on App lock" else "Turn off App lock", null) { ok, err ->
                                    if (ok) { vm.setAppLock(on); lockMsg = null; haptics.confirm() } else if (err != null) lockMsg = err
                                }
                            }
                        })
                    },
                )
            }
            SectionFooter(lockMsg ?: "Lull locks again after you leave it for a minute. Your data stays on this phone either way.")

            SectionHeader("Appearance")
            GroupedCard {
                ListRow("Dark mode with the system", leading = { Tile(Icons.Rounded.DarkMode, LocalExtras.current.palette.lilac) }, trailing = { Switch(settings.followSystem, onFollowSystem) })
            }
            SectionFooter("Lull is light by default. Turn this on to switch to dark whenever your phone does.")

            SectionHeader("Notifications")
            GroupedCard {
                ListRow("Session and schedule alerts", leading = { Tile(Icons.Rounded.Notifications, LocalExtras.current.palette.peach) }, trailing = { Switch(settings.notificationsEnabled, onNotifications) })
            }
            SectionFooter("Android requires a status notification while blocking is on. It stays quiet.")

            SectionHeader("Data")
            GroupedCard {
                ListRow("Export data", leading = { Tile(Icons.Rounded.Download, LocalExtras.current.palette.sky) }, subtitle = "A JSON file of your limits, sessions and screen time. It isn't encrypted, so keep it somewhere private.", chevron = true, onClick = { withAuth("Export your data") { exportLauncher.launch("lull-export.json") } })
                RowDivider(startInset = 66.dp)
                ListRow("Delete all data", leading = { Tile(Icons.Rounded.DeleteOutline, app.stillwater.ui.theme.Tint(MaterialTheme.colorScheme.errorContainer, MaterialTheme.colorScheme.error)) }, destructive = true, enabled = !locked, onClick = { confirmReset = true })
            }
            if (locked) SectionFooter("Deleting data is unavailable while the commitment lock is on.")
            exportMsg?.let { SectionFooter(it) }

            SectionHeader("Help")
            GroupedCard {
                ListRow("Blocking stopped working", leading = { Tile(Icons.Rounded.Build, LocalExtras.current.palette.peach) }, subtitle = "Steps for Xiaomi, OPPO, Huawei, Samsung and others", chevron = true, onClick = onBackgroundHelp)
                RowDivider(startInset = 66.dp)
                ListRow("Privacy", leading = { Tile(Icons.Rounded.Shield, LocalExtras.current.palette.sky) }, chevron = true, onClick = onPrivacy)
                RowDivider(startInset = 66.dp)
                ListRow("Version", leading = { Tile(Icons.Rounded.Info, LocalExtras.current.palette.lilac) }, trailing = { Text(app.stillwater.BuildConfig.VERSION_NAME, color = MaterialTheme.colorScheme.onSurfaceVariant) })
            }
            SectionFooter("Lull is free, with no ads, accounts or tracking.")
        }
    }

    if (lockSheet) ModalBottomSheet(onDismissRequest = { lockSheet = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.background) {
        Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            SheetHeader("Commitment lock", onCancel = { lockSheet = false }, actionLabel = null, cancelLabel = "Close")
            Text(
                if (locked) "On until ${lockLabel(settings.lockUntil)}. You can add more time, never less." else "While the lock is on you can tighten limits and add rules, but not loosen, switch off or delete them.",
                Modifier.padding(horizontal = 4.dp), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            GroupedCard {
                listOf(1, 3, 7).forEachIndexed { i, d ->
                    ListRow(if (locked) "Add $d day${if (d > 1) "s" else ""}" else "Lock for $d day${if (d > 1) "s" else ""}", onClick = { confirmLockDays = d })
                    if (i < 2) RowDivider()
                }
            }
        }
    }
    if (ideasSheet) {
        var ideas by remember { mutableStateOf(settings.replacements.joinToString("\n")) }
        ModalBottomSheet(onDismissRequest = { ideasSheet = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = MaterialTheme.colorScheme.background) {
            Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SheetHeader("Instead of scrolling", onCancel = { ideasSheet = false }, actionLabel = "Save", onAction = { vm.saveIdeas(ideas); ideasSheet = false })
                GroupedCard {
                    TextField(
                        ideas, { ideas = it }, minLines = 5, modifier = Modifier.fillMaxWidth(),
                        placeholder = { Text("Walk around the block\nRead ten pages\nCall a friend") },
                        colors = TextFieldDefaults.colors(focusedContainerColor = Color.Transparent, unfocusedContainerColor = Color.Transparent, focusedIndicatorColor = Color.Transparent, unfocusedIndicatorColor = Color.Transparent),
                    )
                }
                SectionFooter("One idea per line, up to five. One is shown on the shield. Deciding in advance what fills the time makes a break easier to keep.")
            }
        }
    }
    confirmLockDays?.let { d ->
        AlertDialog(
            onDismissRequest = { confirmLockDays = null },
            title = { Text("Lock for $d day${if (d > 1) "s" else ""}?") },
            text = { Text("Until then you can't loosen, switch off or delete intentions and schedules. You can still tighten them and end a normal session. The lock can't be shortened.") },
            confirmButton = { TextButton(onClick = { vm.lockFor(d); haptics.confirm(); confirmLockDays = null; lockSheet = false }) { Text("Lock") } },
            dismissButton = { TextButton(onClick = { confirmLockDays = null }) { Text("Cancel") } },
        )
    }
    if (confirmReset) AlertDialog(
        onDismissRequest = { confirmReset = false },
        title = { Text("Delete all data?") },
        text = { Text("Intentions, sessions, schedules, focus groups and progress are erased and setup starts over. This can't be undone.") },
        confirmButton = { TextButton(onClick = { confirmReset = false; withAuth("Delete all data") { vm.resetAll(onBack) } }) { Text("Delete", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
    )
}

/** Status is shown with an icon and a word, not colour alone. */
@Composable
private fun PermissionRow(title: String, granted: Boolean, required: Boolean = false, icon: androidx.compose.ui.graphics.vector.ImageVector, tint: app.stillwater.ui.theme.Tint, onFix: () -> Unit) {
    val extras = LocalExtras.current
    ListRow(
        title = title, leading = { Tile(icon, tint) }, onClick = if (granted) null else onFix, chevron = !granted,
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (granted) { Icon(Icons.Filled.CheckCircle, null, tint = extras.success); Text("On", color = extras.success, style = MaterialTheme.typography.bodyMedium) }
                else { Icon(Icons.Filled.Warning, null, tint = if (required) MaterialTheme.colorScheme.error else extras.warning); Text(if (required) "Required" else "Off", color = if (required) MaterialTheme.colorScheme.error else extras.warning, style = MaterialTheme.typography.bodyMedium) }
            }
        },
    )
}

/** A value with minus and plus buttons, the iOS stepper idea with 48 dp targets. */
@Composable
private fun StepperRow(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: app.stillwater.ui.theme.Tint, title: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit, minusEnabled: Boolean, plusEnabled: Boolean) {
    Row(Modifier.fillMaxWidth().padding(start = 18.dp, end = 8.dp, top = 4.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Tile(icon, tint)
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            Text(value, style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        IconButton(onClick = onMinus, enabled = minusEnabled) { Icon(Icons.Outlined.Remove, "Decrease $title") }
        IconButton(onClick = onPlus, enabled = plusEnabled) { Icon(Icons.Outlined.Add, "Increase $title") }
    }
}

@Composable
fun PrivacyScreen(onBack: () -> Unit) {
    InfoScreen("Privacy", onBack, listOf(
        "No internet access" to "Lull doesn't request the internet permission, so it can't send anything off this phone.",
        "What is stored" to "Intentions, sessions, schedules, focus groups and progress, in a private database other apps can't read. Android backup is off for it.",
        "What is read" to "Usage access tells Lull which app is in front and for how long. Screen time is calculated from that when you open the screen and isn't copied into storage.",
        "What is not here" to "No accounts, ads, analytics, tracking or purchases.",
        "Control" to "Export your data or delete it all from Settings. Uninstalling also removes it.",
    ))
}

@Composable
fun BackgroundHelpScreen(onBack: () -> Unit) {
    InfoScreen("Blocking stopped working", onBack, listOf(
        "Any Android phone" to "Settings > Apps > Lull > Battery > Unrestricted. In Lull's settings, make sure every permission shows On.",
        "Xiaomi, Redmi and POCO" to "Settings > Apps > Manage apps > Lull: turn on Autostart and set Battery saver to No restrictions. In Recents, long-press Lull and lock it.",
        "OPPO, OnePlus and realme" to "Settings > Battery > App battery management > Lull: allow Auto-launch and Run in background. Lock the app in Recents.",
        "Huawei and Honor" to "Settings > Apps > App launch > Lull: turn off Manage automatically, then allow Auto-launch, Secondary launch and Run in background.",
        "Samsung" to "Settings > Battery > Background usage limits: remove Lull from Sleeping apps and Deep sleeping apps.",
    ))
}

@Composable
private fun InfoScreen(title: String, onBack: () -> Unit, items: List<Pair<String, String>>) {
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, "Back") }
            Text(title, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f).padding(end = 48.dp), textAlign = androidx.compose.ui.text.style.TextAlign.Center)
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp)) {
            GroupedCard {
                items.forEachIndexed { i, (t, b) ->
                    ListRow(title = t, subtitle = b)
                    if (i < items.lastIndex) RowDivider()
                }
            }
        }
    }
}

/** A small tinted square-ish tile for a settings row. */
@Composable
private fun Tile(icon: androidx.compose.ui.graphics.vector.ImageVector, tint: app.stillwater.ui.theme.Tint) {
    androidx.compose.foundation.layout.Box(
        Modifier.size(34.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp)).background(tint.container),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, null, tint = tint.content, modifier = Modifier.size(19.dp)) }
}
