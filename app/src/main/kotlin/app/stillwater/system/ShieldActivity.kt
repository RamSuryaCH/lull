package app.stillwater.system

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lightbulb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.stillwater.MainActivity
import app.stillwater.data.prefs.Settings
import app.stillwater.data.prefs.SettingsStore
import app.stillwater.data.repo.IntentionRepository
import app.stillwater.data.repo.SessionRepository
import androidx.lifecycle.lifecycleScope
import app.stillwater.data.usage.InstalledApps
import app.stillwater.domain.PauseGate
import app.stillwater.domain.ShieldType
import app.stillwater.ui.components.AppIcon
import app.stillwater.ui.components.LocalInstalledApps
import app.stillwater.ui.components.PrimaryButton
import app.stillwater.ui.components.SecondaryButton
import app.stillwater.ui.components.formatClock
import app.stillwater.ui.components.rememberReduceMotion
import app.stillwater.ui.theme.LocalExtras
import app.stillwater.ui.theme.StillwaterTheme
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Full-screen shield in front of a blocked app, or the short pause before a limited one opens. */
@AndroidEntryPoint
class ShieldActivity : ComponentActivity() {
    @Inject lateinit var installed: InstalledApps
    @Inject lateinit var sessions: SessionRepository
    @Inject lateinit var settings: SettingsStore
    @Inject lateinit var coordinator: BlockingCoordinator
    @Inject lateinit var gate: PauseGate
    @Inject lateinit var intentions: IntentionRepository

