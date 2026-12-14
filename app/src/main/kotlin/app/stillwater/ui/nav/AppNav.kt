package app.stillwater.ui.nav

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.widthIn
import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.unit.IntSize
import app.stillwater.ui.theme.rememberIncreasedContrast
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavBackStackEntry
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.layout.height
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import app.stillwater.data.prefs.Settings
import app.stillwater.system.Permissions
import app.stillwater.ui.MainViewModel
import app.stillwater.ui.components.LocalBarInset
import app.stillwater.ui.components.Springs
import app.stillwater.ui.components.rememberReduceMotion
import app.stillwater.ui.screens.ActiveSessionScreen
import app.stillwater.ui.screens.BackgroundHelpScreen
import app.stillwater.ui.screens.FocusGroupsScreen
import app.stillwater.ui.screens.HomeScreen
import app.stillwater.ui.screens.OnboardingScreen
import app.stillwater.ui.screens.ProgressScreen
import app.stillwater.ui.screens.PrivacyScreen
import app.stillwater.ui.screens.ScheduleEditorScreen
import app.stillwater.ui.screens.SchedulesScreen
import app.stillwater.ui.screens.ScreenTimeScreen
import app.stillwater.ui.screens.SessionSetupScreen
import app.stillwater.ui.screens.SettingsScreen

private object Route {
    const val HOME = "home"; const val SCHEDULES = "schedules"; const val SCREEN_TIME = "screentime"; const val PROGRESS = "progress"
    const val GROUPS = "groups"; const val SETTINGS = "settings"; const val PRIVACY = "privacy"; const val BG_HELP = "bghelp"
    const val SESSION_NEW = "session/new"; const val SESSION = "session"
    const val SCHEDULE_EDIT = "schedule/edit?id={id}&tpl={tpl}"
    fun scheduleEdit(id: String?, template: Int? = null) = "schedule/edit?" + listOfNotNull(id?.let { "id=$it" }, template?.let { "tpl=$it" }).joinToString("&")
}

/** Tab labels name what is inside, not a generic container. */
private data class Tab(val route: String, val label: String, val icon: ImageVector, val selectedIcon: ImageVector)
// Single-word labels, outlined icons that fill in when selected.
private val Tabs = listOf(
    Tab(Route.HOME, "Home", Icons.Outlined.Home, Icons.Default.Home),
    Tab(Route.PROGRESS, "Progress", Icons.Outlined.GridView, Icons.Default.GridView),
    Tab(Route.SCHEDULES, "Schedules", Icons.Outlined.Schedule, Icons.Default.Schedule),
    Tab(Route.SCREEN_TIME, "Screen time", Icons.Outlined.BarChart, Icons.Default.BarChart),
)
private val TabRoutes = Tabs.map { it.route }.toSet()

