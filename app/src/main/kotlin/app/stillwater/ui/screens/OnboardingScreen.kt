package app.stillwater.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Block
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Layers
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.QueryStats
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.stillwater.data.repo.IntentionRepository
import app.stillwater.data.usage.InstalledApp
import app.stillwater.domain.IntentionType
import app.stillwater.system.PermissionState
import app.stillwater.system.Permissions
import app.stillwater.ui.components.AppIcon
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.ui.unit.sp
import app.stillwater.ui.components.GroupedCard
import app.stillwater.ui.components.IconTile
import app.stillwater.ui.components.ListRow
import app.stillwater.ui.components.PrimaryButton
import app.stillwater.ui.components.RowDivider
import app.stillwater.ui.components.SecondaryButton
import app.stillwater.ui.components.SectionFooter
import app.stillwater.ui.components.formatMinutes
import app.stillwater.ui.components.rememberReduceMotion
import app.stillwater.ui.theme.ContinuousShape
import app.stillwater.ui.theme.LocalExtras
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.launch

@HiltViewModel
class OnboardingViewModel @Inject constructor(private val intentions: IntentionRepository) : ViewModel() {
    fun createIntentions(apps: List<InstalledApp>, minutes: Int, done: () -> Unit) {
        viewModelScope.launch {
            apps.forEach { intentions.add(it.pkg, it.label, IntentionType.TIME, minutes) }
            done()
        }
    }
}

private enum class Step { WELCOME, USAGE, SHIELD, APPS }

/**
 * Four short steps. Only what the app cannot work without is asked for here, each with a plain reason.
 * Notifications, goals and profile details are offered later, in context or in Settings.
 */