    private var data by mutableStateOf(ShieldData("", ShieldType.SESSION, "", 0L, 0, 0, 0))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (android.os.Build.VERSION.SDK_INT < 31) window.decorView.filterTouchesWhenObscured = true // LULL-SEC-017
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(android.graphics.Color.TRANSPARENT),
        )
        data = read(intent)
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = goHome()
        })
        setContent {
            val st by settings.settings.collectAsStateWithLifecycle(Settings())
            // The shield is always dark: an immersive, single-purpose screen, which Apple's guidance allows.
            StillwaterTheme() {
                androidx.compose.runtime.CompositionLocalProvider(LocalInstalledApps provides installed) {
                    ShieldScreen(
                        d = data, appName = installed.label(data.pkg),
                        idea = remember(data, st.replacements) { st.replacements.randomOrNull() },
                        onHome = ::goHome,
                        onOpenApp = {
                            startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                            finishAndRemoveTask()
                        },
                        onContinue = ::continueToApp,
                        onStartOpen = ::startTimedOpen,
                        onEndSession = { sessions.giveUp().also { if (it) coordinator.requestRefresh() } },
                        isBeast = { sessions.activeNow()?.beastMode == true },
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        data = read(intent)
    }

    private fun read(i: Intent) = ShieldData(
        pkg = i.getStringExtra(EXTRA_PKG).orEmpty(),
        type = runCatching { ShieldType.valueOf(i.getStringExtra(EXTRA_TYPE).orEmpty()) }.getOrDefault(ShieldType.SESSION),
        label = i.getStringExtra(EXTRA_LABEL).orEmpty(),
        endsAt = i.getLongExtra(EXTRA_ENDS_AT, 0L),
        opens = i.getIntExtra(EXTRA_OPENS, 0),
        limit = i.getIntExtra(EXTRA_LIMIT, 0),
        pauseSeconds = i.getIntExtra(EXTRA_PAUSE, 0),
        minutesPerOpen = i.getIntExtra(EXTRA_MINUTES, 0),
        timeUp = i.getBooleanExtra(EXTRA_TIME_UP, false),
    )

    private fun goHome() {
        startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        finishAndRemoveTask()
    }

    /** The person took the pause and still wants the app: let it through for a few minutes. */
    private fun continueToApp() {
        val pkg = data.pkg
        window.decorView.performHapticFeedback(if (android.os.Build.VERSION.SDK_INT >= 30) android.view.HapticFeedbackConstants.CONFIRM else android.view.HapticFeedbackConstants.VIRTUAL_KEY)
        gate.allow(pkg, System.currentTimeMillis())
        packageManager.getLaunchIntentForPackage(pkg)?.let { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
        finishAndRemoveTask()
    }

    /** Count one timed open and let the app through for its minutes. If none are left, say so instead. */
    private fun startTimedOpen() {
        val pkg = data.pkg
        lifecycleScope.launch {
            if (intentions.startOpen(pkg) == null) { data = data.copy(opens = maxOf(data.opens, data.limit), timeUp = false); return@launch }
            window.decorView.performHapticFeedback(if (android.os.Build.VERSION.SDK_INT >= 30) android.view.HapticFeedbackConstants.CONFIRM else android.view.HapticFeedbackConstants.VIRTUAL_KEY)
            packageManager.getLaunchIntentForPackage(pkg)?.let { startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            finishAndRemoveTask()
        }
    }

    companion object {
        const val EXTRA_PKG = "pkg"
        const val EXTRA_TYPE = "type"
        const val EXTRA_LABEL = "label"
        const val EXTRA_ENDS_AT = "ends_at"
        const val EXTRA_OPENS = "opens"
        const val EXTRA_LIMIT = "limit"
        const val EXTRA_PAUSE = "pause"
        const val EXTRA_MINUTES = "minutes"
        const val EXTRA_TIME_UP = "time_up"
    }
}

data class ShieldData(
    val pkg: String, val type: ShieldType, val label: String, val endsAt: Long, val opens: Int, val limit: Int, val pauseSeconds: Int,
    val minutesPerOpen: Int = 0, val timeUp: Boolean = false,
)

@Composable
private fun ShieldScreen(
    d: ShieldData, appName: String, idea: String?, onHome: () -> Unit, onOpenApp: () -> Unit, onContinue: () -> Unit, onStartOpen: () -> Unit,
    onEndSession: suspend () -> Boolean, isBeast: suspend () -> Boolean,
) {
    val extras = LocalExtras.current
    var remaining by remember { mutableLongStateOf(0L) }
    var pauseLeft by remember { mutableIntStateOf(d.pauseSeconds) }
    var confirmEnd by remember { mutableStateOf(false) }
    var beast by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(d) { beast = d.type == ShieldType.SESSION && isBeast(); pauseLeft = d.pauseSeconds }
    val ask = d.type == ShieldType.INTENTION_ASK
    val opensLeft = app.stillwater.domain.TimedOpens.opensLeft(d.limit, d.opens)
    LaunchedEffect(d.type, d.pauseSeconds, d.pkg) { if (d.type == ShieldType.PAUSE || ask) while (pauseLeft > 0) { delay(1_000); pauseLeft-- } }
    LaunchedEffect(d.endsAt) {
        while (true) { remaining = if (d.endsAt > 0) (d.endsAt - System.currentTimeMillis()) / 1000 else 0; delay(500) }
    }

    // A still screen whose only job is one quick decision. A flat field of the brand colour, so it is
    // never mistaken for the app you were about to open.
    val ink = MaterialTheme.colorScheme.onPrimary
    Box(Modifier.fillMaxSize().background(extras.shieldTop)) {
        app.stillwater.ui.components.FocusArt(ink, Modifier.fillMaxSize())
        Column(
            Modifier.fillMaxSize().systemBarsPadding().padding(24.dp),
            horizontalAlignment = Alignment.Start, verticalArrangement = Arrangement.Bottom,
        ) {
            if (d.pkg.isNotEmpty()) AppIcon(d.pkg, 64.dp)
            Spacer(Modifier.height(20.dp))
            Text(
                when (d.type) {
                    ShieldType.PAUSE -> "Open $appName?"
                    ShieldType.INTENTION_ASK -> when { opensLeft == 0 -> "No opens left today"; d.timeUp -> "Time's up"; else -> "Open $appName?" }
                    ShieldType.INTENTION_OPENS, ShieldType.INTENTION_TIME -> "Daily limit reached"
                    else -> "$appName is blocked"
                },
                style = MaterialTheme.typography.displayLarge.copy(fontSize = 40.sp, lineHeight = 44.sp), color = ink,
            )
            Spacer(Modifier.height(8.dp))
            Text(
                when (d.type) {
                    ShieldType.PAUSE -> "Take a breath first. You can still open it."
                    ShieldType.SESSION -> (if (beast) "Beast Mode is on. " else "") +
                        (if (d.label.isBlank() || d.label == "Focus session") "Your focus session is running." else "\"${d.label}\" is running.")
                    ShieldType.SCHEDULE -> "The ${d.label} schedule is on."
                    ShieldType.INTENTION_OPENS -> "No more than ${d.limit} opens a day. You've reached it."
                    ShieldType.INTENTION_TIME -> "No more than ${d.limit} minutes a day. You've reached it."
                    ShieldType.INTENTION_ASK -> when {
                        d.timeUp -> "Your ${app.stillwater.domain.TimedOpens.minutesText(d.minutesPerOpen)} with $appName ${if (d.minutesPerOpen == 1) "is" else "are"} over."
                        else -> "You chose no more than ${d.limit} open${if (d.limit == 1) "" else "s"} a day, ${app.stillwater.domain.TimedOpens.minutesText(d.minutesPerOpen)} each."
                    }
                },
                style = MaterialTheme.typography.bodyLarge, color = ink.copy(alpha = 0.85f),
            )
            if (d.type == ShieldType.INTENTION_OPENS || ask) {
                Spacer(Modifier.height(4.dp))
                Text("${d.opens} of ${d.limit} opens today", style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.85f))
            }
            if (d.type != ShieldType.PAUSE && d.endsAt > 0 && remaining > 0) {
                Spacer(Modifier.height(16.dp))
                Text(formatClock(remaining), style = MaterialTheme.typography.displayMedium, color = ink)
                Text("until it unblocks", style = MaterialTheme.typography.bodyMedium, color = ink.copy(alpha = 0.85f))
            }
            if (idea != null) {
                Spacer(Modifier.height(20.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Outlined.Lightbulb, null, tint = ink, modifier = Modifier.size(20.dp))
                    Text(idea, style = MaterialTheme.typography.titleMedium, color = ink)
                }
            }
            Spacer(Modifier.height(32.dp))
            if (d.type == ShieldType.PAUSE) {
                OnBrandButton("Not now", onHome)
                TextButton(onClick = onContinue, enabled = pauseLeft <= 0, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text(if (pauseLeft > 0) "Open anyway in $pauseLeft" else "Open anyway", color = ink.copy(alpha = if (pauseLeft > 0) 0.85f else 1f))
                }
            } else if (ask) {
                OnBrandButton(if (opensLeft == 0) "Go to home screen" else "Not now", onHome)
                if (opensLeft > 0) TextButton(onClick = onStartOpen, enabled = pauseLeft <= 0, modifier = Modifier.align(Alignment.CenterHorizontally)) {
                    Text(
                        if (pauseLeft > 0) "Open for ${d.minutesPerOpen} min in $pauseLeft" else "Open for ${d.minutesPerOpen} min",
                        color = ink.copy(alpha = if (pauseLeft > 0) 0.85f else 1f),
                    )
                } else TextButton(onClick = onOpenApp, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Change limit", color = ink) }
            } else {
                OnBrandButton("Go to home screen", onHome)
                if (d.type == ShieldType.SESSION && !beast) TextButton(onClick = { confirmEnd = true }, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("End session", color = ink) }
                if (d.type == ShieldType.INTENTION_OPENS || d.type == ShieldType.INTENTION_TIME) TextButton(onClick = onOpenApp, modifier = Modifier.align(Alignment.CenterHorizontally)) { Text("Change limit", color = ink) }
            }
        }
    }

    if (confirmEnd) AlertDialog(
        onDismissRequest = { confirmEnd = false },
        title = { Text("End this session?") },
        text = { Text("Your apps unblock now and the session won't count as focused time.") },
        confirmButton = { TextButton(onClick = { scope.launch { onEndSession(); confirmEnd = false; onHome() } }) { Text("End session", color = MaterialTheme.colorScheme.error) } },
        dismissButton = { TextButton(onClick = { confirmEnd = false }) { Text("Keep going") } },
    )
}

/** The one confirm-style button on the block screen: ink-coloured pill on the brand field. */
@Composable
private fun OnBrandButton(text: String, onClick: () -> Unit) {
    androidx.compose.material3.Button(
        onClick = onClick, modifier = Modifier.fillMaxWidth().height(58.dp), shape = androidx.compose.foundation.shape.CircleShape,
        colors = androidx.compose.material3.ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.onPrimary, contentColor = MaterialTheme.colorScheme.primary),
    ) { Text(text, style = MaterialTheme.typography.labelLarge) }
}