@Composable
fun AppNav(vm: MainViewModel, settings: Settings, resumeTick: Int) {
    val permissions by vm.permissions.collectAsStateWithLifecycle()
    val apps by vm.apps.collectAsStateWithLifecycle()
    val helper: Permissions = vm.permissionIntents()
    val context = LocalContext.current
    val reduceMotion = rememberReduceMotion()

    if (!settings.onboardingDone) {
        OnboardingScreen(permissions, apps, helper, onFinish = { vm.completeOnboarding() })
        return
    }

    // Notifications are asked for at the moment they become useful: right after the first session starts.
    val notifLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { vm.refreshPermissions() }
    var askedNotifications by rememberSaveable { mutableStateOf(false) }
    val onSessionStarted: () -> Unit = {
        if (Build.VERSION.SDK_INT >= 33 && !permissions.notifications && !askedNotifications) {
            askedNotifications = true; notifLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
    val nav = rememberNavController()
    val backStack by nav.currentBackStackEntryAsState()
    val current = backStack?.destination?.route
    val showBar = current in TabRoutes
    var barHeightPx by remember { mutableStateOf(0) }
    val barInset = if (showBar) with(LocalDensity.current) { barHeightPx.toDp() } else 0.dp

    // Tabs cross-fade (they are peers). Everything else moves along one horizontal axis and leaves the
    // way it came: in from the right, back out to the right. Reduced motion: fade only.
    fun bothTabs(s: NavBackStackEntry, t: NavBackStackEntry) = s.destination.route in TabRoutes && t.destination.route in TabRoutes
    val enter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        if (reduceMotion || bothTabs(initialState, targetState)) fadeIn(tween(if (reduceMotion) 120 else 180))
        else slideInHorizontally(Springs.smooth()) { it / 4 } + fadeIn(tween(160))
    }
    val exit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        if (reduceMotion || bothTabs(initialState, targetState)) fadeOut(tween(120))
        else slideOutHorizontally(Springs.smooth()) { -it / 8 } + fadeOut(tween(140))
    }
    val popEnter: AnimatedContentTransitionScope<NavBackStackEntry>.() -> EnterTransition = {
        if (reduceMotion) fadeIn(tween(120)) else slideInHorizontally(Springs.smooth()) { -it / 8 } + fadeIn(tween(160))
    }
    val popExit: AnimatedContentTransitionScope<NavBackStackEntry>.() -> ExitTransition = {
        if (reduceMotion) fadeOut(tween(120)) else slideOutHorizontally(Springs.smooth()) { it / 4 } + fadeOut(tween(140))
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        // On tablets and in landscape the content keeps a readable column instead of stretching.
        Box(Modifier.widthIn(max = 640.dp).fillMaxSize()) {
            Box(Modifier.fillMaxSize()) {
            CompositionLocalProvider(LocalBarInset provides barInset) {
                NavHost(
                    nav, startDestination = Route.HOME, modifier = Modifier.fillMaxSize(),
                    enterTransition = enter, exitTransition = exit, popEnterTransition = popEnter, popExitTransition = popExit,
                ) {
                    composable(Route.HOME) {
                        HomeScreen(
                            apps = apps, permissions = permissions,
                            onOpenSettings = { nav.navigate(Route.SETTINGS) },
                            onStartSession = { nav.navigate(Route.SESSION_NEW) },
                            onOpenSession = { nav.navigate(Route.SESSION) },
                            onOpenSchedules = { nav.navigate(Route.SCHEDULES) { popUpTo(Route.HOME) { saveState = true }; launchSingleTop = true; restoreState = true } },
                            onOpenGroups = { nav.navigate(Route.GROUPS) },
                            onOpenUsage = { nav.navigate(Route.SCREEN_TIME) { popUpTo(Route.HOME) { saveState = true }; launchSingleTop = true; restoreState = true } },
                            onSessionStarted = onSessionStarted,
                            prefillPkg = vm.pendingIntention.collectAsStateWithLifecycle().value,
                            onPrefillConsumed = { vm.pendingIntention.value = null },
                        )
                    }
                    composable(Route.PROGRESS) { ProgressScreen() }
                    composable(Route.SCHEDULES) { SchedulesScreen(onNew = { nav.navigate(Route.scheduleEdit(null)) }, onTemplate = { nav.navigate(Route.scheduleEdit(null, it)) }, onEdit = { nav.navigate(Route.scheduleEdit(it)) }) }
                    composable(Route.SCREEN_TIME) {
                        ScreenTimeScreen(
                            permissions, resumeTick,
                            onGrantUsage = { context.startActivity(helper.usageAccessIntent()) },
                            onMakeIntention = { pkg -> vm.pendingIntention.value = pkg; nav.navigate(Route.HOME) { popUpTo(Route.HOME) { inclusive = true } } },
                        )
                    }
                    composable(Route.SETTINGS) {
                        SettingsScreen(
                            settings, permissions, helper, onBack = { nav.popBackStack() },
                            onNotifications = { vm.setNotifications(it) }, onFollowSystem = { vm.setFollowSystem(it) }, onRefreshPermissions = vm::refreshPermissions,
                            onPrivacy = { nav.navigate(Route.PRIVACY) }, onBackgroundHelp = { nav.navigate(Route.BG_HELP) },
                            onGroups = { nav.navigate(Route.GROUPS) },
                        )
                    }
                    composable(Route.GROUPS) { FocusGroupsScreen(apps, onBack = { nav.popBackStack() }) }
                    composable(Route.PRIVACY) { PrivacyScreen { nav.popBackStack() } }
                    composable(Route.BG_HELP) { BackgroundHelpScreen { nav.popBackStack() } }
                    composable(Route.SESSION_NEW) {
                        SessionSetupScreen(apps, onBack = { nav.popBackStack() }, onStarted = {
                            onSessionStarted()
                            nav.navigate(Route.SESSION) { popUpTo(Route.HOME) }
                        })
                    }
                    composable(Route.SESSION) { ActiveSessionScreen(onBack = { nav.popBackStack() }, onNew = { nav.navigate(Route.SESSION_NEW) }) }
                    composable(Route.SCHEDULE_EDIT, arguments = listOf(navArgument("id") { type = NavType.StringType; nullable = true; defaultValue = null }, navArgument("tpl") { type = NavType.StringType; nullable = true; defaultValue = null })) { e ->
                        ScheduleEditorScreen(e.arguments?.getString("id"), apps, template = e.arguments?.getString("tpl"), onBack = { nav.popBackStack() })
                    }
                }
            }
            }

            // A flat bar on the paper colour, one hairline above it. The selected tab gets a filled pill.
            if (showBar) Column(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                    .onSizeChanged { barHeightPx = it.height }
                    .background(MaterialTheme.colorScheme.background),
            ) {
                HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant)
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = density.fontScale.coerceAtMost(1.15f))) {
                    NavigationBar(containerColor = androidx.compose.ui.graphics.Color.Transparent, tonalElevation = 0.dp) {
                        Tabs.forEach { t ->
                            val selected = current == t.route
                            NavigationBarItem(
                                selected = selected,
                                onClick = { nav.navigate(t.route) { popUpTo(Route.HOME) { saveState = true }; launchSingleTop = true; restoreState = true } },
                                icon = { Icon(if (selected) t.selectedIcon else t.icon, null) },
                                label = { Text(t.label, maxLines = 1, softWrap = false) },
                                colors = NavigationBarItemDefaults.colors(
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer, selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant, unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                        }
                    }
                }
            }
        }
    }
}