@Composable
fun OnboardingScreen(
    permissions: PermissionState,
    apps: List<InstalledApp>,
    permissionHelper: Permissions,
    onFinish: () -> Unit,
    vm: OnboardingViewModel = hiltViewModel(),
) {
    val context = LocalContext.current
    var index by remember { mutableIntStateOf(0) }
    var chosen by remember { mutableStateOf(setOf<String>()) }
    var minutes by remember { mutableIntStateOf(30) }
    var picking by remember { mutableStateOf(false) }
    val step = Step.entries[index]
    val reduce = rememberReduceMotion()

    // Move on by itself when the person comes back from Settings with the permission granted.
    LaunchedEffect(permissions, step) {
        if (step == Step.USAGE && permissions.usageAccess) index++
        if (step == Step.SHIELD && permissions.overlay) index++
    }
    fun finish() = vm.createIntentions(apps.filter { it.pkg in chosen }, minutes, onFinish)

    Box(Modifier.fillMaxSize()) {
    val cover = step == Step.WELCOME
    val paper = MaterialTheme.colorScheme.background
    val brand = MaterialTheme.colorScheme.primary
    val onBrand = MaterialTheme.colorScheme.onPrimary
    val ground by androidx.compose.animation.animateColorAsState(if (cover) brand else paper, tween(400), label = "ground")
    Box(Modifier.fillMaxSize().background(ground))
    if (cover) app.stillwater.ui.components.FocusArt(onBrand, Modifier.fillMaxSize(), rise = true)
    Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 16.dp)) {
        Row(Modifier.fillMaxWidth().padding(top = 8.dp).semantics { contentDescription = "Step ${index + 1} of ${Step.entries.size}" }, horizontalArrangement = Arrangement.Center) {
            Step.entries.forEachIndexed { i, _ ->
                Box(Modifier.padding(horizontal = 4.dp).size(7.dp).clip(CircleShape).background(if (i == index) (if (cover) onBrand else brand) else (if (cover) onBrand.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant)))
            }
        }
        AnimatedContent(
            step, Modifier.weight(1f), label = "step",
            transitionSpec = { fadeIn(tween(if (reduce) 100 else 220)) togetherWith fadeOut(tween(if (reduce) 100 else 140)) },
        ) { s ->
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(top = 32.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                when (s) {
                    Step.WELCOME -> {
                        Spacer(Modifier.height(72.dp))
                        Text("Lull", Modifier.fillMaxWidth(), style = MaterialTheme.typography.displayMedium.copy(fontSize = 96.sp, lineHeight = 96.sp, letterSpacing = (-4).sp), color = onBrand)
                        Text("Take your time back from the apps that take it.", Modifier.fillMaxWidth(), style = MaterialTheme.typography.headlineSmall, color = onBrand.copy(alpha = 0.9f))
                        Text("Free. No account, no ads, no internet.", Modifier.fillMaxWidth().padding(top = 4.dp), style = MaterialTheme.typography.bodyLarge, color = onBrand.copy(alpha = 0.75f))
                    }
                    Step.USAGE -> Permission(
                        Icons.Outlined.BarChart, "Allow usage access",
                        "Lull needs this to know which app is open and for how long. It's read on this phone and never leaves it.",
                        "In the next screen, choose Lull and turn on Permit usage access, then go back.", permissions.usageAccess,
                    )
                    Step.SHIELD -> Permission(
                        Icons.Outlined.Layers, "Allow display over other apps",
                        "This lets Lull put its own screen in front of an app you've blocked. It doesn't draw over anything else.",
                        "In the next screen, turn on Allow display over other apps, then go back.", permissions.overlay,
                    )
                    Step.APPS -> {
                        Text("Choose apps to limit", style = MaterialTheme.typography.headlineMedium)
                        Text("Pick the apps that take more time than you'd like. You can change this at any time, or skip it.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        GroupedCard {
                            ListRow(
                                "Apps", chevron = true, onClick = { picking = true },
                                trailing = {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                                        chosen.take(3).forEach { AppIcon(it, 24.dp) }
                                        Spacer(Modifier.width(10.dp))
                                        Text(if (chosen.isEmpty()) "None" else "${chosen.size}", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                                    }
                                },
                            )
                            if (chosen.isNotEmpty()) {
                                RowDivider()
                                Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f)) {
                                        Text("Daily limit each", style = MaterialTheme.typography.bodyLarge)
                                        Text(formatMinutes(minutes), style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"), color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { minutes = (minutes - 15).coerceAtLeast(15) }, enabled = minutes > 15) { Icon(Icons.Outlined.Remove, "Decrease limit") }
                                    IconButton(onClick = { minutes = (minutes + 15).coerceAtMost(240) }, enabled = minutes < 240) { Icon(Icons.Outlined.Add, "Increase limit") }
                                }
                            }
                        }
                        SectionFooter("Past the limit, the app is covered until midnight.")
                    }
                }
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            when (step) {
                Step.WELCOME -> androidx.compose.material3.Button(
                    onClick = { index++ }, modifier = Modifier.fillMaxWidth().height(58.dp), shape = CircleShape,
                    colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = onBrand, contentColor = brand),
                ) { Text("Get started", style = MaterialTheme.typography.labelLarge) }
                Step.USAGE -> {
                    PrimaryButton("Open Settings", { permissionHelper.open(permissionHelper.usageAccessIntent()) })
                    TextButton(onClick = { index++ }, Modifier.align(Alignment.CenterHorizontally)) { Text("Not now") }
                }
                Step.SHIELD -> {
                    PrimaryButton("Open Settings", { permissionHelper.open(permissionHelper.overlayIntent()) })
                    TextButton(onClick = { index++ }, Modifier.align(Alignment.CenterHorizontally)) { Text("Not now") }
                }
                Step.APPS -> {
                    if (chosen.isEmpty()) { PrimaryButton("Skip for now", ::finish) } else PrimaryButton("Done", ::finish)
                }
            }
        }
    }
    }
    if (picking) AppPickerSheet(apps = apps, initial = chosen, multi = true, title = "Choose apps", onDone = { chosen = it; picking = false }, onDismiss = { picking = false })
}

@Composable
private fun Feature(icon: ImageVector, title: String, body: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.Top) {
        IconTile(icon)
        Spacer(Modifier.width(14.dp))
        Column {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Permission(icon: ImageVector, title: String, why: String, how: String, granted: Boolean) {
    IconTile(icon, Modifier.size(56.dp))
    Text(title, style = MaterialTheme.typography.headlineMedium)
    Text(why, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    if (granted) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Outlined.CheckCircle, null, tint = LocalExtras.current.success)
        Text("Allowed", style = MaterialTheme.typography.titleMedium, color = LocalExtras.current.success)
    } else Text(how, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
